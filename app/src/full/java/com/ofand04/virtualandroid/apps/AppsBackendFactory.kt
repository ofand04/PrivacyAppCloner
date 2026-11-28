package com.ofand04.virtualandroid.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.ofand04.virtualandroid.engine.VirtualCore
import java.io.File

object AppsBackendFactory {
    fun create(context: Context): AppsBackend = EngineAppsBackend(context)
}

/** Engine-backed implementation. All guest apps live in virtual user 0. */
private class EngineAppsBackend(private val context: Context) : AppsBackend {
    private val userId = 0

    override val available: Boolean get() = EngineHost.attached
    override val unavailableReason: String?
        get() = if (EngineHost.attached) null else "The app engine did not start on this device. Check Security for details."

    override fun listGuestApps(): List<GuestApp> {
        val pm = VirtualCore.getPackageManager()
        val apps = VirtualCore.get().getInstalledApplications(0, userId) ?: return emptyList()
        return apps.map { info ->
            val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
            GuestApp(info.packageName, label)
        }.sortedBy { it.label.lowercase() }
    }

    override fun listHostApps(): List<HostApp> {
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(query, 0)
        }
        return resolved.mapNotNull { ri ->
            val app = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
            val systemOnly = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (app.packageName == context.packageName || systemOnly) null
            else HostApp(app.packageName, ri.loadLabel(pm).toString())
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    override fun installFromHost(packageName: String): InstallOutcome = outcome(VirtualCore.get().installPackageAsUser(packageName, userId))

    override fun installFromFile(file: File): InstallOutcome = outcome(VirtualCore.get().installPackageAsUser(file, userId))

    private fun outcome(result: com.ofand04.virtualandroid.engine.entity.pm.InstallResult?): InstallOutcome =
        if (result != null && result.success) InstallOutcome.Success(result.packageName ?: "")
        else InstallOutcome.Failure(result?.msg ?: "The engine did not give a reason.")

    override fun launch(packageName: String): Boolean = VirtualCore.get().launchApk(packageName, userId)

    override fun stop(packageName: String) = VirtualCore.get().stopPackage(packageName, userId)

    override fun uninstall(packageName: String) = VirtualCore.get().uninstallPackageAsUser(packageName, userId)

    override fun clearData(packageName: String) = VirtualCore.get().clearPackage(packageName, userId)
}
