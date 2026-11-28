package com.ofand04.virtualandroid.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeZoneScriptTest {
    private val template = "(function(){var TZ = '__TZ__'; /* body */})();"

    @Test fun validZoneIsSubstitutedExactlyOnce() {
        val s = TimeZoneScript.build(template, " Asia/Tokyo ")!!
        assertTrue(s.contains("var TZ = 'Asia/Tokyo';"))
        assertEquals(1, s.split("Asia/Tokyo").size - 1)
    }

    @Test fun emptyOrInvalidZoneMeansNoOverride() {
        assertNull(TimeZoneScript.build(template, ""))
        assertNull(TimeZoneScript.build(template, "Mars/Olympus"))
        assertNull(TimeZoneScript.build(template, "Europe/Berlin'; alert(1); '"))
    }

    @Test fun brokenTemplateIsRejected() {
        assertNull(TimeZoneScript.build("no token here", "UTC"))
        assertNotNull(TimeZoneScript.build(template, "UTC"))
    }
}
