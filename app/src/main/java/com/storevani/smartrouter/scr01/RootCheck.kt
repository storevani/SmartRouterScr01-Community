package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal object RootCheck {
    var state by mutableStateOf("Chờ kiểm tra")
        private set
    var checking by mutableStateOf(false)
        private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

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
                for (at in listOf(0,60,180,300)) {
                    val now = SystemClock.elapsedRealtime()
                    if (at > 0) {
                        if (manual || now > 300000L || now >= at*1000L) continue
                        delay(at*1000L-now)
                    }
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            val p=ProcessBuilder("/system/bin/su","-c","id -u").start()
                            try { p.waitFor(5,TimeUnit.SECONDS) && p.exitValue()==0 &&
                                p.inputStream.bufferedReader().use { it.readLine()=="0" } }
                            finally { p.destroyForcibly() }
                        }.getOrDefault(false)
                    }
                    val uptime = SystemClock.elapsedRealtime()/1000
                    state = if (ok) "Ứng dụng có root · ghi nhận lần đầu sau ${if(first>=0) first else uptime} giây"
                        else "Chưa xác nhận quyền root của ứng dụng"
                    if (boot >= 0) prefs.edit().putInt("boot",boot)
                        .putLong("first",if(first >= 0) first else if(ok) uptime else -1)
                        .putBoolean("granted",ok).apply()
                    HealthLog.event(state)
                    if (ok) {
                        LauncherGuard.sync(app)
                        return@launch
                    }
                }
            } finally { checking=false }
        }
    }
}
