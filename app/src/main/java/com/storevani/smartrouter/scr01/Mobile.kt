package com.storevani.smartrouter.scr01

import android.net.TrafficStats
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

internal fun radioLabel(type:String?, connected:Boolean) = when(type) {
    "NR" -> "5G SA"
    "LTE","LTE_CA" -> if(connected) "5G NSA" else if(type=="LTE_CA") "4G+" else "4G LTE"
    "HSPA","HSPAP","UMTS","HSDPA" -> "3G"
    "GPRS","EDGE","GSM" -> "2G"
    else -> null
}

@Composable
internal fun MobileDialog(info: DeviceInfo, close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("usage",0) }
    var goal by remember { mutableIntStateOf(prefs.getInt("target",0)) }
    var value by remember { mutableStateOf(if(goal==0) "" else goal.toString()) }
    val rx=TrafficStats.getMobileRxBytes()
    val tx=TrafficStats.getMobileTxBytes()
    val used=if(rx>=0 && tx>=0) (rx+tx)/1e9 else null
    val minutes=SystemClock.elapsedRealtime()/60000
    val change=ApChange
    val phase=if(change.mobile) change.phase else ""
    var confirm by remember { mutableStateOf(false) }
    val data by produceState<Boolean?>(null,phase) {
        this.value=withContext(Dispatchers.IO) {
            runCatching {
                val p=ProcessBuilder("/system/bin/su","-c","settings get global mobile_data").start()
                try {
                    if(!p.waitFor(5,TimeUnit.SECONDS)) null else when(p.inputStream.bufferedReader().use {it.readLine()}) {
                        "1"->true
                        "0"->false
                        else->null
                    }
                } finally { p.destroyForcibly() }
            }.getOrNull()
        }
    }
    RouterToolDialog("Dữ liệu di động",{
        if(change.mobile) { change.decide(false); change.clear() }
        close()
    }) {
        when(phase){
            "WORK"->Text("Đang kiểm tra dữ liệu di động…")
            "FINISHING"->Text(change.finishingMessage)
            "WAIT_RECOVERY"->Text("Quá thời gian chờ. SCR01 có thể đang tự khôi phục. Hãy kiểm tra dữ liệu di động trong giao diện Samsung.")
            "PENDING"->{
                Text("Giữ thay đổi? Tự khôi phục sau ${change.seconds} giây.")
                Button(onClick={change.decide(true)}){Text("Giữ thay đổi")}
                OutlinedButton(onClick={change.decide(false)}){Text("Khôi phục ngay")}
            }
            ""->if (confirm){
                Text(if (data==true) "Tắt dữ liệu SIM sẽ ngắt Internet của các máy dùng điểm phát." else "Bật dữ liệu SIM có thể phát sinh phí nhà mạng.")
                Text("Xác nhận lại trong 55 giây để giữ thay đổi.")
                Button(onClick={
                    change.start(context,if(data==true)"DATA_OFF" else "DATA_ON")
                    confirm=false
                },enabled=data!=null && !ShareSession.busy && !change.inFlight && !vpnTransitionBusy){Text("Áp dụng thử")}
                TextButton(onClick={confirm=false}){Text("Hủy")}
            }else{
                if(ShareSession.busy) Text("Tắt chia sẻ VPN trước khi đổi dữ liệu SIM.")
                OutlinedButton(onClick={confirm=true},enabled=data!=null && !ShareSession.busy && !change.inFlight && !vpnTransitionBusy){
                    Text(when(data){true->"Tắt dữ liệu SIM";false->"Bật dữ liệu SIM";null->"Chưa rõ trạng thái dữ liệu"})
                }
            }
            else->{
                Text(when(phase){
                    "SAVED"->"Đã lưu thay đổi."
                    "RESTORED"->"Đã khôi phục trạng thái cũ."
                    "UNKNOWN"->change.readbackMessage
                    "REJECTED"->"Không áp dụng được. Đã khôi phục trạng thái cũ."
                    else->"Chưa xác minh được kết nối. Kiểm tra lại dữ liệu di động."
                })
                TextButton(onClick={change.clear()}){Text("Xem lại")}
            }
        }
        Label("${info.carrier} · ${info.radio}",17,accent,true)
        Text(info.signal)
        HorizontalDivider()
        Text("Sau ${minutes/60} giờ ${minutes%60} phút từ lúc khởi động")
        Text("↓ ${info.mobileRx}   ↑ ${info.mobileTx}")
        if(used!=null && goal>0){
            LinearProgressIndicator(progress={ (used/goal).toFloat().coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
            Text(String.format(vietnamese,if(used>goal)"Vượt mốc %.2f GB" else "Còn %.2f GB đến mốc",kotlin.math.abs(goal-used)),color=accent)
        }
        OutlinedTextField(value,{if(it.length<=5 && it.all(Char::isDigit))value=it},
            label={Text("Mốc theo dõi (GB)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        Text("Chỉ để theo dõi từ lúc khởi động. Không giới hạn kết nối hoặc tính cước SIM.",color=muted,style=MaterialTheme.typography.bodySmall)
        Button(onClick={
            goal=value.toIntOrNull() ?: 0
            prefs.edit { putInt("target",goal) }
        },enabled=(value.toIntOrNull() ?: 0)!=goal) {
            Text(if(value.isBlank() || value=="0")"Bỏ mốc" else "Lưu mốc")
        }
    }
}
