package com.storevani.smartrouter.scr01

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.util.Base64
import java.util.concurrent.TimeUnit

internal data class Station(val mac: String, val signal: Int?, val seconds: Long?, val rx: Long?, val tx: Long?, val hostname: String? = null, val ip: String? = null)
internal data class RadioStatus(val frequency: Int, val channel: Int, val count: Int, val limit: Int?, val stations: List<Station>?) {
    val band get() = when (frequency) {
        in 2400..2500 -> "2,4 GHz"
        in 4900..5900 -> "5 GHz"
        else -> "$frequency MHz"
    }
}

internal fun parseRadio(raw: String): RadioStatus? {
    fun String.fields() = lineSequence().filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
    val parts = raw.split("\nstation=")
    val head = parts.first().fields()
    if (head["state"] != "ENABLED") return null
    val count = head["num_sta[0]"]?.toIntOrNull()?.takeIf { it in 0..128 } ?: return null
    val stations = parts.drop(1).mapNotNull {
        val mac = it.substringBefore('\n')
        if (!mac.matches(macPattern)) return@mapNotNull null
        val fields = it.fields()
        fun value(key: String) = fields[key]?.toLongOrNull()?.takeIf { v -> v >= 0 }
        Station(mac.uppercase(), fields["signal"]?.toIntOrNull()?.takeIf { v -> v in -127..-1 },
            value("connected_time"),value("rx_bytes"),value("tx_bytes"))
    }
    return RadioStatus(head["freq"]?.toIntOrNull() ?: return null,
        head["channel"]?.toIntOrNull() ?: return null, count, head["max_num_sta"]?.toIntOrNull(),
        stations.takeIf { it.size == count && it.distinctBy(Station::mac).size == count })
}

// Only read station records for the secure client dialog.
internal fun radioStatus(details: Boolean = false): RadioStatus? = runCatching {
    val command = """
        [ "$(id -u)" = 0 ] || exit 1
        cli() { /vendor/bin/hostapd_cli -p /data/vendor/wifi/hostapd/ctrl -i swlan0 "$1"; }
        cli status | grep -E '^(state|freq|channel|num_sta\[0\])='
        grep '^max_num_sta=' /data/vendor/wifi/hostapd/hostapd_swlan0.conf
        [ "${if (details) 1 else 0}" = 1 ] || exit 0
        cli all_sta | awk -F: 'NF==6 && length($0)==17 { print "station=" $0 }
            /^(signal|connected_time|tx_bytes|rx_bytes)=-?[0-9]+$/ {print}'
    """.trimIndent()
    val proc = ProcessBuilder("/system/bin/su","-c",command).start()
    try {
        if (!proc.waitFor(5,TimeUnit.SECONDS) || proc.exitValue()!=0) null
        else proc.inputStream.bufferedReader().use { parseRadio(it.readText()) }
    } finally { proc.destroyForcibly() }
}.getOrNull()

internal fun b64(text: String) = Base64.getEncoder().encodeToString(text.toByteArray())
internal fun decode64(text: String) = Base64.getDecoder().decode(text).decodeToString(throwOnInvalidSequence = true)

internal class AccessPoint(val state: String, val raw: String) {
    private val fields = raw.split('|')
    val name = decode64(fields[0])
    val band = fields[1].toInt()
    val hidden = fields[2].toBooleanStrict()
    val limit = fields[3].toInt()
    val security = fields[4].toInt()
    val autoOff = fields[5].toBooleanStrict()
    val channel = fields[6].toInt()
    val on get() = state == "on"
}

internal fun wifiValidation(name: String, password: String, limit: String, requirePassword: Boolean): String? = when {
    name.isBlank() || name.toByteArray().size > 32 || name.any { it.isISOControl() } -> "Tên Wi-Fi cần từ 1 đến 32 byte UTF-8 và không có ký tự điều khiển."
    (requirePassword || password.isNotEmpty()) && !password.matches(Regex("[ -~]{8,63}")) -> "Mật khẩu cần 8–63 ký tự ASCII in được."
    limit.toIntOrNull() !in 0..10 -> "Giới hạn từ 1 đến 10 máy, hoặc 0 để dùng mặc định."
    else -> null
}

