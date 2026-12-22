package com.storevani.smartrouter.scr01

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShareLeaseTest {
    @Test fun missingVpnPreservesCauseAndUnlocksAfterVerifiedCleanup() = runTest {
        val child = Child()
        val lease = Harness(this).lease
        lease.start { child }
        runCurrent()
        child.frames.send("VPN")
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertTrue(lease.view.canCheck)
        lease.checkClean { false }
        runCurrent()
        assertTrue(lease.view.busy)
        assertEquals("VPN",lease.view.frame)
        lease.checkClean { true }
        runCurrent()
        assertFalse(lease.view.busy)
        assertEquals("VPN",lease.view.frame)
    }

    @Test fun uncleanRestartRequiresEvidenceBeforeUnlock() = runTest {
        val lease = Harness(this).lease
        lease.requireCheck()
        assertTrue(lease.view.canCheck)
        assertTrue(lease.view.busy)
        lease.checkClean { true }
        runCurrent()
        assertFalse(lease.view.busy)
    }

    @Test fun slowSamplingWinsWhenHotOrLow() {
        assertEquals(5000L, sampleInterval(true,false))
        assertEquals(15000L, sampleInterval(false,false))
        assertEquals(30000L, sampleInterval(true,true))
    }
    private class Child : ShareLeaseChild {
        val frames = Channel<String>(Channel.UNLIMITED)
        val exited = CompletableDeferred<Unit>()
        val written = mutableListOf<String>()
        override suspend fun readLine(): String? = frames.receiveCatching().getOrNull()
        override suspend fun writeLine(line: String, allowed: () -> Boolean) {
            if (allowed()) written += line
        }
        override suspend fun awaitExit() { exited.await() }
    }

    private class Harness(scope: CoroutineScope) {
        val views = mutableListOf<ShareLeaseView>()
        val lease = ShareLease(scope, { views += it }, startMs = 200, stopMs = 50, keepMs = 10, drainMs = 5)
    }

    @Test fun stopBeforeFirstActiveWritesImmediatelyAndLateActiveNeverShowsSuccess() = runTest {
        val child = Child()
        val h = Harness(this)
        val lease = h.lease
        lease.start { child }
        runCurrent()
        lease.stop()
        runCurrent()
        assertEquals(listOf("stop"), child.written)
        assertEquals(SharePhase.STOPPING, lease.view.phase)
        assertTrue(lease.view.busy)
        child.frames.send("ACTIVE 1")
        advanceTimeBy(60)
        runCurrent()
        assertEquals(SharePhase.UNVERIFIED, lease.view.phase)
        assertFalse(lease.view.canCheck)
        assertTrue(h.views.none { it.phase == SharePhase.ACTIVE })
        assertEquals(listOf("stop"), child.written)
        child.frames.send("CLOSED")
        child.frames.close()
        runCurrent()
        assertTrue(lease.view.busy)
        child.exited.complete(Unit)
        runCurrent()
        assertEquals(SharePhase.OFF, lease.view.phase)
        assertFalse(lease.view.busy)
    }

    @Test fun stopIntentSurvivesLateProcessAttachment() = runTest {
        val child = Child()
        val opened = CompletableDeferred<ShareLeaseChild>()
        val h = Harness(this)
        h.lease.start { opened.await() }
        runCurrent()
        h.lease.stop()
        advanceTimeBy(60)
        runCurrent()
        assertEquals(SharePhase.UNVERIFIED, h.lease.view.phase)
        assertFalse(h.lease.view.canCheck)
        opened.complete(child)
        runCurrent()
        assertEquals(listOf("stop"), child.written)
        child.frames.send("ACTIVE 2")
        child.frames.send("CLOSED")
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertTrue(h.views.none { it.phase == SharePhase.ACTIVE })
        assertEquals(SharePhase.OFF, h.lease.view.phase)
    }

    @Test fun exitWithoutCleanupProofNeverShowsOffOrUnlocksUntilReadOnlyCheckSucceeds() = runTest {
        val child = Child()
        val lease = Harness(this).lease
        lease.start { child }
        runCurrent()
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertEquals(SharePhase.UNVERIFIED, lease.view.phase)
        assertTrue(lease.view.canCheck)
        assertFalse(networkCanStart(false, lease.view.busy, false))
        var replacementStarted = false
        lease.start { replacementStarted = true; Child() }
        lease.checkClean { false }
        runCurrent()
        assertFalse(replacementStarted)
        assertTrue(lease.view.busy)
        lease.checkClean { true }
        runCurrent()
        assertEquals(SharePhase.OFF, lease.view.phase)
        assertTrue(networkCanStart(false, lease.view.busy, false))
    }

    @Test fun cleanupFailureIsNeverOverriddenByConflictingClosedFrame() = runTest {
        val child = Child()
        val lease = Harness(this).lease
        lease.start { child }
        runCurrent()
        child.frames.send("CLEANUP")
        child.frames.send("CLOSED")
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertEquals(SharePhase.UNVERIFIED, lease.view.phase)
        assertTrue(lease.view.busy)
    }

    @Test fun existingActiveLeaseMayKeepBeforeStopButNotAfter() = runTest {
        val child = Child()
        val lease = Harness(this).lease
        lease.start { child }
        runCurrent()
        child.frames.send("ACTIVE 2")
        runCurrent()
        advanceTimeBy(11)
        assertEquals(listOf("keep"), child.written)
        lease.stop()
        child.frames.send("ACTIVE 2")
        runCurrent()
        advanceTimeBy(11)
        assertEquals(listOf("keep", "stop"), child.written)
        child.frames.send("CLOSED")
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertEquals(SharePhase.OFF, lease.view.phase)
    }

    @Test fun lostWhileActiveDisarmsHeartbeatUntilCleanupIsConfirmed() = runTest {
        val child = Child()
        val lease = Harness(this).lease
        lease.start { child }
        runCurrent()
        child.frames.send("ACTIVE 2")
        runCurrent()
        child.frames.send("LOST")
        runCurrent()
        assertEquals(SharePhase.STOPPING, lease.view.phase)
        advanceTimeBy(60)
        runCurrent()
        assertEquals(SharePhase.UNVERIFIED, lease.view.phase)
        assertEquals(listOf("stop"), child.written)
        assertTrue(lease.view.busy)
        child.frames.send("CLOSED")
        child.frames.close()
        child.exited.complete(Unit)
        runCurrent()
        assertEquals(SharePhase.OFF, lease.view.phase)
        assertEquals("LOST", lease.view.frame)
    }
}
