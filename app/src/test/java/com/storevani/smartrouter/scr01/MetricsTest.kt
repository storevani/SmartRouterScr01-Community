package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class MetricsTest {
    @Test fun rateUsesElapsedTimeAndDecimalMegabits() {
        val rate = measure(Counters(50, 1, 1), Counters(2050, 250001, 500001))!!
        assertEquals(1f, rate.down, .0001f)
        assertEquals(2f, rate.up, .0001f)
    }
    @Test fun rejectsResetAndUnsupportedSamples() {
        val sample = Counters(50, 100, 100)
        assertNull(measure(sample, sample))
        assertNull(measure(sample, Counters(70, 99, 150)))
        assertNull(measure(Counters(1, -1, 1), sample))
    }

    @Test fun clientTrafficIsReadFromMobileInterfaces() {
        val root = java.nio.file.Files.createTempDirectory("net").toFile()
        try {
            for ((name,rx,tx) in listOf(Triple("rmnet0",3_000_000_000L,40L),Triple("rmnet1",5L,6L),Triple("swlan0",9L,9L),Triple("lo",1L,1L))) {
                val dir = java.io.File(root,"$name/statistics").apply { mkdirs() }
                java.io.File(dir,"rx_bytes").writeText("$rx\n")
                java.io.File(dir,"tx_bytes").writeText("$tx\n")
            }
            assertEquals(ByteTotals(3_000_000_005L,46L),MobileBytes.sum(root))
            assertNull(MobileBytes.sum(java.io.File(root,"missing")))
        } finally { root.deleteRecursively() }
    }

    @Test fun drainingToTheChargeLimitStillCountsAsPlugged() {
        val draining = GuardState(1,81,true,true,0,null)
        assertTrue(externalPower(0,draining))
        assertTrue(externalPower(2,null))
        assertFalse(externalPower(0,draining.copy(drain=false)))
        assertFalse(externalPower(-1,null))
    }
}
