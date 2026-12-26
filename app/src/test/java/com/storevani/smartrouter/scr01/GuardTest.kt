package com.storevani.smartrouter.scr01

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GuardTest {
    @Test fun reportsAreParsedStrictly() {
        assertEquals(GuardState(120,81,true,true,2,null),parseGuardState("120 81 1 1 2 ok"))
        assertEquals(GuardState(120,null,false,false,0,"ttl1"),parseGuardState("120 - 0 0 0 ttl1"))
        for (line in listOf(null,"","120 81 1 1 2","x 81 1 1 2 ok","120 81 2 1 2 ok","120 81 1 1 x ok")) assertNull(parseGuardState(line))
    }

    @Test fun oldReportsAreNotTrusted() {
        val state = GuardState(1000,80,false,true,0,null)
        assertTrue(state.fresh(1030))
        assertFalse(state.fresh(1100))
        assertFalse(state.fresh(20)) // After a reboot the uptime starts over.
    }

    @Test fun configuration() {
        assertEquals("80 65\n",GuardConfig(80,65).line())
        assertFalse(GuardConfig().active)
        assertThrows(IllegalArgumentException::class.java) { GuardConfig(55) }
        assertThrows(IllegalArgumentException::class.java) { GuardConfig(80,1) }
        assertEquals(listOf(32,255,null,null,null),listOf("32","255","31","256","").map(::ttlInput))
    }

    @Test fun textFollowsTheReport() {
        val on = GuardConfig(80,128)
        assertTrue(chargeText(on,null).contains("root"))
        assertTrue(chargeText(on,GuardState(1,95,true,true,1,null)).contains("xả"))
        assertTrue(chargeText(on,GuardState(1,80,false,true,1,null)).contains("giữ"))
        assertTrue(ttlText(on,GuardState(1,80,false,true,0,"ttl1")).contains("ttl1"))
        assertTrue(ttlText(on,GuardState(1,80,false,true,0,null)).contains("chờ"))
        assertTrue(ttlText(on,GuardState(1,80,false,true,1,null)).contains("TTL 128"))
    }

    @Test fun rootStates() {
        assertEquals(RootState.READY,rootState(true,true,10))
        assertEquals(RootState.WAITING,rootState(false,false,90))
        assertEquals(RootState.MISSING,rootState(false,false,300))
        assertEquals(RootState.DENIED,rootState(false,true,90))
        assertNull(rootReason(RootState.READY))
        for (state in RootState.entries - RootState.READY) assertNotNull(rootReason(state))
    }

    @Test fun statusStrip() {
        val lost = statusChips(RootState.MISSING,QuickNetworkStatus(),null,Link.ABSENT)
        assertEquals(listOf("Lỗi","Chờ root","Chưa rõ","Mất mạng"),lost.map { it.text })
        val fine = statusChips(RootState.READY,QuickNetworkStatus(true,true),false,Link.ONLINE)
        assertEquals(listOf("Sẵn sàng","Bật","Tắt","Có mạng"),fine.map { it.text })
        // Data switched off by the owner is not a fault.
        assertNull(statusChips(RootState.READY,QuickNetworkStatus(true,false),null,Link.ABSENT).last().good)
    }

    @Test fun toolsFromOtherTabsStaySearchable() {
        assertFalse(matchTools(tools,"").any { it.icon in setOf("wifi","sim","pc","qr","route","ttl","pulse","speed") })
        assertTrue(matchTools(tools,"").any { it.icon == "home" })
        assertEquals(listOf("qr"),matchTools(tools,"mã qr").map { it.icon })
        for (tool in tools) assertTrue(tool.icon,tool.icon in symbols)
        // The author's own entries are no router tools, so they close the list.
        assertEquals(listOf("about","coffee"),matchTools(tools,"").takeLast(2).map { it.icon })
        assertEquals(tools.size,tools.map { it.name }.toSet().size)
    }

    @Test fun ttlLoaderIsStaticArm64() {
        val bytes = File("src/main/res/raw/ttl_loader").readBytes()
        val head = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x464c457f,head.getInt(0))
        assertEquals(183,head.getShort(18).toInt())
        assertTrue(bytes.size < 8192)
    }
}
