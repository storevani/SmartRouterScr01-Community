package com.storevani.smartrouter.scr01

import kotlin.math.abs
import kotlin.math.roundToInt

// A placement aid, not a speed prediction. Never combine a stale NR sample with LTE.
data class SignalPoint(val band:String, val rsrp:Int, val sinr:Int?) {
    val score:Int get() {
        val power = ((rsrp + 120) * 2).coerceIn(0,100)
        if (sinr == null) return power
        val clarity = ((sinr + 5) * 100 / 30.0).coerceIn(0.0,100.0)
        return (power*.65 + clarity*.35).roundToInt()
    }
}

internal fun signalPoint(serving:ServingRadio?, lte:Int?, nr:Int?, sinr:Int?): SignalPoint? {
    if (serving == null) return null
    val nrActive = serving.connected && nr != null && nr in -156..-31
    if (nrActive) return SignalPoint("5G" + (serving.nrBand?.let { " n$it" } ?: ""),
        requireNotNull(nr), sinr?.takeIf { it in -23..40 })
    if (!serving.label.startsWith("4G") || lte == null || lte !in -140..-44) return null
    return SignalPoint("4G" + (serving.lteBand?.let { " B$it" } ?: ""),lte,null)
}

internal data class SignalNote(val text:String, val hint:String, val weak:Boolean)

/** One line for the overview, about the network that carries the data: 5G while connected, otherwise 4G. */
internal fun signalNote(point:SignalPoint?):SignalNote {
    if (point == null) return SignalNote("Chưa đọc được chất lượng sóng","Tìm sóng",false)
    val grade = quality(point.rsrp,point.sinr)
    val weak = grade == "kém"
    return SignalNote("${point.band} $grade · ${point.rsrp} dBm".replace('-','−'),
        if (weak) "Nên đổi chỗ" else "Tìm sóng",weak)
}

internal data class Placement(val name:String, val band:String, val score:Int, val rsrp:Int)
internal fun placement(name:String, points:List<SignalPoint?>):Placement? {
    val last = points.takeLast(3).filterNotNull()
    if (last.size != 3 || last.distinctBy { it.band to (it.sinr != null) }.size != 1) return null
    val safe = name.filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }.trim().take(24)
    if (safe.isBlank()) return null
    return Placement(safe,last.last().band,last.map { it.score }.sorted()[1],
        last.map { it.rsrp }.sorted()[1])
}

internal data class ProbeStats(val sent:Int, val lost:Int, val median:Double?, val jitter:Double?, val p95:Double?)
internal fun analyzeProbe(samples:List<Double?>): ProbeStats {
    val received = samples.filterNotNull().sorted()
    val n = received.size
    val changes = samples.zipWithNext().mapNotNull { (a,b) -> if (a==null || b==null) null else abs(b-a) }
    return ProbeStats(samples.size,samples.size-n,
        if (n==0) null else (received[n/2]+received[(n-1)/2])/2,
        changes.takeIf { it.isNotEmpty() }?.average(),
        received.getOrNull((n*95+99)/100-1))
}

internal data class LinkSummary(val observed:Long,val online:Long,val interruptions:Int,val longest:Long)
internal class LinkTimeline {
    private data class Change(val at:Long,val state:Link)
    private val changes = ArrayDeque<Change>()
    private val day = 86_400_000L
    fun add(at:Long,state:Link) {
        if (changes.lastOrNull()?.state != state) changes.addLast(Change(at,state))
        while (changes.size>2048 || (changes.size>1 && changes[1].at<=at-day)) changes.removeFirst()
    }
    fun summarize(now:Long):LinkSummary {
        var observed=0L
        var online=0L
        var interruptions=0
        var longest=0L
        var down=0L
        var last=Link.UNKNOWN
        for ((index,change) in changes.withIndex()) {
            val end=changes.getOrNull(index+1)?.at ?: now
            if (end<=now-day) { last=change.state; continue }
            val duration=(end-maxOf(change.at,now-day)).coerceAtLeast(0L)
            if(change.state!=Link.UNKNOWN) observed+=duration
            when(change.state) {
                Link.ONLINE -> { online+=duration; down=0 }
                Link.UNKNOWN -> down=0
                else -> {
                    if(last==Link.ONLINE && change.at>=now-day) interruptions++
                    down+=duration
                    longest=maxOf(longest,down)
                }
            }
            last=change.state
        }
        return LinkSummary(observed,online,interruptions,longest)
    }
}

internal enum class LogGroup(val label:String) { NETWORK("Mạng"), RADIO("Sóng"), DEVICE("Hệ thống") }
internal data class RouterEvent(val at:Long, val group:LogGroup, val message:String)
internal fun appendEvent(log:List<RouterEvent>,event:RouterEvent):List<RouterEvent> {
    val last=log.firstOrNull()
    if(last!=null && last.group==event.group && last.message==event.message && event.at-last.at in 0..4999) return log
    // Radio changes are frequent. Keep them from pushing out network and device events.
    var radio=0
    return (listOf(event)+log).filter { it.group!=LogGroup.RADIO || ++radio<=RADIO_EVENTS }.take(150)
}
internal const val RADIO_EVENTS=40

// Report a band only after it holds for a minute, so 4G/5G flapping is not logged.
// A long gap between samples (screen off) is not evidence that the band held.
internal class StableBand(private val holdMs:Long=60_000, private val gapMs:Long=45_000) {
    private var reported:String?=null
    private var candidate:String?=null
    private var since=0L
    private var last=0L
    fun sample(band:String, now:Long):String? {
        if(band!=candidate || now-last>gapMs) { candidate=band; since=now }
        last=now
        if(band==reported || now-since<holdMs) return null
        reported=band
        return band
    }
}

internal fun signalDelay(elapsedMs: Long) = (10_000L - elapsedMs).coerceAtLeast(0L)
