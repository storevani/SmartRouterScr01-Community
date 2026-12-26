package com.storevani.smartrouter.scr01

import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    private val lunar = Lunar(File("src/main/res/raw/lunar.txt").readText())
    @Test fun vietnameseDates(){
        assertEquals("1/1", lunar.label(LocalDate.parse("2026-02-17")))
        assertEquals("12/11", lunar.label(LocalDate.parse("2026-12-20")))
        assertEquals("1/6 nhuận", lunar.label(LocalDate.parse("2025-07-25")))
        assertEquals("1/6N", lunar.label(LocalDate.parse("2025-07-25"),true))
        assertEquals("—", lunar.label(LocalDate.parse("2100-01-01")))
    }
    @Test fun datesInSupportedRange(){
        var day=LocalDate.of(2000,1,1)
        while(day.year<=2099){
            val value=lunar.label(day).removeSuffix(" nhuận").split('/')
            assertTrue(value.first().toInt() in 1..30 && value.last().toInt() in 1..12)
            day=day.plusDays(1)
        }
    }
    @Test fun routingErrorsAreSanitized() {
        assertEquals(shareError("unknown"),shareError("sensitive value"))
        assertTrue(shareError("CLEANUP").contains("ADB"))
        assertTrue(shareError("VPN").contains("NetBird"))
        assertTrue(shareError("VPN").contains("Tailscale"))
    }

    @Test fun decimalMegabitsPerSecond() {
        assertEquals(8.0, throughput(1000000L, 1000000000L), 0.0001)
        assertEquals(134.217728, throughput(16L * MiB, 1000000000L), 0.0001)
        assertThrows(IllegalArgumentException::class.java) { throughput(1L, 0L) }
    }

    @Test fun medianLatencyAndSequentialJitter() {
        val result = timing(listOf(20.0, 30.0, 10.0, 25.0, 15.0))
        assertEquals(20.0, result.latency!!, 0.001)
        assertEquals(13.75, result.jitter!!, 0.001)
    }
}
