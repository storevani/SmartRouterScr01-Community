package com.storevani.smartrouter.scr01

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal enum class TunnelState(val description:String) {
    OFF("Đã tắt"), ACTIVE("Đã có đường hầm"), STARTING("Dịch vụ đang chạy, chưa có đường hầm"),
    OTHER("Đang có VPN khác hoặc chưa rõ chủ đường hầm"), MISSING("Chưa cài đặt"),
    MANAGED("VPN luôn bật đang do Android quản lý"), SETUP("Cần mở NetBird để cấp quyền VPN"),
    UNKNOWN("Chưa đọc được trạng thái. Kiểm tra root.")
}

// Each provider owns its own connection protocol. Sharing routes is a separate, explicit action.
internal interface VpnProvider {
    val name:String
    val packageName:String
    suspend fun state(): TunnelState
    suspend fun change(context:Context,connect:Boolean,allowed:()->Boolean):Boolean
}

internal data class VpnSnapshot(
    val bird:TunnelState=TunnelState.UNKNOWN,
    val tail:TunnelState=TunnelState.UNKNOWN
) {
    operator fun get(provider:VpnProvider) = when(provider) {
        NetBird -> bird
        Tailscale -> tail
        else -> TunnelState.UNKNOWN
    }
}

internal fun parseVpnSnapshot(line:String?):VpnSnapshot {
    val parts=line?.split(" ") ?: return VpnSnapshot()
    if(parts.size!=2) return VpnSnapshot()
    val states=parts.map { name -> TunnelState.entries.firstOrNull { it.name==name } ?: return VpnSnapshot() }
    val (a,b)=states
    fun guard(own:TunnelState,other:TunnelState)=when {
        own==TunnelState.MISSING -> own
        own==TunnelState.MANAGED || other==TunnelState.MANAGED -> TunnelState.MANAGED
        other==TunnelState.ACTIVE || other==TunnelState.STARTING -> TunnelState.OTHER
        other==TunnelState.UNKNOWN -> TunnelState.UNKNOWN
        else -> own
    }
    return VpnSnapshot(guard(a,b),guard(b,a))
}

private suspend fun execute(script:String):String?=withContext(Dispatchers.IO) {
    runCatching {
        val p=ProcessBuilder("/system/bin/su","-c",script).start()
        try {
            if(p.waitFor(8,TimeUnit.SECONDS) && p.exitValue()==0)
                p.inputStream.bufferedReader().use { it.readLine() }
            else null
        } finally { p.destroyForcibly() }
    }.getOrNull()
}

// Fixed package and service identifiers only. No tunnel addresses or account names leave the shell.
internal val vpnStatusScript="""
    [ "$(id -u)" = 0 ] || exit 1
    managed=$(settings get secure always_on_vpn_app) || exit 1
    packages=$(cmd package list packages -U --user 0) || exit 1
    [ -n "${'$'}packages" ] || exit 1
    interfaces=$(ls /sys/class/net) || exit 1
    tunnels=$(echo "${'$'}interfaces" | grep -E '^tun[0-9]+$')
    if [ -n "${'$'}tunnels" ]; then
        [ "$(echo "${'$'}tunnels" | wc -l)" = 1 ] || { echo "OTHER OTHER"; exit; }
        owners=$(dumpsys connectivity | grep -F "InterfaceName: ${'$'}tunnels ")
    fi
    status() {
        uid=$(echo "${'$'}packages" | awk -v pkg="package:${'$'}1" '${'$'}1==pkg{sub(/^uid:/,"",${'$'}2);print ${'$'}2}')
        [ -n "${'$'}uid" ] || { echo MISSING; return; }
        echo "${'$'}uid" | grep -Eq '^[0-9]+$' || { echo UNKNOWN; return; }
        [ "${'$'}managed" = null ] || { echo MANAGED; return; }
        if [ -n "${'$'}tunnels" ]; then
            if echo "${'$'}owners" | grep -Eq "OwnerUid: ?${'$'}uid([^0-9]|$)"; then echo ACTIVE
            else echo OTHER; fi
            return
        fi
        svc=$(dumpsys activity services "${'$'}1") || { echo UNKNOWN; return; }
        if echo "${'$'}svc" | grep -F ServiceRecord | grep -Fq "${'$'}1/${'$'}2"; then echo STARTING
        elif cmd appops get "${'$'}1" ACTIVATE_VPN | grep -q 'ACTIVATE_VPN: allow'; then echo OFF
        else echo SETUP; fi
    }
    echo "$(status io.netbird.client .tool.VPNService) $(status com.tailscale.ipn .IPNService)"
""".trimIndent()

