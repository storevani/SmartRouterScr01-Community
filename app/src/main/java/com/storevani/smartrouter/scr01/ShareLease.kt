package com.storevani.smartrouter.scr01

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class SharePhase { OFF, STARTING, ACTIVE, STOPPING, UNVERIFIED, CHECKING }

internal data class ShareLeaseView(
    val phase: SharePhase = SharePhase.OFF,
    val frame: String? = null,
    val canCheck: Boolean = false,
) {
    val busy get() = phase != SharePhase.OFF
    val canStop get() = phase == SharePhase.STARTING || phase == SharePhase.ACTIVE
}

internal interface ShareLeaseChild {
    suspend fun readLine(): String?
    suspend fun writeLine(line: String, allowed: () -> Boolean)
    suspend fun awaitExit()
}

// All controller entry points and state changes run on its owner dispatcher (Android Main).
// Native reads and writes are independent. Never destroy the mutation child to stop it.
internal class ShareLease(
    private val scope: CoroutineScope,
    private val update: (ShareLeaseView) -> Unit,
    private val startMs: Long = 20_000,
    private val stopMs: Long = 8_000,
    private val keepMs: Long = 4_000,
    private val drainMs: Long = 2_000,
) {
    private class Run {
        var child: ShareLeaseChild? = null
        @Volatile var stopping = false
        @Volatile var finished = false
        var stopSent = false
        var exited = false
        var eof = false
        var closed = false
        var failure: String? = null
        var startup: Job? = null
        var timeout: Job? = null
        var keep: Job? = null
        val writer = Mutex()
    }

    private val active = Regex("ACTIVE ([1-9][0-9]?)")
    private val failureFrames = setOf("ROOT", "WIFI", "VPN", "TARGET", "RETURN", "BUSY", "FILTER", "ROUTE", "LOST", "CLEANUP")
    private var run: Run? = null
    var view = ShareLeaseView()
        private set

    private fun show(phase: SharePhase, frame: String? = null, canCheck: Boolean = false) {
        view = ShareLeaseView(phase, frame, canCheck)
        update(view)
    }

    fun start(open: suspend () -> ShareLeaseChild) {
        if (view.busy) return
        val r = Run()
        run = r
        show(SharePhase.STARTING)
        r.startup = scope.launch {
            delay(startMs)
            requestStop(r)
        }
        scope.launch {
            val child = runCatching { open() }.getOrNull()
            if (child == null) {
                finish(r, false)
                return@launch
            }
            r.child = child
            if (r.stopping) sendStop(r)
            scope.launch {
                val drained = runCatching {
                    while (!r.finished) {
                        val frame = child.readLine() ?: break
                        if (!r.finished) receive(r, frame)
                    }
                }.isSuccess
                if (!r.finished) {
                    r.eof = drained
                    if (r.exited) finish(r, drained) else requestStop(r)
                }
            }
            scope.launch {
                if (runCatching { child.awaitExit() }.isFailure) {
                    requestStop(r)
                    return@launch // No proof of child exit: never release the fence.
                }
                r.exited = true
                if (r.eof) finish(r, true) else {
                    delay(drainMs)
                    if (!r.finished) finish(r, r.eof)
                }
            }
        }
    }

    fun stop() { run?.let(::requestStop) }

    private fun requestStop(r: Run) {
        if (r.finished || r.stopping) return
        r.stopping = true
        r.keep?.cancel()
        show(SharePhase.STOPPING)
        sendStop(r)
        r.timeout = scope.launch {
            delay(stopMs)
            if (!r.finished) show(SharePhase.UNVERIFIED) // UI deadline only; child still owns this run.
        }
    }

    private fun sendStop(r: Run) {
        val child = r.child ?: return // Intent latched; send immediately on late attachment.
        if (r.stopSent || r.finished || r.exited) return
        r.stopSent = true
        scope.launch {
            r.writer.withLock<Unit> { runCatching { child.writeLine("stop") { !r.finished } } }
        }
    }

    private fun receive(r: Run, frame: String) {
        val count = active.matchEntire(frame)?.groupValues?.get(1)?.toIntOrNull()
        when {
            (count != null && count in 1..32 || frame == "WAITING" && view.phase == SharePhase.ACTIVE) && !r.stopping && !r.closed && r.failure == null && !r.exited -> {
                r.startup?.cancel()
                show(SharePhase.ACTIVE, frame)
                r.keep?.cancel()
                r.keep = scope.launch {
                    delay(keepMs)
                    r.writer.withLock<Unit> {
                        if (!r.stopping && !r.finished) {
                            if (runCatching { r.child?.writeLine("keep") { !r.stopping && !r.finished } }.isFailure)
                                requestStop(r)
                        }
                    }
                }
            }
            frame == "CLOSED" -> {
                r.closed = true
                requestStop(r)
            }
            frame in failureFrames -> {
                if (r.failure != "CLEANUP") r.failure = frame
                requestStop(r)
            }
        }
    }

    private fun finish(r: Run, drained: Boolean) {
        if (run !== r || r.finished) return
        r.finished = true
        r.startup?.cancel()
        r.timeout?.cancel()
        r.keep?.cancel()
        run = null
        if (drained && r.exited && r.closed && r.failure != "CLEANUP")
            show(SharePhase.OFF, r.failure ?: "CLOSED")
        else show(SharePhase.UNVERIFIED, r.failure, canCheck = true)
    }

    fun requireCheck() {
        if (!view.busy) show(SharePhase.UNVERIFIED, canCheck = true)
    }

    fun checkClean(check: suspend () -> Boolean) {
        if (!view.canCheck || run != null) return
        val cause = view.frame
        show(SharePhase.CHECKING, cause)
        scope.launch {
            if (runCatching { check() }.getOrDefault(false)) show(SharePhase.OFF, cause ?: "CLOSED")
            else show(SharePhase.UNVERIFIED, cause, canCheck = true)
        }
    }
}
