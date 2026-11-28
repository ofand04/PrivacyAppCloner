package com.ofand04.virtualandroid.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ofand04.virtualandroid.data.EncryptedProfileStore
import com.ofand04.virtualandroid.guest.GuestLaunchConfig
import com.ofand04.virtualandroid.model.EnvironmentState
import com.ofand04.virtualandroid.model.IdentityProfile
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPlan
import com.ofand04.virtualandroid.model.NetworkPlanner
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.ProfileFactory
import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import com.ofand04.virtualandroid.model.Validation
import com.ofand04.virtualandroid.model.ViewportPreset
import com.ofand04.virtualandroid.net.ProxyTestResult
import com.ofand04.virtualandroid.net.ProxyTester
import com.ofand04.virtualandroid.runtime.EnvironmentManager
import com.ofand04.virtualandroid.runtime.GateResult
import com.ofand04.virtualandroid.runtime.Lifecycle
import com.ofand04.virtualandroid.runtime.PrivacyGate
import com.ofand04.virtualandroid.runtime.ResourceInfo
import com.ofand04.virtualandroid.runtime.SessionRecord
import com.ofand04.virtualandroid.runtime.StartResult
import com.ofand04.virtualandroid.security.HostPermissions
import com.ofand04.virtualandroid.security.LogLevel
import com.ofand04.virtualandroid.security.SecurityLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class LoadPhase { LOADING, READY, STORAGE_ERROR }

data class EnvironmentView(
    val profile: IdentityProfile,
    val state: EnvironmentState,
    val record: SessionRecord?,
    val resources: ResourceInfo?
)

sealed interface ProxyUiState {
    data object Testing : ProxyUiState
    data class Done(val result: ProxyTestResult) : ProxyUiState
}

sealed interface GateUi {
    data class Checking(val envName: String) : GateUi
    data class Result(val envId: String, val envName: String, val result: GateResult) : GateUi
}

