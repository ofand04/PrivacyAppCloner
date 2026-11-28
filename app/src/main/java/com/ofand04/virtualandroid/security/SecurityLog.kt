package com.ofand04.virtualandroid.security

enum class LogLevel { INFO, WARN, ERROR }

data class SecurityEvent(val epochMs: Long, val level: LogLevel, val message: String)

/**
 * Small in-memory ring buffer of security-relevant events. It is deliberately not written to logcat or disk.
 * Callers pass fixed messages; text is additionally stripped of control characters and truncated.
 */
class SecurityLog(private val capacity: Int = 200) {
    private val events = ArrayDeque<SecurityEvent>()

    @Synchronized
    fun record(level: LogLevel, message: String, now: Long = System.currentTimeMillis()) {
        if (events.size == capacity) events.removeFirst()
        events.addLast(SecurityEvent(now, level, sanitize(message)))
    }

    @Synchronized
    fun snapshot(): List<SecurityEvent> = events.toList().asReversed()

    @Synchronized
    fun clear() = events.clear()

    companion object {
        fun sanitize(text: String): String =
            text.filter { !it.isISOControl() }.take(200)
    }
}
