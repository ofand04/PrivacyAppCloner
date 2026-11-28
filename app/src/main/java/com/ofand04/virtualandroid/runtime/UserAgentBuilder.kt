package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.GuestDefaults

object UserAgentBuilder {
    private val DEVICE_PART = Regex("\\(Linux; Android [^)]*\\)")

    /**
     * Replaces the host's "(Linux; Android <release>; <model>)" segment with the virtual values.
     * Returns null when the segment is missing so the caller refuses to browse rather than expose host values.
     */
    fun build(defaultUserAgent: String, release: String, model: String): String? {
        if (!DEVICE_PART.containsMatchIn(defaultUserAgent)) return null
        val replacement = "(Linux; Android ${GuestDefaults.release(release)}; ${GuestDefaults.model(model)})"
        return DEVICE_PART.replaceFirst(defaultUserAgent, replacement)
    }
}
