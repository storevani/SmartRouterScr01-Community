package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import android.content.ComponentName
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.text.BasicTextField
import androidx.core.graphics.drawable.toBitmap

private data class Entry(val label:String,val component:ComponentName,val icon:ImageBitmap?)
// Tools that already have a place on another tab stay out of the grid but can still be searched.
internal data class Tool(val name:String,val icon:String,val tint:Long,val elsewhere:Boolean=false)
internal fun matchTools(all:List<Tool>,query:String)=
    if(query.isBlank()) all.filter {!it.elsewhere} else all.filter {it.name.contains(query.trim(),true)}
// Network first, then the device, then its looks. The author's own entries close the list.
internal val tools=listOf(
    Tool("Tìm sóng","signal",0xFFBBF882),Tool("Thống kê","chart",0xFFBCAAFA),Tool("Tin nhắn","sms",0xFFFDA88C),
    Tool("Sức khỏe","health",0xFFB5FB72),Tool("Nhật ký","journal",0xFFFFC677),
    Tool("Pin và màn hình","battery",0xFFFFD486),
    Tool("Cấu hình nhanh","profiles",0xFFFFC677),Tool("Sao lưu","backup",0xFF93BBFF),
    Tool("Cập nhật","ota",0xFF93BBFF),
    Tool("Giao diện","settings",0xFFC4CFFA),Tool("Màn hình chính","home",0xFFB5FB72),
    Tool("Màn hình khóa","lock",0xFFBCAAFA),
    Tool("Sức khỏe mạng","pulse",0xFF73DFEC,true),Tool("Wi-Fi","wifi",0xFF73DFEC,true),
    Tool("Dữ liệu SIM","sim",0xFFFFC677,true),Tool("Định tuyến","route",0xFF75D9B1,true),
    Tool("VPN","shield",0xFFBCAAFA,true),Tool("TTL máy khách","ttl",0xFF75D9B1,true),
    Tool("Thiết bị","pc",0xFF93BBFF,true),Tool("Mã QR","qr",0xFFF4F5FF,true),
    Tool("Đo tốc độ","speed",0xFFBBF882,true),
    Tool("Giới thiệu","about",0xFF93BBFF),Tool("Mời cà phê","coffee",0xFFFFC677)
)

private fun Context.entries():List<Entry>{
    val pm=packageManager
    val special=listOf("com.samsung.android.mhshome","io.netbird.client","com.android.settings")
    val installed=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
        .map {ComponentName(it.activityInfo.packageName,it.activityInfo.name)}
    val priority=listOfNotNull(pm.getLaunchIntentForPackage(special[1])?.component,
        Intent(android.provider.Settings.ACTION_SETTINGS).resolveActivity(pm))
    return (priority+installed.filter {it.packageName !in special && it.packageName!=packageName})
        .distinct().mapNotNull {component->
            runCatching {
                val name=when(component.packageName){

                    special[1]->"NetBird"
                    special[2]->"Cài đặt"
                    else->pm.getActivityInfo(component,0).loadLabel(pm).toString()
                }
                val bitmap=runCatching {pm.getActivityIcon(component).toBitmap(104,104).asImageBitmap()}.getOrNull()
                Entry(name,component,bitmap)
            }.getOrNull()
        }
}

@Composable
private fun AppTile(name:String,click:()->Unit,icon:@Composable ()->Unit){
    Column(Modifier.height(81.dp).clickable(onClick=click),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center) {
        icon(); Spacer(Modifier.height(4.dp)); Label(name,12)
    }
}

@Composable
fun Drawer(select:(Int)->Unit,open:(String)->Unit){
    val wide=LocalWideMode.current
    val context=LocalContext.current
    var query by rememberSaveable {mutableStateOf("")}
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val entries by produceState(emptyList<Entry>(),context,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            value=withContext(Dispatchers.IO){context.entries()}
        }
    }
    val matches=entries.filter{it.label.contains(query,true)}
    val actions=matchTools(tools,query)
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Heading("Ứng dụng")
        Surface(shape=tile){
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically){
                Symbol("find",muted);Spacer(Modifier.width(10.dp))
                BasicTextField(query,{query=it},Modifier.weight(1f),singleLine=true,cursorBrush=SolidColor(accent),
                    textStyle=MaterialTheme.typography.bodyMedium.copy(color=LocalContentColor.current)){
                    if(query.isEmpty())Label("Tìm ứng dụng hoặc công cụ",14,muted)
                    it()
                }
                if(query.isNotEmpty())TextButton(onClick={query=""}){Text("Xóa")}
            }
        }
        LazyVerticalGrid(GridCells.Fixed(if(wide)6 else 3),Modifier.weight(1f)) {
            if(actions.isNotEmpty())item(span={GridItemSpan(maxLineSpan)}){Label("Công cụ router",16,bold=true)}
            items(actions){tool->
                AppTile(tool.name,{
                    when(tool.icon){
                        "wifi"->open("hotspot-tools")
                        "pc"->open("clients")
                        "home"->open("launcher")
                        "route","shield"->select(1)
                        "speed"->select(2)
                        "sim"->open("mobile")
                        "chart"->open("traffic")
                        "settings"->open("theme")
                        else->open(tool.icon)
                    }
                }){
                    val style=LocalSeason.current
                    val iconColor=when(style) {
                        Season.CLASSIC -> Color(tool.tint)
                        Season.NOEL -> when(tool.tint) {
                            0xFFFFC677L -> Color(0xFFFFC39D)
                            0xFFBBF882L,0xFFB5FB72L -> Color(0xFF98DFD0)
                            else -> Color(0xFFBFE2FF)
                        }
                        Season.TET -> when(tool.tint) {
                            0xFFFFC677L,0xFF93BBFFL -> Color(0xFFFFCE73)
                            0xFFBBF882L,0xFFB5FB72L -> Color(0xFFFFE6BB)
                            else -> Color(0xFFFFB3A6)
                        }
                    }
                    Box(Modifier.size(50.dp).background(iconColor,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
                        Symbol(tool.icon,if(style==Season.TET)Color(0xFF69112A) else Color(0xFF10182B),28)
                    }
                }
            }
            if(matches.isNotEmpty())item(span={GridItemSpan(maxLineSpan)}){Label("Ứng dụng trên máy",16,bold=true)}
            items(matches){entry->
                AppTile(entry.label,{
                    context.launchApp(Intent.makeMainActivity(entry.component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                }) {
                    entry.icon?.let { Image(it,null,Modifier.size(50.dp)) } ?: Symbol("apps",accent,46)
                }
            }
            if(matches.isEmpty() && actions.isEmpty())item(span={GridItemSpan(maxLineSpan)}){Label("Không tìm thấy kết quả")}
        }
    }
}
