package com.storevani.smartrouter.scr01

import android.net.Network
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants.*
import android.system.StructTimeval
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.net.InetAddress
import java.nio.ByteBuffer
import kotlinx.coroutines.*

// Linux ping sockets fill the ICMP identifier and checksum. Use one socket per echo
// so a late reply cannot turn the next request into a successful measurement.
internal fun echoSim(network: Network, sequence:Int):Double? {
    val fd=Os.socket(AF_INET,SOCK_DGRAM,IPPROTO_ICMP)
    try {
        network.bindSocket(fd)
        val timeout=StructTimeval.fromMillis(1500)
        Os.setsockoptTimeval(fd,SOL_SOCKET,SO_RCVTIMEO,timeout)
        Os.setsockoptTimeval(fd,SOL_SOCKET,SO_SNDTIMEO,timeout)
        Os.connect(fd,InetAddress.getByAddress(byteArrayOf(1,1,1,1)),0)
        val start=SystemClock.elapsedRealtimeNanos()
        val request=ByteBuffer.allocate(16).put(8).put(0).putShort(0).putShort(0)
            .putShort(sequence.toShort()).putLong(start).array()
        check(Os.write(fd,request,0,request.size)==request.size)
        val reply=ByteArray(64)
        val n=try { Os.read(fd,reply,0,reply.size) } catch (_:java.io.InterruptedIOException) {
            return null
        } catch (e:ErrnoException) {
            if(e.errno==EAGAIN) return null
            throw e
        }
        val end=SystemClock.elapsedRealtimeNanos()
        if(n!=request.size || reply[0].toInt()!=0 || reply[1].toInt()!=0 ||
            (6 until n).any { reply[it]!=request[it] }) return null
        return (end-start)/1e6
    } finally { Os.close(fd) }
}

private fun ms(value:Double?)=value?.let { String.format(vietnamese,"%.1f ms",it) } ?: "—"
private fun durationText(value:Long):String {
    val s=value/1000
    return if(s>=3600) "${s/3600} giờ ${s/60%60} phút" else "${s/60} phút ${s%60} giây"
}

@Composable
private fun MetricPair(title:String,value:String,other:String,second:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        for ((name,item) in listOf(title to value,other to second)) {
            Surface(Modifier.weight(1f),shape=tile,color=accent.copy(alpha=.09f)) {
                Column(Modifier.padding(10.dp)) {
                    Label(name,12,muted)
                    Label(item,17,accent,true)
                }
            }
        }
    }
}

@Composable
internal fun NetworkHealth(info:DeviceInfo,speedBusy:Boolean,open:(String)->Unit,close:()->Unit) {
    var samples by remember { mutableStateOf(emptyList<Double?>()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("") }
    var limit by remember { mutableIntStateOf(10) }
    val life=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(life) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try { while(isActive) { now=SystemClock.elapsedRealtime(); delay(1000) } }
            finally { job?.cancel() }
        }
    }
    LaunchedEffect(info.hot) { if(info.hot) job?.cancel() }
    val current=Cellular.state
    val summary=Cellular.timeline.summarize(now)
    val stats=analyzeProbe(samples)
    val busy=job!=null
    RouterToolDialog("Sức khỏe mạng",close) {
        Label(current.description,17,accent,true)
        Text("Trạng thái Android trong ${durationText(summary.observed)} quan sát gần nhất, tối đa 24 giờ trong phiên.",
            style=MaterialTheme.typography.bodySmall,color=muted)
        MetricPair("Có Internet",if(summary.observed>0)String.format(vietnamese,"%.1f%%",100.0*summary.online/summary.observed) else "—",
            "Gián đoạn",summary.interruptions.toString()+" lần")
        Text("Chưa xác minh lâu nhất · "+durationText(summary.longest),style=MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Label("Đo độ trễ SIM",16,bold=true)
        Text("Gửi ICMP tới Cloudflare 1.1.1.1 qua SIM khi bấm đo. Có dùng data. Không nhận hồi âm cũng có thể do mạng chặn ICMP.",
            style=MaterialTheme.typography.bodySmall,color=muted)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            for (n in listOf(10,30)) FilterChip(selected=limit==n,enabled=!busy,onClick={limit=n},label={Text("$n gói")})
        }
        Button(modifier=Modifier.fillMaxWidth(),enabled=busy || (current==Link.ONLINE && !info.hot && !speedBusy),onClick={
            if(job!=null) { job?.cancel();return@Button }
            val net=Cellular.validatedNetwork() ?: return@Button
            samples=emptyList()
            status=""
            val task=scope.launch(start=CoroutineStart.LAZY) {
                try {
                    repeat(limit) { index ->
                        if(net!=Cellular.validatedNetwork()) {status="Mạng SIM đã đổi. Đã dừng.";return@launch}
                        val value=withContext(Dispatchers.IO) { echoSim(net,index) }
                        if(net!=Cellular.validatedNetwork()) {status="Mạng SIM đã đổi. Đã dừng.";return@launch}
                        samples=samples+value
                        if(index+1<limit) delay(850)
                    }
                    val result=analyzeProbe(samples)
                    status=if(result.lost==limit)"Không có phản hồi ICMP." else "Hoàn tất · $limit gói"
                    HealthLog.event("SIM · ping ${ms(result.median)} · jitter ${ms(result.jitter)} · P95 ${ms(result.p95)} · mất ${result.lost}/$limit gói",LogGroup.NETWORK)
                } catch(e:CancellationException) {
                    status="Đã dừng đo."
                    throw e
                } catch(_:Exception) {
                    status="Không gửi được ICMP trên SIM. Kiểm tra kết nối và quyền mạng."
                } finally { job=null }
            }
            job=task
            task.start()
        }) { Text(when {busy->"Dừng · ${samples.size}/$limit";speedBusy->"Đang đo tốc độ";info.hot->"Máy đang nóng";else->"Bắt đầu đo"}) }
        if(status.isNotEmpty()) Text(status,color=accent)
        if(samples.isNotEmpty()) {
            SampleChart(samples.map { it?.toFloat() },maxOf(50f,samples.filterNotNull().maxOrNull()?.toFloat() ?: 0f))
            MetricPair("Ping trung vị",ms(stats.median),"Jitter",ms(stats.jitter))
            MetricPair("P95",ms(stats.p95),"Mất gói","${stats.lost}/${stats.sent}")
            Text("Jitter là chênh lệch trung bình giữa hai lần phản hồi liên tiếp. Cột đỏ là gói thiếu hồi âm.",style=MaterialTheme.typography.bodySmall,color=muted)
        }
        HorizontalDivider()
        RoutingReport()
        TextButton(onClick={open("journal")},enabled=!busy) {Text("Xem nhật ký sự kiện")}
    }
}