// Fixed class in the installed APK. Only the private pipe carries field values.
private fun startBridge(ctx: Context): Process {
    val path = ctx.applicationInfo.sourceDir
    require(path.matches(Regex("/data/app/[a-zA-Z0-9_./=~+-]+/base[.]apk")))
    val command = "export CLASSPATH='$path'; exec /system/bin/app_process /system/bin $ROUTER.ApBridge"
    return ProcessBuilder("/system/bin/su","-c",command).start()
}

private fun Process.sendBridgeLine(value: String) {
    outputStream.write((value + "\n").toByteArray())
    outputStream.flush()
}

internal fun bridge(ctx: Context, request: String): Process = startBridge(ctx).apply { sendBridgeLine(request) }

internal fun selectNetBird(ctx: Context, connect: Boolean): Boolean = runCatching {
    val p = bridge(ctx, if (connect) "PREPARE_NETBIRD" else "DISCONNECT_NETBIRD")
    try {
        p.waitFor(8,TimeUnit.SECONDS) && p.exitValue()==0 &&
            p.inputStream.bufferedReader().useLines { lines -> lines.any { it == "SCR|VPN_OK" } }
    } finally { p.destroyForcibly() }
}.getOrDefault(false)

internal fun readAp(ctx: Context, secret: Boolean = false, clients: Boolean = false): String? = runCatching {
    val p = bridge(ctx, if (clients) "CLIENTS" else if (secret) "SECRET" else "READ")
    try {
        if (!p.waitFor(12,TimeUnit.SECONDS)) return null
        val prefix = if (clients) "SCR|CLIENTS|" else if (secret) "SCR|SECRET|" else "SCR|DATA|"
        p.inputStream.bufferedReader().useLines { lines -> lines.firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix) }
    } finally { p.destroyForcibly() }
}.getOrNull()

internal val networkMutationBusy: Boolean
    get() = !networkCanStart(ApChange.inFlight, ShareSession.busy, vpnTransitionBusy)

internal object ApChange {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var choice by mutableStateOf<TrialChoice?>(null)
    private var deadline = 0L
    var mobile by mutableStateOf(false)
        private set
    var phase by mutableStateOf("")
        private set
    var seconds by mutableIntStateOf(0)
        private set
    var readback by mutableStateOf<Boolean?>(null)
        private set
    val busy get() = phase in setOf("WORK", "PENDING", "FINISHING", "WAIT_RECOVERY")
    val inFlight get() = busy || QuickNetworkSession.pending != null
    val closeRequestsUndo get() = choice == null && phase in setOf("WORK", "PENDING")
    val finishingMessage get() = if (choice == TrialChoice.KEEP) "Đang lưu và xác minh…" else "Đang khôi phục và xác minh…"
    val readbackMessage get() = when (readback) {
        true -> "Đọc lại: đang bật. Chưa xác minh được kết quả thao tác."
        false -> "Đọc lại: đang tắt. Chưa xác minh được kết quả thao tác."
        null -> "Chưa đọc được trạng thái. Hãy kiểm tra trong giao diện Samsung."
    }

    fun decide(keep: Boolean) {
        choice = latchTrialChoice(choice, phase, if (keep) TrialChoice.KEEP else TrialChoice.UNDO,
            android.os.SystemClock.elapsedRealtime() < deadline)
        if (choice != null && phase == "PENDING") phase = "FINISHING"
    }
    fun clear() { if (!busy) phase = "" }

