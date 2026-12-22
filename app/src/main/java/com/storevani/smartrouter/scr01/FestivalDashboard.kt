package com.storevani.smartrouter.scr01

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val champagne = Color(0xFFFFE2A1)

@Composable
internal fun FestivalHeader(info: DeviceInfo, moment: State<ZonedDateTime>, lunar: Lunar,
                            split:Boolean, rotate:()->Unit, open:(String)->Unit) {
    val wide=LocalWideMode.current
    val now=moment.value
    val today=now.toLocalDate()
    val day=listOf("T2","T3","T4","T5","T6","T7","CN")[today.dayOfWeek.value-1]
    val ink=if(split) MaterialTheme.colorScheme.onSurface else Color.White
    Row(Modifier.fillMaxWidth().height(if(wide)48.dp else 54.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f).fillMaxHeight().clickable { open("calendar") },
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            Text(timeFormat.format(now),color=Color.White,fontSize=28.sp,letterSpacing=(-1).sp,
                fontWeight=FontWeight.SemiBold,maxLines=1)
            Column {
                Label("$day · ${dateFormat.format(today)}",12,Color.White,true)
                Label("Âm lịch · ${lunar.label(today)}",11,champagne)
            }
        }
        Row(Modifier.height(48.dp).clickable { open("battery") },verticalAlignment=Alignment.CenterVertically) {
            if (wide) Label(info.temperature+"   ",13,ink)
            Label(info.battery+" ",12,if (info.low || info.hot) Color(0xFFFFB548) else ink,true)
            Symbol("battery",ink,18)
        }
        Box(Modifier.size(48.dp).clickable(onClickLabel=if(wide)"Chuyển dọc" else "Chuyển ngang",
            role=Role.Button,onClick=rotate),contentAlignment=Alignment.Center) {
            Box(Modifier.size(34.dp).background(ink.copy(alpha=.16f),CircleShape)
                .border(1.dp,ink.copy(alpha=.33f),CircleShape),contentAlignment=Alignment.Center) {
                Symbol("rotate",ink,19)
            }
        }
    }
}

@Composable
internal fun FestivalNavigation(tabs:List<Pair<String,String>>, current:Int, select:(Int)->Unit) {
    val wide=LocalWideMode.current
    val colors=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(24.dp)
    Surface(Modifier.fillMaxWidth().padding(bottom=2.dp),shape=shape,color=colors.surface,
        shadowElevation=4.dp,border=BorderStroke(1.dp,colors.primary.copy(alpha=.15f))) {
        Row(Modifier.padding(4.dp)) {
            tabs.forEachIndexed { index,(key,name) ->
                val active=index==current
                val tint=if(active) colors.onPrimary else muted
                Box(Modifier.weight(1f).height(if(wide)48.dp else 54.dp).clip(RoundedCornerShape(20.dp))
                    .background(if(active)colors.primary else Color.Transparent)
                    .selectable(active,role=Role.Tab) { select(index) },contentAlignment=Alignment.Center) {
                    if (wide) Row(verticalAlignment=Alignment.CenterVertically) {
                        Symbol(key,tint,19)
                        Label("  $name",14,tint,true)
                    } else Column(horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Symbol(key,tint,20)
                        Label(name,11,tint,active)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FestivalTraffic(info: DeviceInfo, samples: State<List<Rate>>, open: (String)->Unit) {
    val colors=MaterialTheme.colorScheme
    val night=LocalNight.current
    val wide=LocalWideMode.current
    val frost=LocalSeason.current==Season.NOEL
    val down=colors.primary
    val up=colors.secondary
    val history=samples.value
    val shape=RoundedCornerShape(25.dp)
    val edge=if(frost) Color(0xFF9DE1FF) else Color(0xFFFFCE75)
    val surface = colors.surface
    val fill=Brush.linearGradient(listOf(surface.copy(.96f),surface,colors.primaryContainer.copy(.94f)))
    val line=Brush.linearGradient(listOf(Color.White.copy(.72f),edge.copy(.28f),edge.copy(.68f)))
    Column(Modifier.fillMaxWidth().clip(shape).background(fill).border(1.dp,line,shape)
        .clickable(role=Role.Button,onClickLabel="Xem thống kê data") { open("traffic") }
        .padding(horizontal=16.dp,vertical=if(wide)10.dp else 14.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Symbol("signal",down,16)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) { Label(info.carrier+" · "+info.radio,14,bold=true) }
            Label("60 giây  ·  Mb/s",12,muted)
        }
        Spacer(Modifier.height(if(wide)7.dp else 13.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            listOf("Tải xuống" to history.lastOrNull()?.down,"Tải lên" to history.lastOrNull()?.up)
                .forEachIndexed { i,(title,value) ->
                    if (i==1) Box(Modifier.width(1.dp).height(if(wide)24.dp else 42.dp)
                        .background(colors.outlineVariant))
                    Column(Modifier.weight(1f).padding(start=if(i==1)16.dp else 0.dp)) {
                        val tint=if(i==0)down else up
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(if(i==0)"↓" else "↑",fontSize=15.sp,lineHeight=18.sp,
                                color=tint,fontWeight=FontWeight.Bold)
                            Label(" $title",13,tint,true)
                        }
                        Text(rate(value),fontSize=if(wide)24.sp else 32.sp,lineHeight=if(wide)28.sp else 38.sp,
                            letterSpacing=(-.8).sp,fontWeight=FontWeight.Bold,maxLines=1)
                    }
                }
        }
        Canvas(Modifier.fillMaxWidth().height(if(wide)34.dp else 55.dp).padding(vertical=4.dp)) {
            repeat(3) { i ->
                val y=size.height*i/2
                drawLine(colors.onSurface.copy(alpha=.10f),Offset(0f,y),Offset(size.width,y))
            }
            if(history.size<2) return@Canvas
            val peak=maxOf(.01f,history.maxOf {maxOf(it.down,it.up)})
            fun curve(tint:Color, pick:(Rate)->Float) {
                fun x(i:Int)=size.width*(60-history.size+i)/59
                val path=Path()
                var lastY=0f
                history.forEachIndexed { index,sample ->
                    lastY=size.height*(1f-pick(sample)/peak)
                    if(index==0)path.moveTo(x(index),lastY) else path.lineTo(x(index),lastY)
                }
                drawPath(path,tint,style=Stroke(1.65.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
                path.lineTo(size.width,size.height)
                path.lineTo(x(0),size.height)
                path.close()
                drawPath(path,Brush.verticalGradient(listOf(tint.copy(if(night).29f else .18f),tint.copy(0f))))
                drawCircle(tint,2.3.dp.toPx(),Offset(size.width,lastY))
            }
            curve(down) { it.down }
            curve(up) { it.up }
        }
    }
}

@Composable
internal fun ArtShortcut(modifier:Modifier,open:(String)->Unit) {
    Box(modifier.clickable(role=Role.Button,onClickLabel="Xem ảnh và đồng hồ toàn màn hình") { open("art") },
        contentAlignment=if(LocalSeason.current==Season.NOEL && !LocalWideMode.current)
            Alignment.CenterEnd else Alignment.BottomEnd) {
        Box(Modifier.padding(6.dp).size(30.dp).background(Color(0x66081020),CircleShape)
            .border(1.dp,Color.White.copy(.42f),CircleShape),contentAlignment=Alignment.Center) {
            Symbol("expand",Color.White,16)
        }
    }
}
