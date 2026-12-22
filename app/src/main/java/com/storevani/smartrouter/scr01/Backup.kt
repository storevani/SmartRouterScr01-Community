package com.storevani.smartrouter.scr01

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun Context.routerSettings(): RouterSettings {
    val ui = getSharedPreferences("ui",0)
    val screen = getSharedPreferences("screen",0)
    return RouterSettings(
        ui.getInt("theme",0), ui.getBoolean("guard",true),
        getSharedPreferences("layout",0).getBoolean("wide",false),
        screen.getBoolean("awake",false), screen.getInt("level",-1),
        screen.getBoolean("eco",false), getSharedPreferences("usage",0).getInt("target",0)
    )
}

// Only explicit keys are touched. No network or root actions during import.
private fun Context.writeSettings(value: RouterSettings) {
    check(getSharedPreferences("ui",0).edit().putInt("theme",value.theme).putBoolean("guard",value.guard).commit())
    check(getSharedPreferences("screen",0).edit().putBoolean("awake",value.awake)
        .putInt("level",value.level).putBoolean("eco",value.eco).commit())
    check(getSharedPreferences("layout",0).edit().putBoolean("wide",value.wide).commit())
    check(getSharedPreferences("usage",0).edit().putInt("target",value.target).commit())
    check(routerSettings() == value)
}

internal fun Context.finishInterruptedRestore() {
    val journal = getSharedPreferences("snapshots",0)
    val pending = journal.getString("pending",null) ?: return
    runCatching {
        writeSettings(decodeSettings(pending,RouterSettings()))
        check(journal.edit().remove("pending").commit())
    }.onFailure { HealthLog.event("Cần kiểm tra bản sao trước khi khôi phục") }
}

internal fun Context.restoreSettings(value: RouterSettings) {
    val journal = getSharedPreferences("snapshots",0)
    check(!journal.contains("pending"))
    val old = routerSettings().encode()
    check(journal.edit().putString("undo",old).putString("pending",old).commit())
    try {
        writeSettings(value)
        check(journal.edit().remove("pending").commit())
    } catch (failure: Exception) {
        writeSettings(decodeSettings(old,RouterSettings()))
        journal.edit().remove("pending").commit()
        throw failure
    }
}

private fun Context.readSnapshot(uri: Uri): String {
    val input = requireNotNull(contentResolver.openInputStream(uri))
    return input.use {
        val buffer = ByteArray(4097)
        var size = 0
        while (size < buffer.size) {
            val count = it.read(buffer,size,buffer.size-size)
            if(count < 0) break
            require(count > 0)
            size += count
        }
        require(size in 1..4096)
        buffer.decodeToString(0,size,throwOnInvalidSequence=true)
    }
}

@Composable
internal fun BackupDialog(activity: MainActivity, applied: (RouterSettings)->Unit, close: ()->Unit) {
    val journal = remember { activity.getSharedPreferences("snapshots",0) }
    val scope = rememberCoroutineScope()
    var candidate by remember { mutableStateOf<RouterSettings?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var stored by remember { mutableStateOf(journal.contains("saved")) }
    var undo by remember { mutableStateOf(journal.contains("undo")) }
    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status="Không hoàn tất. Kiểm tra tệp, dung lượng và bản sao trước đó." }
            finally { busy=false }
        }
    }
    fun preview(text: String) {
        candidate = decodeSettings(text,activity.routerSettings())
        status = ""
    }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) runAction {
            val bytes = activity.routerSettings().encode().toByteArray()
            withContext(Dispatchers.IO) {
                requireNotNull(activity.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
            }
            status="Đã xuất tệp cài đặt."
        }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if(uri != null) runAction { preview(withContext(Dispatchers.IO) { activity.readSnapshot(uri) }) }
    }
    val next = candidate
    RouterToolDialog(if(next==null) "Sao lưu và khôi phục" else "Xem trước khôi phục",
        close={ if (!busy) { if(next!=null) candidate=null else close() } }) {
        if(status.isNotBlank()) Text(status,color=accent)
        if (next != null) {
            Text(next.preview())
            Text("Lưu lại cấu hình hiện tại trước khi áp dụng. Không thay đổi mạng.")
            Button(enabled=!busy && !networkMutationBusy,onClick={
                runAction {
                    withContext(Dispatchers.IO) { activity.restoreSettings(next) }
                    undo=true
                    candidate=null
                    status="Đã áp dụng và kiểm tra lại cài đặt."
                    applied(next)
                }
            }) { Text("Áp dụng") }
            TextButton(enabled=!busy,onClick={ candidate=null }) { Text("Hủy") }
        } else {
            Text("Lưu giao diện, hướng, màn hình, tự trở về HOME và mốc data. Không lưu mật khẩu, khóa VPN hoặc dữ liệu khách.",
                style=MaterialTheme.typography.bodySmall,color=muted)
            Button(modifier=Modifier.fillMaxWidth(),enabled=!busy,onClick={
                runAction {
                    val json = activity.routerSettings().encode()
                    withContext(Dispatchers.IO) {
                        check(journal.edit().putString("saved",json).commit())
                    }
                    stored=true
                    status="Đã lưu bản sao trên SCR01."
                }
            }) { Text(if(stored) "Cập nhật bản sao trên máy" else "Sao lưu trên máy") }
            if (stored) OutlinedButton(enabled=!busy,onClick={
                runAction { preview(requireNotNull(journal.getString("saved",null))) }
            }) { Text("Xem bản sao trên máy") }
            if (undo) OutlinedButton(enabled=!busy,onClick={
                runAction { preview(requireNotNull(journal.getString("undo",null))) }
            }) { Text("Hoàn tác lần khôi phục") }
            HorizontalDivider()
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(enabled=!busy,onClick={
                    runCatching { export.launch("SmartRouter.json") }
                        .onFailure { status="Máy thiếu trình chọn tệp. Dùng sao lưu trên máy." }
                }) { Text("Xuất tệp") }
                TextButton(enabled=!busy,onClick={
                    runCatching { import.launch(arrayOf("application/json","text/plain","application/octet-stream")) }
                        .onFailure { status="Máy thiếu trình chọn tệp. Dùng bản sao trên máy." }
                }) { Text("Nhập tệp") }
            }
            if(networkMutationBusy) Text("Đợi thao tác mạng hoặc dừng chia sẻ trước khi khôi phục.")
        }
    }
}
