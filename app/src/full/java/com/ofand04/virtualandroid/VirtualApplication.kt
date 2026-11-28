package com.ofand04.virtualandroid

import android.app.Application
import android.content.Context
import com.ofand04.virtualandroid.apps.EngineHost

/**
 * Application for the full build. The engine must attach in every process that hosts virtualized apps, so this runs
 * in the main process and in the engine's own processes. The guest-browser processes (":guestN") are skipped.
 */
class VirtualApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        EngineHost.attach(base, Application.getProcessName())
    }

    override fun onCreate() {
        super.onCreate()
        EngineHost.create()
    }
}
