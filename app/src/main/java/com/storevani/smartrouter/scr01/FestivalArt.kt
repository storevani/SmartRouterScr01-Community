package com.storevani.smartrouter.scr01

import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.*

internal val LocalNight = staticCompositionLocalOf { false }
internal val LocalMotion = compositionLocalOf { false }

internal fun Season.artwork() = when (this) {
    Season.NOEL -> R.drawable.festive_noel
    Season.TET -> R.drawable.festive_tet
    Season.CLASSIC -> error("Classic has no wallpaper")
}


// Bias the crop towards the cottage or the middle of the flag, even in the picker.
@Composable
internal fun Artwork(style: Season, modifier: Modifier, focus: Float? = null) {
    val bias = focus ?: if (style == Season.NOEL) .62f else -.10f
    Image(painterResource(style.artwork()),null,modifier,contentScale=ContentScale.Crop,
        alignment=BiasAlignment(0f,bias))
}

private data class Light(val x:Float, val y:Float, val radius:Float, val phase:Float)

internal const val MOTION_SECONDS = 10f

/** How far the snow has moved after [elapsed] seconds: full speed first, then slowing to a stop over the last two. */
internal fun glide(elapsed: Float): Float {
    val cruise = MOTION_SECONDS - 2f
    if (elapsed <= cruise) return elapsed.coerceAtLeast(0f)
    val slow = (elapsed - cruise).coerceAtMost(2f)
    return cruise + slow - slow * slow / 4f
}

/** The overview usually stays on screen with nobody watching, so it only moves for a moment. [endless] is for the clock. */
@Composable
private fun FairyLights(style: Season, move: Boolean, modifier: Modifier, endless: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tick = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle,move,endless) {
        if (!move) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (Settings.Global.getFloat(context.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f)
                return@repeatOnLifecycle
            val began = android.os.SystemClock.uptimeMillis()
            val from = tick.floatValue
            while (isActive) {
                val elapsed = android.os.SystemClock.uptimeMillis() - began
                tick.floatValue = (from + if (endless) (elapsed%60000L)/1000f else glide(elapsed/1000f)) % 60f
                if (!endless && elapsed >= MOTION_SECONDS*1000) break
                delay(if (endless) 80L else 40L)
            }
        }
    }
    val cold = style == Season.NOEL
    val gold = if (cold) Color(0xFFFFE8B0) else Color(0xFFFFD35A)
    val lights = remember {
        listOf(.055f to .46f,.125f to .28f,.22f to .60f,.31f to .235f,.725f to .34f,
            .89f to .235f,.955f to .60f,.78f to .65f,.14f to .70f,.855f to .47f)
            .mapIndexed { i, (x,y) -> Light(x,y,2f+(i*7%5)*.72f,i*1.73f) }
    }
    Spacer(modifier.drawWithCache {
        val halo = Brush.radialGradient(listOf(gold.copy(alpha=.6f),gold.copy(alpha=.14f),Color.Transparent),
            Offset.Zero,15.dp.toPx())
        val star = Path().apply {
            moveTo(0f,-1.2f)
            quadraticTo(.08f,-.12f,.86f,0f)
            quadraticTo(.08f,.12f,0f,1.2f)
            quadraticTo(-.08f,.12f,-.86f,0f)
            quadraticTo(-.08f,-.12f,0f,-1.2f)
            close()
        }
        val glowSize = 15.dp.toPx()
        onDrawBehind {
            val time = tick.floatValue
            for (p in lights) {
                val strength=.63f+.36f*sin(time*1.885f+p.phase)
                val r=p.radius*density*(.6f+strength*.65f)
                translate(size.width*p.x,size.height*p.y) {
                    drawCircle(halo,glowSize,Offset.Zero,alpha=strength)
                    scale(r, pivot=Offset.Zero) { drawPath(star,Color.White,alpha=strength) }
                }
            }
            repeat(21) { i ->
                val f = (i*.371f+time*(1+i%3)/60f)%1f
                val x = (.025f+i*.618f)%1f + sin(f*6.28f+i)*.027f
                val pos=Offset(size.width*x,size.height*f)
                val r=(.7f+i%4*.34f)*density
                val a=(sin(f*3.14159f)*.83f).coerceIn(0f,1f)
                if (cold) drawCircle(Color.White,r,pos,a)
                else rotate(45f+f*260f,pos) {
                    drawOval(gold, pos-Offset(r,r*.52f),androidx.compose.ui.geometry.Size(r*2,r*1.04f),a)
                }
            }
        }
    })
}

