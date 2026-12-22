package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class NetworkToolsTest {
    private val serving="LTE\nPS\nregistrationState=HOME\naccessNetworkTechnology=LTE\nmEarfcn=1700\nmBands=[]\nisNrAvailable = true\n"
    @Test fun nsaIdleKeepsLabelButNotConnectedStatus() {
        val idle=parseServing(serving+"nrState=NOT_RESTRICTED")!!
        val active=parseServing(serving+"nrState=CONNECTED")!!
        assertEquals(active.label,idle.label)
        assertFalse(idle.connected)
        assertTrue(active.connected)
        assertEquals(3,idle.lteBand)
        assertNull(active.nrBand)
        assertTrue(idle.summary(-90,-108,1).contains("sẵn sàng"))
        assertTrue(active.summary(-90,-108,1).contains("5G kém"))
        assertEquals("4G LTE",parseServing(serving+"nrState=NONE")!!.label)
    }
    @Test fun nrBandMustBeReported() {
        val sample=serving+"nrState=CONNECTED\nNR\nmNrarfcn=520002\nmBands=[41]"
        assertEquals(41,parseServing(sample)!!.nrBand)
        assertEquals(520002,parseServing(sample)!!.nr)
        assertNull(parseServing(sample.replace("CONNECTED","NOT_RESTRICTED"))!!.nr)
        assertNull(parseServing(sample.replace("[41]","[38, 41]"))!!.nrBand)
        assertNull(lteBand(Int.MAX_VALUE))
        assertEquals("chưa có mẫu",quality(Int.MAX_VALUE))
        assertEquals("trung bình",quality(-80,2))
    }
    @Test fun clientsJoinedOnlyByCurrentMac() {
        val mac="02:00:00:00:AA:BB"
        val ap=parseRadio("state=ENABLED\nfreq=5200\nchannel=40\nnum_sta[0]=1\nstation=$mac\nsignal=-56")!!
        val row="${mac.lowercase()},192.0.2.2,${b64("Máy thử")};"
        val data=ap.withDetails(row,"").stations!!.single()
        assertEquals("Máy thử",data.hostname)
        assertEquals("192.0.2.2",data.ip)
        assertEquals(mac,data.mac)
        assertNull(ap.withDetails(row.replace("aa:bb","ab:cd"),"").stations!!.single().ip)
        assertNull(ap.withDetails(row.replace("192.0.2.2","999.0.0.1"),"").stations!!.single().ip)
        assertEquals("192.0.2.4",ap.withDetails("","$mac 192.0.2.4").stations!!.single().ip)
    }
    @Test fun vpnDoesNotDisplaceOtherTunnels() {
        assertFalse(canToggle(TunnelState.OTHER,false))
        assertFalse(canToggle(TunnelState.ACTIVE,true))
        assertFalse(canToggle(TunnelState.UNKNOWN,false))
        assertTrue(canToggle(TunnelState.OFF,false))
    }
    @Test fun separateMobileDeltas() {
        val rate=measure(Counters(0,500,500),Counters(1000,25000500,125500))!!
        assertEquals(200f,rate.down,.001f)
        assertEquals(1f,rate.up,.001f)
    }
    @Test fun dataBudgetAndSharedInterval() {
        listOf(1,8,32).forEach {
            val plan=probePlan(it)
            assertEquals(3*it,plan.totalMiB)
            assertEquals(0,plan.downMiB%plan.lanes)
            assertEquals(0,plan.upMiB%plan.lanes)
        }
        assertEquals(200.0,aggregateSpeed(25000000,25000000,1000000000),0.0001)
        assertThrows(java.io.IOException::class.java){ aggregateSpeed(23,24,10) }
    }
}
