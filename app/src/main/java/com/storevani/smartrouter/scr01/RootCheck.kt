package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal enum class RootState { WAITING, READY, MISSING, DENIED }

/** SCRoot usually needs one to two minutes after boot. Past five minutes it does not retry until the next boot. */
internal fun rootState(granted: Boolean, installed: Boolean, uptimeSeconds: Long) = when {
    granted -> RootState.READY
    installed -> RootState.DENIED
    uptimeSeconds < 300 -> RootState.WAITING
    else -> RootState.MISSING
}

internal fun rootReason(state: RootState): String? = when (state) {
    RootState.READY -> null
    RootState.WAITING -> "SCRoot đang cấp root, thường mất 1–2 phút sau khi bật máy."
    RootState.MISSING -> "SCRoot chưa cấp được root lần này. Khởi động lại máy để thử lại."
    RootState.DENIED -> "Smart Router chưa có quyền root. Mở KernelSU Next → Superuser để cho phép."
}

internal object RootCheck {
    var state by mutableStateOf("Chờ kiểm tra")
        private set
    var status by mutableStateOf(RootState.WAITING)
        private set
    val granted get() = status == RootState.READY
    var checking by mutableStateOf(false)
        private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    private fun installed() = File("/system/bin/su").canExecute()

    private fun probe() = runCatching {
        val p=ProcessBuilder("/system/bin/su","-c","id -u").start()
        try { p.waitFor(5,TimeUnit.SECONDS) && p.exitValue()==0 &&
            p.inputStream.bufferedReader().use { it.readLine()=="0" } }
        finally { p.destroyForcibly() }
    }.getOrDefault(false)

    fun start(context: Context, manual: Boolean = false) {
        if (checking || (started && !manual)) return
        checking = true
        started = true
        val app = context.applicationContext
        scope.launch {
            try {
                val boot = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1)
                val prefs = app.getSharedPreferences("root_check",0)
                val previous = prefs.getInt("boot",-1)
                val first = if (previous == boot && boot >= 0) prefs.getLong("first",-1) else -1
                while (true) {
                    val present = withContext(Dispatchers.IO) { installed() }
                    val ok = present && withContext(Dispatchers.IO) { probe() }
                    val uptime = SystemClock.elapsedRealtime()/1000
                    val next = rootState(ok,present,uptime)
                    val changed = next != status || state == "Chờ kiểm tra"
                    status = next
                    state = if (ok) "Ứng dụng có root · ghi nhận lần đầu sau ${if(first>=0) first else uptime} giây"
                        else "Chưa xác nhận quyền root của ứng dụng"
                    if (boot >= 0) prefs.edit().putInt("boot",boot)
                        .putLong("first",if(first >= 0) first else if(ok) uptime else -1)
                        .putBoolean("granted",ok).apply()
                    if (changed) HealthLog.event(state)
                    if (ok) {
                        LauncherGuard.sync(app)
                        Guard.refresh(app)
                        QuickNetworkSession.settleBand(app)
                        return@launch
                    }
                    if (manual || uptime >= 300) return@launch
                    // A denied request asks su again, a missing file is free to poll.
                    delay(if (present) 30_000 else 5_000)
                }
            } finally { checking=false }
        }
    }
}
