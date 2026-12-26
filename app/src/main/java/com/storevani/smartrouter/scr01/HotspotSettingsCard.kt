package com.storevani.smartrouter.scr01

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

private val modes = mapOf(0 to "Mở", 1 to "WPA2", 2 to "WPA2/WPA3", 3 to "WPA3")

@Composable
private fun Options(title: String, options: Map<Int,String>, selected: Int, select: (Int)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$title · ${options[selected] ?: "Khác"}  ▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { select(value); expanded = false })
            }
        }
    }
}

@Composable
internal fun EditAp(ap: AccessPoint, cancel: () -> Unit, request: (String) -> Unit) {
    var name by remember { mutableStateOf(ap.name) }
    var pass by remember { mutableStateOf("") }
    var autoOff by remember { mutableStateOf(ap.autoOff) }
    var hidden by remember { mutableStateOf(ap.hidden) }
    var band by remember { mutableIntStateOf(ap.bandChoice) }
    var security by remember { mutableIntStateOf(ap.security.coerceIn(1,3)) }
    var limit by remember { mutableStateOf(ap.limit.toString()) }
    var reveal by remember { mutableStateOf(false) }
    val problem = wifiValidation(name,pass,limit,security != ap.security)
    val changed = autoOff != ap.autoOff || name != ap.name || pass.isNotEmpty() || hidden != ap.hidden ||
        band != ap.bandChoice || limit.toIntOrNull() != ap.limit || security != ap.security
    OutlinedTextField(name, {name=it}, label={Text("Tên Wi-Fi")},singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(pass, {pass=it},label={Text("Mật khẩu mới")},singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
        visualTransformation=if(reveal) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon={TextButton(onClick={reveal=!reveal}){Text(if(reveal)"Ẩn" else "Hiện")}},
        modifier=Modifier.fillMaxWidth())
    Text("Để trống để giữ mật khẩu. Khi đổi bảo mật cần nhập mật khẩu mới.", style=MaterialTheme.typography.bodySmall,color=muted)
    Options("Bảo mật", modes.filterKeys { it != 0 }, security) {security=it}
    Options("Băng tần", bandChoices, band) {band=it}
    Text("\"Tự động\" trên SCR01 thường chọn 2,4 GHz. Muốn chắc chắn dùng 5 GHz hãy chọn kênh 36. Nếu kênh 36 yếu hoặc nhiễu, thử kênh 149. Khi chọn 5 GHz, máy không hỏi lại lúc khởi động: điểm phát lên bằng 2,4 GHz rồi tự chuyển sang 5 GHz khi có root.", style=MaterialTheme.typography.bodySmall,color=muted)
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Text("Ẩn tên Wi-Fi",Modifier.weight(1f))
        Switch(hidden,{hidden=it})
    }
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Text("Tự tắt khi không có máy kết nối", Modifier.weight(1f))
        Switch(autoOff,{autoOff=it})
    }
    OutlinedTextField(limit, {if(it.length<=2 && it.all(Char::isDigit))limit=it},
        label={Text("Giới hạn máy · 0 mặc định")}, singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
    if (problem!=null) Text(problem,color=MaterialTheme.colorScheme.error)
    Button(onClick={
        request(listOf("SAVE",b64(ap.raw),b64(name),b64(pass),band,hidden,limit,security,autoOff).joinToString("|"))
    },enabled=changed && problem==null && !ShareSession.busy,modifier=Modifier.fillMaxWidth()) { Text("Xem lại thay đổi") }
    TextButton(onClick=cancel){Text("Hủy chỉnh sửa")}
}

@Composable
internal fun HotspotSettingsCard(ap: AccessPoint, radio: RadioStatus?, edit: () -> Unit, qr: () -> Unit, request: (String) -> Unit) {
    val context=LocalContext.current
    var secret by remember { mutableStateOf<String?>(null) }
    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(reveal) {
        if (reveal) {
            secret=withContext(Dispatchers.IO){ runCatching { readAp(context,true)?.let(::decode64) }.getOrNull() } ?: "Không đọc được mật khẩu"
            delay(20000)
            reveal=false
            secret=null
        }
    }
    Text(ap.name,style=MaterialTheme.typography.titleLarge)
    Text(when(ap.state) {
        "on" -> "Đang phát · ${modes[ap.security] ?: "Khác"}"
        "off" -> "Đã tắt"
        else -> "Đang chuyển trạng thái"
    }, color=accent)
    if (radio!=null) Text("${radio.band}  ·  Kênh ${radio.channel}  ·  ${radio.frequency} MHz")
    Text("Băng tần đặt: ${bandChoices[ap.bandChoice] ?: "Khác"}\nTên mạng: ${if(ap.hidden)"Ẩn" else "Hiện"}  ·  Tối đa: ${radio?.limit ?: ap.limit.takeIf{it>0} ?: "Tự động"}",color=muted)
    if (ap.security!=0) {
        if (reveal) Text(secret ?: "Đang đọc…")
        TextButton(onClick={reveal=!reveal;secret=null}) { Text(if(reveal)"Ẩn mật khẩu" else "Xem mật khẩu · 20 giây") }
    }
    if (ap.on) Button(onClick=qr,modifier=Modifier.fillMaxWidth()){Text("Chia sẻ bằng mã QR")}
    if (ShareSession.busy) Text("Tắt chia sẻ VPN trước khi đổi điểm phát.",color=muted)
    val available = ap.state != "busy" && !ShareSession.busy
    OutlinedButton(onClick=edit,enabled=available && ap.band in 1..3 && ap.security in modes,
        modifier=Modifier.fillMaxWidth()){Text("Đổi tên, mật khẩu và băng tần")}
    OutlinedButton(onClick={request(if(ap.on)"OFF" else "ON")},enabled=available,modifier=Modifier.fillMaxWidth()){
        Text(if(ap.on)"Tắt điểm phát" else "Bật điểm phát")
    }
}
