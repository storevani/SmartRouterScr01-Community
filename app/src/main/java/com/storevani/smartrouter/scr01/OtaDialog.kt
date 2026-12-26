package com.storevani.smartrouter.scr01

import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.File
import java.util.Locale
import kotlinx.coroutines.*

@Suppress("DEPRECATION")
private fun MainActivity.openInstaller(file: File) {
    val uri = FileProvider.getUriForFile(this,"$packageName.ota",file)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val target = packageManager.queryIntentActivities(intent,
        PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY)
        .firstOrNull { it.activityInfo.exported }?.activityInfo
        ?: throw OtaError("Máy thiếu trình cài đặt. Hãy cập nhật bằng Toolbox.")
    startActivity(intent.setClassName(target.packageName,target.name))
}

@Composable
internal fun OtaDialog(activity: MainActivity, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val installed = remember { activity.installedBeta() }
    var allowed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<OtaRelease?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("") }
    var percent by remember { mutableIntStateOf(-1) }
    LifecycleResumeEffect(key1 = activity) {
        allowed = activity.packageManager.canRequestPackageInstalls()
        onPauseOrDispose { }
    }
    fun runTask(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { task() }
            catch (e: CancellationException) { throw e }
            catch (e: OtaError) { status = e.message.orEmpty() }
            catch (_: Exception) { status = "Chưa tải được. Kiểm tra Internet rồi thử lại." }
            finally { busy = false; percent = -1 }
        }
    }
    fun look() = runTask {
        status = "Đang tìm bản mới…"
        release = null
        apk = null
        val latest = activity.latestBeta()
        if (latest.version > installed.longVersionCode) {
            release = latest
            status = "Có bản mới ${latest.name}"
        } else status = "Bạn đang dùng bản mới nhất."
    }
    LaunchedEffect(Unit) { look() }
    RouterToolDialog("Cập nhật", close) {
        Label("Đang dùng ${installed.versionName}", 14, muted)
        Label(status, 17, accent, true)
        if (percent >= 0) {
            LinearProgressIndicator(progress = { percent/100f }, modifier = Modifier.fillMaxWidth())
            Text("$percent%")
        }
        val update = release
        val file = apk
        if (update != null && !busy) {
            if (update.notes.isNotBlank()) Text(update.notes)
            if (file == null) {
                val size = String.format(Locale.forLanguageTag("vi-VN"),"%.1f",update.size/1048576.0)
                val saved = activity.partialSize(update)
                Text("Tải $size MB qua SIM hoặc VPN đang dùng. Tùy chọn và dữ liệu được giữ nguyên.",color=muted)
                Button(onClick={ runTask {
                    status="Đang tải…"
                    percent=0
                    apk=activity.downloadBeta(update) { percent=it }
                    status="Đã tải xong và kiểm tra chữ ký."
                } }) { Text(if (saved > 0) "Tải tiếp · đã có ${saved*100/update.size}%" else "Tải bản cập nhật") }
            } else if (!allowed) {
                Text("Android cần bạn cho phép Smart Router cài ứng dụng. Bật công tắc ở trang tiếp theo rồi quay lại đây.")
                Button(onClick={
                    runCatching { activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        "package:${activity.packageName}".toUri())) }
                        .onFailure { status="Máy thiếu trang cấp quyền. Hãy cập nhật bằng Toolbox." }
                }) { Text("Mở trang cho phép") }
            } else {
                Text("Android sẽ hỏi lại lần cuối. Màn hình chính tự mở lại sau khi cài.")
                if (networkMutationBusy || Recovery.enabled) Text("Tắt chia sẻ VPN và Duy trì VPN trước khi cài.")
                Button(enabled=!networkMutationBusy && !Recovery.enabled,onClick={ runTask {
                    status="Đang kiểm tra lại tệp…"
                    activity.checkBeforeInstall(file,update)
                    check(!networkMutationBusy && !Recovery.enabled && activity.packageManager.canRequestPackageInstalls())
                    activity.openInstaller(file)
                    status="Đã mở trình cài đặt."
                } }) { Text("Cài đặt") }
            }
        }
        if (busy) Text("Có thể đóng để dừng. Phần đã tải được giữ lại.",color=muted)
        else if (update == null) OutlinedButton(onClick={ look() }) { Text("Kiểm tra lại") }
    }
}
