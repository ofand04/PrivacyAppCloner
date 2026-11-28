package com.ofand04.virtualandroid.runtime

enum class GuestPhase { RUNNING, STOPPED }

enum class GuestRoute { PENDING, BLOCKED, DIRECT, PROXY }

/** Heartbeat written by a guest process and read by the host. It is the only channel from guest to host. */
data class SessionRecord(
    val envId: String,
    val slot: Int,
    val epochMs: Long,
    val pid: Int,
    val phase: GuestPhase,
    val route: GuestRoute,
    val proxyOverrideSupported: Boolean,
    val docStartScriptSupported: Boolean,
    val locationApplied: Boolean
) {
    fun isAlive(now: Long): Boolean =
        phase == GuestPhase.RUNNING && now - epochMs <= STALE_AFTER_MS && epochMs - now <= CLOCK_SKEW_MS

    fun encode(): String = listOf(
        envId, slot, epochMs, pid, phase.name, route.name,
        proxyOverrideSupported, docStartScriptSupported, locationApplied
    ).joinToString("\n")

    companion object {
        const val HEARTBEAT_INTERVAL_MS = 2_000L
        const val STALE_AFTER_MS = 7_000L
        private const val CLOCK_SKEW_MS = 5_000L

        fun parse(text: String): SessionRecord? {
            val lines = text.trim().split("\n")
            if (lines.size != 9 || !Ids.isValid(lines[0])) return null
            return try {
                SessionRecord(
                    envId = lines[0],
                    slot = lines[1].toInt(),
                    epochMs = lines[2].toLong(),
                    pid = lines[3].toInt(),
                    phase = GuestPhase.valueOf(lines[4]),
                    route = GuestRoute.valueOf(lines[5]),
                    proxyOverrideSupported = bool(lines[6]),
                    docStartScriptSupported = bool(lines[7]),
                    locationApplied = bool(lines[8])
                )
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        private fun bool(s: String): Boolean = when (s) {
            "true" -> true
            "false" -> false
            else -> throw IllegalArgumentException("bad boolean")
        }
    }
}
