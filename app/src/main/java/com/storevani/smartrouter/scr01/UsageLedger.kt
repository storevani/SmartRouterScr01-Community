package com.storevani.smartrouter.scr01

import java.time.LocalDate
import java.util.Locale

internal const val GB = 1_000_000_000L
internal fun gb(bytes:Long) = String.format(Locale.forLanguageTag("vi-VN"),"%.2f GB",bytes/1e9)
internal data class UsagePoint(val date: LocalDate,val boot: Int,val uptime: Long,val rx: Long,val tx: Long)
internal data class UsageDelta(val rx: Long, val tx: Long, val gap: Boolean)

// Sample only mobile counters. Don't assign an overnight or multi-day gap to the wrong cycle.
internal fun usageDelta(old: UsagePoint?, now: UsagePoint): UsageDelta? {
    if (now.rx < 0 || now.tx < 0) return null
    if (old == null || old.date != now.date || now.boot < 0 || now.boot != old.boot ||
        now.uptime < old.uptime || now.rx < old.rx || now.tx < old.tx)
        return UsageDelta(0,0,true)
    return UsageDelta(now.rx-old.rx,now.tx-old.tx,false)
}

internal data class DayUsage(val date: LocalDate, val rx: Long, val tx: Long, val gap:Boolean) {
    val total get() = rx+tx
}
internal data class UsageReport(
    val days: List<DayUsage>,
    val window: SimBillingWindow,
    val count: Long,
    val limit: Long,
    val level: Int?,
    val estimated: Boolean,
    val corrected: Boolean
)
internal fun usageReport(today:LocalDate,plan:SimDataPlan,days:List<DayUsage>,adjustment:Long?,
                         since: LocalDate? = null): UsageReport {
    val window = requireNotNull(plan.cycle.windowAt(today))
    val entries = days.filter { it.date >= window.start && it.date <= today }
    val amount = (entries.sumOf { it.total } + (adjustment ?: 0L)).coerceAtLeast(0L)
    val quota = plan.quotaOn(today,SimCycleUsage(window,amount))!!
    val start = since?.takeIf { adjustment != null && it in window.start..today } ?: window.start
    val incomplete = entries.count { it.date >= start } < today.toEpochDay()-start.toEpochDay()+1 ||
        entries.any { it.gap && it.date >= start && (adjustment == null || it.date != start) }
    return UsageReport(days.sortedByDescending { it.date },window,amount,plan.limitBytes,
        quota.quotaLevel?.percent,incomplete,adjustment!=null)
}

internal fun usageCorrection(text:String):Long? {
    if (!text.matches(Regex("[0-9]{1,5}([,.][0-9]{1,3})?"))) return null
    return text.replace(',','.').toBigDecimalOrNull()?.movePointRight(9)?.longValueExact()
}

internal enum class DisplayProfile(val title:String,val level:Int,val keepAwake:Boolean,val eco:Boolean) {
    HOME("Ở nhà", -1,true,false),
    TRAVEL("Di chuyển",45,false,false),
    BATTERY("Tiết kiệm pin",25,false,true);

    fun applyTo(settings:RouterSettings) = settings.copy(level=level,awake=keepAwake,eco=eco)
}
