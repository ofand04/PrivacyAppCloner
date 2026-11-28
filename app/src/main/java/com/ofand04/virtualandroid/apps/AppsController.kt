package com.ofand04.virtualandroid.apps

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ofand04.virtualandroid.runtime.GateResult
import com.ofand04.virtualandroid.security.HostPermissions
import com.ofand04.virtualandroid.security.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

sealed interface AppGateUi {
    data class Checking(val label: String) : AppGateUi
    data class Result(val packageName: String, val label: String, val result: GateResult) : AppGateUi
}

/** UI state and actions for virtualized apps. Engine calls run on Dispatchers.IO; state changes happen on the main thread. */
class AppsController(context: Context, private val log: (LogLevel, String) -> Unit) {
    private val appContext = context.applicationContext
    private val backend: AppsBackend = AppsBackendFactory.create(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val available: Boolean get() = backend.available
    val unavailableReason: String? get() = backend.unavailableReason

    var guestApps by mutableStateOf<List<GuestApp>>(emptyList()); private set
    var hostApps by mutableStateOf<List<HostApp>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var showPicker by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var gate by mutableStateOf<AppGateUi?>(null); private set
    val busy = mutableStateMapOf<String, String>()

    fun refresh() {
        if (!backend.available) return
        scope.launch {
            loading = true
            val list = withContext(Dispatchers.IO) { runCatching { backend.listGuestApps() } }
            list.onSuccess { guestApps = it }
                .onFailure { message = "The engine could not list apps. It may still be starting; try again in a moment." }
            loading = false
        }
    }

    fun openPicker() {
        if (!backend.available) return
        scope.launch {
            val list = withContext(Dispatchers.IO) { runCatching { backend.listHostApps() }.getOrDefault(emptyList()) }
            hostApps = list
            showPicker = true
        }
    }

    fun installFromHost(app: HostApp) {
        if (!AppLaunchGate.isValidPackageName(app.packageName)) return
        runInstall(app.label) { backend.installFromHost(app.packageName) }
    }

    fun installFromFile(uri: Uri) {
        runInstall("APK file") {
            val dir = File(appContext.cacheDir, "incoming").apply { mkdirs() }
            val target = File(dir, UUID.randomUUID().toString() + ".apk")
            try {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > MAX_APK_BYTES) throw IOException("The file is larger than the 1 GB limit.")
                            out.write(buffer, 0, n)
                        }
                    }
                } ?: throw IOException("The file could not be opened.")
                backend.installFromFile(target)
            } catch (e: IOException) {
                InstallOutcome.Failure(e.message ?: "The file could not be read.")
            } finally {
                target.delete()
            }
        }
    }

    private fun runInstall(label: String, action: () -> InstallOutcome) {
        if (!backend.available) return
        scope.launch {
            loading = true
            val outcome = withContext(Dispatchers.IO) {
                runCatching(action).getOrElse { InstallOutcome.Failure("The engine could not install the app.") }
            }
            when (outcome) {
                is InstallOutcome.Success -> {
                    message = "$label was added."
                    log(LogLevel.INFO, "An app was added to the virtual space.")
                }
                is InstallOutcome.Failure -> {
                    message = "Could not add $label: ${outcome.reason}"
                    log(LogLevel.WARN, "Adding an app failed.")
                }
            }
            loading = false
            showPicker = false
            refresh()
        }
    }

    /** Runs the launch checks; the app only starts if nothing is blocked and the user confirms the warnings. */
    fun requestLaunch(app: GuestApp) {
        if (gate != null || busy.containsKey(app.packageName)) return
        gate = AppGateUi.Checking(app.label)
        scope.launch {
            val permissions = withContext(Dispatchers.IO) {
                runCatching { HostPermissions.requested(appContext) }.getOrDefault(listOf("unknown"))
            }
            val result = AppLaunchGate.evaluate(app.packageName, backend.available, permissions)
            if (result.blocked) log(LogLevel.WARN, "A virtual app launch was blocked by the checks.")
            gate = AppGateUi.Result(app.packageName, app.label, result)
        }
    }

    fun confirmLaunch() {
        val g = gate as? AppGateUi.Result ?: return
        gate = null
        if (g.result.blocked) return
        val ok = runCatching { backend.launch(g.packageName) }.getOrDefault(false)
        if (ok) log(LogLevel.INFO, "A virtual app was launched.")
        else message = "${g.label} could not be launched."
    }

    fun dismissGate() {
        if (gate is AppGateUi.Result) gate = null
    }

    fun stop(app: GuestApp) = background(app, "Stopping…") { backend.stop(app.packageName) }

    fun clearData(app: GuestApp) = background(app, "Clearing…") { backend.clearData(app.packageName) }

    fun remove(app: GuestApp) = background(app, "Removing…") { backend.uninstall(app.packageName) }

    private fun background(app: GuestApp, label: String, action: () -> Unit) {
        if (busy.containsKey(app.packageName)) return
        busy[app.packageName] = label
        scope.launch {
            withContext(Dispatchers.IO) { runCatching(action) }
            busy.remove(app.packageName)
            log(LogLevel.INFO, "A virtual app action finished.")
            refresh()
        }
    }

    fun onDestroy() {
        scope.cancel()
    }

    private companion object {
        const val MAX_APK_BYTES = 1024L * 1024L * 1024L
    }
}
