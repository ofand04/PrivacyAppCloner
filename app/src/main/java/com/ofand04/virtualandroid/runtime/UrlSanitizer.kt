package com.ofand04.virtualandroid.runtime

import java.net.URI
import java.net.URISyntaxException

object UrlSanitizer {
    /** Accepts only https URLs. A bare host name gets https:// prepended. Everything else returns null. */
    fun normalize(input: String): String? {
        val t = input.trim()
        if (t.isEmpty() || t.length > 2048) return null
        if (t.any { it.isISOControl() || it.isWhitespace() }) return null
        val candidate = if (t.contains("://")) t else "https://$t"
        val uri = try {
            URI(candidate)
        } catch (e: URISyntaxException) {
            return null
        }
        if (uri.scheme?.lowercase() != "https") return null
        if (uri.host.isNullOrEmpty()) return null
        return uri.toString()
    }
}
