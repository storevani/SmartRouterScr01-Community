package com.storevani.smartrouter.scr01

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*

@Composable
internal fun ProfileDialog(activity: MainActivity, plugged: Boolean, close: ()->Unit) {
    val scope=rememberCoroutineScope()
    var current by remember { mutableStateOf(activity.routerSettings()) }
    var preview by remember { mutableStateOf<DisplayProfile?>(null) }
    var status by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val profile=preview
    RouterToolDialog("Profile màn hình", close={ if(!saving)close() }) {
        Text("Chỉ đổi độ sáng, giữ sáng khi cắm sạc và nhịp theo dõi. Giữ nguyên mạng.",color=muted)
        if (status.isNotBlank()) Text(status,color=accent)
        if (profile==null) {
            DisplayProfile.entries.forEach { option ->
                OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={preview=option}) {
                    Text(option.title + if(option.applyTo(current)==current) " · Đang dùng" else "")
                }
            }
        } else {
            val settings=profile.applyTo(current)
            Label(profile.title,18,accent,true)
            Text(settings.preview())
            Text("Có thể hoàn tác trong Ứng dụng → Sao lưu.",color=muted)
            if (networkMutationBusy) Text("Đợi thao tác mạng kết thúc hoặc tắt chia sẻ trước khi áp dụng.")
            Button(enabled=!saving && !networkMutationBusy && current!=settings,onClick={
                saving=true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { activity.restoreSettings(settings) }
                        current=settings
                        activity.applyScreen(plugged)
                        status="Đã áp dụng · ${profile.title}"
                        preview=null
                    } catch (_: Exception) { status="Lỗi lưu. Kiểm tra bản sao trước đó." }
                    finally {saving=false}
                }
            }){Text("Áp dụng profile")}
            TextButton(enabled=!saving,onClick={preview=null}) {Text("Quay lại")}
        }
    }
}
