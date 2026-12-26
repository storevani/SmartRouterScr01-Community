package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal val chargeStops = listOf(0,70,80,90)
// Below 32 the packet may not reach its destination, and traceroute from a client stops working.
internal val ttlRange = 32..255
internal fun ttlInput(text: String): Int? = text.toIntOrNull()?.takeIf { it in ttlRange }

internal data class GuardConfig(val stop: Int = 0, val ttl: Int = 0) {
    init { require(stop in chargeStops && (ttl == 0 || ttl in ttlRange)) }
    val active get() = stop > 0 || ttl > 0
    fun line() = "$stop $ttl\n"
}

/** One line written by res/raw/guard.sh: uptime, level, draining, holding, interfaces with TTL, result. */
internal data class GuardState(val at: Long, val level: Int?, val drain: Boolean, val hold: Boolean,
                               val links: Int, val failure: String?) {
    // The script reports every 30 seconds. Two missed reports mean it stopped.
    fun fresh(uptime: Long) = uptime - at in -5L..75L
}

internal fun parseGuardState(line: String?): GuardState? {
    val parts = line?.trim()?.split(' ') ?: return null
    if (parts.size != 6) return null
    fun flag(value: String) = when (value) { "1" -> true; "0" -> false; else -> null }
    return GuardState(parts[0].toLongOrNull() ?: return null, parts[1].toIntOrNull(),
        flag(parts[2]) ?: return null, flag(parts[3]) ?: return null,
        parts[4].toIntOrNull() ?: return null, parts[5].takeIf { it != "ok" })
}

internal fun chargeText(config: GuardConfig, state: GuardState?): String = when {
    config.stop == 0 -> "Đang tắt. Pin sạc đầy như bình thường."
    state == null -> "Chưa chạy. Cần quyền root."
    state.drain -> "Đang xả từ ${state.level ?: "—"}% xuống ${config.stop}%. Máy tạm dùng pin dù cắm nguồn."
    state.hold -> "Đang giữ pin quanh ${config.stop}%. Hiện ${state.level ?: "—"}%."
    else -> "Sạc tới ${config.stop}% rồi dừng."
}

internal fun ttlText(config: GuardConfig, state: GuardState?): String = when {
    config.ttl == 0 -> "Đang tắt."
    state == null -> "Chưa chạy. Cần quyền root."
    state.failure != null -> "Không áp dụng được (${state.failure}). Thử tắt rồi bật lại."
    state.links == 0 -> "Đang chờ mạng di động."
    else -> "Đang đặt TTL ${config.ttl} cho mọi máy khách."
}

internal object Guard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startedAt = -60_000L
    var config by mutableStateOf(GuardConfig())
        private set
    var state by mutableStateOf<GuardState?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    private fun folder(context: Context) = File(context.noBackupFilesDir,"guard")

    fun attach(context: Context) {
        val prefs = context.getSharedPreferences("guard",0)
        config = GuardConfig(prefs.getInt("stop",0).takeIf { it in chargeStops } ?: 0,
            // 1.4.0 stored an on/off flag that meant 64.
            prefs.getInt("ttlValue",if (prefs.getBoolean("ttl",false)) 64 else 0).takeIf { it in ttlRange } ?: 0)
    }

    fun set(context: Context, value: GuardConfig) {
        if (busy) return
        val app = context.applicationContext
        app.getSharedPreferences("guard",0).edit().putInt("stop",value.stop).putInt("ttlValue",value.ttl).remove("ttl").apply()
        config = value
        launch(app)
    }

    /** Reads the last report and restarts the root script when it is gone, for example after a reboot. */
    suspend fun refresh(context: Context) {
        if (busy) return
        val app = context.applicationContext
        if (!config.active) return
        state = withContext(Dispatchers.IO) { read(app) }
        // The script outlives an app update, so an older copy may still be running.
        val stale = app.getSharedPreferences("guard",0).getLong("installed",0) != installed(app)
        if ((state == null || stale) && RootCheck.granted && SystemClock.elapsedRealtime() - startedAt > 60_000L) launch(app)
    }

    private fun installed(app: Context) = app.packageManager.getPackageInfo(app.packageName,0).lastUpdateTime

    private fun read(app: Context) = runCatching {
        parseGuardState(File(folder(app),"state").readText())?.takeIf { it.fresh(SystemClock.elapsedRealtime()/1000) }
    }.getOrNull()

    private fun launch(app: Context) {
        busy = true
        startedAt = SystemClock.elapsedRealtime()
        val wanted = config
        scope.launch {
            try {
                state = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = folder(app).apply { mkdirs() }
                        for ((id,name) in listOf(R.raw.guard to "guard.sh", R.raw.ttl_loader to "ttl_loader")) {
                            // Replace, never rewrite: the running script still reads its old file.
                            val part = File(dir,"$name.new")
                            app.resources.openRawResource(id).use { input -> part.outputStream().use { input.copyTo(it) } }
                            check(part.setExecutable(true) && part.renameTo(File(dir,name)))
                        }
                        File(dir,"conf").writeText(wanted.line())
                        // Created here so the app keeps ownership of the files root writes to.
                        for (name in listOf("state","pid")) File(dir,name).let { if (!it.exists()) it.createNewFile() }
                        File(dir,"state").writeText("")
                        val path = dir.absolutePath
                        require(path.matches(Regex("/data/[a-zA-Z0-9_./-]+")))
                        val p = ProcessBuilder("/system/bin/su","-c",
                            "setsid sh $path/guard.sh $path </dev/null >/dev/null 2>&1 &").start()
                        try { check(p.waitFor(8,TimeUnit.SECONDS)) } finally { p.destroyForcibly() }
                    }
                        .onSuccess { app.getSharedPreferences("guard",0).edit().putLong("installed",installed(app)).apply() }
                    var report: GuardState? = null
                    for (i in 0 until 12) {
                        delay(500)
                        report = read(app)
                        if (report != null) break
                    }
                    report
                }
                HealthLog.event(if (state == null) "Chưa khởi động được phần giữ pin và TTL"
                    else "Giữ pin ${if (wanted.stop == 0) "tắt" else "${wanted.stop}%"} · TTL ${if (wanted.ttl == 0) "tắt" else wanted.ttl}")
            } finally { busy = false }
        }
    }
}

