package com.storevani.smartrouter.scr01

import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SpeedProbeTest {
    private val partial = Measurement(down = 12.0, progress = .4f, status = "Tải xuống")

    @Test fun rampUpIsNotPartOfTheResult() {
        // One second of slow start, then a steady 25 MB/s = 200 Mb/s.
        val ticks = (0..50).map { i -> Tick(i * 100_000_000L, if (i <= 10) i * 200_000L else 2_000_000L + (i - 10) * 2_500_000L) }
        assertEquals(200.0,steadyRate(ticks,2_000_000_000L)!!,.001)
        assertTrue(steadyRate(ticks,0L)!! < 175)
    }

    @Test fun runEndedByTheDataCapUsesItsSecondHalf() {
        val ticks = (0..10).map { i -> Tick(i * 100_000_000L, if (i <= 5) i * 1_000_000L else 5_000_000L + (i - 5) * 10_000_000L) }
        assertEquals(800.0,steadyRate(ticks,2_500_000_000L)!!,.001)
    }

    @Test fun missingDataHasNoRate() {
        assertNull(steadyRate(listOf(Tick(0,0),Tick(1_000_000_000L,0)),0))
        assertNull(steadyRate(listOf(Tick(0,0),Tick(1_000_000_000L,5)),0))
        assertEquals(15.0,median(listOf(10.0,20.0,99.0,1.0)),.001)
    }

    @Test fun networkFailureClearsPartialMeasurement() = runBlocking {
        val readings = mutableListOf(Measurement(down = 99.0, up = 99.0, progress = 1f))
        runProbeAttempt(8, probe = { publish -> publish(partial); throw IOException("disconnected") }, update = { readings += it })
        assertEquals(listOf(partial,Measurement(status = "Lỗi mạng. Không có kết quả. Hãy thử lại.")),readings.drop(1))
    }

    @Test fun timeoutNeverShowsCompletedOrPreviousValues() = runBlocking {
        val readings = mutableListOf<Measurement>()
        runProbeAttempt(8, timeoutMillis = 0, probe = { error("expired attempt must not call transport") },
            update = { readings += it })
        assertEquals(listOf(Measurement(status = "Quá thời gian. Thử lại với gói nhanh.")), readings)
    }

    @Test fun inFlightTimeoutEndsTransport() = runTest {
        val readings = mutableListOf<Measurement>()
        var exited = false
        runProbeAttempt(8, timeoutMillis = 1000, probe = { publish ->
            publish(partial)
            try { delay(2000) } finally { exited = true }
            partial.copy(progress = 1f)
        }, update = { readings += it })
        assertTrue(exited)
        assertEquals(listOf(partial,Measurement(status = "Quá thời gian. Thử lại với gói nhanh.")),readings)
    }

    @Test fun stopWinsOverLateResultOrLateFailure() = runBlocking {
        for (fails in listOf(false,true)) {
            val readings = mutableListOf<Measurement>()
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val worker = launch {
                runProbeAttempt(1, probe = { publish ->
                    publish(partial)
                    // Simulate a blocking request that cannot stop immediately.
                    withContext(NonCancellable) {
                        started.complete(Unit)
                        release.await()
                        if (fails) throw IOException("late disconnect")
                    }
                    Measurement(down = 1.0, up = 1.0, progress = 1f, status = "Đo xong")
                }, update = { readings += it })
            }
            try {
                withTimeout(5000L) { started.await() }
                worker.cancel()
                assertFalse(worker.isCompleted)
            } finally { release.complete(Unit) }
            worker.join()
            assertTrue(worker.isCancelled)
            assertEquals(listOf(partial,Measurement(status = "Đã dừng")),readings)
        }
    }

    @Test fun successfulRunCanFollowFailure() = runBlocking {
        val readings = mutableListOf<Measurement>()
        runProbeAttempt(1, probe = { throw IOException("disconnected") }, update = { readings += it })
        val done = Measurement(down = 1.0, up = 1.0, progress = 1f, status = "Đo xong")
        runProbeAttempt(1, probe = { done }, update = { readings += it })
        assertEquals(done,readings.last())
    }
}
