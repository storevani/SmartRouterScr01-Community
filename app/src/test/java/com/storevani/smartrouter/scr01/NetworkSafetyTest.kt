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

    @Test fun contradictoryReplyIsNotSuccess() {
        for (reply in listOf(null,"ERROR","CHECKED","PENDING")) for (kept in listOf(true,false))
            assertNull(verifiedTrialResult(reply,kept))
        assertNull(verifiedTrialResult("SAVED",false))
        assertEquals("SAVED",verifiedTrialResult("SAVED",true))
        for (reply in listOf("RESTORED","REJECTED","RECOVERY")) assertEquals(reply,verifiedTrialResult(reply,true))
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
