package com.storevani.smartrouter.scr01

import com.google.zxing.*
import com.google.zxing.client.result.WifiResultParser
import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Assert.*
import org.junit.Test

class SpeedQrTest {
    @Test fun readBackWifi() {
        val name = "Thử;A:B"
        val pass = "test;:=,\\123"
        val hex = name.toByteArray().joinToString("") { "%02x".format(it) }
        val qr = wifiCode("ssid2=$hex\nwpa=2\nwpa_passphrase=$pass\nignore_broadcast_ssid=1")
        val grid = Array(qr.width - 8) { y -> BooleanArray(qr.width - 8) { x -> qr[x+4,y+4] } }
        val result = Result(Decoder().decode(grid).text, null, null, BarcodeFormat.QR_CODE)
        val parsed = WifiResultParser().parse(result)
        assertEquals(name, parsed.ssid)
        assertEquals(pass, parsed.password)
        assertTrue(parsed.isHidden)
        assertEquals("WPA", parsed.networkEncryption)
    }

    @Test fun missingSecretIsNotOpen() {
        assertTrue(runCatching { wifiCode("ssid2=4162\nwpa=2") }.isFailure)
    }
}
