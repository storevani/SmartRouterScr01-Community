package com.storevani.smartrouter.scr01

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagesTest {
    @Test fun defaultAppComesFirst() {
        assertEquals("a", messagesPackage("a", "b") { true })
    }

    @Test fun anAppThatCannotOpenIsSkipped() {
        assertEquals("b", messagesPackage("a", "b") { it == "b" })
    }

    @Test fun theSystemChooserIsNotAnApp() {
        assertNull(messagesPackage(null, "android") { true })
    }

    @Test fun nothingInstalledOpensNothing() {
        assertNull(messagesPackage(null, null) { true })
    }
}