@Composable
internal fun FestiveBackdrop(home: Boolean) {
    val style=LocalSeason.current
    val wide=LocalWideMode.current
    val colors=MaterialTheme.colorScheme
    val base=colors.background
    val night=LocalNight.current
    val shade=if(style==Season.NOEL) Color(0xFF031329) else Color(0xFF460516)
    Box(Modifier.fillMaxSize().background(base)) {
        val scene = when {
            !home -> Modifier.fillMaxWidth().height(if(wide) 84.dp else 128.dp)
            wide -> Modifier.fillMaxHeight().fillMaxWidth(.395f)
            else -> Modifier.fillMaxWidth().aspectRatio(1.12f)
        }
        Box(scene.clip(androidx.compose.ui.graphics.RectangleShape)) {
            Artwork(style, Modifier.matchParentSize(),if(!home) -.83f else null)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to shade.copy(alpha=.91f), (if(home).26f else .37f) to shade.copy(alpha=if(home).15f else .67f),
                .55f to shade.copy(alpha=if(!home).68f else if(night).10f else 0f),1f to Color.Transparent)))
            if(home) FairyLights(style,LocalMotion.current,Modifier.matchParentSize().graphicsLayer())
            val fade=if (wide && home) Brush.horizontalGradient(.69f to base.copy(alpha=0f),1f to base)
                else Brush.verticalGradient((if(home).58f else .69f) to base.copy(alpha=0f),1f to base)
            Box(Modifier.matchParentSize().background(fade))
        }
    }
}

@Composable
internal fun ArtworkClock(moment: State<ZonedDateTime>, close: ()->Unit) {
    val style=LocalSeason.current
    val now=moment.value
    Dialog(close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF100C18)).clickable(
            role=Role.Button,onClickLabel="Trở về Tổng quan",onClick=close),contentAlignment=Alignment.TopCenter) {
            val wide=LocalWideMode.current
            if(wide) Artwork(style,Modifier.matchParentSize())
            if(wide) Box(Modifier.matchParentSize().background(Color.Black.copy(.72f)))
            Box(if(wide) Modifier.fillMaxHeight().aspectRatio(.5625f) else Modifier.fillMaxSize()) {
                Artwork(style,Modifier.matchParentSize(),0f)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(.54f), .40f to Color.Transparent)))
                FairyLights(style,LocalMotion.current,Modifier.matchParentSize().graphicsLayer(),endless=true)
            }
            Column(Modifier.padding(top=if(wide) 12.dp else 52.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(now.format(DateTimeFormatter.ofPattern("HH:mm")),color=Color.White,
                    fontSize=if(wide) 38.sp else 66.sp, lineHeight=if(wide)42.sp else 74.sp,
                    letterSpacing=(-2).sp,fontWeight=FontWeight.Light)
                Text(now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM",vietnamese)),
                    color=Color.White,fontSize=15.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(40.dp).background(Color.Black.copy(.30f),CircleShape),
                contentAlignment=Alignment.Center) { Text("×",fontSize=24.sp,color=Color.White) }
        }
    }
}

// Subtle, non-interactive motifs in the corners of the two connectivity cards.
@Composable
internal fun Modifier.winterDetail():Modifier {
    val style=LocalSeason.current
    if(style==Season.CLASSIC) return this
    val color=accent
    val opacity=if(LocalNight.current).11f else .09f
    return clip(tile).drawWithCache {
        val center=Offset(size.width-5.dp.toPx(),size.height-6.dp.toPx())
        val length=48.dp.toPx()
        val tint=color.copy(alpha=opacity)
        onDrawWithContent {
            drawContent()
            translate(center.x,center.y) {
                if(style==Season.NOEL) {
                    repeat(6) { i -> rotate(15f+i*60f,Offset.Zero) {
                        drawLine(tint,Offset.Zero,Offset(0f,-length),2.dp.toPx(),StrokeCap.Round)
                        for (height in listOf(.48f,.72f)) for(sign in listOf(-1,1)) {
                            drawLine(tint,Offset(0f,-length*height),
                                Offset(sign*length*.18f,-length*(height+.16f)),2.dp.toPx(),StrokeCap.Round)
                        }
                    } }
                } else {
                    repeat(5) { i -> rotate(i*72f-8f,Offset.Zero) {
                        drawOval(tint,Offset(-length*.26f,-length),
                            androidx.compose.ui.geometry.Size(length*.52f,length*.8f))
                    } }
                    drawCircle(tint,length*.14f,Offset.Zero)
                }
            }
        }
    }
}
