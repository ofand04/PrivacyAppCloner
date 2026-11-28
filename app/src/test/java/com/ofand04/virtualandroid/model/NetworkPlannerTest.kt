package com.ofand04.virtualandroid.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkPlannerTest {
    private val good = ProxySettings(true, ProxyProtocol.HTTP_CONNECT, "Proxy.Example.com", 8080, "u", "secret-pw")

    @Test fun blockedPolicyBlocks() {
        assertTrue(NetworkPlanner.resolve(NetworkPolicy.BLOCKED, good, true) is NetworkPlan.Blocked)
    }

    @Test fun directPolicyIsDirect() {
        assertEquals(NetworkPlan.Direct, NetworkPlanner.resolve(NetworkPolicy.DIRECT, ProxySettings(), true))
    }

    @Test fun proxyOnlyNeverFallsBackToDirect() {
        assertTrue(NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, ProxySettings(), true) is NetworkPlan.Blocked)
        assertTrue(NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, good.copy(host = "bad host"), true) is NetworkPlan.Blocked)
        assertTrue(NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, good, false) is NetworkPlan.Blocked)
    }

    @Test fun socks5WithCredentialsIsBlocked() {
        val plan = NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, good.copy(protocol = ProxyProtocol.SOCKS5), true)
        assertTrue(plan is NetworkPlan.Blocked)
    }

    @Test fun validProxyResolvesWithNormalisedHost() {
        val plan = NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, good, true) as NetworkPlan.ViaProxy
        assertEquals("http://proxy.example.com:8080", plan.url)
        val socks = NetworkPlanner.resolve(
            NetworkPolicy.PROXY_ONLY, ProxySettings(true, ProxyProtocol.SOCKS5, "10.0.0.2", 1080), true
        ) as NetworkPlan.ViaProxy
        assertEquals("socks5://10.0.0.2:1080", socks.url)
    }

    @Test fun passwordsNeverAppearInToString() {
        val plan = NetworkPlanner.resolve(NetworkPolicy.PROXY_ONLY, good, true)
        assertFalse(plan.toString().contains("secret-pw"))
        assertFalse(good.toString().contains("secret-pw"))
        assertFalse(IdentityProfile(name = "x", proxy = good).toString().contains("secret-pw"))
    }
}
