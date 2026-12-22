package com.storevani.smartrouter.scr01

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONArray
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun SampleChart(values:List<Float?>, ceiling:Float) {
    val line=accent
    val missed=MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxWidth().height(62.dp).background(line.copy(.06f),RoundedCornerShape(12.dp)).padding(8.dp)) {
        val step=size.width/values.size.coerceAtLeast(10)
        for ((index,item) in values.withIndex()) {
            val h=if(item==null) 3.dp.toPx() else (size.height*item/ceiling).coerceIn(2f,size.height)
            drawRoundRect(if(item==null) missed else line,Offset(index*step,size.height-h),
                Size(step*.7f,h),CornerRadius(3.dp.toPx()))
        }
    }
}

@Composable
internal fun SignalGauge(point:SignalPoint?, best:Int?) {
    val line=accent
    val secondary=violet
    Box(Modifier.fillMaxWidth().height(144.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(144.dp).padding(9.dp)) {
            val shape=Stroke(10.dp.toPx(),cap=StrokeCap.Round)
            drawArc(line.copy(alpha=.13f),140f,260f,false,style=shape)
            if(point!=null) drawArc(Brush.sweepGradient(listOf(line,secondary,line)),
                140f,point.score*2.6f,false,style=shape)
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Label(point?.band ?: "Chờ mẫu",13,muted,true)
            Text(point?.score?.toString() ?: "—",fontWeight=FontWeight.Bold,fontSize=40.sp,lineHeight=44.sp,color=accent)
            Label("trên 100",12,muted)
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            Label("Cao nhất  "+(best?.toString() ?: "—"),13,secondary,true)
        }
    }
}

@Composable
internal fun SignalFinder(info:DeviceInfo,sampleId:Long,close:()->Unit) {
    val ctx=LocalContext.current
    val prefs=remember { ctx.getSharedPreferences("signal_places",0) }
    var saved by remember { mutableStateOf(runCatching {
        val list=JSONArray(prefs.getString("places","[]"))
        List(minOf(8,list.length())) { index ->
            val row=list.getJSONArray(index)
            Placement(row.getString(0),row.getString(1),row.getInt(2),row.getInt(3))
        }
    }.getOrDefault(emptyList())) }
    fun update(values:List<Placement>) {
        saved=values
        val list=JSONArray()
        for(v in values) list.put(JSONArray().put(v.name).put(v.band).put(v.score).put(v.rsrp))
        prefs.edit { putString("places",list.toString()) }
    }
    var name by remember { mutableStateOf("") }
    var readings by remember { mutableStateOf(emptyList<SignalPoint?>()) }
    var best by remember { mutableStateOf<Int?>(null) }
    var sound by remember { mutableStateOf(false) }
    val tone=remember(sound) {
        if(sound) runCatching { ToneGenerator(AudioManager.STREAM_MUSIC,35) }.getOrNull() else null
    }
    DisposableEffect(tone) { onDispose { tone?.release() } }
    val point=info.placementSignal
    var start by remember { mutableLongStateOf(sampleId) }
    val life=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(life) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_PAUSE) readings=emptyList()
        }
        life.addObserver(observer)
        onDispose { life.removeObserver(observer) }
    }
    LaunchedEffect(sampleId) {
        if (sampleId>start) {
            readings=(readings+point).takeLast(30)
            if (point!=null) {
                if(best!=null && point.score>(best ?: 0) && life.currentState==Lifecycle.State.RESUMED)
                    tone?.startTone(ToneGenerator.TONE_PROP_BEEP,100)
                best=maxOf(best ?: 0,point.score)
            }
        }
    }
    val candidate=placement(name,readings)
    RouterToolDialog("Tìm vị trí bắt sóng",close) {
        Label("Tự cập nhật mỗi 10 giây  ·  ${readings.size}/30 mẫu",13,accent)
        Label(info.carrier+"  ·  "+info.radio,14,muted,true)
        SignalGauge(point,best)
        Text(info.summary,color=accent)
        SampleChart(readings.map { it?.score?.toFloat() },100f)
        Text("Điểm tham khảo theo RSRP và SINR nếu có. Biểu đồ 30 mẫu gần nhất. "+
            "Giữ máy tại chỗ ít nhất 3 mẫu trước khi lưu.",
            color=muted,style=MaterialTheme.typography.bodySmall)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Báo âm khi đạt điểm cao mới",Modifier.weight(1f))
            Switch(sound,{sound=it})
        }
        if(sound && tone==null) Text("Máy chưa hỗ trợ âm báo.",color=muted)
        Text(info.signal,style=MaterialTheme.typography.bodyMedium)
        if (point?.band?.startsWith("4G")==true && info.radio.contains("5G"))
            Text("Điểm đang dựa trên LTE vì chưa có mẫu 5G đang kết nối.",color=muted)
        HorizontalDivider()
        Label("So sánh vị trí",16,bold=true)
        Text("Lưu trung vị 3 mẫu liên tiếp cùng băng tần. Chỉ lưu tên bạn đặt trên máy, không cần GPS.",
            style=MaterialTheme.typography.bodySmall,color=muted)
        OutlinedTextField(name,{name=it.take(24)},singleLine=true,label={Text("Tên, ví dụ Cửa sổ")},modifier=Modifier.fillMaxWidth())
        Row {
            Button(enabled=candidate!=null && (saved.size<8 || saved.any { it.name==candidate.name }),onClick={
                candidate?.let { update(listOf(it)+saved.filterNot { v -> v.name==it.name }); name="" }
            }) { Text(if(saved.any { it.name==candidate?.name }) "Cập nhật" else "Lưu vị trí") }
            TextButton(onClick={readings=emptyList();best=null;start=sampleId}) { Text("Đo lại") }
        }
        if(placement("x",readings)==null) Text("Chờ đủ 3 mẫu ổn định…",color=muted)
        if(saved.size>=8) Text("Đủ 8 vị trí. Hãy cập nhật tên đã có hoặc bỏ một vị trí.")
        for (place in saved.sortedByDescending { it.score }) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(place.name,14,bold=true)
                    Label(place.band+" · "+place.rsrp+" dBm",12,muted)
                }
                Label(place.score.toString(),22,accent,true)
                TextButton(onClick={update(saved-place)}) { Text("Bỏ") }
            }
        }
    }
}
