package com.storevani.smartrouter.scr01

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

internal fun shareError(code: String) = when (code) {
    "ROOT" -> "Không có quyền root."
    "WIFI" -> "Bật điểm phát Wi-Fi Samsung và kiểm tra chuyển tiếp IPv4."
    "VPN" -> "Chỉ kết nối VPN đã chọn (NetBird hoặc Tailscale) rồi thử lại."
    "TARGET" -> "Không tìm thấy tập tuyến IPv4 nội bộ phù hợp."
    "RETURN" -> "Thiếu tuyến trả về Wi-Fi."
    "BUSY" -> "Có quy tắc trùng. Cần kiểm tra trước khi bật."
    "FILTER", "ROUTE" -> "Không cài được quy tắc chia sẻ."
    "LOST" -> "Mạng hoặc tuyến đã đổi. Hãy kiểm tra rồi bật lại."
    "CLEANUP" -> "Chưa xác nhận gỡ hết quy tắc. Kiểm tra qua ADB."
    else -> "Không đọc được trạng thái root."
}

private class NativeShareChild(private val process: Process) : ShareLeaseChild {
    private val input = process.inputStream.bufferedReader()

    override suspend fun readLine(): String? = withContext(Dispatchers.IO) {
        input.readLine()
    }

    override suspend fun writeLine(line: String, allowed: () -> Boolean): Unit = withContext(Dispatchers.IO) {
        if (allowed()) {
            process.outputStream.write((line + "\n").toByteArray())
            process.outputStream.flush()
        }
    }

    override suspend fun awaitExit() {
        while (process.isAlive) delay(100)
    }
}

// Shared by the HOME alias and the launcher activity. No saved ON state.
object ShareSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var view by mutableStateOf(ShareLeaseView())
    private var appContext: Context? = null
    private var provider by mutableStateOf<VpnProvider>(NetBird)
    val title get() = if (view.phase == SharePhase.OFF && !checkingStart) "Chia sẻ VPN qua Wi-Fi" else "Chia sẻ ${provider.name} qua Wi-Fi"
    private var checkingStart by mutableStateOf(false)
    private var preflightError by mutableStateOf<String?>(null)
    private val lease = ShareLease(scope, { next ->
        val autoCheck = next.canCheck && view.phase != SharePhase.CHECKING
        view = next
        appContext?.let { app ->
            if (next.phase == SharePhase.OFF)
                app.getSharedPreferences("session",0).edit().remove("dirty").apply()
            if (autoCheck) scope.launch { yield(); checkClean(app) }
        }
    })
    fun attach(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        if (context.getSharedPreferences("session",0).getBoolean("dirty",false))
            lease.requireCheck()
    }
    val label get() = if (checkingStart) "Đang kiểm tra" else when (view.phase) {
        SharePhase.OFF -> "Tắt"
        SharePhase.STARTING -> "Đang bật"
        SharePhase.ACTIVE -> if (view.frame == "WAITING") "Đang chờ VPN" else "Đã bật"
        SharePhase.STOPPING -> "Đang tắt"
        SharePhase.UNVERIFIED -> "Chưa xác minh đã tắt"
        SharePhase.CHECKING -> "Đang kiểm tra"
    }
    val note get() = preflightError ?: when (view.phase) {
        SharePhase.OFF -> when (val frame = view.frame) {
            null -> "Chỉ mạng nội bộ IPv4. Internet vẫn qua SIM."
            "CLOSED" -> "Đã xác nhận không còn quy tắc chia sẻ của SCR01."
            else -> shareError(frame) + " Đã xác nhận gỡ chia sẻ."
        }
        SharePhase.STARTING -> "Đang kiểm tra ${provider.name} và điểm phát…"
        SharePhase.ACTIVE -> if (view.frame == "WAITING") "Đã gỡ tuyến cũ. Đang chờ Tailscale kết nối lại trên cùng điểm phát." else "Đã cài ${view.frame?.substringAfter(' ')} tuyến IPv4 cho mọi máy Wi-Fi. Cần kiểm tra từ máy khách."
        SharePhase.STOPPING -> "Đã yêu cầu dừng; đang chờ SCR01 xác nhận gỡ quy tắc."
        SharePhase.UNVERIFIED -> (view.frame?.let { shareError(it) + " " } ?: "") +
            "Chưa xác nhận gỡ hết quy tắc. Tạm khóa đổi mạng. Có thể kiểm tra lại hoặc dùng Samsung/USB."
        SharePhase.CHECKING -> "Đang đọc trạng thái quy tắc, không thay đổi mạng."
    }
    val enabled get() = view.canStop
    val busy get() = checkingStart || view.busy
    val mayStart get() = !networkMutationBusy
    val mayCheck get() = view.canCheck

    fun stop() = lease.stop()

    internal fun start(context: Context, selected: VpnProvider) {
        if (!mayStart || (selected !== NetBird && selected !== Tailscale)) return
        provider = selected
        val app = context.applicationContext
        checkingStart = true
        preflightError = null
        scope.launch {
            try {
                if (selected.state() != TunnelState.ACTIVE) {
                    preflightError = "Cần kết nối ${selected.name} trước khi chia sẻ."
                    return@launch
                }
                val state = withContext(Dispatchers.IO) { parseQuickStatus(quickReply(app, "QUICK_READ", 8)) }
                if (state.hotspot != true) {
                    preflightError = shareError("WIFI")
                    return@launch
                }
                lease.start { withContext(Dispatchers.IO) {
                    val script = app.resources.openRawResource(R.raw.sharing).bufferedReader().use { it.readText() }
                    check(app.getSharedPreferences("session",0).edit().putBoolean("dirty",true).commit())
                    NativeShareChild(ProcessBuilder("/system/bin/su", "-c", "action=start\nprovider=${selected.packageName}\n$script").start())
                } }
            } finally { checkingStart = false }
        }
    }

    fun checkClean(context: Context) {
        val app = context.applicationContext
        lease.checkClean { withContext(Dispatchers.IO) {
            val script = app.resources.openRawResource(R.raw.sharing).bufferedReader().use { it.readText() }
            val probe = ProcessBuilder("/system/bin/su", "-c", "action=check_clean\n$script").start()
            try {
                probe.waitFor(8, TimeUnit.SECONDS) && probe.exitValue() == 0 && probe.inputStream.use { stream ->
                    val count = stream.available()
                    if (count !in 1..16) false else {
                        val bytes = ByteArray(count)
                        stream.read(bytes) == count && bytes.decodeToString().trimEnd('\r', '\n') == "CLEAN"
                    }
                }
            } finally {
                // This probe is read-only, never the mutation child.
                if (probe.isAlive) probe.destroyForcibly()
            }
        } }
    }
}

