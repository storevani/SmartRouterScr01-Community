package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class QuickNetworkTest {
    @Test fun `explicit verified states remain independent`() {
        assertEquals(QuickNetworkStatus(true, false), parseQuickStatus("SCR|QUICK_STATE|ON|OFF"))
        assertEquals(QuickNetworkStatus(false, true), parseQuickStatus("SCR|QUICK_STATE|OFF|ON"))
        assertEquals(QuickNetworkStatus(null, true), parseQuickStatus("SCR|QUICK_STATE|UNKNOWN|ON"))
        assertEquals(QuickNetworkStatus(true, null), parseQuickStatus("SCR|QUICK_STATE|ON|UNKNOWN"))
    }

    @Test fun `failed or malformed bridge reply never becomes off`() {
        for (reply in listOf(null, "SCR|ERROR", "SCR|QUICK_STATE|ON", "SCR|QUICK_STATE|OFF|OFF|extra")) {
            assertEquals(QuickNetworkStatus(), parseQuickStatus(reply))
        }
    }

    @Test fun `unknown busy and same state are not actionable`() {
        assertFalse(quickCanChange(false, null, true))
        assertFalse(quickCanChange(true, false, true))
        assertFalse(quickCanChange(false, true, true))
        assertTrue(quickCanChange(false, false, true))
        assertTrue(quickCanChange(false, true, false))
    }

    @Test fun `confirmation is required unless there are verified zero clients`() {
        assertTrue(quickNeedsHotspotConfirmation(null))
        assertTrue(quickNeedsHotspotConfirmation(2))
        assertFalse(quickNeedsHotspotConfirmation(0))
        assertEquals(true, QuickNetworkStatus(hotspot = true, clients = 0).enabled(QuickNetwork.HOTSPOT))
    }

    @Test fun `simple toggle never enters legacy trial routes`() {
        assertEquals("QUICK_WIFI_ON", quickCommand(QuickNetwork.HOTSPOT, true))
        assertEquals("QUICK_WIFI_OFF", quickCommand(QuickNetwork.HOTSPOT, false))
        assertEquals("QUICK_DATA_ON", quickCommand(QuickNetwork.MOBILE, true))
        assertEquals("QUICK_DATA_OFF", quickCommand(QuickNetwork.MOBILE, false))
    }

    @Test fun oneRadioObservationProvidesBothDashboardAndClientCountOnlyWhenOn() {
        var reads = 0
        val ap = RadioStatus(2412, 1, 0, null, null)
        fun sample(state: Boolean?) = quickObserve(QuickNetworkStatus(hotspot = state)) {
            reads++
            ap
        }

        assertNull(sample(false).radio)
        assertNull(sample(null).status.clients)
        assertEquals(0, reads)
        val on = sample(true)
        assertSame(ap, on.radio)
        assertEquals(0, on.status.clients ?: -1)
        assertEquals(1, reads)
        val failed = quickObserve(QuickNetworkStatus(hotspot = true)) { null }
        assertNull(failed.radio)
        assertTrue(quickNeedsHotspotConfirmation(failed.status.clients))
    }
}
