package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class SharingTest {
    private val active = Sharing(simOnline = true).reduce(Event.Share(true)).state
    private fun Sharing.callback(result: Event.Result) = reduce(Event.Callback(generation, result))

    @Test fun hotspotAlone() {
        val next = Sharing().reduce(Event.Hotspot(true))
        assertEquals(listOf(Effect.START_HOTSPOT), next.effects)
        assertFalse(next.state.vpnSharingEnabledByUser)
    }

    @Test fun requireForwardingProof() {
        assertEquals(Phase.CONNECTING, active.callback(Event.Result.FORWARDING_VERIFIED).state.phase)
        val tunnel = active.callback(Event.Result.CONNECTED).state
        assertEquals(Phase.ENABLING_FORWARDING, tunnel.phase)
        assertEquals(Phase.ONLINE, tunnel.callback(Event.Result.FORWARDING_VERIFIED).state.phase)
    }

    @Test fun lostKeepsHotspot() {
        val retry = active.callback(Event.Result.LOST)
        assertTrue(retry.state.hotspotEnabledByUser)
        assertFalse(Effect.STOP_HOTSPOT in retry.effects)
        assertTrue(Effect.WARN in retry.effects)
        assertTrue(Effect.CONNECT in retry.state.callback(Event.Result.TIMER).effects)
    }

    @Test fun manualOffWinsEvenAfterNewSession() {
        val retry = active.callback(Event.Result.LOST).state
        val off = retry.reduce(Event.Share(false))
        assertTrue(off.state.hotspotEnabledByUser)
        assertTrue(Effect.CANCEL_WORK in off.effects && Effect.STOP_OBSERVING in off.effects)
        val old = Event.Callback(retry.generation, Event.Result.TIMER)
        assertEquals(Transition(off.state), off.state.reduce(old))
        val fresh = off.state.reduce(Event.Share(true)).state
        assertEquals(Transition(fresh), fresh.reduce(Event.Callback(active.generation, Event.Result.CONNECTED)))
    }

    @Test fun simRecovery() {
        val waiting = active.reduce(Event.Sim(false)).state
        assertEquals(Phase.WAITING_FOR_SIM, waiting.phase)
        assertTrue(Effect.CONNECT in waiting.reduce(Event.Sim(true)).effects)
        assertTrue(waiting.reduce(Event.Share(false)).state.reduce(Event.Sim(true)).effects.isEmpty())
    }

    @Test fun rebootIsOptIn() {
        assertEquals(Phase.OFF, active.reduce(Event.Boot()).state.phase)
        assertEquals(Phase.WAITING_FOR_SIM, active.reduce(Event.Boot(true)).state.phase)
        assertEquals(Phase.OFF, Sharing().reduce(Event.Boot(true)).state.phase)
    }

    @Test fun boundedRetryAndStopHotspot() {
        var s = active
        repeat(20) {
            s = s.callback(Event.Result.LOST).state
            assertTrue(s.retrySeconds in 2..60)
            s = s.callback(Event.Result.TIMER).state
        }
        assertEquals(60, s.retrySeconds)
        assertEquals(Phase.OFF, s.reduce(Event.Hotspot(false)).state.phase)
    }
}
