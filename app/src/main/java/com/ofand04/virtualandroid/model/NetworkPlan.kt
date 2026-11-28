package com.ofand04.virtualandroid.model

/** The resolved routing decision for a guest. Computed identically by the host (for display) and the guest (for enforcement). */
sealed interface NetworkPlan {
    data class Blocked(val reason: String) : NetworkPlan

    data object Direct : NetworkPlan

    data class ViaProxy(
        val scheme: String,
        val host: String,
        val port: Int,
        val username: String,
        val password: String
    ) : NetworkPlan {
        val url: String get() = "$scheme://$host:$port"
        override fun toString(): String = "ViaProxy($url, credentials=${if (username.isNotEmpty()) "<redacted>" else "none"})"
    }
}

object NetworkPlanner {
    fun resolve(policy: NetworkPolicy, proxy: ProxySettings, proxyOverrideSupported: Boolean): NetworkPlan =
        when (policy) {
            NetworkPolicy.BLOCKED -> NetworkPlan.Blocked("Network policy blocks all guest traffic.")
            NetworkPolicy.DIRECT -> NetworkPlan.Direct
            NetworkPolicy.PROXY_ONLY -> resolveProxy(proxy, proxyOverrideSupported)
        }

    private fun resolveProxy(proxy: ProxySettings, supported: Boolean): NetworkPlan {
        if (!proxy.enabled) return NetworkPlan.Blocked("Policy requires a proxy, but no proxy is enabled.")
        Validation.proxy(proxy)?.let { return NetworkPlan.Blocked("Proxy configuration is invalid: $it") }
        if (proxy.protocol == ProxyProtocol.SOCKS5 && proxy.hasCredentials) {
            return NetworkPlan.Blocked(
                "Android WebView cannot authenticate to SOCKS5 proxies. Use an HTTP proxy, or a SOCKS5 proxy without credentials."
            )
        }
        if (!supported) {
            return NetworkPlan.Blocked("This device's WebView cannot apply a per-environment proxy, so traffic is blocked instead of leaking.")
        }
        val scheme = if (proxy.protocol == ProxyProtocol.SOCKS5) "socks5" else "http"
        return NetworkPlan.ViaProxy(scheme, proxy.host.trim().lowercase(), proxy.port, proxy.username, proxy.password)
    }
}
