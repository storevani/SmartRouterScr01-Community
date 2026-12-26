package com.storevani.smartrouter.scr01

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withTimeoutOrNull

internal fun networkCanStart(apBusy: Boolean, shareBusy: Boolean, vpnBusy: Boolean) =
    !apBusy && !shareBusy && !vpnBusy

/** SAVED counts only after this app told the bridge to keep the verified change. */
internal fun verifiedTrialResult(reply: String?, kept: Boolean): String? = when (reply) {
    "SAVED" -> reply.takeIf { kept }
    "RESTORED", "REJECTED", "RECOVERY" -> reply
    else -> null
}

internal suspend fun awaitTrialReply(channel: ReceiveChannel<String>, timeoutMs: Long): String? =
    withTimeoutOrNull(timeoutMs) { channel.receiveCatching().getOrNull() }
