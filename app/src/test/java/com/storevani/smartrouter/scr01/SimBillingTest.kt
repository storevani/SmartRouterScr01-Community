package com.storevani.smartrouter.scr01

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SimBillingTest {
    private fun date(iso: String) = LocalDate.parse(iso)
    private fun window(start: String, end: String) = SimBillingWindow(date(start), date(end))

    @Test fun monthlyClampRetainsOriginalDayNextMonth() {
        for (startDay in 29..31) {
            val cycle = SimBillingCycle.Monthly(startDay)
            assertEquals(window("2025-01-$startDay", "2025-02-28"), cycle.windowAt(date("2025-02-27")))
            assertEquals(window("2025-02-28", "2025-03-$startDay"), cycle.windowAt(date("2025-02-28")))
            assertEquals(window("2025-03-$startDay", "2025-04-${minOf(startDay, 30)}"), cycle.windowAt(date("2025-03-$startDay")))
        }
    }

    @Test fun monthlyLeapAndYearBoundary() {
        val cycle = SimBillingCycle.Monthly(31)
        assertEquals(window("2024-02-29", "2024-03-31"), cycle.windowAt(date("2024-02-29")))
        assertEquals(window("2024-11-30", "2024-12-31"), cycle.windowAt(date("2024-12-30")))
        assertEquals(window("2024-12-31", "2025-01-31"), cycle.windowAt(date("2025-01-01")))
        assertEquals(window("2025-01-01", "2025-02-01"), SimBillingCycle.Monthly(1).windowAt(date("2025-01-31")))
    }

    @Test fun rollingIsThirtyCivilDaysAndDoesNotInventACycleBeforeActivation() {
        val plan = SimDataPlan(SimBillingCycle.Every30Days(date("2024-01-31")))
        assertNull(plan.quotaOn(date("2024-01-30")))
        assertEquals(window("2024-01-31", "2024-03-01"), plan.quotaOn(date("2024-02-29"))?.window)
        assertEquals(window("2024-03-01", "2024-03-31"), plan.quotaOn(date("2024-03-01"))?.window)
        assertEquals(window("2024-03-31", "2024-04-30"), plan.quotaOn(date("2024-04-29"))?.window)
    }

    @Test fun missingAndAnotherCycleAreUnknownButConfirmedZeroIsNot() {
        val plan = SimDataPlan(SimBillingCycle.Monthly(31))
        val boundary = date("2025-02-28")
        val old = SimCycleUsage(window("2025-01-31", "2025-02-28"), 500_000_000_000L)
        val noReading = requireNotNull(plan.quotaOn(boundary))
        assertNull(noReading.usedBytes)
        assertNull(noReading.remainingBytes)
        assertNull(noReading.quotaLevel)
        assertEquals(noReading, plan.quotaOn(boundary, old))
        val zero = requireNotNull(plan.quotaOn(boundary, SimCycleUsage(noReading.window, 0)))
        assertEquals(0L, zero.usedBytes)
        assertEquals(500_000_000_000L, zero.remainingBytes)
        assertNull(zero.quotaLevel)
    }

    @Test fun decimal500GBThresholdsEvaluateExactlyAtBoundaries() {
        val plan = SimDataPlan(SimBillingCycle.Monthly(1))
        val w = window("2025-01-01", "2025-02-01")
        fun status(bytes: Long) = requireNotNull(plan.quotaOn(w.start, SimCycleUsage(w, bytes)))
        assertNull(status(249_999_999_999L).quotaLevel)
        assertEquals(SimQuotaLevel.HALF, status(250_000_000_000L).quotaLevel)
        assertEquals(SimQuotaLevel.HALF, status(399_999_999_999L).quotaLevel)
        assertEquals(SimQuotaLevel.HIGH, status(400_000_000_000L).quotaLevel)
        assertEquals(SimQuotaLevel.HIGH, status(449_999_999_999L).quotaLevel)
        assertEquals(SimQuotaLevel.NEAR_LIMIT, status(450_000_000_000L).quotaLevel)
        assertEquals(SimQuotaLevel.NEAR_LIMIT, status(499_999_999_999L).quotaLevel)
        assertEquals(SimQuotaLevel.LIMIT_REACHED, status(500_000_000_000L).quotaLevel)
        assertEquals(499_000_000_000L, status(1_000_000_000L).remainingBytes)
        assertEquals(0L, status(550_000_000_000L).remainingBytes)
        assertEquals(550_000_000_000L, status(550_000_000_000L).usedBytes)
    }

    @Test fun fractionalByteThresholdsRoundUpWithoutOverflow() {
        val cycle = SimBillingCycle.Monthly(1)
        val w = window("2025-01-01", "2025-02-01")
        val small = SimDataPlan(cycle, 11)
        assertNull(small.quotaOn(w.start, SimCycleUsage(w, 5))?.quotaLevel)
        assertEquals(SimQuotaLevel.HALF, small.quotaOn(w.start, SimCycleUsage(w, 6))?.quotaLevel)
        val large = SimDataPlan(cycle, Long.MAX_VALUE)
        val atLimit = requireNotNull(large.quotaOn(w.start, SimCycleUsage(w, Long.MAX_VALUE)))
        assertEquals(SimQuotaLevel.LIMIT_REACHED, atLimit.quotaLevel)
        assertEquals(0L, atLimit.remainingBytes)
        val half = Long.MAX_VALUE / 2 + 1
        assertNull(large.quotaOn(w.start, SimCycleUsage(w, half - 1))?.quotaLevel)
        assertEquals(SimQuotaLevel.HALF, large.quotaOn(w.start, SimCycleUsage(w, half))?.quotaLevel)
    }

    @Test fun rejectsInvalidDomainInputs() {
        val w = window("2025-01-01", "2025-02-01")
        assertThrows(IllegalArgumentException::class.java) { SimBillingCycle.Monthly(0) }
        assertThrows(IllegalArgumentException::class.java) { SimBillingCycle.Monthly(32) }
        assertThrows(IllegalArgumentException::class.java) { SimBillingWindow(w.start, w.start) }
        assertThrows(IllegalArgumentException::class.java) { SimDataPlan(SimBillingCycle.Monthly(1), 0) }
        assertThrows(IllegalArgumentException::class.java) { SimCycleUsage(w, -1) }
    }
}
