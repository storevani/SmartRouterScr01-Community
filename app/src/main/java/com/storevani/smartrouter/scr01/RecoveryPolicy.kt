package com.storevani.smartrouter.scr01

internal enum class Link { UNKNOWN, ABSENT, WAITING, CAPTIVE, ONLINE }
internal enum class Repair { NONE, CELLULAR, NETBIRD }
internal val retrySeconds = listOf(5, 15, 30, 60, 120)

internal fun repairFor(link: Link, dataEnabled: Boolean?, internet: Boolean, vpn: Boolean,
                       tunnel: TunnelState, busy: Boolean): Repair = when {
    busy || dataEnabled != true -> Repair.NONE
    internet && link in setOf(Link.ABSENT, Link.WAITING) -> Repair.CELLULAR
    vpn && link == Link.ONLINE && tunnel == TunnelState.OFF -> Repair.NETBIRD
    else -> Repair.NONE
}

internal fun linkState(available: Boolean, validated: Boolean, captive: Boolean): Link = when {
    !available -> Link.ABSENT
    captive -> Link.CAPTIVE
    validated -> Link.ONLINE
    else -> Link.WAITING
}

internal val Link.description: String get() = when (this) {
    Link.UNKNOWN -> "Chưa rõ Internet SIM"
    Link.ABSENT -> "Chưa có mạng dữ liệu SIM"
    Link.WAITING -> "SIM chưa được xác minh Internet"
    Link.CAPTIVE -> "Mạng yêu cầu đăng nhập"
    Link.ONLINE -> "SIM có Internet"
}
