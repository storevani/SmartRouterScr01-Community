package com.storevani.smartrouter.scr01

// Only pass a verified count from current Wi-Fi associations. Mixed Wi-Fi/USB
// counters and unavailable or stale readings must be passed as null.
internal fun hotspotWifiClientSummary(wifiClientCount: Int?): String = when {
    wifiClientCount == null || wifiClientCount < 0 -> "Chưa đọc được số thiết bị Wi-Fi."
    wifiClientCount == 0 -> "Không có thiết bị đang kết nối Wi-Fi."
    else -> "$wifiClientCount thiết bị đang kết nối Wi-Fi."
}
