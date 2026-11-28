package com.ofand04.virtualandroid.model

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileFactoryTest {
    @Test
    fun profilesReceiveIndependentIdentifiers() {
        val first = ProfileFactory.create("Work")
        val second = ProfileFactory.create("Personal")
        assertNotEquals(first.id, second.id)
    }

    @Test
    fun profilesDefaultToBlockedLocationAndDisabledProxy() {
        val profile = ProfileFactory.create("Private")
        assertEquals(LocationPolicy.BLOCKED, profile.locationPolicy)
        assertEquals(false, profile.proxy.enabled)
        assertEquals(NetworkPolicy.PROXY_ONLY, profile.networkPolicy)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankProfileNamesAreRejected() {
        ProfileFactory.create("   ")
    }
}
