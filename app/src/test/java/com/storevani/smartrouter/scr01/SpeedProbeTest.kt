package com.storevani.smartrouter.scr01

import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SpeedProbeTest {
    @Test fun networkFailureClearsPartialMeasurementAndDoesNotRetry() = runBlocking {
        val requests = mutableListOf<Pair<Int, Boolean>>()
        val readings = mutableListOf(Measurement(down = 99.0, up = 99.0, progress = 1f))
        runProbeAttempt(8, probe = { publish ->
            measureBatches(8, publish) { bytes, upload ->
                requests += bytes to upload
                if (requests.size == 8) throw IOException("disconnected")
                1000000000L
            }
        }, update = { readings += it })

        assertEquals(List(6) { 0 to false } + List(2) { 2 * MiB to false }, requests)
        assertEquals(Measurement(status = "Đang đo độ trễ…"), readings[1])
        assertNotNull(readings[readings.lastIndex - 1].down)
        assertEquals(Measurement(status = "Lỗi mạng. Không có kết quả. Hãy thử lại."), readings.last())
        assertFalse(readings.drop(1).any { it.progress == 1f })
    }

    @Test fun timeoutNeverShowsCompletedOrPreviousValues() = runBlocking {
        val readings = mutableListOf<Measurement>()
        runProbeAttempt(8, timeoutMillis = 0, probe = { error("expired attempt must not call transport") },
            update = { readings += it })
        assertEquals(listOf(Measurement(status = "Quá thời gian. Thử lại với gói nhanh.")), readings)
    }

    @Test fun inFlightTimeoutClearsPartialMeasurementAndStopsRemainingRequests() = runTest {
        val requests = mutableListOf<Pair<Int, Boolean>>()
        val readings = mutableListOf<Measurement>()
        var transferExited = false
        runProbeAttempt(8, timeoutMillis = 1000, probe = { publish ->
            measureBatches(8, publish) { bytes, upload ->
                requests += bytes to upload
                if (requests.size == 8) {
                    try {
                        delay(2000)
                    } finally {
                        transferExited = true
                    }
                }
                1000000000L
            }
        }, update = { readings += it })

        assertEquals(List(6) { 0 to false } + List(2) { 2 * MiB to false }, requests)
        assertTrue(transferExited)
        assertNotNull(readings[readings.lastIndex - 1].down)
        assertEquals(Measurement(status = "Quá thời gian. Thử lại với gói nhanh."), readings.last())
    }

    @Test fun stopDuringWarmupDoesNotStartLatencyRequests() = runBlocking {
        assertCancelledRequest(1)
    }

    @Test fun lateNetworkFailureAfterStopDoesNotWin() = runBlocking {
        assertCancelledRequest(7, lateFailure = true)
    }

    @Test fun stopDuringLastUploadDoesNotPublishSuccess() = runBlocking {
        assertCancelledRequest(8)
    }

    @Test fun successfulQuickRunCanFollowTransportFailure() = runBlocking {
        val readings = mutableListOf<Measurement>()
        runProbeAttempt(1, probe = { throw IOException("disconnected") }, update = { readings += it })
        val requests = mutableListOf<Pair<Int, Boolean>>()
        runProbeAttempt(1, probe = { publish ->
            measureBatches(1, publish) { bytes, upload ->
                requests += bytes to upload
                1000000000L
            }
        }, update = { readings += it })

        assertEquals(List(6) { 0 to false } + listOf(2 * MiB to false, MiB to true), requests)
        assertEquals(1, readings.count { it.progress == 1f })
        assertEquals("Đo xong · 3 MiB", readings.last().status)
    }

    private suspend fun assertCancelledRequest(cancelAt: Int, lateFailure: Boolean = false) = coroutineScope {
        val requests = mutableListOf<Pair<Int, Boolean>>()
        val readings = mutableListOf<Measurement>()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val worker = launch {
            runProbeAttempt(1, probe = { publish ->
                measureBatches(1, publish) { bytes, upload ->
                    requests += bytes to upload
                    if (requests.size == cancelAt) {
                        // Simulate a blocking HTTP request that cannot stop immediately.
                        withContext(NonCancellable) {
                            started.complete(Unit)
                            release.await()
                            if (lateFailure) throw IOException("late disconnect")
                        }
                    }
                    1000000000L
                }
            }, update = { readings += it })
        }

        // If the fake never reaches the desired phase, fail instead of hanging.
        try {
            withTimeout(5000L) { started.await() }
            worker.cancel()
            assertFalse(worker.isCompleted)
        } finally {
            release.complete(Unit)
        }
        worker.join()
        assertTrue(worker.isCancelled)
        assertEquals(cancelAt, requests.size)
        assertFalse(readings.any { it.status.startsWith("Đo xong") || it.progress == 1f })
        assertEquals(Measurement(status = "Đã dừng"), readings.last())
    }
}
