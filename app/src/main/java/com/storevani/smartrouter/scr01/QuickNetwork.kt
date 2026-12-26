package com.storevani.smartrouter.scr01

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal enum class QuickNetwork { HOTSPOT, MOBILE }

internal data class QuickNetworkStatus(
    val hotspot: Boolean? = null,
    val mobile: Boolean? = null,
    val clients: Int? = null,
) {
    fun enabled(kind: QuickNetwork) = if (kind == QuickNetwork.HOTSPOT) hotspot else mobile
}

internal data class QuickNetworkNotice(
    val kind: QuickNetwork,
    val message: String,
    val needsHotspotOffConfirmation: Boolean = false,
)

internal fun parseQuickStatus(reply: String?): QuickNetworkStatus {
    val fields = reply?.split('|') ?: return QuickNetworkStatus()
    if (fields.size != 4 || fields[0] != "SCR" || fields[1] != "QUICK_STATE")
        return QuickNetworkStatus()
    fun flag(value: String) = when (value) { "ON" -> true; "OFF" -> false; else -> null }
    return QuickNetworkStatus(hotspot = flag(fields[2]), mobile = flag(fields[3]))
}

internal fun quickCommand(kind: QuickNetwork, enabled: Boolean) = when (kind) {
    QuickNetwork.HOTSPOT -> if (enabled) "QUICK_WIFI_ON" else "QUICK_WIFI_OFF"
    QuickNetwork.MOBILE -> if (enabled) "QUICK_DATA_ON" else "QUICK_DATA_OFF"
}

internal fun quickCanChange(locked: Boolean, current: Boolean?, target: Boolean) =
    !locked && current != null && current != target

internal fun quickNeedsHotspotConfirmation(clients: Int?) = clients != 0

// Only fixed request tokens; same installation-scoped bridge as detail screens.
internal fun quickReply(context: Context, request: String, timeoutSeconds: Long): String? = runCatching {
    val process = bridge(context, request)
    try {
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS) || process.exitValue() != 0) null
        else process.inputStream.bufferedReader().useLines { lines -> lines.firstOrNull { it.startsWith("SCR|") } }
    } finally { process.destroyForcibly() }
}.getOrNull()

internal data class QuickObservation(
    val status: QuickNetworkStatus = QuickNetworkStatus(),
    val radio: RadioStatus? = null,
)

internal fun quickObserve(state: QuickNetworkStatus, readRadio: () -> RadioStatus?): QuickObservation {
    val radio = if (state.hotspot == true) readRadio() else null
    return QuickObservation(state.copy(clients = radio?.count), radio)
}

private data class QuickSample(val observation: QuickObservation, val at: Long) {
    val status get() = observation.status
}

private fun quickSample(context: Context): QuickSample {
    val at = SystemClock.elapsedRealtime()
    val state = parseQuickStatus(quickReply(context, "QUICK_READ", 8))
    return QuickSample(quickObserve(state) { radioStatus() }, at)
}

