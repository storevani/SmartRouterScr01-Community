package com.storevani.smartrouter.scr01

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class OverviewTextTest {
    @Test fun snowSlowsDownAndStops() {
        assertEquals(0f,glide(-1f),0f)
        assertEquals(5f,glide(5f),0f)
        val steps=(0..300).map { glide(it*.04f) }.zipWithNext { a,b -> b-a }
        assertTrue(steps.all { it in 0f..0.0401f })
        assertEquals(9f,glide(MOTION_SECONDS),.001f)
        assertEquals(glide(MOTION_SECONDS),glide(60f),0f)
        // Nearly still in the last frame, so the stop is not visible as a jerk.
        assertTrue(glide(MOTION_SECONDS)-glide(MOTION_SECONDS-.04f)<.001f)
    }

    @Test fun signalLineNamesTheNetworkInUse() {
        assertEquals(SignalNote("5G n41 kém · −110 dBm","Nên đổi chỗ",true),signalNote(SignalPoint("5G n41",-110,3)))
        assertEquals(SignalNote("4G B3 tốt · −90 dBm","Tìm sóng",false),signalNote(SignalPoint("4G B3",-90,null)))
        // Strong but drowned in noise is still a bad place.
        assertTrue(signalNote(SignalPoint("5G",-80,-4)).weak)
        assertFalse(signalNote(null).weak)
    }

    @Test fun delayUnderLoad() {
        assertNotNull(loadedWarning(48.0,1288.0))
        assertNotNull(loadedWarning(50.0,250.0))
        assertNull(loadedWarning(50.0,249.0))
        assertNull(loadedWarning(null,1288.0))
        assertNull(loadedWarning(48.0,null))
    }

    @Test fun aboutShowsVersionAndSafeLinks() {
        assertEquals("Phiên bản 1.5.4 · mã 27",versionText("1.5.4",27))
        for ((_,shown,url) in authorLinks) {
            assertTrue(url.startsWith("https://"))
            assertTrue(url.trimEnd('/').endsWith(shown.substringAfter("fb.com")))
        }
    }

    @Test fun hotspotAndClients() {
        val on=QuickNetworkStatus(true,true)
        fun radio(count:Int)=RadioStatus(5180,36,count,null,null)
        assertEquals("5 GHz · kênh 36",hotspotText(on,radio(1)))
        assertEquals(listOf("Chưa có máy","1 máy"),listOf(clientsText(on,radio(0)),clientsText(on,radio(1))))
        assertEquals("Quản lý" to "Xem kết nối",hotspotText(on,null) to clientsText(on,null))
        val off=QuickNetworkStatus(false,true)
        assertEquals("Đang tắt" to "Điểm phát tắt",hotspotText(off,radio(1)) to clientsText(off,radio(1)))
    }

    @Test fun ordinaryColoursStayAwayFromTheWarningRed() {
        for (style in listOf(Season.NOEL,Season.TET)) for (night in listOf(true,false)) {
            val colors=seasonalPalette(style,night,lightColorScheme())
            fun red(value:Color)=value.red>.55f && value.green<.5f*value.red && value.blue<.5f*value.red
            assertFalse("$style $night",red(colors.secondary))
        }
    }
}
