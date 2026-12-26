package com.storevani.smartrouter.scr01

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.*

private fun Double?.display() = this?.let { String.format(vietnamese, "%.1f", it) } ?: "—"

@Composable
private fun Metric(title: String, value: Double?, tint: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Label(title, 14, tint)
        Label(value.display(), if (LocalWideMode.current) 26 else 31, bold = true)
        Label("Mb/s", 12, muted)
    }
}

// Owned by Router so switching tabs cannot start a second measurement while I/O drains.
internal class ProbeSession(private val scope: CoroutineScope) {
    var result by mutableStateOf(Measurement())
        private set
    var scale by mutableIntStateOf(8)
        private set
    var stopping by mutableStateOf(false)
        private set
    private var job by mutableStateOf<Job?>(null)
    val busy get() = job != null

    fun select(size: Int) {
        if (busy || scale == size) return
        result = Measurement()
        scale = size
    }

    fun start() {
        if (busy) return
        val selected = scale
        val next = scope.launch(start = CoroutineStart.LAZY) {
            runProbeAttempt(selected) { result = it }
        }
        result = Measurement(status = "Đang đo độ trễ…")
        job = next
        // This also runs if the coroutine is cancelled before its body starts.
        next.invokeOnCompletion {
            scope.launch {
                if (job !== next) return@launch
                if (stopping) result = Measurement(status = "Đã dừng")
                stopping = false
                job = null
            }
        }
        next.start()
    }

    fun stop() {
        val active = job ?: return
        if (stopping || active.isCompleted) return
        stopping = true
        result = Measurement(status = "Đang dừng…")
        active.cancel()
    }
}

@Composable
internal fun SpeedPage(session: ProbeSession, hot: Boolean = false) {
    val context = LocalContext.current
    DisposableEffect(session) {
        onDispose { session.stop() }
    }
    val result = session.result
    val scale = session.scale
    val plan = probePlan(scale)
    var wifi by remember { mutableStateOf(false) }
    if(wifi) HotspotQrDialog(speedTest=true) { wifi=false }
    val busy = session.busy
    val wide = LocalWideMode.current
    val stats: @Composable () -> Unit = {
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Symbol("speed", accent, 25)
                Spacer(Modifier.width(8.dp))
                Label("Cloudflare", 17, bold = true)
                Spacer(Modifier.weight(1f))
                Label("HTTPS · ${plan.lanes} luồng", 12, muted)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Metric("↓ Tải xuống", result.down, accent, Modifier.weight(1f))
                Metric("↑ Tải lên", result.up, violet, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label("Trễ  ${result.latency.display()} ms", 13)
                Label("Khi tải  ${result.loaded.display()} ms", 13)
                Label("Jitter  ${result.jitter.display()} ms", 13)
            }
            Spacer(Modifier.height(10.dp))
            if (busy && !session.stopping) LinearProgressIndicator(progress = { result.progress }, modifier = Modifier.fillMaxWidth())
            Text(result.status, color = muted, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
    val controls: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                probeScales.forEach { size ->
                    FilterChip(selected = scale == size, enabled = !busy, onClick = { session.select(size) }, label = { Label(probePlan(size).name, 13) })
                }
            }
            if (hot) Text("Máy đang nóng. Chờ nhiệt giảm trước khi bắt đầu đo.", color=MaterialTheme.colorScheme.error)
            Button(modifier = Modifier.fillMaxWidth().height(48.dp), enabled = !session.stopping && (!hot || busy), onClick = {
                if (session.busy) session.stop() else session.start()
            }) {
                Text(when {
                    session.stopping -> "Đang dừng…"
                    busy -> "Dừng đo"
                    else -> "Đo trên SCR01 · tối đa ${plan.totalMiB} MiB"
                })
            }
            Text("Mỗi chiều ${plan.seconds} giây. Dùng tối đa ${plan.downMiB} MiB tải xuống và ${plan.upMiB} MiB tải lên, mạng chậm dùng ít hơn. Cloudflare nhận IP kết nối.",
                color = muted, fontSize = 12.sp, lineHeight = 16.sp)
            Text("Kết quả là tốc độ trung bình sau ${String.format(vietnamese,"%.1f",plan.warmMillis/1000.0)} giây khởi động. Máy khách đang dùng mạng sẽ làm kết quả thấp hơn.",
                color=muted,fontSize=12.sp,lineHeight=16.sp)
            OutlinedButton(onClick={wifi=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text("Đo qua Wi-Fi · Quét QR")
            }
            TextButton(enabled = !busy, onClick = {
                val native = context.packageManager.getLaunchIntentForPackage("org.zwanoo.android.speedtest")
                context.launchApp(native ?: Intent(Intent.ACTION_VIEW, "https://www.speedtest.net/".toUri()))
            }) { Text("Mở Ookla bên ngoài ↗") }
        }
    }
    val layout = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    if (wide) {
        Row(layout, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { stats() }
            Box(Modifier.weight(1f)) { controls() }
        }
    } else {
        Column(layout, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Heading("Đo tốc độ")
            stats()
            controls()
        }
    }
}
