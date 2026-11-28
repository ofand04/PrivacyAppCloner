package com.ofand04.virtualandroid.model

/** Input validation shared by the UI, the storage layer and the guest process. Each function returns an error message or null. */
object Validation {
    private val NAME = Regex("^[\\p{L}\\p{N} ._()+-]{1,40}$")
    private val DEVICE_TEXT = Regex("^[A-Za-z0-9 ._+-]{1,40}$")
    private val RELEASE = Regex("^\\d{1,2}(\\.\\d{1,2}){0,2}$")
    private val LANGUAGE = Regex("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,2}$")
    private val HOST_LABEL = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$")
    private val IPV4 = Regex("^(25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}$")
    private val ZONE_ID = Regex("^[A-Za-z]+(/[A-Za-z0-9_+-]+){0,2}$")
    private const val MAX_CREDENTIAL_BYTES = 255

    fun name(value: String): String? {
        val t = value.trim()
        return when {
            t.isEmpty() -> "Name cannot be empty."
            !NAME.matches(t) -> "Use 1–40 letters, digits, spaces or . _ - ( ) +"
            else -> null
        }
    }

    fun deviceText(value: String): String? =
        if (DEVICE_TEXT.matches(value.trim())) null else "Use 1–40 letters, digits, spaces or . _ - +"

    fun androidRelease(value: String): String? =
        if (RELEASE.matches(value.trim())) null else "Use a version such as 14 or 13.1"

    fun languageTag(value: String): String? =
        if (LANGUAGE.matches(value.trim())) null else "Use a language tag such as en-US or de"

    fun host(value: String): String? {
        val h = value.trim().lowercase()
        if (h.isEmpty()) return "Proxy host is required."
        if (h.length > 253) return "Proxy host is too long."
        if (h.all { it.isDigit() || it == '.' }) {
            return if (IPV4.matches(h)) null else "Not a valid IPv4 address."
        }
        return if (h.split('.').all { HOST_LABEL.matches(it) }) null
        else "Use a host name or IPv4 address (IPv6 literals are not supported)."
    }

    fun port(value: Int): String? =
        if (value in 1..65535) null else "Port must be between 1 and 65535."

    fun latitude(value: Double?): String? = when {
        value == null || value.isNaN() || value.isInfinite() -> "Latitude is required."
        value < -90.0 || value > 90.0 -> "Latitude must be between -90 and 90."
        else -> null
    }

    fun longitude(value: Double?): String? = when {
        value == null || value.isNaN() || value.isInfinite() -> "Longitude is required."
        value < -180.0 || value > 180.0 -> "Longitude must be between -180 and 180."
        else -> null
    }

    fun credentials(username: String, password: String): String? {
        if (username.isEmpty() && password.isEmpty()) return null
        if (username.isEmpty()) return "A password needs a username."
        if (username.contains(':')) return "The username cannot contain a colon."
        if (username.toByteArray(Charsets.UTF_8).size > MAX_CREDENTIAL_BYTES ||
            password.toByteArray(Charsets.UTF_8).size > MAX_CREDENTIAL_BYTES
        ) return "Credentials are limited to 255 bytes each."
        if ((username + password).any { it.code < 0x20 || it.code == 0x7f }) {
            return "Credentials cannot contain control characters."
        }
        return null
    }

    fun proxy(settings: ProxySettings): String? =
        host(settings.host) ?: port(settings.port) ?: credentials(settings.username, settings.password)

    /** An empty id is valid and means "keep the device's genuine time zone". */
    fun timeZone(value: String): String? {
        val v = value.trim()
        if (v.isEmpty()) return null
        if (!ZONE_ID.matches(v)) return "Use a zone id such as Europe/Berlin."
        return if (java.time.ZoneId.getAvailableZoneIds().contains(v)) null else "Unknown time zone."
    }

    fun textZoom(value: Int): String? =
        if (value in 50..200) null else "Text size must be between 50% and 200%."

    fun uiScale(value: Float): String? =
        if (!value.isNaN() && value in 0.8f..1.6f) null else "Scale must be between 80% and 160%."
}
