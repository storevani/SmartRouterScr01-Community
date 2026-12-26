package com.storevani.smartrouter.scr01

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.*
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

// Explicitly enabled for this session only. Never bring back a manually disabled connection on boot.
internal object Recovery {
    var internet by mutableStateOf(false)
        private set
    /** The VPN kept connected. Android allows one VPN at a time, so there is at most one. */
    var vpn by mutableStateOf<VpnProvider?>(null)
        private set
    var message by mutableStateOf("Chỉ theo dõi")
    val enabled get() = internet || vpn != null
    var generation = 0
        private set
    fun set(context: Context, sim: Boolean, keep: VpnProvider?) {
        generation++
        val intent = Intent(context, RecoveryService::class.java)
        internet = sim
        vpn = keep
        if (!enabled) {
            message = "Đã dừng thử lại"
            context.stopService(intent)
        } else {
            message = "Đang kiểm tra…"
            runCatching { ContextCompat.startForegroundService(context,intent) }.onFailure {
                reset()
                message = "Không khởi chạy được. Mở lại ứng dụng."
            }
        }
    }
    fun reset() {
        generation++
        internet = false
        vpn = null
        message = "Chỉ theo dõi"
    }
}

@Composable
internal fun RecoveryCard() {
    val context = LocalContext.current
    val active = Recovery.enabled
    Panel(Modifier.fillMaxWidth()) {
        Label("Tự phục hồi",16,bold=true)
        Text(Cellular.state.description, color=accent)
        Text(Recovery.message,style=MaterialTheme.typography.bodySmall)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Internet SIM",Modifier.weight(1f))
            Switch(Recovery.internet,{ Recovery.set(context,it,Recovery.vpn) })
        }
        for (provider in listOf(NetBird,Tailscale)) Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Duy trì ${provider.name}",Modifier.weight(1f))
            Switch(Recovery.vpn===provider,{ Recovery.set(context,Recovery.internet,if (it) provider else null) },
                enabled=Recovery.vpn===provider || (!vpnTransitionBusy && canMaintain(provider,Recovery.vpn,VpnSession.observed)),
                modifier=Modifier.semantics { contentDescription="Duy trì ${provider.name}" })
        }
        Text("Chỉ trong phiên này. Yêu cầu lại mạng khi dữ liệu SIM đang bật. Duy trì VPN sẽ tự kết nối lại hồ sơ đã cấp quyền, kể cả khi tắt từ app khác. Mỗi lúc chỉ duy trì một VPN. Tối đa 5 lượt mỗi sự cố. Không tự chia sẻ VPN.",
            color=muted,style=MaterialTheme.typography.bodySmall)
        if (active) TextButton(onClick={Recovery.set(context,false,null)}) { Text("Dừng tự phục hồi") }
    }
}

