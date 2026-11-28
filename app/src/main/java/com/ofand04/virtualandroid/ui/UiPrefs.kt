package com.ofand04.virtualandroid.ui

import android.content.Context

/** Non-sensitive display preferences (text size and interface size). Nothing identifying is stored here. */
class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)

    var fontScale: Float
        get() = prefs.getFloat("font_scale", 1f).coerceIn(MIN, MAX)
        set(value) { prefs.edit().putFloat("font_scale", value.coerceIn(MIN, MAX)).apply() }

    var uiScale: Float
        get() = prefs.getFloat("ui_scale", 1f).coerceIn(MIN, MAX)
        set(value) { prefs.edit().putFloat("ui_scale", value.coerceIn(MIN, MAX)).apply() }

    companion object {
        const val MIN = 0.8f
        const val MAX = 1.6f
    }
}
