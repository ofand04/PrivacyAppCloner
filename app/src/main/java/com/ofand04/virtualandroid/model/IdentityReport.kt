package com.ofand04.virtualandroid.model

enum class IdentityKind { VIRTUAL, GENUINE, UNAVAILABLE }

data class IdentityRow(val label: String, val value: String, val kind: IdentityKind, val note: String)

/** Builds the "what does the guest actually see" table so virtual, genuine and unavailable values are never blurred. */
object IdentityReport {
    fun build(profile: IdentityProfile, plan: NetworkPlan): List<IdentityRow> {
        val rows = mutableListOf<IdentityRow>()
        rows += IdentityRow(
            "Device model", GuestDefaults.model(profile.model), IdentityKind.VIRTUAL,
            "Sent in the guest browser's User-Agent."
        )
        rows += IdentityRow(
            "Android release", GuestDefaults.release(profile.androidRelease), IdentityKind.VIRTUAL,
            "Sent in the guest browser's User-Agent."
        )
        rows += IdentityRow(
            "Language", profile.languageTag, IdentityKind.VIRTUAL,
            "Sent as Accept-Language on page loads and exposed as navigator.language."
        )
        rows += when (plan) {
            is NetworkPlan.ViaProxy -> IdentityRow(
                "Network address", "Proxy's address", IdentityKind.VIRTUAL,
                "Guest browser traffic is sent through the proxy once the guest confirms the override is active."
            )
            NetworkPlan.Direct -> IdentityRow(
                "Network address", "Your real IP address", IdentityKind.GENUINE,
                "Policy is Direct: sites see the host's connection."
            )
            is NetworkPlan.Blocked -> IdentityRow(
                "Network address", "No traffic", IdentityKind.UNAVAILABLE, plan.reason
            )
        }
        rows += when (profile.locationPolicy) {
            LocationPolicy.FIXED_VIRTUAL -> IdentityRow(
                "Location", "%.5f, %.5f".format(java.util.Locale.ROOT, profile.latitude ?: 0.0, profile.longitude ?: 0.0),
                IdentityKind.VIRTUAL, "Answered by the guest browser's geolocation API only. The device GPS is never read."
            )
            LocationPolicy.BLOCKED -> IdentityRow(
                "Location", "Permission denied", IdentityKind.UNAVAILABLE, "The guest browser reports that location access is denied."
            )
            LocationPolicy.UNAVAILABLE -> IdentityRow(
                "Location", "Position unavailable", IdentityKind.UNAVAILABLE, "The guest browser reports that no position can be determined."
            )
        }
        rows += if (profile.timeZoneId.isNotBlank() && Validation.timeZone(profile.timeZoneId) == null) {
            IdentityRow(
                "Time zone", profile.timeZoneId.trim(), IdentityKind.VIRTUAL,
                "Applied to the guest page's date and time APIs. The device clock and UTC time stay genuine."
            )
        } else {
            IdentityRow(
                "Time zone", "Same as the device", IdentityKind.GENUINE,
                "No virtual time zone is set, so sites can read the device's zone."
            )
        }
        rows += IdentityRow("WebView / Chrome version", "Same as the host WebView", IdentityKind.GENUINE, "It is the shared system WebView and cannot be changed.")
        rows += IdentityRow("Screen size, fonts, GPU", "Same as the host", IdentityKind.GENUINE, "Not modified. These values can be used to fingerprint the device.")
        rows += IdentityRow("IMEI, IMSI, serial number, Android ID", "Not accessible", IdentityKind.UNAVAILABLE, "The guest cannot read them and the app does not spoof or collect them.")
        rows += IdentityRow("SIM / carrier", "Not available", IdentityKind.UNAVAILABLE, "A virtual SIM cannot be exposed to guests or register on a network.")
        rows += IdentityRow("Wi-Fi name", "Not available", IdentityKind.UNAVAILABLE, "No guest API reads it.")
        rows += IdentityRow("Hardware attestation", "Not spoofable", IdentityKind.UNAVAILABLE, "Hardware-backed attestation cannot be faked by an app.")
        return rows
    }
}
