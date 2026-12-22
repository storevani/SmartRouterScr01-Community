package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class RecoveryPolicyTest {
    @Test fun noRepairWithoutExplicitConsentOrWhenBusy() {
        for (link in Link.entries) for (state in TunnelState.entries) {
            assertEquals(Repair.NONE,repairFor(link,true,false,false,state,false))
            assertEquals(Repair.NONE,repairFor(link,true,true,true,state,true))
            assertEquals(Repair.NONE,repairFor(link,false,true,true,state,false))
            assertEquals(Repair.NONE,repairFor(link,null,true,true,state,false))
        }
    }

    @Test fun cellularOnlyForMissingUnvalidatedLink() {
        assertEquals(Repair.CELLULAR,repairFor(Link.ABSENT,true,true,false,TunnelState.OFF,false))
        assertEquals(Repair.CELLULAR,repairFor(Link.WAITING,true,true,true,TunnelState.OFF,false))
        for (link in listOf(Link.CAPTIVE,Link.UNKNOWN))
            assertEquals(Repair.NONE,repairFor(link,true,true,true,TunnelState.OFF,false))
    }

    @Test fun vpnRequiresValidatedInternetAndFreeTunnel() {
        for (state in TunnelState.entries) {
            val expected = if(state==TunnelState.OFF) Repair.NETBIRD else Repair.NONE
            assertEquals(expected,repairFor(Link.ONLINE,true,false,true,state,false))
        }
        assertEquals(listOf(5,15,30,60,120),retrySeconds)
        assertEquals(Link.CAPTIVE,linkState(true,true,true))
        assertEquals(Link.ONLINE,linkState(true,true,false))
        assertEquals(Link.ABSENT,linkState(false,true,false))
    }
}
