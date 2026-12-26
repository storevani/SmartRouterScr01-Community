package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class HomeGateTest {
    @Test fun onlySystemUiHomeTapIsRefused() {
        val main = "$STOCK.MainActivity"
        assertTrue(HomeGate.refuses(STOCK,main,null,false))
        // SCRoot restarts MHSHome with MAIN and HOME, this app opens it with MAIN.
        assertFalse(HomeGate.refuses(STOCK,main,"android.intent.action.MAIN",true))
        assertFalse(HomeGate.refuses(STOCK,main,"android.intent.action.MAIN",false))
        assertFalse(HomeGate.refuses(STOCK,"$STOCK.Other",null,false))
        assertFalse(HomeGate.refuses(ROUTER,"$ROUTER.RouterHome",null,false))
    }

    @Test fun homeCommandsNameOnlyTheTwoLaunchers() {
        assertEquals("cmd package set-home-activity --user 0 'com.storevani.smartrouter.scr01/.RouterHome'",homeCommand(true))
        assertEquals("cmd package set-home-activity --user 0 'com.samsung.android.mhshome/.MainActivity'",homeCommand(false))
    }
}
