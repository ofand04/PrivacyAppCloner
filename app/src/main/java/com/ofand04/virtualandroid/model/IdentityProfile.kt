package com.ofand04.virtualandroid.model

import java.util.UUID

enum class ProxyProtocol {
    HTTP_CONNECT,
    SOCKS5
}

enum class LocationPolicy {
    BLOCKED,
    FIXED_VIRTUAL,
    UNAVAILABLE
}

/** What a guest environment is allowed to do on the network. There is no silent fallback between modes. */
enum class NetworkPolicy {
    BLOCKED,
    DIRECT,
    PROXY_ONLY
}

/** Width the guest window is limited to (in dp). AUTO uses the whole window. */
enum class ViewportPreset(val widthDp: Int, val label: String) {
    AUTO(0, "Full width"),
    PHONE_SMALL(360, "Small phone"),
    PHONE_LARGE(412, "Large phone"),
    TABLET(768, "Tablet"),
    DESKTOP(1024, "Desktop")
}

enum class EnvironmentState {
    STOPPED,
    STARTING,
    RUNNING,
    ERROR
}

data class ProxySettings(
    val enabled: Boolean = false,
    val protocol: ProxyProtocol = ProxyProtocol.SOCKS5,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = ""
) {
    val hasCredentials: Boolean get() = username.isNotEmpty() || password.isNotEmpty()

    /** Never prints credentials, so accidental logging cannot leak them. */
    override fun toString(): String =
        "ProxySettings(enabled=$enabled, protocol=$protocol, host=$host, port=$port, " +
            "credentials=${if (hasCredentials) "<redacted>" else "none"})"
}

/**
 * One guest environment: its virtual identity, network policy, virtual location and last known lifecycle state.
 * (The class keeps its original name so previously stored vaults keep loading.)
 */
data class IdentityProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    /** Stored for compatibility. Browsers never reveal a manufacturer, so this is not exposed to guests. */
    val manufacturer: String = "Virtual",
    val model: String = "Guest Device",
    val androidRelease: String = GuestDefaults.DEFAULT_RELEASE,
    /** Stored for compatibility. No guest API can read it, so it is shown as not applied. */
    val wifiName: String = "",
    /** Stored for compatibility. A virtual SIM is not implemented (see README), so this is never exposed. */
    val operatorLabel: String = "Unavailable",
    val languageTag: String = "en-US",
    /** IANA zone id applied to the guest's date/time APIs. Empty means the device's genuine zone is visible. */
    val timeZoneId: String = "",
    /** Text size inside the guest browser, 50-200 percent. */
    val textZoomPercent: Int = 100,
    val viewport: ViewportPreset = ViewportPreset.AUTO,
    /** The user confirmed that Direct mode shows their real IP address. */
    val directAcknowledged: Boolean = false,
    val locationPolicy: LocationPolicy = LocationPolicy.BLOCKED,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val networkPolicy: NetworkPolicy = NetworkPolicy.PROXY_ONLY,
    val proxy: ProxySettings = ProxySettings(),
    val state: EnvironmentState = EnvironmentState.STOPPED,
    val lastStartedAtEpochMs: Long? = null,
    val lastError: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

object ProfileFactory {
    fun create(name: String): IdentityProfile {
        require(name.isNotBlank()) { "Profile name cannot be blank" }
        Validation.name(name)?.let { throw IllegalArgumentException(it) }
        return IdentityProfile(name = name.trim())
    }
}
