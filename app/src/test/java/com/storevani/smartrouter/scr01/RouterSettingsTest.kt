package com.storevani.smartrouter.scr01

import org.junit.Assert.*
import org.junit.Test

class RouterSettingsTest {
    private val initial = RouterSettings(1,false,true,true,80,true,500)

    @Test fun exportRoundTripsAllAllowedFields() {
        assertEquals(initial, decodeSettings(initial.encode(),RouterSettings()))
        assertEquals(RouterSettings(), decodeSettings(RouterSettings().encode(),initial))
    }

    @Test fun legacyFileDoesNotResetGuardOrScreen() {
        assertEquals(initial.copy(theme=2),
            decodeSettings("""{ "schema": 1, "theme": 2 }""",initial))
    }

    @Test fun malformedRecordsFailBeforeWriting() {
        val raw = initial.encode()
        for (text in listOf(
            raw.replace("80","101"), raw.replace("500","-1"), raw.replace("true","1"),
            raw.replace("schema\":2","schema\":3"), raw.dropLast(1),
            raw.replace("target","other"),raw.replace("target","level"),
            """{"schema":1,"theme":10}"""," ".repeat(4100)+raw
        )) assertTrue(text,runCatching { decodeSettings(text,initial) }.isFailure)
    }
}
