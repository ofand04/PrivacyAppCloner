package com.ofand04.virtualandroid.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityReportTest {
    private fun rows(p: IdentityProfile, plan: NetworkPlan) = IdentityReport.build(p, plan).associateBy { it.label }

    @Test fun hardwareIdentifiersAreAlwaysUnavailable() {
        val r = rows(IdentityProfile(name = "x"), NetworkPlan.Direct)
        assertEquals(IdentityKind.UNAVAILABLE, r["IMEI, IMSI, serial number, Android ID"]!!.kind)
        assertEquals(IdentityKind.UNAVAILABLE, r["SIM / carrier"]!!.kind)
        assertEquals(IdentityKind.UNAVAILABLE, r["Hardware attestation"]!!.kind)
        assertEquals(IdentityKind.GENUINE, r["WebView / Chrome version"]!!.kind)
    }

    @Test fun directNetworkIsMarkedGenuine() {
        assertEquals(IdentityKind.GENUINE, rows(IdentityProfile(name = "x"), NetworkPlan.Direct)["Network address"]!!.kind)
    }

    @Test fun invalidModelShowsGenericValueNotHostValue() {
        val r = rows(IdentityProfile(name = "x", model = "<bad>", androidRelease = "Guest profile"), NetworkPlan.Direct)
        assertEquals(GuestDefaults.GENERIC_MODEL, r["Device model"]!!.value)
        assertEquals(GuestDefaults.GENERIC_RELEASE, r["Android release"]!!.value)
    }

    @Test fun locationRowFollowsPolicy() {
        val fixed = IdentityProfile(name = "x", locationPolicy = LocationPolicy.FIXED_VIRTUAL, latitude = 1.0, longitude = 2.0)
        assertEquals(IdentityKind.VIRTUAL, rows(fixed, NetworkPlan.Direct)["Location"]!!.kind)
        assertTrue(rows(IdentityProfile(name = "x"), NetworkPlan.Direct)["Location"]!!.kind == IdentityKind.UNAVAILABLE)
    }

    @Test fun timeZoneRowFollowsSetting() {
        assertEquals(IdentityKind.GENUINE, rows(IdentityProfile(name = "x"), NetworkPlan.Direct)["Time zone"]!!.kind)
        val virtual = rows(IdentityProfile(name = "x", timeZoneId = "Asia/Tokyo"), NetworkPlan.Direct)["Time zone"]!!
        assertEquals(IdentityKind.VIRTUAL, virtual.kind)
        assertEquals("Asia/Tokyo", virtual.value)
        assertEquals(IdentityKind.GENUINE, rows(IdentityProfile(name = "x", timeZoneId = "Nope/Nope"), NetworkPlan.Direct)["Time zone"]!!.kind)
    }
}
