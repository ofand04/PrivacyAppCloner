package com.ofand04.virtualandroid.apps

import android.content.Context
import java.io.File

/** The "lite" build has no app virtualization engine. */
object AppsBackendFactory {
    fun create(@Suppress("UNUSED_PARAMETER") context: Context): AppsBackend = object : AppsBackend {
        override val available = false
        override val unavailableReason: String =
            "This is the lite build, which runs guest browsers only. Install the full build to virtualize apps."

        override fun listGuestApps(): List<GuestApp> = emptyList()
        override fun listHostApps(): List<HostApp> = emptyList()
        override fun installFromHost(packageName: String): InstallOutcome = InstallOutcome.Failure(unavailableReason)
        override fun installFromFile(file: File): InstallOutcome = InstallOutcome.Failure(unavailableReason)
        override fun launch(packageName: String) = false
        override fun stop(packageName: String) = Unit
        override fun uninstall(packageName: String) = Unit
        override fun clearData(packageName: String) = Unit
    }
}
