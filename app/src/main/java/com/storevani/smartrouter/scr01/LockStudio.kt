package com.storevani.smartrouter.scr01

import android.app.WallpaperManager
import android.content.Context
import android.graphics.*
import androidx.core.graphics.createBitmap
import androidx.core.content.edit
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color as Ink
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.*
import kotlin.random.Random
import kotlinx.coroutines.*

// Render at SCR01 native resolution. Android owns the real clock, alerts and unlock affordance.
internal fun lockBackdrop(context:Context, mode:Int, night:Boolean):Bitmap {
    val style=season(mode)
    val tet=style==Season.TET
    val base=when {
        tet -> if(night) 0xff370518 else 0xff98171e
        style==Season.NOEL -> if(night) 0xff03172f else 0xff256183
        else -> if(night) 0xff06152b else 0xff09534f
    }.toInt()
    val light=if(tet) 0xffffcb67.toInt() else if(style==Season.NOEL) 0xffabedff.toInt() else 0xff70ffdc.toInt()
    val output=createBitmap(720,1480)
    val canvas=Canvas(output)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawColor(base)
    if(style!=Season.CLASSIC) {
        val image=BitmapFactory.decodeResource(context.resources,style.artwork())
        val scale=max(720f/image.width,1480f/image.height)
        val w=image.width*scale
        val h=image.height*scale
        canvas.drawBitmap(image,null,RectF((720-w)/2,(1480-h)/2,(720+w)/2,(1480+h)/2),paint)
        image.recycle()
    } else {
        for(i in 0..35) {
            val y=780f+i*12
            val ridge=Path().apply {
                moveTo(-10f,y)
                cubicTo(240f,y+350f-i*12f,490f,320f+i*35,740f,y-50f)
            }
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=2f
            paint.color=light
            paint.alpha=110-i*2
            canvas.drawPath(ridge,paint)
        }
    }
    fun tint(color:Int,opacity:Int)=Color.argb(opacity,Color.red(color),Color.green(color),Color.blue(color))
    paint.style=Paint.Style.FILL
    paint.alpha=255
    paint.shader=LinearGradient(0f,0f,0f,1480f,
        intArrayOf(tint(base,225),tint(base,if(tet) 195 else 128),tint(base,0),tint(base,0),tint(base,234)),
        floatArrayOf(0f,.16f,.41f,.74f,1f),Shader.TileMode.CLAMP)
    canvas.drawPaint(paint)
    val random=Random(120+mode)
    fun glint(x:Float,y:Float,r:Float) {
        paint.shader=RadialGradient(x,y,r*3,tint(light,130),tint(light,0),Shader.TileMode.CLAMP)
        canvas.drawCircle(x,y,r*3,paint)
        paint.shader=null
        paint.color=if(tet) 0xffffe9ab.toInt() else Color.WHITE
        val star=Path().apply {
            moveTo(x,y-r*1.35f)
            quadTo(x+r*.06f,y-r*.06f,x+r,y)
            quadTo(x+r*.06f,y+r*.06f,x,y+r*1.35f)
            quadTo(x-r*.06f,y+r*.06f,x-r,y)
            quadTo(x-r*.06f,y-r*.06f,x,y-r*1.35f)
        }
        canvas.drawPath(star,paint)
    }
    repeat(if(style==Season.CLASSIC) 205 else 60) {
        val x=random.nextFloat()*720
        val y=random.nextFloat()*1480
        if(x in 105f..615f && y in 110f..1260f && style!=Season.CLASSIC) return@repeat
        paint.shader=null
        paint.color=tint(light,random.nextInt(68,190))
        canvas.drawCircle(x,y,random.nextFloat()*2.5f+1,paint)
    }
    for ((x,y) in listOf(75 to 190,644 to 331,107 to 517,592 to 48,55 to 1000,652 to 1196,573 to 1337,180 to 1296))
        glint(x.toFloat(),y.toFloat(),random.nextFloat()*6+6)
    for (side in listOf(-1,1)) {
        paint.shader=LinearGradient(360+side*22f,0f,360+side*229f,0f,tint(light,225),tint(light,0),Shader.TileMode.CLAMP)
        canvas.drawLine(360+side*22f,475f,360+side*229f,475f,paint.apply { strokeWidth=2f })
    }
    glint(360f,475f,12f)
    return output
}

