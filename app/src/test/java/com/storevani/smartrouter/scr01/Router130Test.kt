package com.storevani.smartrouter.scr01

import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Assert.assertEquals
import org.junit.Test

class Router130Test {
    @Test fun signalCadence() {
        assertEquals(10000L,signalDelay(0))
        assertEquals(8750L,signalDelay(1250))
        assertEquals(0L,signalDelay(12000))
    }

    @Test fun qrMatchesSuppliedImage() {
        val bits = coffeeCode()
        val width = bits.width - 8
        val code = Array(width) { y -> BooleanArray(width) { x -> bits[x+4,y+4] } }
        assertEquals("00020101021138530010A0000007270123000697042201099999396660208QRIBFTTA53037045802VN6304021d",
            Decoder().decode(code).text)
    }
}
