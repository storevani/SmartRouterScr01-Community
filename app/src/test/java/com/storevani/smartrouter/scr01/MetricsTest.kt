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
}
