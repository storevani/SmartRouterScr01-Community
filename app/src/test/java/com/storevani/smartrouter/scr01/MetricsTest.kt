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

    @Test fun keepsTryingInterfaceCountersThatAppearAfterBoot() {
        var links: ByteTotals? = null
        var uptime = 11_000L
        val source = ByteSource({ links },{ ByteTotals(8,9,false) },{ uptime })
        assertEquals(ByteTotals(-1,-1),source.read())
        links = ByteTotals(488,41)
        assertEquals(ByteTotals(488,41),source.read())
        // A single failed read later must not fall back to totals that miss client traffic.
        links = null
        uptime = 600_000L
        assertEquals(ByteTotals(-1,-1),source.read())
    }
    @Test fun usesTheFallbackOnlyWhenInterfaceCountersNeverAppear() {
        var links: ByteTotals? = null
        val source = ByteSource({ links },{ ByteTotals(8,9,false) },{ 180_000L })
        val fallback = source.read()
        assertEquals(ByteTotals(8,9,false),fallback)
        links = ByteTotals(488,41)
        assertEquals(ByteTotals(488,41),source.read())
        assertNull(measure(Counters(0,8,9,false),Counters(1000,488,41)))
    }

    @Test fun drainingToTheChargeLimitStillCountsAsPlugged() {
        val draining = GuardState(1,81,true,true,0,null)
        assertTrue(externalPower(0,draining))
        assertTrue(externalPower(2,null))
        assertFalse(externalPower(0,draining.copy(drain=false)))
        assertFalse(externalPower(-1,null))
    }
}
