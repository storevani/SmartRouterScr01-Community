package com.storevani.smartrouter.scr01

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

import androidx.compose.ui.unit.dp
import androidx.core.content.edit

@Composable
internal fun ScreenDialog(activity: MainActivity, info: DeviceInfo, close: () -> Unit) {

    val prefs=remember { activity.getSharedPreferences("screen",0) }
    var keep by remember { mutableStateOf(prefs.getBoolean("awake",false)) }
    var level by remember { mutableIntStateOf(prefs.getInt("level",-1)) }
    fun save() {
        prefs.edit { putBoolean("awake",keep); putInt("level",level) }
        activity.applyScreen(info.plugged)
    }
    RouterToolDialog("Pin và màn hình",close) {
        Label("${info.battery}  ·  ${info.temperature}",21,accent,true)
        Text(info.charging, color=muted)
        if (info.hot) Text("Máy đang nóng. Đã giảm tần suất theo dõi.",color=MaterialTheme.colorScheme.error)
        EcoSwitch(activity)
        HorizontalDivider()
        ChargeLimitCard()
        HorizontalDivider()
        Label(if(level<0)"Độ sáng theo hệ thống" else "Độ sáng $level%",16,bold=true)
        Slider(value=if(level<0)50f else level.toFloat(), valueRange=10f..100f,
            onValueChange={level=it.toInt()}, onValueChangeFinished={save()})
        TextButton(onClick={level=-1; save()}) { Text("Dùng độ sáng hệ thống") }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Giữ sáng khi cắm sạc",Modifier.weight(1f))
            Switch(keep,{keep=it; save()})
        }
        Text("Chỉ áp dụng cho Smart Router. Rút sạc sẽ cho phép màn hình tự tắt như bình thường.",color=muted)
    }
}

internal fun MainActivity.applyScreen(plugged: Boolean) {
    val prefs=getSharedPreferences("screen",0)
    val level=prefs.getInt("level",-1)
    val brightness=if(level in 10..100) level/100f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    if(window.attributes.screenBrightness != brightness)
        window.attributes=window.attributes.apply { screenBrightness=brightness }
    val flag=WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    if(plugged && prefs.getBoolean("awake",false)) window.addFlags(flag) else window.clearFlags(flag)
}
