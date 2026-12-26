package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class NetworkInsightsTest {
    private val nsa=ServingRadio("4G + 5G NSA",1200,3,520000,41,true,true)
    @Test fun scoreUsesOnlyServingRadio() {
        assertEquals("5G n41",signalPoint(nsa,-110,-85,20)?.band)
        assertEquals("4G B3",signalPoint(nsa.copy(connected=false),-110,-85,20)?.band)
        assertEquals("4G B3",signalPoint(nsa,-110,Int.MAX_VALUE,20)?.band)
        assertNull(signalPoint(nsa.copy(label="5G"),-110,Int.MAX_VALUE,20))
        assertNull(signalPoint(null,-95,-85,20))
        assertNull(signalPoint(nsa,Int.MAX_VALUE,Int.MAX_VALUE,null))
    }
    @Test fun signalRangeAndClarity() {
        assertEquals(0,SignalPoint("4G",-140,null).score)
        assertEquals(100,SignalPoint("5G",-60,32).score)
        assertTrue(SignalPoint("5G",-80,-3).score < SignalPoint("5G",-80,18).score)
        assertNull(signalPoint(nsa,-110,-85,Int.MAX_VALUE)?.sinr)
    }
    @Test fun placementRejectsGapsAndBandChanges() {
        val a=SignalPoint("4G B3",-90,null)
        assertNull(placement("A",listOf(a,a)))
        assertNull(placement("A",listOf(a,null,a)))
        assertNull(placement("A",listOf(a,a,a.copy(band="4G B1"))))
        assertNull(placement("A",listOf(a,a,a.copy(sinr=10))))
        assertNull(placement("  ",listOf(a,a,a)))
        assertEquals(Placement("A","4G B3",60,-90),
            placement(" A ",listOf(null,a,a.copy(rsrp=-140),a.copy(rsrp=-60))))
    }
    @Test fun lossIsNotZeroLatency() {
        assertEquals(ProbeStats(0,0,null,null,null),analyzeProbe(emptyList()))
        assertEquals(ProbeStats(2,2,null,null,null),analyzeProbe(listOf(null,null)))
        assertEquals(ProbeStats(3,1,22.0,null,24.0),analyzeProbe(listOf(20.0,null,24.0)))
    }
    @Test fun latencyAndJitterKeepOriginalOrder() {
        val result=analyzeProbe(listOf(40.0,10.0,20.0,null,50.0))
        assertEquals(ProbeStats(5,1,30.0,20.0,50.0),result)
        assertEquals(19.0,analyzeProbe((1..20).map { it.toDouble() }).p95)
    }
    @Test fun observationDoesNotInventTimeOrOutages() {
        val t=LinkTimeline()
        t.add(0,Link.UNKNOWN)
        t.add(100,Link.WAITING)
        t.add(150,Link.ONLINE)
        t.add(200,Link.ABSENT)
        t.add(220,Link.WAITING)
        t.add(300,Link.ONLINE)
        assertEquals(LinkSummary(300,150,1,100),t.summarize(400))
    }
    @Test fun windowClipsAtOneDay() {
        val t=LinkTimeline()
        t.add(0,Link.ONLINE)
        t.add(100,Link.ABSENT)
        t.add(500,Link.ONLINE)
        assertEquals(LinkSummary(86400000,86399700,0,300),t.summarize(86400200))
    }
    @Test fun boundedJournal() {
        val e=RouterEvent(1,LogGroup.NETWORK,"test")
        val rows=listOf(e)
        assertSame(rows,appendEvent(rows,e.copy(at=300)))
        assertEquals(2,appendEvent(rows,e.copy(at=300,group=LogGroup.DEVICE)).size)
        assertEquals(150,appendEvent(List(150){e},e.copy(at=5001)).size)
    }
    @Test fun radioCannotCrowdOutJournal() {
        val network=RouterEvent(1,LogGroup.NETWORK,"VPN")
        var rows=listOf(network)
        repeat(300) { rows=appendEvent(rows,RouterEvent(10_000L*(it+1),LogGroup.RADIO,"$it")) }
        assertEquals(RADIO_EVENTS+1,rows.size)
        assertEquals("299",rows.first().message)
        assertEquals(network,rows.last())
    }
    @Test fun flappingBandIsNotReported() {
        val bands=StableBand()
        repeat(40) { assertNull(bands.sample(if(it%3==0) "5G" else "4G B3",it*15_000L)) }
    }
    @Test fun heldBandIsReportedOnce() {
        val bands=StableBand()
        val seen=(0..20).mapNotNull { bands.sample("5G",it*15_000L) }
        assertEquals(listOf("5G"),seen)
        assertNull(bands.sample("4G B3",315_000L))
        assertNull(bands.sample("5G",330_000L))
        assertNull(bands.sample("5G",400_000L))
    }
    @Test fun screenOffGapRestartsHold() {
        val bands=StableBand()
        assertNull(bands.sample("5G",0))
        assertNull(bands.sample("5G",3_600_000))
        assertNull(bands.sample("5G",3_630_000))
        assertEquals("5G",bands.sample("5G",3_660_000))
    }
}