internal suspend fun readVpns()=parseVpnSnapshot(execute(vpnStatusScript))

internal fun vpnRequestAllowed(state:TunnelState,connect:Boolean,busy:Boolean) =
    canToggle(state,busy) && (state==TunnelState.OFF)==connect

internal object Tailscale : VpnProvider {
    override val name="Tailscale"
    override val packageName="com.tailscale.ipn"
    override suspend fun state()=readVpns().tail
    fun action(connect:Boolean)=packageName+if(connect)".CONNECT_VPN" else ".DISCONNECT_VPN"

    override suspend fun change(context:Context,connect:Boolean,allowed:()->Boolean):Boolean {
        val current=state()
        if(!allowed()) return false
        return request(context,current,connect,ShareSession.busy || ApChange.inFlight,Recovery.vpn===NetBird)
    }

    internal fun request(context:Context,current:TunnelState,connect:Boolean,busy:Boolean,maintainBird:Boolean):Boolean {
        if(!vpnRequestAllowed(current,connect,busy) || (connect && maintainBird)) return false
        val intent=android.content.Intent(action(connect))
            .setClassName(packageName,"com.tailscale.ipn.IPNReceiver")
            .addFlags(android.content.Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        return runCatching { context.sendBroadcast(intent) }.isSuccess
    }
}

internal object NetBird : VpnProvider {
    override val name="NetBird"
    override val packageName="io.netbird.client"
    override suspend fun state()=readVpns().bird

    override suspend fun change(context:Context,connect:Boolean,allowed:()->Boolean):Boolean {
        val current=state()
        if (!allowed()) return false
        if (!vpnRequestAllowed(current,connect,ShareSession.busy || ApChange.inFlight)) return false
        if(connect && !withContext(Dispatchers.IO) { selectNetBird(context,true) }) return false
        if (!allowed()) return false
        // NetBird Android v0.6.5 handles the system start action by running its saved profile.
        val command=if(connect)
            "am start-foreground-service --user 0 -a android.net.VpnService -n io.netbird.client/.tool.VPNService"
        else "am stop-service --user 0 -n io.netbird.client/.tool.VPNService"
        // Android am stop-service can return a nonzero status on success. Verify by observing the service.
        execute("$command >/dev/null 2>&1")
        if(!connect && state()==TunnelState.ACTIVE && !ShareSession.busy)
            withContext(Dispatchers.IO) { selectNetBird(context,false) }
        return true
    }
}

/** One VPN is kept at a time, and never one that would push out a running tunnel of the other. */
internal fun canMaintain(provider:VpnProvider,kept:VpnProvider?,seen:VpnSnapshot):Boolean {
    val other=if(provider===NetBird) Tailscale else NetBird
    return kept==null && seen[provider]!=TunnelState.MISSING &&
        seen[other] !in setOf(TunnelState.ACTIVE,TunnelState.STARTING)
}

internal fun canToggle(state:TunnelState, busy:Boolean)=!busy &&
    state in setOf(TunnelState.OFF,TunnelState.ACTIVE,TunnelState.STARTING)

internal object VpnSession {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    var busy by mutableStateOf(false)
        private set
    var observed by mutableStateOf(VpnSnapshot())
        private set
    private val messages=mutableStateMapOf<VpnProvider,String>()
    var generation by mutableIntStateOf(0)
        private set
    fun message(provider:VpnProvider)=messages[provider].orEmpty()

