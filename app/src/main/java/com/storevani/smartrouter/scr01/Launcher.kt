package com.storevani.smartrouter.scr01

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit
import java.io.File
import android.os.SystemClock

internal const val STOCK = "com.samsung.android.mhshome"
internal const val ROUTER = "com.storevani.smartrouter.scr01"

internal fun Context.isRouterHome(): Boolean =
    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .resolveActivity(packageManager)?.className == "$ROUTER.RouterHome"

internal fun shouldReturn(home: Boolean, active: String, interactive: Boolean) =
    home && interactive && active == "$STOCK/.MainActivity"

// SystemUI on SCR01 can explicitly open MHSHome even when another HOME is selected.
// Only subscribe to those launch events. Never persist log data or inspect other apps' UI.
internal object LauncherGuard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var watcher: Process? = null
    private var job: Job? = null
    var enabled by mutableStateOf(false)
        private set
    var listening by mutableStateOf(false)
        private set

    fun sync(context: Context) {
        val app = context.applicationContext
        enabled = app.isRouterHome() && app.getSharedPreferences("ui", 0).getBoolean("guard", true)
        if (!enabled) {
            job?.cancel()
            watcher?.destroyForcibly()
            job = null
            listening = false
        } else if (job?.isActive != true) {
            job = scope.launch {
                // On a cold boot HOME can start minutes before the existing root service.
                while (isActive) {
                    while (isActive && !File("/system/bin/su").canExecute() && SystemClock.elapsedRealtime() < 300000L) {
                        delay(5000)
                    }
                    ensureActive()
                    val start = SystemClock.elapsedRealtime()
                    // A bounded subscription also cleans up after abrupt launcher process death.
                    val process = runCatching { ProcessBuilder("/system/bin/su", "-c",
                        """[ "$(id -u)" = 0 ] || exit 1
                        echo ready
                        exec timeout 300 logcat -b events -v brief -T 1 -e 'com[.]samsung[.]android[.]mhshome/[.]MainActivity' wm_resume_activity:I wm_new_intent:I wm_create_activity:I '*:S'
                        """.trimIndent()).start() }.getOrNull() ?: break
                    watcher = process
                    try {
                        ensureActive()
                        process.inputStream.bufferedReader().use { lines ->
                            if (lines.readLine() != "ready") return@launch
                            withContext(Dispatchers.Main) { listening = true }
                            checkStock(app)
                            while (isActive) {
                                val line = lines.readLine() ?: break
                                if ("$STOCK/.MainActivity" in line) {
                                    delay(350)
                                    ensureActive()
                                    checkStock(app)
                                }
                            }
                        }
                    } catch (_: java.io.IOException) {
                        return@launch
                    } finally {
                        process.destroyForcibly()
                        if (watcher === process) {
                            watcher = null
                            listening = false
                        }
                    }
                    if (SystemClock.elapsedRealtime() - start < 290000L) break
                }
            }
        }
    }

    private fun checkStock(app: Context) {
        if (!enabled || !app.isRouterHome()) return
        val command = """
            current() { dumpsys activity activities | grep -m1 'mResumedActivity' | grep -Fq '$STOCK/.MainActivity '; }
            current && echo '$STOCK/.MainActivity'
        """.trimIndent()
        val child = ProcessBuilder("/system/bin/su", "-c", command).start()
        val active = try {
            if (!child.waitFor(4,TimeUnit.SECONDS)) return
            child.inputStream.bufferedReader().use { it.readLine() } ?: return
        } finally { child.destroyForcibly() }
        if (!shouldReturn(enabled && app.isRouterHome(), active, app.getSystemService(PowerManager::class.java).isInteractive)) return
        val launch = """
            dumpsys activity activities | grep -m1 'mResumedActivity' | grep -Fq '$STOCK/.MainActivity ' || exit 0
            cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep -Fxq '$ROUTER/.RouterHome' || exit 0
            am start --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME -n '$ROUTER/.RouterHome' >/dev/null
        """.trimIndent()
        if (enabled) ProcessBuilder("/system/bin/su","-c",launch).start().apply {
            if (!waitFor(5,TimeUnit.SECONDS)) destroyForcibly()
        }
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences("ui", 0).edit { putBoolean("guard", value) }
        sync(context)
    }
}

@Composable
internal fun LauncherDialog(close: () -> Unit) {
    val context = LocalContext.current
    val home = context.isRouterHome()
    RouterToolDialog("Màn hình chính", close) {
        Label(if (home) "Smart Router đang là HOME" else "Chưa đặt làm HOME", 16, accent, true)
        if (home) {
            Text("Tự trở về Smart Router khi hệ thống gọi màn hình chính Samsung. Cần root. Các ứng dụng khác vẫn mở bình thường.")
            Switch(checked = LauncherGuard.enabled, onCheckedChange = { LauncherGuard.set(context, it) })
            Text(when {
                !LauncherGuard.enabled -> "Đã tắt tự trở về."
                LauncherGuard.listening -> "Đang theo dõi màn hình chính Samsung."
                else -> "Chưa kết nối. Kiểm tra quyền root."
            }, color = muted)
        }
        HorizontalDivider()
        Text("Mở giao diện gốc sẽ tắt tự trở về. Để bật lại, mở Smart Router → Ứng dụng → Màn hình chính.")
        OutlinedButton(onClick = {
            LauncherGuard.set(context, false)
            close()
            context.samsung()
        }) { Text("Mở Samsung thủ công") }
    }
}
