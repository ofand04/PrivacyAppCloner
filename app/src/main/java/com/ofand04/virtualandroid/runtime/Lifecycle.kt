package com.ofand04.virtualandroid.runtime

import com.ofand04.virtualandroid.model.EnvironmentState

data class LifecycleDecision(val state: EnvironmentState, val error: String?)

object Lifecycle {
    const val START_TIMEOUT_MS = 15_000L
    const val CRASH_MESSAGE = "The guest process ended unexpectedly and was recovered to a stopped state. Start it again."
    const val START_TIMEOUT_MESSAGE = "The guest process did not start in time."

    /**
     * Derives the real state from the last persisted state, the newest heartbeat and any in-progress launch.
     * A persisted RUNNING state without a live heartbeat (and without a clean STOPPED marker) is a crash.
     */
    fun decide(persisted: EnvironmentState, record: SessionRecord?, now: Long, startingSince: Long?): LifecycleDecision {
        if (record?.isAlive(now) == true) return LifecycleDecision(EnvironmentState.RUNNING, null)
        if (startingSince != null) {
            return if (now - startingSince > START_TIMEOUT_MS) {
                LifecycleDecision(EnvironmentState.ERROR, START_TIMEOUT_MESSAGE)
            } else {
                LifecycleDecision(EnvironmentState.STARTING, null)
            }
        }
        return when (persisted) {
            EnvironmentState.RUNNING, EnvironmentState.STARTING ->
                if (record?.phase == GuestPhase.STOPPED) LifecycleDecision(EnvironmentState.STOPPED, null)
                else LifecycleDecision(EnvironmentState.ERROR, CRASH_MESSAGE)
            else -> LifecycleDecision(persisted, null)
        }
    }
}
