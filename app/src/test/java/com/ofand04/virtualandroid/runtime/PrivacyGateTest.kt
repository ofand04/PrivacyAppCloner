package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.IdentityProfile
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import com.ofand04.virtualandroid.net.ProxyTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyGateTest {
    private val internet = listOf("android.permission.INTERNET")
    private val proxy = ProxySettings(true, ProxyProtocol.HTTP_CONNECT, "proxy.example.com", 8080, "u", "secret-pw")
    private val ok = ProxyTestResult.Success(42, "ok")

    private fun eval(
        p: IdentityProfile,
        storage: Boolean = true,
        perms: List<String> = internet,
        supported: Boolean = true,
        test: ProxyTestResult? = null
    ) = PrivacyGate.evaluate(p, storage, perms, supported, test)

    private fun check(r: GateResult, title: String) = r.checks.first { it.title == title }

    @Test fun cleanProxyProfilePasses() {
        val r = eval(IdentityProfile(name = "x", proxy = proxy), test = ok)
        assertFalse(r.blocked)
        assertFalse(r.hasWarnings)
    }

    @Test fun proxyOnlyWithoutTestOrWithFailureIsBlocked() {
        val p = IdentityProfile(name = "x", proxy = proxy)
        assertTrue(eval(p, test = null).blocked)
        assertTrue(eval(p, test = ProxyTestResult.Failure("refused")).blocked)
    }

    @Test fun proxyOnlyWithoutProxyIsBlocked() {
        assertEquals(GateSeverity.BLOCK, check(eval(IdentityProfile(name = "x")), "Network").severity)
    }

    @Test fun directNeedsAcknowledgement() {
        val p = IdentityProfile(name = "x", networkPolicy = NetworkPolicy.DIRECT)
        assertEquals(GateSeverity.BLOCK, check(eval(p), "Network").severity)
        val acked = eval(p.copy(directAcknowledged = true))
        assertEquals(GateSeverity.WARN, check(acked, "Network").severity)
        assertFalse(acked.blocked)
        assertTrue(acked.hasWarnings)
    }

    @Test fun blockedPolicyOnlyWarns() {
        val r = eval(IdentityProfile(name = "x", networkPolicy = NetworkPolicy.BLOCKED))
        assertFalse(r.blocked)
        assertEquals(GateSeverity.WARN, check(r, "Network").severity)
    }

    @Test fun extraHostPermissionsBlockStart() {
        val r = eval(IdentityProfile(name = "x", proxy = proxy), perms = internet + "android.permission.READ_SMS", test = ok)
        assertTrue(r.blocked)
        assertTrue(check(r, "App permissions").detail.contains("READ_SMS"))
    }

    @Test fun unavailableStorageBlocks() {
        assertTrue(eval(IdentityProfile(name = "x", proxy = proxy), storage = false, test = ok).blocked)
    }

    @Test fun incompleteVirtualLocationAndBadZoneBlock() {
        val base = IdentityProfile(name = "x", proxy = proxy)
        assertTrue(eval(base.copy(locationPolicy = LocationPolicy.FIXED_VIRTUAL), test = ok).blocked)
        assertTrue(eval(base.copy(timeZoneId = "Mars/Olympus"), test = ok).blocked)
        assertTrue(eval(base.copy(textZoomPercent = 500), test = ok).blocked)
    }

    @Test fun virtualLocationWithoutZoneWarns() {
        val p = IdentityProfile(name = "x", proxy = proxy, locationPolicy = LocationPolicy.FIXED_VIRTUAL, latitude = 1.0, longitude = 2.0)
        assertEquals(GateSeverity.WARN, check(eval(p, test = ok), "Time zone").severity)
        assertEquals(GateSeverity.PASS, check(eval(p.copy(timeZoneId = "Asia/Tokyo"), test = ok), "Time zone").severity)
    }

    @Test fun gateTextNeverContainsCredentials() {
        val r = eval(IdentityProfile(name = "x", proxy = proxy), test = ok)
        assertFalse(r.toString().contains("secret-pw"))
    }
}
