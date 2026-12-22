package com.storevani.smartrouter.scr01

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun RouterToolDialog(
    title: String,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        },
        confirmButton = { TextButton(onClick = close) { Text("Đóng") } },
    )
}

@Composable
internal fun HotspotToolsDialog(clients: Boolean, open: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val life = LocalLifecycleOwner.current.lifecycle
    var radio by remember { mutableStateOf<RadioStatus?>(null) }
    var ap by remember { mutableStateOf<AccessPoint?>(null) }
    var request by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    val change = ApChange
    val phase = if (change.mobile) "" else change.phase
    val dismiss = {
        if (!change.mobile) {
            change.decide(false)
            change.clear()
        }
        close()
    }
    DisposableEffect(life) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) dismiss() }
        life.addObserver(observer)
        onDispose { life.removeObserver(observer) }
    }
    LaunchedEffect(tick,phase,clients) {
        if (phase.isNotEmpty()) return@LaunchedEffect
        loading=true
        withContext(Dispatchers.IO) {
            radio=clientSnapshot(context)
            ap=if(clients) null else runCatching {
                readAp(context)?.let { AccessPoint(it.substringBefore('|'),it.substringAfter('|')) }
            }.getOrNull()
        }
        loading=false
        if (clients) while(isActive) {
            delay(6000)
            radio=withContext(Dispatchers.IO){clientSnapshot(context)}
        }
    }
    val title = when {
        phase.isNotEmpty() || request.isNotEmpty() -> "Xác nhận Wi-Fi"
        edit -> "Cấu hình Wi-Fi"
        clients -> "Máy đang kết nối"
        else -> "Điểm phát Wi-Fi"
    }
    key(title, phase, request.isNotEmpty()) {
        AlertDialog(onDismissRequest=dismiss,
            properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
            title={Text(title)},text={
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    when {
                        phase=="WORK" -> { LinearProgressIndicator(); Text("Đang áp dụng và kiểm tra điểm phát…") }
                        phase=="FINISHING" -> { LinearProgressIndicator(); Text(change.finishingMessage) }
                        phase=="WAIT_RECOVERY" -> Text("Quá thời gian chờ. SCR01 có thể vẫn đang tự khôi phục. Chưa thể xác nhận kết quả; kiểm tra trong giao diện Samsung nếu tiếp tục chờ lâu.")
                        phase=="PENDING" -> {
                            Text("Kiểm tra kết nối rồi xác nhận trên SCR01. Tự khôi phục sau ${change.seconds} giây.")
                            Button(onClick={change.decide(true)}) {Text("Giữ thay đổi")}
                            OutlinedButton(onClick={change.decide(false)}) {Text("Khôi phục ngay")}
                        }
                        phase.isNotEmpty() -> {
                            Text(when(phase){
                                "SAVED"->"Đã lưu thay đổi."
                                "RESTORED"->"Đã khôi phục cấu hình trước."
                                "REJECTED"->"Không áp dụng được. Đã khôi phục cấu hình trước."
                                "CHECKED"->"Đã kiểm tra cấu hình, không thay đổi điểm phát."
                                "UNKNOWN"->change.readbackMessage
                                "RECOVERY"->"Khôi phục không thành công. Kiểm tra điểm phát trong giao diện gốc."
                                else->"Không xác minh được thay đổi. Hãy kiểm tra lại điểm phát và quyền root."
                            })
                            Button(onClick={change.clear()}) {Text("Xem trạng thái")}
                        }
                        request.isNotEmpty() -> {
                            Text(when(request){
                                "ON" -> "Bật điểm phát Wi-Fi?"
                                "OFF" -> "Tắt điểm phát Wi-Fi?"
                                else -> "Áp dụng cấu hình Wi-Fi mới?"
                            })
                            Text("Các máy dùng Wi-Fi có thể mất kết nối. Cần xác nhận lần nữa tại đây trong vòng 55 giây để giữ thay đổi.")
                            Button(onClick={
                                if(!ShareSession.busy && !change.inFlight && !vpnTransitionBusy) {
                                    change.start(context,request)
                                    request=""
                                    edit=false
                                }
                            },enabled=!ShareSession.busy && !change.inFlight && !vpnTransitionBusy){Text("Áp dụng thử")}
                            TextButton(onClick={request="";edit=false}){Text("Hủy")}
                        }
                        loading -> {LinearProgressIndicator(); Text("Đang đọc từ SCR01…")}
                        edit -> ap?.let { EditAp(it,{edit=false},{value->request=value}) }
                        else -> {
                            if (clients) HotspotClientsCard(radio)
                            else ap?.let { HotspotSettingsCard(it,radio,{edit=true},{open("qr")},{value->request=value}) }
                                ?: Text("Không đọc được cấu hình. Kiểm tra quyền root và firmware SCR01.")
                            if (!clients) {
                                HorizontalDivider()
                                HotspotClientsCard(radio)
                            } else OutlinedButton(onClick={open("hotspot-tools")}) {Text("Quản lý điểm phát")}
                            TextButton(onClick={tick++}){Text("Làm mới")}
                        }
                    }
                }
            },confirmButton={TextButton(onClick=dismiss){ Text(if(!change.mobile && change.closeRequestsUndo) "Đóng và hoàn tác" else "Đóng") }})
    }
}
