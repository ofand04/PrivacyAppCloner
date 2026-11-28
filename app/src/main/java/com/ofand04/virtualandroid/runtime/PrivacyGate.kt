package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.IdentityProfile
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPlan
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.Validation
import com.ofand04.virtualandroid.net.ProxyTestResult

enum class GateSeverity { PASS, WARN, BLOCK }

data class GateCheck(val title: String, val severity: GateSeverity, val detail: String)

data class GateResult(val checks: List<GateCheck>) {
    val blocked: Boolean get() = checks.any { it.severity == GateSeverity.BLOCK }
    val hasWarnings: Boolean get() = checks.any { it.severity == GateSeverity.WARN }
}

/**
 * Privacy checks that must pass before an environment is allowed to start. A BLOCK stops the start; a WARN needs the
 * user's explicit confirmation. The guest process re-checks the network plan and its inputs on its own (fail closed).
 */
object PrivacyGate {
    private const val INTERNET = "android.permission.INTERNET"

    fun evaluate(
        profile: IdentityProfile,
        storageReady: Boolean,
        hostPermissions: List<String>,
        proxyOverrideSupported: Boolean,
        proxyTest: ProxyTestResult?
    ): GateResult {
        val checks = mutableListOf<GateCheck>()

        checks += if (storageReady) GateCheck("Encrypted storage", GateSeverity.PASS, "Settings are stored encrypted.")
        else GateCheck("Encrypted storage", GateSeverity.BLOCK, "The encrypted storage is not available.")

        val extra = hostPermissions.filter { it != INTERNET }.map { it.substringAfterLast('.') }
        checks += if (extra.isEmpty()) GateCheck("App permissions", GateSeverity.PASS, "The app holds only the INTERNET permission.")
        else GateCheck("App permissions", GateSeverity.BLOCK, "The app holds extra permissions guests could use: ${extra.joinToString(", ")}.")

        val plan = NetworkPlanner.resolve(profile.networkPolicy, profile.proxy, proxyOverrideSupported)
        when (plan) {
            is NetworkPlan.Blocked ->
                checks += if (profile.networkPolicy == NetworkPolicy.BLOCKED) {
                    GateCheck("Network", GateSeverity.WARN, "All guest traffic is blocked, so no page will load.")
                } else {
                    GateCheck("Network", GateSeverity.BLOCK, plan.reason)
                }
            NetworkPlan.Direct ->
                checks += if (profile.directAcknowledged) {
                    GateCheck("Network", GateSeverity.WARN, "Direct mode: sites will see your real IP address (you acknowledged this).")
                } else {
                    GateCheck("Network", GateSeverity.BLOCK, "Direct mode shows your real IP address. Acknowledge this in Network settings first.")
                }
            is NetworkPlan.ViaProxy -> {
                checks += GateCheck("Network", GateSeverity.PASS, "Guest traffic will be routed through ${plan.host}:${plan.port}.")
                checks += when (proxyTest) {
                    null -> GateCheck("Proxy check", GateSeverity.BLOCK, "The proxy has not been tested.")
                    is ProxyTestResult.Failure -> GateCheck("Proxy check", GateSeverity.BLOCK, "Proxy test failed: ${proxyTest.reason}")
                    is ProxyTestResult.Success -> GateCheck("Proxy check", GateSeverity.PASS, "The proxy accepted a tunnel request (${proxyTest.latencyMs} ms).")
                }
            }
        }

        val identityOk = Validation.deviceText(profile.model) == null &&
            Validation.androidRelease(profile.androidRelease) == null &&
            Validation.languageTag(profile.languageTag) == null
        checks += if (identityOk) GateCheck("Virtual identity", GateSeverity.PASS, "Model, Android release and language are valid.")
        else GateCheck("Virtual identity", GateSeverity.WARN, "Some identity values are invalid. Fixed generic values will be used, never your device's.")

        checks += when (profile.locationPolicy) {
            LocationPolicy.FIXED_VIRTUAL ->
                if (Validation.latitude(profile.latitude) == null && Validation.longitude(profile.longitude) == null)
                    GateCheck("Location", GateSeverity.PASS, "A virtual location will be reported to the guest.")
                else GateCheck("Location", GateSeverity.BLOCK, "The virtual location is incomplete or out of range.")
            else -> GateCheck("Location", GateSeverity.PASS, "Location is withheld from the guest.")
        }

        val zoneError = Validation.timeZone(profile.timeZoneId)
        checks += when {
            zoneError != null -> GateCheck("Time zone", GateSeverity.BLOCK, zoneError)
            profile.timeZoneId.isNotBlank() -> GateCheck("Time zone", GateSeverity.PASS, "Virtual time zone ${profile.timeZoneId.trim()}.")
            profile.locationPolicy == LocationPolicy.FIXED_VIRTUAL ->
                GateCheck("Time zone", GateSeverity.WARN, "The device time zone is visible and may not match the virtual location.")
            else -> GateCheck("Time zone", GateSeverity.PASS, "The device time zone is used.")
        }

        checks += if (Validation.textZoom(profile.textZoomPercent) == null) GateCheck("Display", GateSeverity.PASS, "Guest text size ${profile.textZoomPercent}%.")
        else GateCheck("Display", GateSeverity.BLOCK, "The guest text size is out of range.")

        return GateResult(checks)
    }
}
