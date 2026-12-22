package com.storevani.smartrouter.scr01

/** Pure policy. Physical tethering and NetBird adapters must be validated separately. */
enum class Phase { OFF, WAITING_FOR_SIM, CONNECTING, ENABLING_FORWARDING, ONLINE, RETRY }
enum class Effect {
    START_HOTSPOT, STOP_HOTSPOT, OBSERVE, CONNECT, ENABLE_FORWARDING,
    REMOVE_FORWARDING, CANCEL_WORK, STOP_OBSERVING, DISCONNECT_OWN_SESSION, WARN, RETRY_LATER
}

sealed interface Event {
    data class Hotspot(val on: Boolean) : Event
    data class Share(val on: Boolean) : Event
    data class Sim(val online: Boolean) : Event
    data class Boot(val optIn: Boolean = false) : Event
    data class Callback(val generation: Long, val result: Result) : Event
    enum class Result { CONNECTED, FORWARDING_VERIFIED, LOST, TIMER }
}

data class Transition(val state: Sharing, val effects: List<Effect> = emptyList())

data class Sharing(
    val hotspotEnabledByUser: Boolean = false,
    val vpnSharingEnabledByUser: Boolean = false,
    val simOnline: Boolean = false,
    val generation: Long = 0,
    val phase: Phase = Phase.OFF,
    val failures: Int = 0
) {
    val retrySeconds get() = minOf(60, 2 shl (failures - 1).coerceIn(0, 5))

    private fun stop() = Transition(
        copy(vpnSharingEnabledByUser = false, phase = Phase.OFF, generation = generation + 1, failures = 0),
        listOf(Effect.CANCEL_WORK, Effect.STOP_OBSERVING, Effect.REMOVE_FORWARDING, Effect.DISCONNECT_OWN_SESSION)
    )

    private fun begin() = Transition(
        copy(vpnSharingEnabledByUser = true, hotspotEnabledByUser = true, generation = generation + 1,
            phase = if (simOnline) Phase.CONNECTING else Phase.WAITING_FOR_SIM),
        buildList {
            if (!hotspotEnabledByUser) add(Effect.START_HOTSPOT)
            add(Effect.CANCEL_WORK)
            add(Effect.OBSERVE)
            if (simOnline) add(Effect.CONNECT)
        }
    )

    fun reduce(event: Event): Transition {
        val unchanged = Transition(this)
        return when (event) {
            is Event.Share -> when {
                event.on == vpnSharingEnabledByUser -> unchanged
                event.on -> begin()
                else -> stop()
            }
            is Event.Hotspot -> when {
                event.on == hotspotEnabledByUser -> unchanged
                event.on -> Transition(copy(hotspotEnabledByUser = true), listOf(Effect.START_HOTSPOT))
                else -> {
                    val next = if (vpnSharingEnabledByUser) stop() else unchanged
                    Transition(next.state.copy(hotspotEnabledByUser = false), next.effects + Effect.STOP_HOTSPOT)
                }
            }
            is Event.Boot -> {
                val resume = event.optIn && vpnSharingEnabledByUser
                val off = stop()
                val reset = off.state.copy(simOnline = false)
                if (resume) {
                    val next = reset.begin()
                    Transition(next.state, off.effects + Effect.START_HOTSPOT + next.effects)
                } else Transition(reset, off.effects)
            }
            is Event.Sim -> when {
                simOnline == event.online -> unchanged
                !vpnSharingEnabledByUser -> Transition(copy(simOnline = event.online))
                event.online -> copy(simOnline = true).begin()
                else -> Transition(copy(simOnline = false, generation = generation + 1, phase = Phase.WAITING_FOR_SIM),
                    listOf(Effect.CANCEL_WORK, Effect.REMOVE_FORWARDING, Effect.WARN))
            }
            is Event.Callback -> {
                if (generation != event.generation || !vpnSharingEnabledByUser || !simOnline) return unchanged
                when (event.result) {
                    Event.Result.CONNECTED -> if (phase != Phase.CONNECTING) unchanged else
                        Transition(copy(phase = Phase.ENABLING_FORWARDING), listOf(Effect.ENABLE_FORWARDING))
                    Event.Result.FORWARDING_VERIFIED -> if (phase != Phase.ENABLING_FORWARDING) unchanged else
                        Transition(copy(phase = Phase.ONLINE, failures = 0))
                    Event.Result.LOST -> if (phase == Phase.RETRY) unchanged else
                        Transition(copy(phase = Phase.RETRY, failures = minOf(6, failures + 1), generation = generation + 1),
                            listOf(Effect.CANCEL_WORK, Effect.REMOVE_FORWARDING, Effect.WARN, Effect.RETRY_LATER))
                    Event.Result.TIMER -> if (phase == Phase.RETRY) begin() else unchanged
                }
            }
        }
    }
}
