package com.storevani.smartrouter.scr01

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class NetworkSafetyTest {
    @Test fun anyExistingOwnerExcludesAnotherMutation() {
        assertTrue(networkCanStart(false, false, false))
        for (mask in 1..7) assertFalse(networkCanStart(mask and 1 != 0, mask and 2 != 0, mask and 4 != 0))
    }

    @Test fun keepAndUndoCannotReplaceFirstDecision() {
        for (first in TrialChoice.entries) {
            val selected = latchTrialChoice(null, "PENDING", first, true)
            assertSame(first, selected)
            for (next in TrialChoice.entries) {
                assertSame(first, latchTrialChoice(selected, "PENDING", next, true))
                assertSame(first, latchTrialChoice(selected, "FINISHING", next, false))
            }
        }
    }

    @Test fun closingBeforePendingCanOnlyUndoAndExpiredKeepIsRejected() {
        assertNull(latchTrialChoice(null, "WORK", TrialChoice.KEEP, true))
        assertEquals(TrialChoice.UNDO, latchTrialChoice(null, "WORK", TrialChoice.UNDO, false))
        assertNull(latchTrialChoice(null, "PENDING", TrialChoice.KEEP, false))
        assertEquals(TrialChoice.UNDO, latchTrialChoice(null, "PENDING", TrialChoice.UNDO, false))
        assertNull(latchTrialChoice(null, "WAIT_RECOVERY", TrialChoice.KEEP, true))
    }

    @Test fun noConfirmationOrContradictoryReplyIsNotSuccess() {
        assertNull(verifiedTrialResult(null, TrialChoice.KEEP))
        assertNull(verifiedTrialResult("ERROR", TrialChoice.KEEP))
        assertNull(verifiedTrialResult("CHECKED", null))
        assertEquals("CHECKED", verifiedTrialResult("CHECKED", null, nonMutatingCheck = true))
        assertNull(verifiedTrialResult("CHECKED", TrialChoice.KEEP, nonMutatingCheck = true))
        assertNull(verifiedTrialResult("PENDING", TrialChoice.KEEP))
        assertNull(verifiedTrialResult("SAVED", null))
        assertNull(verifiedTrialResult("SAVED", TrialChoice.UNDO))
        assertEquals("SAVED", verifiedTrialResult("SAVED", TrialChoice.KEEP))
        assertEquals("RECOVERY", verifiedTrialResult("RECOVERY", TrialChoice.UNDO))
    }

    @Test fun deadlinesCoverBothReplyStagesAndDoNotConsumeFutureMessages() = runTest {
        val replies = Channel<String>(2)
        assertNull(awaitTrialReply(replies, 50))
        replies.trySend("PENDING")
        assertEquals("PENDING", awaitTrialReply(replies, 50))
        assertNull(awaitTrialReply(replies, 50))
        replies.trySend("RESTORED")
        assertEquals("RESTORED", awaitTrialReply(replies, 50))
        replies.close()
        assertNull(awaitTrialReply(replies, 50))
    }
}
