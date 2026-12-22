package com.storevani.smartrouter.scr01

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsComposeSupportTest {
    @Test fun stockFirmwareWithoutHandlerDoesNotInspectTelephony() {
        assertEquals(SmsComposerStatus.NoComposer, smsComposerStatus(false) {
            error("Do not inspect telephony when no composer can open")
        })
    }

    @Test fun composerAndDeviceCapabilityEnableOpening() {
        assertEquals(SmsComposerStatus.Available, smsComposerStatus(true) { true })
    }

    @Test fun composerAloneDoesNotProveSmsSupport() {
        assertEquals(SmsComposerStatus.UnsupportedDevice, smsComposerStatus(true) { false })
    }

    @Test fun missingCapabilityIsNotTreatedAsSupported() {
        assertEquals(SmsComposerStatus.UnverifiedDevice, smsComposerStatus(true) { null })
    }
}
