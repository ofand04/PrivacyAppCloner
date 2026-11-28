package com.ofand04.virtualandroid.runtime

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import com.ofand04.virtualandroid.guest.GuestLaunchConfig
import com.ofand04.virtualandroid.guest.GuestLauncher
import java.io.File

sealed interface StartResult {
    data class Started(val slot: Int) : StartResult
    data class Failed(val reason: String) : StartResult
}

/** Host-side lifecycle for guest processes: per-environment directories, slot assignment, stop and data wipe. */
class EnvironmentManager(private val context: Context) {
    private val root = File(context.filesDir, "environments")
    private val claims = mutableMapOf<Int, Long>()

    fun envDir(id: String): File {
        require(Ids.isValid(id)) { "Invalid environment id" }
        return File(root, id)
    }

    fun ensureDir(id: String) {
        envDir(id).mkdirs()
    }

    fun readRecord(id: String): SessionRecord? = SessionFiles.read(envDir(id))

    private fun aliveSlots(now: Long): Set<Int> {
        val dirs = root.listFiles() ?: return emptySet()
        return dirs.filter { it.isDirectory && Ids.isValid(it.name) }
            .mapNotNull { SessionFiles.read(it) }
            .filter { it.isAlive(now) }
            .map { it.slot }
            .toSet()
    }

    @Synchronized
    private fun claimedSlots(now: Long): Set<Int> {
        claims.entries.removeAll { now - it.value > Lifecycle.START_TIMEOUT_MS }
        return claims.keys.toSet()
    }

    /** Opens a guest window in a free slot. Call on the main thread (it starts an activity). */
    fun start(config: GuestLaunchConfig): StartResult {
        val now = System.currentTimeMillis()
        ensureDir(config.envId)
        val dir = envDir(config.envId)
        val used = aliveSlots(now) + claimedSlots(now)
        val slot = (0 until GuestLauncher.SLOT_COUNT).firstOrNull { it !in used }
            ?: return StartResult.Failed("All ${GuestLauncher.SLOT_COUNT} guest slots are in use. Stop another environment first.")
        SessionFiles.clearStopRequest(dir)
        return try {
            context.startActivity(GuestLauncher.intent(context, slot, config))
            synchronized(this) { claims[slot] = now }
            StartResult.Started(slot)
        } catch (e: RuntimeException) {
            StartResult.Failed("Android refused to open the guest window (${e.javaClass.simpleName}).")
        }
    }

    /** Asks the guest to exit, then force-stops only a verified guest process of this app. Blocking: call off the main thread. */
    fun stopBlocking(id: String, timeoutMs: Long = 4_000L) {
        val dir = envDir(id)
        SessionFiles.requestStop(dir)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val rec = SessionFiles.read(dir)
            if (rec == null || !rec.isAlive(System.currentTimeMillis())) break
            Thread.sleep(150)
        }
        val rec = SessionFiles.read(dir)
        if (rec != null && rec.isAlive(System.currentTimeMillis())) {
            forceKill(rec.pid)
            Thread.sleep(300)
        }
        val slot = SessionFiles.read(dir)?.slot
        if (slot != null) synchronized(this) { claims.remove(slot) }
    }

    private fun forceKill(pid: Int) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val ours = am.runningAppProcesses?.any {
            it.pid == pid && it.processName.startsWith(context.packageName + ":guest")
        } == true
        if (ours) Process.killProcess(pid)
    }

    fun resources(id: String, startedAt: Long?, record: SessionRecord?, includeStorage: Boolean, cachedStorage: Long): ResourceInfo {
        val storage = if (includeStorage) storageBytes(id) else cachedStorage
        val now = System.currentTimeMillis()
        val alive = record != null && record.isAlive(now)
        val mem = if (alive && record != null) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.getProcessMemoryInfo(intArrayOf(record.pid)).firstOrNull()?.totalPss
        } else null
        val uptime = if (alive && startedAt != null) now - startedAt else null
        return ResourceInfo(storage, mem, uptime)
    }

    private fun storageBytes(id: String): Long =
        (listOf(envDir(id)) + webViewDirs(id)).sumOf { dir ->
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }

    /** WebView keeps each environment's cookies and storage in directories named after its suffix, which contains the id. */
    private fun webViewDirs(id: String): List<File> {
        val found = mutableListOf<File>()
        fun scan(dir: File, depth: Int) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child == context.filesDir) continue
                if (child.name.contains(id)) found += child
                else if (child.isDirectory && depth < 2) scan(child, depth + 1)
            }
        }
        scan(context.dataDir, 0)
        return found
    }

    /** Deletes every file belonging to one environment. The caller must have stopped it. */
    fun wipeData(id: String) {
        webViewDirs(id).forEach { it.deleteRecursively() }
        envDir(id).deleteRecursively()
    }

    fun wipeAll() {
        val dirs = root.listFiles() ?: return
        dirs.filter { Ids.isValid(it.name) }.forEach { d ->
            runCatching { stopBlocking(d.name, 1_500L) }
            wipeData(d.name)
        }
    }
}
