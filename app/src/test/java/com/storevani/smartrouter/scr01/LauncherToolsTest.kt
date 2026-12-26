package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class LauncherToolsTest {
    private val status = "state=ENABLED\nfreq=5200\nchannel=40\nnum_sta[0]=1\nmax_num_sta=10"
    @Test fun onlyStockHomeWhileInteractive() {
        assertTrue(shouldReturn(true,"$STOCK/.MainActivity",true))
        assertFalse(shouldReturn(false,"$STOCK/.MainActivity",true))
        assertFalse(shouldReturn(true,"$STOCK/.MainActivity",false))
        assertFalse(shouldReturn(true,"$STOCK/.OtherActivity",true))
        assertFalse(shouldReturn(true,"com.vbook.android/.MainActivity",true))
    }
    @Test fun waitsForScrootWithoutMatchingItself() {
        assertFalse(shouldReturn(true,SCROOT_BUSY,true))
        val pattern=Regex(SCROOT_BOOT)
        assertTrue(pattern.containsMatchIn("/data/adb/ksu/bin/busybox sh /data/adb/modules/scr01_scroot_menu/boot-completed.sh"))
        assertFalse(pattern.containsMatchIn("sh -c pgrep -f '$SCROOT_BOOT'"))
        assertFalse(pattern.containsMatchIn("busybox sh /data/adb/modules/scr01_sms_receive/boot-completed.sh"))
    }
    @Test fun associationAndTraffic() {
        val actual=parseRadio("$status\nstation=02:00:00:00:aa:bc\nsignal=-49\nconnected_time=64\nrx_bytes=2147483648\ntx_bytes=25")!!
        assertEquals("5 GHz",actual.band)
        assertEquals(1,actual.count)
        assertEquals(Station("02:00:00:00:AA:BC",-49,64,2147483648,25),actual.stations!!.single())
    }
    @Test fun missingDataIsNotZero() {
        assertNull(parseRadio(""))
        assertNull(parseRadio(status.replace("ENABLED","DISABLED")))
        assertNull(parseRadio(status)?.stations)
        assertNull(parseRadio("$status\nstation=aa:bc")?.stations)
        assertEquals(0,parseRadio(status.replace("[0]=1","[0]=0"))?.stations?.size)
    }
    @Test fun configRoundTrip() {
        val name="Mạng thử | 5G"
        val ap=AccessPoint("on",b64(name)+"|3|false|0|1|false|0")
        assertEquals(name,ap.name)
        assertTrue(ap.on)
        assertFalse(ap.hidden)
        assertEquals(3,ap.band)
        fun pinned(band:Int,channel:Int,pin:Int)=AccessPoint("on",b64(name)+"|$band|false|0|1|false|$channel",pin).bandChoice
        assertEquals(36,pinned(1,0,36))
        assertEquals(149,pinned(2,149,36))
        assertEquals(3,pinned(3,0,36))
        assertEquals(1,pinned(1,0,0))
        fun choice(band:Int,channel:Int)=AccessPoint("on",b64(name)+"|$band|false|0|1|false|$channel").bandChoice
        assertEquals(listOf(3,1,36,149),listOf(choice(3,0),choice(1,6),choice(2,36),choice(2,149)))
        assertEquals(2,choice(2,44)) // An unlisted channel is kept unless the owner picks another one.
    }
    @Test fun credentialsAndLimits() {
        assertNull(wifiValidation("Nhà","", "0",false))
        assertNotNull(wifiValidation("Nhà","", "0",true))
        assertNotNull(wifiValidation("a\nb","testtest","1",true))
        assertNotNull(wifiValidation("ế".repeat(11),"testtest","1",false))
        assertNotNull(wifiValidation("Wi-Fi","1234567","1",false))
        assertNotNull(wifiValidation("Wi-Fi","12345678","11",false))
        assertNull(wifiValidation("Wi-Fi","x".repeat(63),"10",true))
        assertNotNull(wifiValidation("Wi-Fi","x".repeat(64),"10",true))
    }
    @Test fun radioNeedsConnectedNr() {
        assertEquals("5G NSA",radioLabel("LTE",true))
        assertEquals("4G LTE",radioLabel("LTE",false))
        assertEquals("5G SA",radioLabel("NR",false))
        assertNull(radioLabel("Unknown",true))
    }
}
