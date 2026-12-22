package com.storevani.smartrouter.scr01

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class UsageLedgerTest {
    private val today=LocalDate.of(2026,12,21)
    private val last=UsagePoint(today,3,1000,300,400)
    private val plan=SimDataPlan(SimBillingCycle.Monthly(20),100*GB)
    @Test fun mobileDeltasDoNotChargePriorBootOrMissingObservations() {
        assertEquals(UsageDelta(100,30,false),usageDelta(last,last.copy(uptime=2000,rx=400,tx=430)))
        assertNull(usageDelta(last,last.copy(tx=-1)))
        listOf(null, last.copy(boot=2), last.copy(rx=320), last.copy(date=today.minusDays(1)),
            last.copy(uptime=5000)).forEach { assertEquals(UsageDelta(0,0,true),usageDelta(it,last)) }
    }
    @Test fun completeCycleRejectsOutsideDatesAndTriggersThreshold() {
        val days=listOf(DayUsage(today.minusDays(2),100*GB,0,false),
            DayUsage(today.minusDays(1),30*GB,0,false),DayUsage(today,40*GB,10*GB,false))
        val report=usageReport(today,plan,days,null)
        assertEquals(80*GB,report.count)
        assertEquals(80,report.level)
        assertFalse(report.estimated)
        assertEquals(today,report.days.first().date)
    }
    @Test fun correctionsStartAtCalibrationAndNeverProduceNegativeData() {
        val days=listOf(DayUsage(today,3*GB,0,true))
        assertTrue(usageReport(today,plan,days,null).estimated)
        val manual=usageReport(today,plan,days,47*GB,today)
        assertFalse(manual.estimated)
        assertEquals(50,manual.level)
        assertEquals(0L,usageReport(today,plan,days,-5*GB,today).count)
        assertEquals(12345000000L,usageCorrection("12,345"))
        assertNull(usageCorrection("0.0001"))
        assertNull(usageCorrection("-1"))
    }
    @Test fun displayProfilesKeepLauncherAndQuotaSettings() {
        val old=RouterSettings(theme=2,guard=false,wide=true,target=500)
        DisplayProfile.entries.forEach { profile ->
            val new=profile.applyTo(old)
            assertEquals(old,new.copy(level=old.level,awake=old.awake,eco=old.eco))
        }
    }
}
