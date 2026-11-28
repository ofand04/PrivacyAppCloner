package com.ofand04.virtualandroid.apps

import com.ofand04.virtualandroid.runtime.GateCheck
import com.ofand04.virtualandroid.runtime.GateResult
import com.ofand04.virtualandroid.runtime.GateSeverity

/**
 * Checks that run before a virtualized app is launched. Guest apps run in this app's own processes, so they get the
 * device's network and none of the per-environment proxy, location or identity controls; the gate says so and asks for
 * confirmation instead of implying otherwise.
 */
object AppLaunchGate {
    private val PACKAGE = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    private const val INTERNET = "android.permission.INTERNET"

    fun isValidPackageName(name: String): Boolean = name.length <= 255 && PACKAGE.matches(name)

    fun evaluate(packageName: String, engineAvailable: Boolean, hostPermissions: List<String>): GateResult {
        val checks = mutableListOf<GateCheck>()

        checks += if (engineAvailable) GateCheck("App engine", GateSeverity.PASS, "The app virtualization engine is present.")
        else GateCheck("App engine", GateSeverity.BLOCK, "This build does not include the app virtualization engine.")

        checks += if (isValidPackageName(packageName)) GateCheck("Package", GateSeverity.PASS, "The package name is well formed.")
        else GateCheck("Package", GateSeverity.BLOCK, "The package name is not valid.")

        val extra = hostPermissions.filter { it != INTERNET }.map { it.substringAfterLast('.') }
        checks += if (extra.isEmpty()) {
            GateCheck(
                "Device access",
                GateSeverity.PASS,
                "This app holds only INTERNET, so guest apps cannot use location, camera, microphone, contacts, SMS or storage."
            )
        } else {
            GateCheck("Device access", GateSeverity.BLOCK, "This app holds extra permissions guest apps could use: ${extra.joinToString(", ")}.")
        }

        checks += GateCheck(
            "Network",
            GateSeverity.WARN,
            "Guest apps use the device's normal connection and show your real IP address. The per-environment proxy does not apply to them."
        )
        checks += GateCheck(
            "Isolation",
            GateSeverity.WARN,
            "Guest apps run in this app's processes under the same Android user. They are separated by app data folders, not by the operating system."
        )
        return GateResult(checks)
    }
}
