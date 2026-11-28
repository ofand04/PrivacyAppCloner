package com.ofand04.virtualandroid.apps

import java.io.File

data class GuestApp(val packageName: String, val label: String)

data class HostApp(val packageName: String, val label: String)

sealed interface InstallOutcome {
    data class Success(val packageName: String) : InstallOutcome
    data class Failure(val reason: String) : InstallOutcome
}

/**
 * What the dashboard needs from an app-virtualization engine. The "lite" build ships a backend that reports itself as
 * unavailable; the "full" build ships the engine-backed implementation. All methods block and must run off the main thread
 * except [launch], which starts an activity.
 */
interface AppsBackend {
    val available: Boolean
    val unavailableReason: String?

    fun listGuestApps(): List<GuestApp>
    fun listHostApps(): List<HostApp>
    fun installFromHost(packageName: String): InstallOutcome
    fun installFromFile(file: File): InstallOutcome
    fun launch(packageName: String): Boolean
    fun stop(packageName: String)
    fun uninstall(packageName: String)
    fun clearData(packageName: String)
}