/** Single source of truth for the host UI. All state changes happen on the main thread; IO runs on Dispatchers.IO. */
class AppController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = EncryptedProfileStore(appContext)
    private val manager = EnvironmentManager(appContext)
    private val saveMutex = Mutex()
    private val refreshMutex = Mutex()
    val securityLog = SecurityLog()
    private val uiPrefs = UiPrefs(appContext)

    var phase by mutableStateOf(LoadPhase.LOADING); private set
    var storageError by mutableStateOf<String?>(null); private set
    var environments by mutableStateOf<List<EnvironmentView>>(emptyList()); private set
    var selectedId by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var logTick by mutableIntStateOf(0); private set
    var currentFontScale by mutableFloatStateOf(uiPrefs.fontScale); private set
    var currentUiScale by mutableFloatStateOf(uiPrefs.uiScale); private set
    var gate by mutableStateOf<GateUi?>(null); private set
    val busy = mutableStateMapOf<String, String>()
    val proxyTests = mutableStateMapOf<String, ProxyUiState>()

    private var profiles: List<IdentityProfile> = emptyList()
    private val startingSince = mutableMapOf<String, Long>()
    private val storageCache = mutableMapOf<String, Long>()
    private var pollJob: Job? = null
    private var tick = 0

    val selected: EnvironmentView?
        get() = environments.firstOrNull { it.profile.id == selectedId } ?: environments.firstOrNull()

    private fun log(level: LogLevel, text: String) {
        securityLog.record(level, text)
        logTick++
    }

    fun logEvent(level: LogLevel, text: String) = log(level, text)

    fun clearLog() {
        securityLog.clear()
        logTick++
    }

    fun load() {
        scope.launch {
            phase = LoadPhase.LOADING
            val loaded = withContext(Dispatchers.IO) { runCatching { store.load() } }
            loaded.onSuccess {
                profiles = it
                phase = LoadPhase.READY
                log(LogLevel.INFO, "Encrypted environment storage opened (${it.size} environments).")
                refreshOnce()
            }.onFailure {
                storageError = "The encrypted storage could not be opened (the key is unavailable or the file is damaged). " +
                    "Nothing was changed. You can reset storage, which permanently deletes all environments."
                phase = LoadPhase.STORAGE_ERROR
                log(LogLevel.ERROR, "Encrypted environment storage could not be opened.")
            }
        }
    }

    fun resetStorage() {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { manager.wipeAll() }
                runCatching { store.destroy() }
            }
            profiles = emptyList()
            environments = emptyList()
            startingSince.clear()
            storageError = null
            phase = LoadPhase.READY
            log(LogLevel.WARN, "Storage was reset by the user; all environments were deleted.")
        }
    }

    fun onResume() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                refreshOnce()
                delay(2_000)
            }
        }
    }

    fun onPause() {
        pollJob?.cancel()
    }

    fun onDestroy() {
        scope.cancel()
    }

    private suspend fun refreshOnce(): Unit = refreshMutex.withLock {
        if (phase != LoadPhase.READY) return@withLock
        tick++
        val snapshot = profiles
        val includeStorage = tick % 5 == 1
        val cache = storageCache.toMap()
        val records = withContext(Dispatchers.IO) {
            snapshot.associate { it.id to manager.readRecord(it.id) }
        }
        val now = System.currentTimeMillis()
        var changed = false
        val states = mutableMapOf<String, EnvironmentState>()
        val updated = snapshot.map { p ->
            val decision = Lifecycle.decide(p.state, records[p.id], now, startingSince[p.id])
            if (decision.state != EnvironmentState.STARTING) startingSince.remove(p.id)
            states[p.id] = decision.state
            if (decision.state != p.state && decision.state != EnvironmentState.STARTING) {
                if (decision.state == EnvironmentState.ERROR) {
                    log(LogLevel.WARN, "Environment ${p.id.take(8)} stopped unexpectedly or failed to start.")
                }
                changed = true
                p.copy(
                    state = decision.state,
                    lastError = decision.error,
                    lastStartedAtEpochMs = if (decision.state == EnvironmentState.RUNNING) (p.lastStartedAtEpochMs ?: now) else p.lastStartedAtEpochMs
                )
            } else p
        }
        if (changed) {
            // Keep any edits made while we were reading: merge only lifecycle fields into the current list.
            val byId = updated.associateBy { it.id }
            profiles = profiles.map { cur ->
                val u = byId[cur.id]
                if (u != null) cur.copy(state = u.state, lastError = u.lastError, lastStartedAtEpochMs = u.lastStartedAtEpochMs) else cur
            }
            persist()
        }
        val resources = withContext(Dispatchers.IO) {
            updated.associate { p ->
                p.id to runCatching {
                    manager.resources(p.id, p.lastStartedAtEpochMs, records[p.id], includeStorage, cache[p.id] ?: 0L)
                }.getOrNull()
            }
        }
        resources.forEach { (id, r) -> if (r != null) storageCache[id] = r.storageBytes }
        val views = profiles.map { p ->
            EnvironmentView(p, states[p.id] ?: p.state, records[p.id], resources[p.id])
        }
        environments = views
        if (selectedId == null || views.none { it.profile.id == selectedId }) selectedId = views.firstOrNull()?.profile?.id
    }

    private fun persist() {
        val snapshot = profiles
        scope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { runCatching { store.save(snapshot) } }
                    .onFailure { message = "Saving to encrypted storage failed. Recent changes may be lost." }
            }
        }
    }

    private fun profile(id: String) = profiles.firstOrNull { it.id == id }

    private fun replace(id: String, transform: (IdentityProfile) -> IdentityProfile) {
        profiles = profiles.map { if (it.id == id) transform(it) else it }
        persist()
        scope.launch { refreshOnce() }
    }

    // ---- environment management -------------------------------------------------------------------------

    fun create(name: String): String? {
        if (phase != LoadPhase.READY) return "Storage is not available."
        Validation.name(name)?.let { return it }
        val p = ProfileFactory.create(name)
        profiles = profiles + p
        persist()
        selectedId = p.id
        scope.launch {
            withContext(Dispatchers.IO) { manager.ensureDir(p.id) }
            refreshOnce()
        }
        log(LogLevel.INFO, "Environment ${p.id.take(8)} created.")
        return null
    }

    /** Runs the privacy checks and starts the environment only if they pass (and the user accepts any warnings). */
    fun requestStart(id: String) {
        val current = environments.firstOrNull { it.profile.id == id }?.state
        if (current == EnvironmentState.RUNNING || current == EnvironmentState.STARTING) return
        beginGate(id)
    }

    private fun beginGate(id: String) {
        val p = profile(id) ?: return
        if (phase != LoadPhase.READY || busy.containsKey(id) || gate != null) return
        gate = GateUi.Checking(p.name)
        scope.launch {
            val result = evaluateGate(p)
            if (result.blocked) {
                log(LogLevel.WARN, "Start of ${id.take(8)} was blocked by the privacy checks.")
                gate = GateUi.Result(id, p.name, result)
            } else if (result.hasWarnings) {
                gate = GateUi.Result(id, p.name, result)
            } else {
                gate = null
                startNow(id)
            }
        }
    }

    private suspend fun evaluateGate(p: IdentityProfile): GateResult {
        val permissions = withContext(Dispatchers.IO) { runCatching { HostPermissions.requested(appContext) }.getOrDefault(listOf("unknown")) }
        val supported = environments.firstOrNull { it.profile.id == p.id }?.record?.proxyOverrideSupported ?: true
        val plan = NetworkPlanner.resolve(p.networkPolicy, p.proxy, supported)
        var test: ProxyTestResult? = null
        if (plan is NetworkPlan.ViaProxy) {
            proxyTests[p.id] = ProxyUiState.Testing
            test = withContext(Dispatchers.IO) { ProxyTester.test(p.proxy) }
            proxyTests[p.id] = ProxyUiState.Done(test)
        }
        return PrivacyGate.evaluate(p, phase == LoadPhase.READY, permissions, supported, test)
    }

    fun confirmGate() {
        val g = gate as? GateUi.Result ?: return
        gate = null
        if (!g.result.blocked) startNow(g.envId)
    }

    fun dismissGate() {
        if (gate is GateUi.Result) gate = null
    }

    private fun startNow(id: String) {
        val p = profile(id) ?: return
        scope.launch {
            when (val r = manager.start(GuestLaunchConfig.fromProfile(p, currentFontScale, currentUiScale))) {
                is StartResult.Started -> {
                    startingSince[id] = System.currentTimeMillis()
                    log(LogLevel.INFO, "Environment ${id.take(8)} launch requested in slot ${r.slot}.")
                }
                is StartResult.Failed -> {
                    profiles = profiles.map { if (it.id == id) it.copy(state = EnvironmentState.ERROR, lastError = r.reason) else it }
                    persist()
                    log(LogLevel.WARN, "Environment ${id.take(8)} could not start.")
                }
            }
            refreshOnce()
        }
    }

    private suspend fun stopInternal(id: String) {
        busy[id] = "Stopping…"
        withContext(Dispatchers.IO) { runCatching { manager.stopBlocking(id) } }
        startingSince.remove(id)
        profiles = profiles.map {
            if (it.id == id) it.copy(state = EnvironmentState.STOPPED, lastError = null) else it
        }
        persist()
        busy.remove(id)
        log(LogLevel.INFO, "Environment ${id.take(8)} stopped.")
    }

    fun stop(id: String) {
        if (profile(id) == null || busy.containsKey(id)) return
        scope.launch {
            stopInternal(id)
            refreshOnce()
        }
    }

    fun restart(id: String) {
        if (profile(id) == null || busy.containsKey(id)) return
        scope.launch {
            stopInternal(id)
            refreshOnce()
            beginGate(id)
        }
    }

    fun delete(id: String) {
        if (profile(id) == null || busy.containsKey(id)) return
        scope.launch {
            stopInternal(id)
            busy[id] = "Deleting…"
            withContext(Dispatchers.IO) { runCatching { manager.wipeData(id) } }
            profiles = profiles.filter { it.id != id }
            persist()
            storageCache.remove(id)
            proxyTests.remove(id)
            busy.remove(id)
            log(LogLevel.INFO, "Environment ${id.take(8)} and its data were deleted.")
            refreshOnce()
        }
    }

    // ---- settings ---------------------------------------------------------------------------------------

    fun saveIdentity(id: String, model: String, release: String, language: String): String? {
        Validation.deviceText(model)?.let { return "Model: $it" }
        Validation.androidRelease(release)?.let { return "Android release: $it" }
        Validation.languageTag(language)?.let { return "Language: $it" }
        replace(id) { it.copy(model = model.trim(), androidRelease = release.trim(), languageTag = language.trim()) }
        log(LogLevel.INFO, "Identity of ${id.take(8)} updated.")
        return null
    }

    fun setFontScale(value: Float) {
        uiPrefs.fontScale = value
        currentFontScale = uiPrefs.fontScale
    }

    fun setUiScale(value: Float) {
        uiPrefs.uiScale = value
        currentUiScale = uiPrefs.uiScale
    }

    fun saveDisplay(id: String, textZoomPercent: Int, viewport: ViewportPreset): String? {
        Validation.textZoom(textZoomPercent)?.let { return it }
        replace(id) { it.copy(textZoomPercent = textZoomPercent, viewport = viewport) }
        log(LogLevel.INFO, "Guest display settings of ${id.take(8)} updated.")
        return null
    }

    fun saveTimeZone(id: String, zoneId: String): String? {
        Validation.timeZone(zoneId)?.let { return it }
        replace(id) { it.copy(timeZoneId = zoneId.trim()) }
        log(LogLevel.INFO, "Time zone of ${id.take(8)} updated.")
        return null
    }

    fun setDirectAcknowledged(id: String, value: Boolean) {
        replace(id) { it.copy(directAcknowledged = value) }
        log(LogLevel.WARN, "Direct-mode acknowledgement of ${id.take(8)} set to $value.")
    }

    fun savePolicy(id: String, policy: NetworkPolicy) {
        replace(id) { it.copy(networkPolicy = policy) }
        log(LogLevel.INFO, "Network policy of ${id.take(8)} set to ${policy.name}.")
    }

    /** A blank password keeps the stored one unless [clearCredentials] is set. */
    fun saveProxy(
        id: String, enabled: Boolean, protocol: ProxyProtocol, host: String, portText: String,
        username: String, password: String, clearCredentials: Boolean
    ): String? {
        val current = profile(id) ?: return "Environment not found."
        val port = portText.trim().toIntOrNull() ?: 0
        val effectivePassword = when {
            clearCredentials -> ""
            password.isNotEmpty() -> password
            else -> current.proxy.password
        }
        val effectiveUser = if (clearCredentials) "" else username
        val candidate = ProxySettings(enabled, protocol, host.trim().lowercase(), port, effectiveUser, effectivePassword)
        if (enabled || host.isNotBlank()) Validation.proxy(candidate)?.let { return it }
        replace(id) { it.copy(proxy = candidate) }
        proxyTests.remove(id)
        log(LogLevel.INFO, "Proxy settings of ${id.take(8)} updated.")
        return null
    }

    fun testProxy(id: String) {
        val p = profile(id) ?: return
        proxyTests[id] = ProxyUiState.Testing
        scope.launch {
            val result = withContext(Dispatchers.IO) { ProxyTester.test(p.proxy) }
            proxyTests[id] = ProxyUiState.Done(result)
            log(
                if (result is ProxyTestResult.Success) LogLevel.INFO else LogLevel.WARN,
                "Proxy test for ${id.take(8)} ${if (result is ProxyTestResult.Success) "succeeded" else "failed"}."
            )
        }
    }

    fun saveLocation(id: String, policy: LocationPolicy, latText: String, lonText: String): String? {
        var lat: Double? = null
        var lon: Double? = null
        if (policy == LocationPolicy.FIXED_VIRTUAL) {
            lat = latText.trim().toDoubleOrNull()
            lon = lonText.trim().toDoubleOrNull()
            Validation.latitude(lat)?.let { return it }
            Validation.longitude(lon)?.let { return it }
        } else {
            lat = profile(id)?.latitude
            lon = profile(id)?.longitude
        }
        replace(id) { it.copy(locationPolicy = policy, latitude = lat, longitude = lon) }
        log(LogLevel.INFO, "Virtual location of ${id.take(8)} set to ${policy.name}.")
        return null
    }
}
