package com.storevani.smartrouter.scr01

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A carrier civil-date window. End is exclusive. Resolve timestamps in the plan's time zone first. */
internal data class SimBillingWindow(val start: LocalDate, val endExclusive: LocalDate) {
    init { require(start < endExclusive) }
}

internal sealed interface SimBillingCycle {
    fun windowAt(day: LocalDate): SimBillingWindow?

    data class Monthly(val startDay: Int) : SimBillingCycle {
        init { require(startDay in 1..31) }

        override fun windowAt(day: LocalDate): SimBillingWindow {
            val month = YearMonth.from(day)
            val startMonth = if (day < boundary(month)) month.minusMonths(1) else month
            return SimBillingWindow(boundary(startMonth), boundary(startMonth.plusMonths(1)))
        }

        private fun boundary(month: YearMonth) = month.atDay(minOf(startDay, month.lengthOfMonth()))
    }

    data class Every30Days(val firstStart: LocalDate) : SimBillingCycle {
        override fun windowAt(day: LocalDate): SimBillingWindow? {
            if (day < firstStart) return null
            val elapsedDays = ChronoUnit.DAYS.between(firstStart, day)
            val start = firstStart.plusDays(elapsedDays / 30 * 30)
            return SimBillingWindow(start, start.plusDays(30))
        }
    }
}

internal data class SimDataPlan(
    val cycle: SimBillingCycle,
    val limitBytes: Long = 500_000_000_000L, // 500 GB in decimal units
) {
    init { require(limitBytes > 0) }
}

/** A complete or explicitly reconciled total for this cycle, not a raw device counter. */
internal data class SimCycleUsage(val window: SimBillingWindow, val usedBytes: Long) {
    init { require(usedBytes >= 0) }
}

internal enum class SimQuotaLevel(val percent: Int) {
    HALF(50), HIGH(80), NEAR_LIMIT(90), LIMIT_REACHED(100),
}

internal data class SimQuotaStatus(
    val window: SimBillingWindow,
    val limitBytes: Long,
    val usedBytes: Long?,
    val remainingBytes: Long?,
    val quotaLevel: SimQuotaLevel?,
)

/** The caller must supply a verified total for the same SIM profile; this rejects wrong periods. */
internal fun SimDataPlan.quotaOn(day: LocalDate, usage: SimCycleUsage? = null): SimQuotaStatus? {
    val window = cycle.windowAt(day) ?: return null
    val used = usage?.takeIf { it.window == window }?.usedBytes
    val remaining = used?.let { (limitBytes - it).coerceAtLeast(0L) }
    val level = used?.let { value ->
        SimQuotaLevel.entries.lastOrNull { value >= thresholdBytes(limitBytes, it.percent) }
    }
    return SimQuotaStatus(window, limitBytes, used, remaining, level)
}

/** Ceil(limit * percent / 100) without floating point or overflowing a Long. */
private fun thresholdBytes(limit: Long, percent: Int): Long =
    (limit / 100) * percent + ((limit % 100) * percent + 99) / 100
