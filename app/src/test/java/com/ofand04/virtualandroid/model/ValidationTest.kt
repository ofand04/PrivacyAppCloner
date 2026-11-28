package com.ofand04.virtualandroid.model

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidationTest {
    @Test fun nameRules() {
        assertNull(Validation.name("Work profile"))
        assertNotNull(Validation.name(""))
        assertNotNull(Validation.name("a".repeat(41)))
        assertNotNull(Validation.name("bad/name"))
    }

    @Test fun hostRules() {
        assertNull(Validation.host("proxy.example.com"))
        assertNull(Validation.host("10.0.0.1"))
        assertNotNull(Validation.host("999.1.1.1"))
        assertNotNull(Validation.host("bad host"))
        assertNotNull(Validation.host(""))
        assertNotNull(Validation.host("-bad.example.com"))
    }

    @Test fun portAndCoordinates() {
        assertNull(Validation.port(1080))
        assertNotNull(Validation.port(0))
        assertNotNull(Validation.port(70000))
        assertNull(Validation.latitude(47.6))
        assertNotNull(Validation.latitude(91.0))
        assertNotNull(Validation.latitude(Double.NaN))
        assertNotNull(Validation.longitude(null))
        assertNotNull(Validation.longitude(-181.0))
    }

    @Test fun credentialRules() {
        assertNull(Validation.credentials("", ""))
        assertNull(Validation.credentials("user", "pw"))
        assertNotNull(Validation.credentials("", "pw"))
        assertNotNull(Validation.credentials("a:b", "pw"))
        assertNotNull(Validation.credentials("user", "x".repeat(256)))
        assertNotNull(Validation.credentials("user", "bad\npw"))
    }

    @Test fun deviceValues() {
        assertNull(Validation.androidRelease("14"))
        assertNull(Validation.androidRelease("13.1"))
        assertNotNull(Validation.androidRelease("Guest profile"))
        assertNull(Validation.languageTag("en-US"))
        assertNotNull(Validation.languageTag("en_US;x"))
        assertNull(Validation.deviceText("Pixel 8"))
        assertNotNull(Validation.deviceText("<script>"))
    }
}

class ValidationDisplayTest {
    @Test fun timeZoneRules() {
        assertNull(Validation.timeZone(""))
        assertNull(Validation.timeZone("Europe/Berlin"))
        assertNull(Validation.timeZone("UTC"))
        assertNotNull(Validation.timeZone("Mars/Olympus"))
        assertNotNull(Validation.timeZone("../../etc/passwd"))
        assertNotNull(Validation.timeZone("Europe/Berlin'; alert(1); '"))
    }

    @Test fun textAndScaleRanges() {
        assertNull(Validation.textZoom(50))
        assertNull(Validation.textZoom(200))
        assertNotNull(Validation.textZoom(49))
        assertNotNull(Validation.textZoom(201))
        assertNull(Validation.uiScale(1f))
        assertNotNull(Validation.uiScale(0.5f))
        assertNotNull(Validation.uiScale(Float.NaN))
    }
}
