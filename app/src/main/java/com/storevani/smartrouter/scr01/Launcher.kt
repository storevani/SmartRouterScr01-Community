package com.storevani.smartrouter.scr01

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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

// SCRoot opens MHSHome at boot and undoes its Root menu if another HOME takes over meanwhile.
// The brackets keep pgrep from matching the shell that carries this pattern.
internal const val SCROOT_BOOT = "scr01_scroot_menu/boot-completed[.]sh"
internal const val SCROOT_BUSY = "busy"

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
    @Volatile private var gateProcess: Process? = null
    private var job: Job? = null
    var enabled by mutableStateOf(false)
        private set
    var listening by mutableStateOf(false)
        private set
    /** True while HomeGate refuses SystemUI's own MHSHome start, so nothing flashes on HOME. */
    var gated by mutableStateOf(false)
        private set

    fun sync(context: Context) {
        val app = context.applicationContext
        enabled = app.isRouterHome() && app.getSharedPreferences("ui", 0).getBoolean("guard", true)
        if (!enabled) {
            job?.cancel()
            watcher?.destroyForcibly()
            gateProcess?.let { runCatching { it.outputStream.close() }; it.destroyForcibly() }
            job = null
            listening = false
            gated = false
        } else if (job?.isActive != true) {
            job = scope.launch {
                // The gate stops the flash on HOME. The loop below still returns from MHSHome when
                // something else opens it, such as SCRoot at boot, and works alone if the gate fails.
                launch {
                    while (isActive) {
                        if (RootCheck.granted) gate(app)
                        delay(5000)
                    }
                }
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

    /** Runs while the gate process lives. SCRoot must have finished with MHSHome first. */
    private suspend fun gate(app: Context) {
        while (scrootBusy()) delay(3000)
        val path = app.applicationInfo.sourceDir
        if (!path.matches(Regex("/data/app/[a-zA-Z0-9_./=~+-]+/base[.]apk"))) return
        val process = runCatching { ProcessBuilder("/system/bin/su", "-c",
            "export CLASSPATH='$path'; exec /system/bin/app_process /system/bin $ROUTER.HomeGate").start() }.getOrNull() ?: return
        gateProcess = process
        try {
            if (!enabled) return
            process.inputStream.bufferedReader().use { lines ->
                while (currentCoroutineContext().isActive) {
                    if ((lines.readLine() ?: break) == "SCR|GATE") withContext(Dispatchers.Main) { gated = enabled }
                }
            }
        } catch (_: java.io.IOException) {
            // Closed by sync() or by the process itself.
        } finally {
            // Closing its input is what ends the root process and gives the controller back.
            runCatching { process.outputStream.close() }
            process.destroyForcibly()
            if (gateProcess === process) {
                gateProcess = null
                gated = false
            }
        }
    }

    private fun scrootBusy(): Boolean = runCatching {
        val child = ProcessBuilder("/system/bin/su", "-c", "pgrep -f '$SCROOT_BOOT' >/dev/null").start()
        try { child.waitFor(4,TimeUnit.SECONDS) && child.exitValue() == 0 } finally { child.destroyForcibly() }
    }.getOrDefault(false)

    private suspend fun checkStock(app: Context) {
        repeat(60) {
            if (!checkStockOnce(app)) return
            delay(2000)
        }
    }

    /** Returns true while SCRoot is still working and the check must be repeated. */
    private fun checkStockOnce(app: Context): Boolean {
        if (!enabled || !app.isRouterHome()) return false
        val command = """
            pgrep -f '$SCROOT_BOOT' >/dev/null && { echo $SCROOT_BUSY; exit 0; }
            current() { dumpsys activity activities | grep -m1 'mResumedActivity' | grep -Fq '$STOCK/.MainActivity '; }
            current && echo '$STOCK/.MainActivity'
        """.trimIndent()
        val child = ProcessBuilder("/system/bin/su", "-c", command).start()
        val active = try {
            if (!child.waitFor(4,TimeUnit.SECONDS)) return false
            child.inputStream.bufferedReader().use { it.readLine() } ?: return false
        } finally { child.destroyForcibly() }
        if (active == SCROOT_BUSY) return true
        if (!shouldReturn(enabled && app.isRouterHome(), active, app.getSystemService(PowerManager::class.java).isInteractive)) return false
        val launch = """
            dumpsys activity activities | grep -m1 'mResumedActivity' | grep -Fq '$STOCK/.MainActivity ' || exit 0
            cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep -Fxq '$ROUTER/.RouterHome' || exit 0
            am start --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME -n '$ROUTER/.RouterHome' >/dev/null
        """.trimIndent()
        if (enabled) ProcessBuilder("/system/bin/su","-c",launch).start().apply {
            if (!waitFor(5,TimeUnit.SECONDS)) destroyForcibly()
        }
        return false
    }

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences("ui", 0).edit { putBoolean("guard", value) }
        sync(context)
    }
}

/** Commands for the owner's explicit choice in the app. Samsung's launcher is never disabled. */
internal fun homeCommand(router: Boolean) = "cmd package set-home-activity --user 0 '" +
    (if (router) "$ROUTER/.RouterHome" else "$STOCK/.MainActivity") + "'"

/** Returns whether Android now resolves HOME to the requested launcher. Runs off the main thread. */
internal fun changeHome(context: Context, router: Boolean): Boolean {
    val app = context.applicationContext
    if (router) offerHome(app, true)
    runCatching {
        val process = ProcessBuilder("/system/bin/su", "-c", homeCommand(router)).start()
        try { process.waitFor(8, TimeUnit.SECONDS) } finally { process.destroyForcibly() }
    }
    repeat(10) {
        if (app.isRouterHome() == router) return true
        SystemClock.sleep(200)
    }
    return false
}

internal fun offerHome(context: Context, on: Boolean) = context.packageManager.setComponentEnabledSetting(
    ComponentName(context, "$ROUTER.RouterHome"),
    if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
    PackageManager.DONT_KILL_APP)

@Composable
internal fun LauncherDialog(close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var home by remember { mutableStateOf(context.isRouterHome()) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    fun change(router: Boolean) {
        busy = true
        note = ""
        scope.launch {
            try {
                val done = withContext(Dispatchers.IO) { changeHome(context, router) }
                home = context.isRouterHome()
                LauncherGuard.sync(context)
                if (!done) note = "Chưa đổi được bằng root. Hãy chọn trong cài đặt của Android."
            } finally { busy = false }
        }
    }
    RouterToolDialog("Màn hình chính", close) {
        Label(if (home) "Smart Router đang là HOME" else "Chưa đặt làm HOME", 16, accent, true)
        if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.error)
        if (home) {
            Text("Bấm HOME vào thẳng Smart Router, không qua màn hình Samsung. Cần root.")
            Switch(checked = LauncherGuard.enabled, onCheckedChange = { LauncherGuard.set(context, it) })
            Text(when {
                !LauncherGuard.enabled -> "Đang tắt. Nút HOME sẽ mở màn hình Samsung trước."
                LauncherGuard.gated -> "Đang chặn màn hình Samsung chen vào."
                LauncherGuard.listening -> "Đang tự trở về. Có thể thấy màn hình Samsung thoáng qua."
                else -> "Đang chờ root."
            }, color = muted)
            OutlinedButton(enabled = !busy, onClick = { change(false) }) { Text("Trả HOME về Samsung") }
        } else {
            Text("Đặt ngay tại đây, không cần dùng máy tính.")
            Button(enabled = !busy, onClick = { change(true) }) {
                Text(if (busy) "Đang đặt…" else "Đặt Smart Router làm mặc định")
            }
            TextButton(enabled = !busy, onClick = {
                offerHome(context, true)
                context.launchApp(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
            }) { Text("Chọn trong cài đặt Android") }
        }
        HorizontalDivider()
        Text("Mở giao diện gốc sẽ tắt phần chặn ở trên. Để bật lại, mở Smart Router → Ứng dụng → Màn hình chính.")
        OutlinedButton(onClick = {
            LauncherGuard.set(context, false)
            close()
            context.samsung()
        }) { Text("Mở Samsung thủ công") }
    }
}
