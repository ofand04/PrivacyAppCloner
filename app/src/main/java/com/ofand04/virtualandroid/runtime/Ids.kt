package com.ofand04.virtualandroid.runtime

object Ids {
    private val UUID_PATTERN = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    /** Environment ids become directory names, so only canonical lowercase UUIDs are accepted (no path traversal). */
    fun isValid(id: String): Boolean = UUID_PATTERN.matches(id)
}
