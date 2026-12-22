package com.storevani.smartrouter.scr01

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

internal const val coffeeAccount = "999939666"
// Exact VietQR payload decoded from the supplied MB image, including its original CRC.
internal const val coffeePayload = "00020101021138530010A000000727012300069704220109" +
    coffeeAccount + "0208QRIBFTTA53037045802VN6304021d"

internal fun coffeeCode() = QRCodeWriter().encode(coffeePayload, BarcodeFormat.QR_CODE, 1, 1)

@Composable
internal fun CoffeeDialog(close: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val bits = remember { coffeeCode() }
    var copied by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = tile, modifier = Modifier.padding(12.dp)) {
            val qr: @Composable () -> Unit = {
                Canvas(Modifier.size(240.dp).background(Color.White)) {
                    val unit = (size.minDimension / bits.width).toInt().toFloat()
                    val x0 = ((size.width - bits.width * unit) / 2).toInt()
                    val y0 = ((size.height - bits.height * unit) / 2).toInt()
                    for (y in 0 until bits.height) for (x in 0 until bits.width) {
                        if (bits[x,y]) drawRect(Color.Black,
                            Offset(x0 + x * unit, y0 + y * unit), Size(unit, unit))
                    }
                }
            }
            val details: @Composable () -> Unit = {
                Column(Modifier.widthIn(max = 286.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label("MB Bank", 15, accent, true)
                    Text("NGUYEN MANH CUONG", style = MaterialTheme.typography.titleMedium)
                    Label(coffeeAccount, 23, bold = true)
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(coffeeAccount))
                        copied = true
                    }) { Text(if (copied) "Đã sao chép" else "Sao chép số tài khoản") }
                    Text("Cảm ơn bạn đã mời mình một ly cà phê! Sự ủng hộ của bạn giúp mình có thêm động lực chăm chút cho Smart Router.",
                        color = muted, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = close) { Text("Đóng") }
                }
            }
            if (LocalWideMode.current) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    qr()
                    Column(Modifier.verticalScroll(rememberScrollState())) { details() }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("Mời mình một ly cà phê", 19, bold = true)
                    qr()
                    details()
                }
            }
        }
    }
}