@Composable
fun ShareSwitch(share: ShareSession, confirm: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(share.title, 14, bold = true)
            Label(share.label + if (share.enabled) " · Mọi máy Wi-Fi" else " · NetBird / Tailscale", 12, muted)
        }
        Switch(checked = share.enabled, enabled = share.mayStart || share.enabled,
            onCheckedChange = { if (it) confirm() else share.stop() })
    }
    Text(share.note, fontSize = 12.sp, lineHeight = 16.sp, color = muted)
    val context = androidx.compose.ui.platform.LocalContext.current
    if (share.mayCheck) TextButton(onClick = { share.checkClean(context) }) { Text("Kiểm tra đã gỡ") }
}

@Composable
fun ShareDialog(share: ShareSession, close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selected by remember { mutableStateOf<VpnProvider>(
        if (VpnSession.observed.tail == TunnelState.ACTIVE) Tailscale else NetBird
    ) }
    AlertDialog(onDismissRequest = close, title = { Text("Chia sẻ cho mọi máy Wi-Fi?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (vpn in listOf(NetBird, Tailscale)) {
                        FilterChip(selected === vpn, { selected = vpn }, { Text(vpn.name) })
                    }
                }
                Text("Tất cả máy đang kết nối và máy vào Wi-Fi sau này sẽ dùng được các tuyến IPv4 nội bộ phù hợp với quyền của SCR01 trên ${selected.name}. Chỉ bật khi tin cậy mọi máy khách.\n\nInternet vẫn qua SIM. Không chia sẻ DNS hoặc IPv6. Trong phiên này, Tailscale tự cập nhật tuyến khi kết nối lại hoặc thay đổi danh sách máy.")
            }
        },
        confirmButton = { Button(onClick = { close(); share.start(context, selected) }, enabled = share.mayStart) { Text("Bật chia sẻ") } },
        dismissButton = { TextButton(onClick = close) { Text("Hủy") } })
}
