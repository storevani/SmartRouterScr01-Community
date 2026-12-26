package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test
import com.storevani.smartrouter.scr01.TunnelState.*

class TailscaleTest {
    @Test fun explicitProtocol() {
        assertEquals("com.tailscale.ipn",Tailscale.packageName)
        assertEquals("com.tailscale.ipn.CONNECT_VPN",Tailscale.action(true))
        assertEquals("com.tailscale.ipn.DISCONNECT_VPN",Tailscale.action(false))
    }
    @Test fun independentProviders() {
        val result=parseVpnSnapshot("MISSING OFF")
        assertEquals(MISSING,result[NetBird])
        assertEquals(OFF,result[Tailscale])
        assertEquals(VpnSnapshot(OFF,MISSING),parseVpnSnapshot("OFF MISSING"))
        assertEquals(VpnSnapshot(SETUP,OFF),parseVpnSnapshot("SETUP OFF"))
    }
    @Test fun startingEitherLocksTheOther() {
        assertEquals(VpnSnapshot(STARTING,OTHER),parseVpnSnapshot("STARTING OFF"))
        assertEquals(VpnSnapshot(OTHER,STARTING),parseVpnSnapshot("OFF STARTING"))
        assertEquals(VpnSnapshot(OTHER,OTHER),parseVpnSnapshot("STARTING STARTING"))
    }
    @Test fun recoveryNeverReplacesTailscale() {
        for (reply in listOf("OTHER ACTIVE","OFF STARTING","OTHER OTHER","MANAGED MANAGED","OFF UNKNOWN")) {
            val observation=parseVpnSnapshot(reply)
            assertEquals(Repair.NONE,repairFor(Link.ONLINE,true,true,true,observation.bird,false))
            assertFalse(vpnRequestAllowed(observation.bird,true,false))
        }
    }
    @Test fun unsafeObservationsNeverToggle() {
        for (reply in listOf(null,"","OFF","ACTIVE OFF more","off OFF","OFF  OFF","ACTIVE ACTIVE","UNKNOWN OFF","OFF MANAGED")) {
            val observation=parseVpnSnapshot(reply)
            for (state in listOf(observation.bird,observation.tail)) assertFalse(canToggle(state,false))
        }
    }
    @Test fun staleRequestsAndNetworkChangesBlocked() {
        for(state in TunnelState.entries) {
            assertEquals(state==OFF,vpnRequestAllowed(state,true,false))
            assertEquals(state==ACTIVE || state==STARTING,vpnRequestAllowed(state,false,false))
            for(connect in listOf(true,false)) assertFalse(vpnRequestAllowed(state,connect,true))
        }
    }

    @Test fun onlyOneVpnIsKept() {
        val off=VpnSnapshot(TunnelState.OFF,TunnelState.OFF)
        for(p in listOf(NetBird,Tailscale)) {
            assertTrue(canMaintain(p,null,off))
            assertFalse(canMaintain(p,if(p===NetBird) Tailscale else NetBird,off))
        }
        assertTrue(canMaintain(Tailscale,null,VpnSnapshot(TunnelState.OTHER,TunnelState.ACTIVE)))
        assertFalse(canMaintain(NetBird,null,VpnSnapshot(TunnelState.OTHER,TunnelState.ACTIVE)))
        assertFalse(canMaintain(Tailscale,null,VpnSnapshot(TunnelState.OFF,TunnelState.MISSING)))
    }
}
