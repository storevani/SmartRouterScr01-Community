package com.storevani.smartrouter.scr01

import org.junit.Assert.assertEquals
import org.junit.Test

class HotspotClientsStateTest {
    @Test fun missingOrInvalidCountDoesNotLookLikeZero() {
        val unavailable = "Chưa đọc được số thiết bị Wi-Fi."
        assertEquals(unavailable, hotspotWifiClientSummary(null))
        assertEquals(unavailable, hotspotWifiClientSummary(-1))
    }

    @Test fun verifiedZeroIsDifferentFromUnavailable() {
        assertEquals("Không có thiết bị đang kết nối Wi-Fi.", hotspotWifiClientSummary(0))
    }

    @Test fun countsReferOnlyToWiFi() {
        assertEquals("1 thiết bị đang kết nối Wi-Fi.", hotspotWifiClientSummary(1))
        assertEquals("12 thiết bị đang kết nối Wi-Fi.", hotspotWifiClientSummary(12))
    }
}
