package com.storevani.smartrouter.scr01

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

private fun escapeWifi(text: String) = buildString {
    for (c in text) {
        if (c in "\\;,\":") append('\\')
        append(c)
    }
}

internal fun wifiCode(config: String): BitMatrix {
    val keys = config.lineSequence().filter { '=' in it }
        .associate { it.substringBefore('=') to it.substringAfter('=') }
    val hex = keys.getValue("ssid2")
    require(hex.length in 2..64 && hex.length % 2 == 0)
    val name = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        .decodeToString(throwOnInvalidSequence = true)
    val type = when (keys["wpa"]) {
        "2" -> when (keys["wpa_key_mgmt"] ?: "WPA-PSK") {
            "SAE" -> "SAE"
            "WPA-PSK", "WPA-PSK SAE", "SAE WPA-PSK" -> "WPA"
            else -> error("unsupported")
        }
        "0", null -> {
            require(keys["wpa_passphrase"] == null && keys["wpa_key_mgmt"] == null)
            "nopass"
        }
        else -> error("unsupported")
    }
    val hidden = keys["ignore_broadcast_ssid"] != "0"
    val payload = buildString {
        append("WIFI:T:$type;S:${escapeWifi(name)};")
        if (type != "nopass") {
            val password = keys.getValue("wpa_passphrase")
            require(password.isNotEmpty())
            append("P:${escapeWifi(password)};")
        }
        if (hidden) append("H:true;")
        append(';')
    }
    return QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 1, 1,
        mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 4))
}

// Only hold the active hotspot configuration while generating the QR. No logs or files.
private fun readCode(): BitMatrix {
    val command = """
        [ "$(id -u)" = 0 ] || exit 1
        dumpsys tethering | grep -q 'swlan0 - TetheredState' || exit 1
        grep -E '^(ssid2|wpa|wpa_key_mgmt|ignore_broadcast_ssid|wpa_passphrase)=' /data/vendor/wifi/hostapd/hostapd_swlan0.conf
    """.trimIndent()
    val process = ProcessBuilder("/system/bin/su", "-c", command).start()
    try {
        check(process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0)
        return process.inputStream.bufferedReader().use { wifiCode(it.readText()) }
    } finally {
        process.destroyForcibly()
    }
}

@Composable
fun HotspotQrDialog(speedTest: Boolean = false, close: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var matrix by remember { mutableStateOf<BitMatrix?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        matrix = withContext(Dispatchers.IO) { runCatching {
            if (speedTest) QRCodeWriter().encode("https://speed.cloudflare.com/",BarcodeFormat.QR_CODE,1,1)
            else readCode()
        }.getOrNull() }
        failed = matrix == null
        delay(60000)
        close()
    }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) close()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(
        securePolicy = SecureFlagPolicy.SecureOn, usePlatformDefaultWidth = false
    )) {
        val wide = LocalWideMode.current
        Surface(shape = tile, modifier = Modifier.padding(12.dp)) {
            val code: @Composable () -> Unit = {
                matrix?.let { bits ->
                    Canvas(Modifier.size(if (wide) 228.dp else 272.dp).background(Color.White)) {
                        val unit = (size.minDimension / bits.width).toInt().toFloat()
                        val start = ((size.minDimension - unit * bits.width) / 2).toInt()
                        for (y in 0 until bits.height) for (x in 0 until bits.width) {
                            if (bits[x,y]) drawRect(Color.Black,
                                Offset(start + x * unit, start + y * unit), Size(unit, unit))
                        }
                    }
                } ?: if (!failed) CircularProgressIndicator() else Symbol("wifi", muted, 42)
            }
            val caption: @Composable () -> Unit = {
                Column(Modifier.widthIn(max = 275.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(if(speedTest)"Đo qua Wi-Fi" else "Kết nối Wi-Fi", 19, bold = true)
                    Text(when {
                        failed && speedTest -> "Không tạo được mã. Mở speed.cloudflare.com trên máy khách."
                        failed -> "Không đọc được điểm phát. Kiểm tra Wi-Fi Samsung và quyền root rồi mở lại."
                        matrix == null -> "Đang tạo mã…"
                        speedTest -> "Kết nối điện thoại với Wi-Fi SCR01, tắt dữ liệu SIM trên điện thoại rồi quét. Cloudflare đo trên điện thoại và dùng dữ liệu SIM của router."
                        else -> "Quét mã để vào Wi-Fi. Chỉ cho người tin cậy xem mã này."
                    }, color = muted)
                    Label("Tự đóng sau 60 giây", 12, muted)
                    Button(onClick = close) { Text("Đóng") }
                }
            }
            if (wide) Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) { code(); caption() }
            else Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)) { code(); caption() }
        }
    }
}
