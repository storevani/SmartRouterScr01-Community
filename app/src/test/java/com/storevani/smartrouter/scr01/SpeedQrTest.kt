package com.storevani.smartrouter.scr01

import com.google.zxing.*
import com.google.zxing.client.result.WifiResultParser
import com.google.zxing.qrcode.decoder.Decoder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SpeedQrTest {
    @Test fun longTransferBudget() = runBlocking {
        val requests = mutableListOf<Pair<Int,Boolean>>()
        val result = measureBatches(8, {}) { bytes, upload ->
            requests.add(bytes to upload)
            1000000000L
        }
        assertEquals(6, requests.count { it.first == 0 })
        assertEquals(8, requests.count { it == (2 * MiB to false) })
        assertEquals(8, requests.count { it == (MiB to true) })
        assertEquals(24 * MiB, requests.sumOf { it.first })
        assertEquals(16.777216, result.down!!, 0.000001)
        assertEquals(8.388608, result.up!!, 0.000001)
        assertEquals(1f, result.progress)
    }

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
