package com.storevani.smartrouter.scr01

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

internal val themeNames = listOf("Theo hệ thống","Sáng","Tối","Noel · Sáng","Noel · Tối",
    "Tết Nguyên Đán · Sáng","Tết Nguyên Đán · Tối")
internal enum class Season { CLASSIC, NOEL, TET }
internal fun season(id: Int) = when (id) {
    3,4 -> Season.NOEL
    5,6 -> Season.TET
    else -> Season.CLASSIC
}
internal fun darkTheme(id: Int, systemDark: Boolean) = id in listOf(2,4,6) || (id == 0 && systemDark)
internal val LocalSeason = staticCompositionLocalOf { Season.CLASSIC }

internal fun seasonalPalette(style: Season, night: Boolean, classic: ColorScheme): ColorScheme {
    if (style == Season.CLASSIC) return classic
    val pine = style == Season.NOEL
    fun tone(day: Long, dark: Long) = Color(if (night) dark else day)
    val bg = if (pine) tone(0xFFD6E7F3,0xFF071628) else tone(0xFFFFE6C9,0xFF290914)
    val paper = if (pine) tone(0xFFF8FCFF,0xFF142C43) else tone(0xFFFFFBF1,0xFF481723)
    val ink = if (pine) tone(0xFF0F2D45,0xFFF0F8FF) else tone(0xFF511526,0xFFFFF4E3)
    val subtle = if (pine) tone(0xFF455F75,0xFFB5CFE2) else tone(0xFF7A4842,0xFFF0C3B1)
    val main = if (pine) tone(0xFF075C83,0xFF97E6FF) else tone(0xFFA1122E,0xFFFFD279)
    val second = if (pine) tone(0xFF6B4BA3,0xFFFFBE8C) else tone(0xFF935106,0xFFD3C0FF)
    val tint = if (pine) tone(0xFFD8EBFA,0xFF173954) else tone(0xFFFFE1BD,0xFF661A2D)
    val contrast = if (night) bg else Color.White
    return classic.copy(primary=main, onPrimary=contrast, primaryContainer=tint, onPrimaryContainer=ink,
        secondary=second,onSecondary=contrast,secondaryContainer=tint,onSecondaryContainer=ink,
        tertiary=second,onTertiary=contrast,background=bg,onBackground=ink,surface=paper,onSurface=ink,
        surfaceVariant=tint,onSurfaceVariant=subtle,outline=subtle,outlineVariant=subtle.copy(alpha=.32f),
        surfaceTint=main, surfaceContainer=paper, surfaceContainerLow=paper,surfaceContainerLowest=bg,
        surfaceContainerHigh=paper,surfaceContainerHighest=tint)
}

@Composable
internal fun ThemePicker(mode:Int, motion:Boolean, move:(Boolean)->Unit, select:(Int)->Unit, close:()->Unit) {
    RouterToolDialog("Giao diện",close) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Hiệu ứng chuyển động",15,bold=true)
                Text("Ảnh Noel và Tết chuyển động ${MOTION_SECONDS.toInt()} giây khi mở Tổng quan rồi dừng.",
                    style=MaterialTheme.typography.bodySmall,color=muted)
            }
            Switch(motion,move,Modifier.semantics { contentDescription="Hiệu ứng chuyển động" })
        }
        ThemeOptions(mode,select)
    }
}

@Composable
internal fun ThemeOptions(mode: Int, select:(Int)->Unit) {
    Text("Đang dùng · ${themeNames[mode]}",color=muted)
    TextButton(onClick={select(0)}) { Text(if(mode==0) "✓ Theo hệ thống" else "Theo hệ thống") }
    listOf("Noel" to 3,"Tết Nguyên Đán" to 5,"Cổ điển" to 1).forEach { (title,first) ->
        val style=season(first)
        Label(title,16,bold=true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            for (id in first..first+1) {
                val night=darkTheme(id,false)
                val palette=seasonalPalette(style,night,if(night)darkColorScheme() else lightColorScheme())
                val shape=RoundedCornerShape(15.dp)
                Column(Modifier.weight(1f).clip(shape).background(palette.background)
                    .border(if(mode==id)2.dp else 1.dp,if(mode==id)accent else muted.copy(alpha=.38f),shape)
                    .selectable(mode==id,role=Role.RadioButton) { select(id) }
                    .semantics { contentDescription=themeNames[id] }) {
                    if (style!=Season.CLASSIC) Box(Modifier.fillMaxWidth().height(62.dp)) {
                        Artwork(style,Modifier.matchParentSize(),if(style==Season.NOEL).49f else -.06f)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            0f to Color.Transparent, .45f to Color.Transparent,1f to palette.background)))
                    }
                    Row(Modifier.height(if(style==Season.CLASSIC)48.dp else 36.dp).fillMaxWidth(),
                        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                        if(mode==id) Label("✓",14,palette.primary,true)
                        else Box(Modifier.size(9.dp).background(palette.primary,CircleShape))
                        Label(if(night)"  Tối" else "  Sáng",14,palette.onBackground,true)
                    }
                }
            }
        }
    }
}