    fun start(context: Context, request: String) {
        if (networkMutationBusy) return
        val onMobile = request.startsWith("DATA_")
        if (request == "DATA_OFF" && Recovery.enabled) Recovery.set(context,false,false)
        mobile = onMobile
        choice = null
        deadline = 0L
        seconds = 0
        readback = null
        phase = "WORK"
        val app = context.applicationContext
        scope.launch {
            val replies = Channel<String>(2)
            var process: Process? = null
            var reader: Job? = null
            val result = try {
                val p = withContext(Dispatchers.IO) { startBridge(app) }
                process = p
                // Keep the reader outside the reply timeout. A blocking pipe read is not coroutine-cancellable.
                reader = scope.launch(Dispatchers.IO) {
                    try {
                        p.inputStream.bufferedReader().useLines { lines ->
                            lines.filter { it.startsWith("SCR|") }.forEach { replies.trySend(it.removePrefix("SCR|")) }
                        }
                    } catch (_: java.io.IOException) {
                        // Missing reply is handled as an unverified outcome.
                    } finally { replies.close() }
                }
                withContext(Dispatchers.IO) { p.sendBridgeLine(request) }
                val initial = awaitTrialReply(replies, 70_000)
                if (initial != "PENDING") verifiedTrialResult(initial, null, request.substringBefore('|') == "CHECK") else {
                    deadline = android.os.SystemClock.elapsedRealtime() + 55_000
                    seconds = 55
                    phase = if (choice == null) "PENDING" else "FINISHING"
                    while (choice == null && p.isAlive && seconds > 0) {
                        delay(200)
                        seconds = ((deadline - android.os.SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)
                    }
                    val selected = choice ?: TrialChoice.UNDO
                    choice = selected
                    phase = "FINISHING"
                    if (p.isAlive) withContext(Dispatchers.IO) { p.sendBridgeLine(selected.name) }
                    verifiedTrialResult(awaitTrialReply(replies, 70_000), selected)
                }
            } catch (_: Exception) {
                null
            }
            process?.let { p ->
                // Never kill a mutation process with an outstanding rollback. EOF does not necessarily wake
                // ApBridge immediately; its own lease and finally block still own restoration.
                scope.launch(Dispatchers.IO) { runCatching { p.outputStream.close() } }
                if (result == null) phase = "WAIT_RECOVERY"
                val exited = withTimeoutOrNull(2_000) {
                    while (p.isAlive) delay(100)
                    true
                } == true
                if (!exited) {
                    phase = "WAIT_RECOVERY"
                    while (p.isAlive) delay(500)
                }
            }
            replies.close()
            reader?.cancel()
            if (result == null) {
                readback = withContext(Dispatchers.IO) {
                    val status = parseQuickStatus(quickReply(app, "QUICK_READ", 8))
                    if (onMobile) status.mobile else status.hotspot
                }
            }
            QuickNetworkSession.invalidateAfterLegacyChange()
            phase = result ?: "UNKNOWN"
        }
    }
}

private val macPattern = Regex("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}")

private fun String.validV4(): Boolean {
    val parts = split('.')
    return parts.size == 4 && parts.all { it.length in 1..3 && it.all(Char::isDigit) && it.toIntOrNull() in 0..255 } &&
        parts.first().toInt() in 1..223 && parts.first() != "127"
}

internal fun RadioStatus.withDetails(records: String, neighbors: String): RadioStatus {
    val dhcp = records.split(';').mapNotNull { line ->
        val pieces = line.split(',')
        if (pieces.size != 3 || !pieces[0].matches(macPattern)) return@mapNotNull null
        val label = runCatching { decode64(pieces[2]) }.getOrNull()?.filterNot {
            it.isISOControl() || it.category == CharCategory.FORMAT
        }?.trim()?.take(128)?.takeUnless { it.lowercase() in setOf("", "*", "null", "unknown", "(null)") }
        Triple(pieces[0].uppercase(), pieces[1].takeIf { it.validV4() }, label)
    }.groupBy { it.first }
    val ips = neighbors.lineSequence().mapNotNull {
        val fields = it.trim().split(' ')
        if (fields.size != 2 || !fields[0].matches(macPattern) || !fields[1].validV4()) null
        else fields[0].uppercase() to fields[1]
    }.groupBy({it.first},{it.second})
    return copy(stations = stations?.map { station ->
        val lease = dhcp[station.mac]?.distinct()?.singleOrNull()
        station.copy(hostname = lease?.third, ip = lease?.second ?: ips[station.mac]?.distinct()?.singleOrNull())
    })
}

internal fun clientSnapshot(context: Context): RadioStatus? {
    val ap = radioStatus(true) ?: return null
    if (ap.stations.isNullOrEmpty()) return ap
    val leases = readAp(context, clients=true).orEmpty()
    val neighbors = runCatching {
        val p=ProcessBuilder("/system/bin/su","-c",
            """ip -4 neigh show dev swlan0 | grep -E ' (REACHABLE|DELAY|PROBE)$' | awk '$2=="lladdr" {print $3, $1}'""").start()
        try {
            if (p.waitFor(3,TimeUnit.SECONDS)) p.inputStream.bufferedReader().use { it.readText() } else ""
        } finally { p.destroyForcibly() }
    }.getOrDefault("")
    return ap.withDetails(leases,neighbors)
}
