package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class QuickNetworkTest {
    @Test fun hotspotReturnsToTheChosenChannelWithoutLooping() {
        val low = RadioStatus(2412,1,0,10,null)
        val high = RadioStatus(5180,36,2,10,null)
        assertEquals(BandStep.NONE, bandStep(0,low,false,0,90_000))
        assertEquals(BandStep.NONE, bandStep(36,null,false,0,90_000))
        assertEquals(BandStep.FIVE, bandStep(36,low,true,0,90_000))
        assertEquals(BandStep.NONE, bandStep(36,low,true,1,59_999))
        assertEquals(BandStep.NONE, bandStep(36,low,true,3,90_000))
        assertEquals(BandStep.REST, bandStep(36,high,false,0,90_000))
        assertEquals(BandStep.NONE, bandStep(36,high,true,0,90_000))
    }
    @Test fun switchingOnStartsOnTheChosenChannel() {
        assertEquals("QUICK_WIFI_ON|36", startOn("QUICK_WIFI_ON",36))
        assertEquals("ON|149", startOn("ON",149))
        assertEquals("QUICK_WIFI_ON", startOn("QUICK_WIFI_ON",0))
        listOf("OFF","QUICK_WIFI_OFF","QUICK_DATA_ON","DATA_ON").forEach { assertEquals(it, startOn(it,36)) }
    }
    @Test fun onlyKeptBandEditsChangeThePin() {
        fun save(band: Int) = "SAVE|a|b|c|$band|false|0|1|false"
        assertEquals(36, pinAfter(save(36)))
        assertEquals(0, pinAfter(save(1)))
        assertEquals(0, pinAfter(save(3)))
        assertNull(pinAfter("OFF"))
        assertNull(pinAfter("DATA_ON"))
    }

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