// Both entry points run on Main; mutation outlives navigation so readback is not lost.
internal object QuickNetworkSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshToken = 0L
    private var sampledAt = 0L
    private val refreshLock = Mutex()
    private var observation by mutableStateOf(QuickObservation())
    val status get() = observation.status
    val radio get() = observation.radio
    var pending by mutableStateOf<QuickNetwork?>(null)
        private set
    var notice by mutableStateOf<QuickNetworkNotice?>(null)
        private set

    val locked get() = networkMutationBusy
    val freshHotspotClients get() =
        status.clients.takeIf { status.hotspot == true && SystemClock.elapsedRealtime() - sampledAt <= 10_000L }

    fun clearNotice() { notice = null }

    fun invalidateAfterLegacyChange() {
        ++refreshToken
        sampledAt = 0L
        observation = QuickObservation()
    }

    private fun update(sample: QuickSample) {
        sampledAt = sample.at
        observation = sample.observation
    }

    suspend fun refresh(context: Context) = refreshLock.withLock<Unit> {
        if (pending != null || ApChange.busy) return@withLock
        val token = ++refreshToken
        val sample = withContext(Dispatchers.IO) { quickSample(context.applicationContext) }
        if (pending == null && !ApChange.busy && token == refreshToken) {
            update(sample)
            keepBand(context.applicationContext)
        }
    }

    /** Runs once root is available after a boot, also with the screen off. The hotspot may still be starting. */
    fun settleBand(context: Context) {
        val app = context.applicationContext
        val channel = BandPin.channel(app)
        if (channel == 0) return
        scope.launch {
            repeat(8) {
                refresh(app)
                if (bandRested && radio?.channel == channel) return@launch
                delay(15_000)
            }
        }
    }

    private var bandRested = false
    private var bandFailures = 0
    private var bandTriedAt = -60_000L

    /** Returns the hotspot to the chosen 5 GHz channel after a reboot or a restart from outside this app. */
    private fun keepBand(app: Context) {
        if (locked || status.hotspot != true) return
        val channel = BandPin.channel(app)
        val step = bandStep(channel, radio, bandRested, bandFailures, SystemClock.elapsedRealtime() - bandTriedAt)
        if (step == BandStep.NONE) return
        pending = QuickNetwork.HOTSPOT
        ++refreshToken
        scope.launch {
            try {
                val (ok, actual) = withContext(Dispatchers.IO) {
                    val request = if (step == BandStep.FIVE) "BAND_FIVE|$channel" else "BAND_REST"
                    (quickReply(app, request, 60) == "SCR|QUICK_OK") to quickSample(app)
                }
                update(actual)
                bandRested = ok
                if (step == BandStep.FIVE) {
                    bandTriedAt = SystemClock.elapsedRealtime()
                    val moved = ok && radio?.channel == channel
                    bandFailures = if (moved) 0 else bandFailures + 1
                    HealthLog.event(if (moved) "Điểm phát đã về 5 GHz kênh $channel" else "Chưa đưa được điểm phát về 5 GHz kênh $channel")
                } else if (!ok) bandRested = true
            } finally { pending = null }
        }
    }

    fun change(context: Context, kind: QuickNetwork, enabled: Boolean, confirmedHotspotOff: Boolean = false) {
        if (!quickCanChange(locked, status.enabled(kind), enabled)) return
        val app = context.applicationContext
        if (kind == QuickNetwork.MOBILE && !enabled && Recovery.enabled) Recovery.set(app,false,null)
        pending = kind
        ++refreshToken
        notice = null
        scope.launch {
            try {
                // Clients may join between drawing the tile and tapping an off switch.
                if (kind == QuickNetwork.HOTSPOT && !enabled && !confirmedHotspotOff) {
                    val before = withContext(Dispatchers.IO) { quickSample(app) }
                    update(before)
                    when (before.status.hotspot) {
                        false -> return@launch
                        null -> {
                            notice = QuickNetworkNotice(kind, "Chưa đọc được trạng thái điểm phát.")
                            return@launch
                        }
                        true -> if (quickNeedsHotspotConfirmation(before.status.clients)) {
                            notice = QuickNetworkNotice(kind, "", needsHotspotOffConfirmation = true)
                            return@launch
                        }
                    }
                }
                val (acknowledged, actual) = withContext(Dispatchers.IO) {
                    val request = startOn(quickCommand(kind, enabled), BandPin.channel(app))
                    val ok = quickReply(app, request, 60) == "SCR|QUICK_OK"
                    ok to quickSample(app)
                }
                update(actual)
                if (!acknowledged || actual.status.enabled(kind) != enabled) {
                    val name = if (kind == QuickNetwork.HOTSPOT) "điểm phát" else "dữ liệu SIM"
                    notice = QuickNetworkNotice(kind, "Chưa xác nhận đổi được trạng thái $name. Hãy kiểm tra lại.")
                }
            } finally { pending = null }
        }
    }
}
