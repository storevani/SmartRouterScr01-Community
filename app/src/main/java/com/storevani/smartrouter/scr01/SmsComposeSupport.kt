package com.storevani.smartrouter.scr01

internal enum class SmsComposerStatus {
    Available, NoComposer, UnsupportedDevice, UnverifiedDevice, OpenFailed
}

internal fun smsComposerStatus(
    hasHandler: Boolean,
    deviceSupportsSms: () -> Boolean?
): SmsComposerStatus {
    if (!hasHandler) return SmsComposerStatus.NoComposer
    return when (deviceSupportsSms()) {
        true -> SmsComposerStatus.Available
        false -> SmsComposerStatus.UnsupportedDevice
        null -> SmsComposerStatus.UnverifiedDevice
    }
}
