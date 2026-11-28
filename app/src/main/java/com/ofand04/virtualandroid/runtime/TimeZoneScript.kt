package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.Validation

object TimeZoneScript {
    private const val TOKEN = "'__TZ__'"

    /** Returns the script for a validated zone, or null when no override is wanted or the input is not valid. */
    fun build(template: String, zoneId: String): String? {
        val zone = zoneId.trim()
        if (zone.isEmpty() || Validation.timeZone(zone) != null) return null
        if (template.split(TOKEN).size != 2) return null
        return template.replace(TOKEN, "'$zone'")
    }
}
