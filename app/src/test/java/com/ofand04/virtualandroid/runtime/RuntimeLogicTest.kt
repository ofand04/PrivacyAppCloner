package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.EnvironmentState
import com.ofand04.virtualandroid.model.LocationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RuntimeLogicTest {
    @get:Rule val tmp = TemporaryFolder()
    private val id = "123e4567-e89b-42d3-a456-426614174000"

    private fun record(now: Long, phase: GuestPhase = GuestPhase.RUNNING) =
        SessionRecord(id, 1, now, 4242, phase, GuestRoute.PROXY, true, true, false)

    @Test fun idsRejectTraversal() {
        assertTrue(Ids.isValid(id))
        assertFalse(Ids.isValid("../../etc"))
        assertFalse(Ids.isValid(id.uppercase()))
    }

    @Test fun recordRoundTrips() {
        val r = record(1_000)
        assertEquals(r, SessionRecord.parse(r.encode()))
        assertNull(SessionRecord.parse("garbage"))
        assertNull(SessionRecord.parse(r.encode().replace("RUNNING", "FLYING")))
    }

    @Test fun aliveOnlyWhenFreshAndRunning() {
        assertTrue(record(10_000).isAlive(11_000))
        assertFalse(record(10_000).isAlive(10_000 + SessionRecord.STALE_AFTER_MS + 1))
        assertFalse(record(10_000, GuestPhase.STOPPED).isAlive(10_500))
    }

    @Test fun filesRoundTripAndStopRequest() {
        val dir = tmp.newFolder("env")
        assertNull(SessionFiles.read(dir))
        SessionFiles.write(dir, record(5))
        assertNotNull(SessionFiles.read(dir))
        assertFalse(SessionFiles.stopRequested(dir))
        SessionFiles.requestStop(dir)
        assertTrue(SessionFiles.stopRequested(dir))
        SessionFiles.clearStopRequest(dir)
        assertFalse(SessionFiles.stopRequested(dir))
    }

    @Test fun lifecycleDetectsCrashAndCleanStop() {
        val now = 100_000L
        val stale = record(now - 60_000)
        assertEquals(EnvironmentState.RUNNING, Lifecycle.decide(EnvironmentState.STOPPED, record(now), now, null).state)
        val crash = Lifecycle.decide(EnvironmentState.RUNNING, stale, now, null)
        assertEquals(EnvironmentState.ERROR, crash.state)
        assertEquals(Lifecycle.CRASH_MESSAGE, crash.error)
        assertEquals(EnvironmentState.STOPPED, Lifecycle.decide(EnvironmentState.RUNNING, record(now - 60_000, GuestPhase.STOPPED), now, null).state)
        assertEquals(EnvironmentState.STOPPED, Lifecycle.decide(EnvironmentState.STOPPED, null, now, null).state)
    }

    @Test fun lifecycleStartTimeout() {
        val now = 100_000L
        assertEquals(EnvironmentState.STARTING, Lifecycle.decide(EnvironmentState.STOPPED, null, now, now - 1_000).state)
        assertEquals(EnvironmentState.ERROR, Lifecycle.decide(EnvironmentState.STOPPED, null, now, now - Lifecycle.START_TIMEOUT_MS - 1).state)
    }

    @Test fun userAgentReplacesHostDevice() {
        val host = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro Build/AP4A; wv) AppleWebKit/537.36 Chrome/140.0.0.0 Mobile Safari/537.36"
        val ua = UserAgentBuilder.build(host, "13", "Guest One")!!
        assertTrue(ua.contains("(Linux; Android 13; Guest One)"))
        assertFalse(ua.contains("Pixel"))
        assertTrue(ua.contains("Chrome/140.0.0.0"))
        assertNull(UserAgentBuilder.build("Mozilla/5.0 (X11; Linux)", "13", "Guest"))
        assertTrue(UserAgentBuilder.build(host, "bad", "<x>")!!.contains("(Linux; Android 10; K)"))
    }

    @Test fun urlSanitizerAcceptsOnlyHttps() {
        assertEquals("https://example.com", UrlSanitizer.normalize("example.com"))
        assertEquals("https://example.com/a?b=1", UrlSanitizer.normalize(" https://example.com/a?b=1 "))
        assertNull(UrlSanitizer.normalize("http://example.com"))
        assertNull(UrlSanitizer.normalize("javascript:alert(1)"))
        assertNull(UrlSanitizer.normalize("file:///sdcard/x"))
        assertNull(UrlSanitizer.normalize("intent://x#Intent;end"))
        assertNull(UrlSanitizer.normalize("exa mple.com"))
        assertNull(UrlSanitizer.normalize(""))
    }

    @Test fun geolocationScriptFollowsPolicy() {
        val fixed = GeolocationScript.build(LocationPolicy.FIXED_VIRTUAL, 47.6062, -122.3321, "en-US")
        assertTrue(fixed.contains("mode='FIXED'"))
        assertTrue(fixed.contains("lat=47.606200"))
        assertTrue(fixed.contains("lon=-122.332100"))
        val denied = GeolocationScript.build(LocationPolicy.BLOCKED, 47.6, -122.3, "en-US")
        assertTrue(denied.contains("mode='BLOCKED'"))
        assertFalse(denied.contains("47.6"))
        val missing = GeolocationScript.build(LocationPolicy.FIXED_VIRTUAL, null, null, "en-US")
        assertTrue(missing.contains("mode='UNAVAILABLE'"))
        assertFalse(GeolocationScript.build(LocationPolicy.BLOCKED, null, null, "en';alert(1);'").contains("alert(1);'"))
    }
}
