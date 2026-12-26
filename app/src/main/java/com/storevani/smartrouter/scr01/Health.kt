package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

internal fun sampleInterval(inspecting: Boolean, conserve: Boolean): Long = when {
    conserve -> 30_000L
    inspecting -> 5_000L
    else -> 15_000L
}

internal object HealthLog {
    private val clock = DateTimeFormatter.ofPattern("HH:mm")
    private var lastSample = -1L
    private var previous: DeviceInfo? = null
    private val stableBand = StableBand()
    val events = mutableStateListOf<String>()
    val samples = mutableStateListOf<String>()

    fun event(message: String, group:LogGroup=LogGroup.DEVICE) {
        RouterJournal.record(message,group)
        events.add(0, LocalTime.now(zone).format(clock) + "  " + message)
        if (events.size > 24) events.removeAt(events.lastIndex)
    }

    fun record(info: DeviceInfo) {
        val old = previous
        val now = SystemClock.elapsedRealtime()
        info.placementSignal?.band?.let { stableBand.sample(it,now) }?.let {
            event("Mẫu sóng · $it",LogGroup.RADIO)
        }
        if (info.low && old?.low != true) event("Pin yếu")
        if (info.hot && old?.hot != true) event("Hệ thống báo nóng")
        if (old?.hot == true && !info.hot) event("Đã hết cảnh báo nhiệt")
        if (old != null && info.plugged != old.plugged) event(info.charging)
        if (old != null && info.vpn != old.vpn && info.vpn != null)
            event(if (info.vpn) "VPN đang hoạt động" else "Đã mất kết nối VPN",LogGroup.NETWORK)
        previous = info
        if (lastSample < 0 || now - lastSample >= 60_000) {
            samples.add(0, LocalTime.now(zone).format(clock) + "  ·  " + info.battery + "  ·  " + info.temperature)
            if (samples.size > 60) samples.removeAt(samples.lastIndex)
            lastSample = now
        }
    }
}

@Composable
internal fun EcoSwitch(context: Context) {
    val prefs = remember { context.getSharedPreferences("screen",0) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("eco",false)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
        Text("Tiết kiệm pin", Modifier.weight(1f))
        Switch(enabled, { enabled=it; prefs.edit { putBoolean("eco", it) } })
    }
    Text("Khi tiết kiệm pin, đọc sóng và điểm phát mỗi 30 giây. Riêng Tìm sóng cập nhật mỗi 10 giây.",
        style=MaterialTheme.typography.bodySmall,color=muted)
}

@Composable
internal fun HealthLine(info: DeviceInfo, open: (String)->Unit) {
    Panel(Modifier.fillMaxWidth(),click={open("health")}) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Symbol("health",accent)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Label(when { info.hot -> "Máy đang nóng"; info.low -> "Pin yếu"; else -> "Sức khỏe hệ thống" },14,
                    if (info.hot || info.low) MaterialTheme.colorScheme.error else accent,true)
                Text("Pin ${info.temperature} · ${if (info.conserve) "Tiết kiệm" else info.charging}",
                    style=MaterialTheme.typography.bodySmall,color=muted)
                Text(Cellular.state.description,style=MaterialTheme.typography.bodySmall,color=muted)
            }
            Symbol("arrow",muted,17)
        }
    }
}

@Composable
internal fun HealthDialog(info: DeviceInfo, close: ()->Unit) {
    val context = LocalContext.current
    var resources by remember { mutableStateOf("Đang đo ứng dụng…") }
    LaunchedEffect(Unit) {
        val at = SystemClock.elapsedRealtime()
        val cpu = Process.getElapsedCpuTime()
        delay(1000)
        val percent = (Process.getElapsedCpuTime()-cpu)*100/(SystemClock.elapsedRealtime()-at).coerceAtLeast(1)
        val memory = withContext(Dispatchers.IO) { Debug.getPss()/1024 }
        resources = "Ứng dụng · CPU ${percent}% một lõi · PSS $memory MiB"
    }
    RouterToolDialog("Sức khỏe hệ thống", close) {
        Label("Pin ${info.battery} · ${info.temperature}",19,accent,true)
        val thermal = listOf("Bình thường","Hơi nóng","Nóng","Rất nóng","Tới hạn","Khẩn cấp","Sắp tắt")
            .getOrNull(info.thermal ?: -1) ?: "Chưa rõ"
        Text("Mức nhiệt Android · $thermal")
        Text(resources,style=MaterialTheme.typography.bodySmall)
        Text("Đã chạy ${SystemClock.elapsedRealtime()/60000} phút kể từ khi khởi động.")
        Text(RootCheck.state)
        Text(Cellular.state.description)
        if (Recovery.enabled) Text(Recovery.message)
        TextButton(onClick={RootCheck.start(context,true)},enabled=!RootCheck.checking) {
            Text(if (RootCheck.checking) "Đang kiểm tra root…" else "Kiểm tra lại root")
        }
        EcoSwitch(context)
        HorizontalDivider()
        Label("Sự kiện trong phiên",16,bold=true)
        if (HealthLog.events.isEmpty()) Text("Chưa có cảnh báo.")
        HealthLog.events.forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
        Label("Pin khi mở ứng dụng · 60 mẫu gần nhất",14,bold=true)
        HealthLog.samples.forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
    }
}
