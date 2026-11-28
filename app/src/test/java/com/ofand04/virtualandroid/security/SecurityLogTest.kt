package com.ofand04.virtualandroid.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SecurityLogTest {
    @Test fun ringBufferKeepsNewestFirst() {
        val log = SecurityLog(capacity = 3)
        (1..5).forEach { log.record(LogLevel.INFO, "m$it", now = it.toLong()) }
        assertEquals(listOf("m5", "m4", "m3"), log.snapshot().map { it.message })
    }

    @Test fun controlCharactersAreStrippedAndLengthIsCapped() {
        val log = SecurityLog()
        log.record(LogLevel.WARN, "a\nb\u0000" + "x".repeat(500))
        val m = log.snapshot().single().message
        assertFalse(m.contains('\n'))
        assertEquals(200, m.length)
    }
}