@Composable
internal fun LockPreview(bitmap:Bitmap,now:ZonedDateTime,modifier:Modifier) {
    BoxWithConstraints(modifier,contentAlignment=Alignment.TopCenter) {
        Image(bitmap.asImageBitmap(),null,Modifier.matchParentSize())
        val scale=maxWidth.value/360f
        Column(Modifier.padding(top=58.dp*scale),horizontalAlignment=Alignment.CenterHorizontally) {
            Symbol("lock",Ink.White,(15*scale).roundToInt())
            Spacer(Modifier.height(14.dp*scale))
            Text(now.format(DateTimeFormatter.ofPattern("HH:mm")),fontSize=(78*scale).sp,
                letterSpacing=(-3*scale).sp,fontWeight=FontWeight.Light,color=Ink.White)
            Text(now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM",vietnamese)),
                fontSize=(15*scale).sp,fontWeight=FontWeight.Medium,color=Ink.White)
        }
    }
}

@Composable
internal fun LockStudio(mode:Int,moment:State<ZonedDateTime>,close:()->Unit) {
    val ctx=LocalContext.current.applicationContext
    val prefs=remember { ctx.getSharedPreferences("screen",0) }
    var useFace by remember { mutableStateOf(prefs.getBoolean("lock_face",false)) }
    val night=LocalNight.current
    val scope=rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val image by produceState<Bitmap?>(null,mode,night) {
        value=withContext(Dispatchers.Default) { runCatching { lockBackdrop(ctx,mode,night) }.getOrNull() }
        if(value==null) message="Không dựng được ảnh. Hãy thử lại."
    }
    AlertDialog(onDismissRequest={if(!busy)close()},title={Text("Màn hình khóa")},
        text={
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Label(themeNames[mode],16,accent,true)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("Đồng hồ khi khóa",Modifier.weight(1f))
                    Switch(useFace,{ value ->
                        useFace=value
                        prefs.edit { putBoolean("lock_face",value) }
                    },enabled=!busy)
                }
                image?.let { LockPreview(it,moment.value,Modifier.width(176.dp).aspectRatio(720f/1480).clip(RoundedCornerShape(20.dp))) }
                Text(when {
                    message.isNotEmpty()->message
                    confirm->"Thay nền khóa hiện tại bằng ảnh này? Ứng dụng không lưu bản cũ. Khi đổi chủ đề, bạn có thể áp dụng lại."
                    useFace->"Tắt màn hình khi đang mở Smart Router. Vuốt lên để Android xử lý mở khóa. Đồng hồ tự theo chủ đề."
                    else->"Samsung có thể che hình nền bằng lịch. Bật đồng hồ để hiện tranh khi khóa từ Smart Router."
                },style=MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton={
            Button(enabled=image!=null && !busy,onClick={
                if(!confirm) { confirm=true;message="";return@Button }
                val bitmap=image ?: return@Button
                busy=true
                scope.launch {
                    try {
                        message=withContext(Dispatchers.IO) {
                            runCatching {
                                val wm=WallpaperManager.getInstance(ctx)
                                if(!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed)
                                    "Hệ thống chưa cho phép đổi hình nền."
                                else {
                                    val id=wm.setBitmap(bitmap,null,false,WallpaperManager.FLAG_LOCK)
                                    if (id>0 && wm.getWallpaperId(WallpaperManager.FLAG_LOCK)==id)
                                        "Đã đặt nền khóa. Tắt và bật màn hình để xem."
                                    else "Chưa xác nhận được nền khóa trên máy."
                                }
                            }.getOrDefault("Không đặt được nền khóa. Hãy kiểm tra cài đặt hệ thống.")
                        }
                    } finally {busy=false;confirm=false}
                }
            }) {Text(if(busy)"Đang đặt…" else if(confirm)"Xác nhận" else "Đặt nền khóa")}
        },dismissButton={TextButton(enabled=!busy,onClick={if(confirm)confirm=false else close()}) {Text(if(confirm)"Hủy" else "Đóng")}})
}
