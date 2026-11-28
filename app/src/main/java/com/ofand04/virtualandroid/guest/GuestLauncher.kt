package com.ofand04.virtualandroid.guest

import android.content.Context
import android.content.Intent

object GuestLauncher {
    const val SLOT_COUNT = 4

    private val activities: List<Class<out GuestActivity>> = listOf(
        GuestActivity0::class.java,
        GuestActivity1::class.java,
        GuestActivity2::class.java,
        GuestActivity3::class.java
    )

    /** Explicit intent to a non-exported activity that runs in its own process (":guestN"). */
    fun intent(context: Context, slot: Int, config: GuestLaunchConfig): Intent {
        require(slot in 0 until SLOT_COUNT) { "Invalid slot" }
        return Intent(context, activities[slot]).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            config.writeTo(this)
        }
    }
}

class GuestActivity0 : GuestActivity() { override val slot = 0 }
class GuestActivity1 : GuestActivity() { override val slot = 1 }
class GuestActivity2 : GuestActivity() { override val slot = 2 }
class GuestActivity3 : GuestActivity() { override val slot = 3 }
