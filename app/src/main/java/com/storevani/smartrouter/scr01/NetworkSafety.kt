package com.storevani.smartrouter.scr01

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withTimeoutOrNull

internal fun networkCanStart(apBusy: Boolean, shareBusy: Boolean, vpnBusy: Boolean) =
    !apBusy && !shareBusy && !vpnBusy

internal enum class TrialChoice { KEEP, UNDO }

internal fun latchTrialChoice(
    current: TrialChoice?, phase: String, requested: TrialChoice, beforeDeadline: Boolean,
): TrialChoice? = current ?: when {
    phase == "PENDING" && (beforeDeadline || requested == TrialChoice.UNDO) -> requested
    phase == "WORK" && requested == TrialChoice.UNDO -> requested
    else -> null
}

internal fun verifiedTrialResult(
    reply: String?, choice: TrialChoice?, nonMutatingCheck: Boolean = false,
): String? = when (reply) {
    "CHECKED" -> reply.takeIf { nonMutatingCheck && choice == null }
    "SAVED" -> reply.takeIf { choice == TrialChoice.KEEP }
    "RESTORED", "REJECTED", "RECOVERY" -> reply
    else -> null
}

internal suspend fun awaitTrialReply(channel: ReceiveChannel<String>, timeoutMs: Long): String? =
    withTimeoutOrNull(timeoutMs) { channel.receiveCatching().getOrNull() }
