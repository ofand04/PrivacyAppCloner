package com.ofand04.virtualandroid.apps

import com.ofand04.virtualandroid.runtime.GateSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLaunchGateTest {
    private val internet = listOf("android.permission.INTERNET")

    private fun result(pkg: String = "com.example.app", engine: Boolean = true, perms: List<String> = internet) =
        AppLaunchGate.evaluate(pkg, engine, perms)

    @Test fun validAppNeedsConfirmationButIsNotBlocked() {
        val r = result()
        assertFalse(r.blocked)
        assertTrue(r.hasWarnings)
    }

    @Test fun networkAndIsolationAreAlwaysDisclosed() {
        val titles = result().checks.filter { it.severity == GateSeverity.WARN }.map { it.title }
        assertEquals(listOf("Network", "Isolation"), titles)
    }

    @Test fun missingEngineBlocks() {
        assertTrue(result(engine = false).blocked)
    }

    @Test fun extraHostPermissionsBlock() {
        val r = result(perms = internet + "android.permission.READ_CONTACTS")
        assertTrue(r.blocked)
        assertTrue(r.checks.first { it.title == "Device access" }.detail.contains("READ_CONTACTS"))
    }

    @Test fun packageNamesAreValidated() {
        assertTrue(AppLaunchGate.isValidPackageName("com.whatsapp"))
        assertTrue(AppLaunchGate.isValidPackageName("org.example.app_2"))
        assertFalse(AppLaunchGate.isValidPackageName("../../etc"))
        assertFalse(AppLaunchGate.isValidPackageName("nodots"))
        assertFalse(AppLaunchGate.isValidPackageName("com.example;rm -rf"))
        assertTrue(result(pkg = "bad name").blocked)
    }
}