class RecoveryService: Service() {
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val signals = Channel<Unit>(Channel.CONFLATED)
    private var worker: Job? = null
    private val cm by lazy { getSystemService(ConnectivityManager::class.java) }
    private val tunnel = object: ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { signals.trySend(Unit) }
        override fun onLost(network: Network) { signals.trySend(Unit) }
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("router_recovery","Tự phục hồi",NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this,0,Intent(this,RecoveryService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE)
        val show = PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        startForeground(71, Notification.Builder(this,"router_recovery")
            .setContentTitle("Smart Router · Tự phục hồi")
            .setContentText("Đang theo dõi kết nối trong phiên này")
            .setContentIntent(show).setSmallIcon(android.R.drawable.stat_notify_sync).setOngoing(true)
            .addAction(Notification.Action.Builder(null,"Dừng",stop).build()).build())
        ShareSession.attach(this)
        Cellular.attach(this)
        scope.launch { Cellular.changes.collect { signals.trySend(Unit) } }
        val request = NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN).build()
        runCatching { cm.registerNetworkCallback(request,tunnel,Handler(Looper.getMainLooper())) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP" || !Recovery.enabled) {
            Recovery.reset()
            stopSelf()
        } else {
            worker?.cancel()
            val token = Recovery.generation
            worker = scope.launch {
                try { monitor(token) } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    if (token == Recovery.generation) {
                        Recovery.reset()
                        Recovery.message = "Không đọc được mạng. Hãy kiểm tra quyền."
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun mobileEnabled() = withContext(Dispatchers.IO) {
        parseQuickStatus(quickReply(applicationContext,"QUICK_READ",8)).mobile
    }

    private suspend fun refreshCellular(token: Int) {
        val cb = object: ConnectivityManager.NetworkCallback() {}
        try {
            if (!Recovery.internet || token != Recovery.generation || networkMutationBusy) return
            cm.requestNetwork(Cellular.request,cb,15_000)
            withTimeoutOrNull(15_000) {
                while (Cellular.state != Link.ONLINE && token == Recovery.generation) delay(500)
            }
        } finally { runCatching { cm.unregisterNetworkCallback(cb) } }
    }

    private suspend fun monitor(token: Int) {
        var cellAttempts = 0
        var vpnAttempts = 0
        while (currentCoroutineContext().isActive && token == Recovery.generation) {
            val link = Cellular.state
            if (link == Link.ONLINE) cellAttempts = 0
            val kept = Recovery.vpn
            val tunnelState = if (kept != null && link == Link.ONLINE) kept.state() else TunnelState.UNKNOWN
            if (tunnelState == TunnelState.ACTIVE) vpnAttempts = 0
            val data = if (link == Link.ONLINE && kept == null) true else mobileEnabled()
            if (token != Recovery.generation) return
            val action = repairFor(link,data,Recovery.internet,kept != null,tunnelState,networkMutationBusy)
            val attempt = if (action == Repair.CELLULAR) cellAttempts else vpnAttempts
            if (action == Repair.NONE || attempt >= retrySeconds.size) {
                Recovery.message = when {
                    networkMutationBusy -> "Đợi thao tác mạng hoàn tất"
                    data == false -> "Tôn trọng lựa chọn tắt dữ liệu SIM"
                    data == null -> "Chưa đọc được công tắc SIM"
                    link == Link.CAPTIVE -> "Cần đăng nhập mạng"
                    action != Repair.NONE -> "Đã hết 5 lượt. Kiểm tra mạng hoặc tắt rồi bật lại."
                    link != Link.ONLINE -> "Đang chờ Internet SIM"
                    kept != null -> "${kept.name}: ${tunnelState.description}"
                    else -> "Mạng đang hoạt động"
                }
                // Network events wake the monitor immediately. Slow fallback for changes outside the app.
                withTimeoutOrNull(if(networkMutationBusy) 5000L else 60000L) { signals.receive() }
                continue
            }
            val wait = retrySeconds[attempt]
            val label = if (action == Repair.CELLULAR) "Internet SIM" else kept?.name.orEmpty()
            Recovery.message = "$label · thử ${attempt+1}/5 sau $wait giây"
            if (withTimeoutOrNull(wait*1000L) { signals.receive() } != null) continue
            val on = mobileEnabled()
            if (token != Recovery.generation || networkMutationBusy || link != Cellular.state || on != true) continue
            if (action == Repair.CELLULAR) {
                cellAttempts++
                HealthLog.event("Yêu cầu lại mạng SIM · $cellAttempts/5",LogGroup.NETWORK)
                refreshCellular(token)
            } else if (kept != null && Recovery.vpn === kept) {
                vpnAttempts++
                HealthLog.event("Thử lại ${kept.name} · $vpnAttempts/5",LogGroup.NETWORK)
                VpnSession.switch(applicationContext,kept,true,token)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { cm.unregisterNetworkCallback(tunnel) }
        if (Recovery.enabled) Recovery.reset()
        super.onDestroy()
    }
}