    suspend fun refresh() {
        if(busy) return
        val stamp=generation
        val fresh=readVpns()
        if(stamp!=generation || busy) return
        for(p in listOf(NetBird,Tailscale)) if(fresh[p]!=observed[p]) messages.remove(p)
        observed=fresh
    }

    fun switch(context:Context,provider:VpnProvider,connect:Boolean,token:Int?=null) {
        if(networkMutationBusy || (connect && Recovery.vpn.let { it!=null && it!==provider })) return
        if (!connect && provider===Recovery.vpn) Recovery.set(context,Recovery.internet,null)
        busy=true
        generation++
        messages[provider]=if(connect)"Đang kết nối…" else "Đang ngắt…"
        scope.launch {
            try {
                val target=if(connect)TunnelState.ACTIVE else TunnelState.OFF
                val sent=provider.change(context,connect) {
                    token == null || (token == Recovery.generation && Recovery.vpn===provider && Cellular.state == Link.ONLINE)
                }
                for(i in 0 until (if(sent)16 else 1)) {
                    if(sent) delay(800)
                    observed=readVpns()
                    if(observed[provider]==target) {
                        messages.remove(provider)
                        if(sent) HealthLog.event(provider.name+if(connect)" đã có đường hầm" else " đã ngắt",LogGroup.NETWORK)
                        return@launch
                    }
                    if(observed[provider] in setOf(TunnelState.OTHER,TunnelState.MANAGED,TunnelState.MISSING)) break
                }
                messages[provider]="Chưa xác nhận thay đổi. Mở ${provider.name} để kiểm tra."
            } finally { busy=false }
        }
    }
}

internal val vpnTransitionBusy: Boolean get() = VpnSession.busy

@Composable
internal fun VpnCards() {
    val owner=LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(isActive) {
                VpnSession.refresh()
                delay(15000)
            }
        }
    }
    VpnCard(NetBird)
    VpnCard(Tailscale)
}

@Composable
private fun VpnCard(provider:VpnProvider) {
    val context=LocalContext.current
    val session=VpnSession
    val state=session.observed[provider]
    val checked=state==TunnelState.ACTIVE || state==TunnelState.STARTING
    val conflict=Recovery.vpn.let { it!=null && it!==provider } && !checked
    val description=when {
        state==TunnelState.SETUP -> "Mở ${provider.name} để đăng nhập và cấp quyền VPN."
        state==TunnelState.OFF && conflict -> "Tắt Duy trì ${Recovery.vpn?.name} trước khi bật ${provider.name}."
        else -> state.description
    }
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Symbol("shield",if(provider===Tailscale)accent else violet)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)){
                Label(provider.name,16,bold=true)
                Text(description,style=MaterialTheme.typography.bodySmall,color=muted)
            }
            Switch(checked=checked,enabled=canToggle(state,networkMutationBusy) && !conflict,
                modifier=Modifier.semantics { contentDescription=provider.name },
                onCheckedChange={ session.switch(context.applicationContext,provider,it) })
        }
        if(session.message(provider).isNotBlank()) Text(session.message(provider),color=muted)
        if(ShareSession.busy && checked) Text("Tắt chia sẻ định tuyến trước khi ngắt VPN.",color=muted)
        if(state==TunnelState.MISSING && provider===Tailscale) {
            TextButton(onClick={context.launchApp(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://tailscale.com/download/android")))}) { Text("Tải Tailscale ↗") }
        } else if(state!=TunnelState.MISSING) {
            TextButton(enabled=!networkMutationBusy && state!=TunnelState.OTHER && !conflict,
                onClick={context.launchApp(context.packageManager.getLaunchIntentForPackage(provider.packageName))}) {
                Text("Mở ${provider.name} ↗")
            }
        }
    }
}
