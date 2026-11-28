package com.ofand04.virtualandroid.apps

import android.content.Context
import android.util.Log
import com.ofand04.virtualandroid.engine.VirtualCore
import com.ofand04.virtualandroid.engine.app.configuration.ClientConfiguration

/** Configuration handed to the engine. Every optional behaviour that widens access or hides the sandbox is off. */
private class HostConfiguration(private val hostPackage: String) : ClientConfiguration() {
    override fun getHostPackageName(): String = hostPackage
    override fun isHideRoot(): Boolean = false
    override fun isEnableDaemonService(): Boolean = false
    override fun isUseVpnNetwork(): Boolean = false
    override fun isDisableFlagSecure(): Boolean = false
    override fun requestInstallPackage(file: java.io.File, userId: Int): Boolean = false
}

/** Starts the engine in the processes that need it. A failure is contained and leaves the rest of the app working. */
object EngineHost {
    private const val TAG = "EngineHost"

    @Volatile
    var attached: Boolean = false
        private set

    fun attach(base: Context, processName: String?) {
        if (processName != null && processName.contains(":guest")) return
        try {
            VirtualCore.get().doAttachBaseContext(base, HostConfiguration(base.packageName))
            attached = true
        } catch (t: Throwable) {
            Log.w(TAG, "The engine could not attach (${t.javaClass.simpleName}).")
        }
    }

    fun create() {
        if (!attached) return
        try {
            VirtualCore.get().doCreate()
        } catch (t: Throwable) {
            Log.w(TAG, "The engine could not finish starting (${t.javaClass.simpleName}).")
        }
    }
}