@Composable
internal fun ChargeLimitCard() {
    val context = LocalContext.current
    val guard = Guard
    LaunchedEffect(Unit) { while (isActive) { guard.refresh(context); delay(5000) } }
    Label("Giới hạn sạc",16,bold=true)
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        for (level in chargeStops) FilterChip(selected=guard.config.stop==level,enabled=!guard.busy,
            onClick={ if (level != guard.config.stop) guard.set(context,guard.config.copy(stop=level)) },
            label={ Text(if (level == 0) "Tắt" else "$level%") })
    }
    Text(if (guard.busy) "Đang áp dụng…" else chargeText(guard.config,guard.state),color=accent)
    Text("Giữ pin quanh mức đã chọn khi cắm sạc cả ngày. Sạc lại khi giảm 5%. Luôn sạc nếu pin dưới 20%.",
        style=MaterialTheme.typography.bodySmall,color=muted)
}

@Composable
internal fun TtlDialog(close: () -> Unit) {
    val context = LocalContext.current
    val guard = Guard
    LaunchedEffect(Unit) { while (isActive) { guard.refresh(context); delay(5000) } }
    RouterToolDialog("TTL máy khách",close) {
        var text by remember { mutableStateOf((guard.config.ttl.takeIf { it > 0 } ?: 64).toString()) }
        val value = ttlInput(text)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Đổi TTL",Modifier.weight(1f))
            Switch(guard.config.ttl > 0,{ on -> guard.set(context,guard.config.copy(ttl=if (on) value ?: 64 else 0)) },
                enabled=!guard.busy && (guard.config.ttl > 0 || value != null),
                modifier=Modifier.semantics { contentDescription="Đổi TTL" })
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for (preset in listOf(64,65,128)) FilterChip(selected=value==preset,enabled=!guard.busy,
                onClick={ text=preset.toString() },label={ Text(preset.toString()) })
        }
        OutlinedTextField(text,{ if (it.length <= 3 && it.all(Char::isDigit)) text=it },label={ Text("TTL từ 32 đến 255") },
            singleLine=true,isError=value==null,modifier=Modifier.fillMaxWidth(),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        if (guard.config.ttl > 0 && value != guard.config.ttl) Button(enabled=!guard.busy && value != null,
            onClick={ value?.let { guard.set(context,guard.config.copy(ttl=it)) } }) { Text("Áp dụng TTL ${value ?: ""}") }
        Text(if (guard.busy) "Đang áp dụng…" else ttlText(guard.config,guard.state),color=accent)
        Text("Gói tin của máy khách ra mạng di động có TTL là số này, cả IPv4 và IPv6. Traceroute từ máy khách vẫn dùng được.",
            style=MaterialTheme.typography.bodySmall)
        Text("Một số gói cước cấm hoặc giới hạn chia sẻ mạng. Hãy xem điều khoản gói cước trước khi bật.",
            style=MaterialTheme.typography.bodySmall,color=muted)
    }
}
