package com.ofand04.virtualandroid.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object HostPermissions {
    /** Permissions this app has requested in its merged manifest. */
    fun requested(context: Context): List<String> {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        return info.requestedPermissions?.toList() ?: emptyList()
    }
}
