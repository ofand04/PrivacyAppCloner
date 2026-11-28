package com.ofand04.virtualandroid.model

/**
 * Values used when a profile has no valid virtual value. They are fixed, generic constants
 * (the same ones Chrome's reduced User-Agent uses) and are never derived from the host device.
 */
object GuestDefaults {
    const val DEFAULT_RELEASE = "14"
    const val GENERIC_MODEL = "K"
    const val GENERIC_RELEASE = "10"

    fun model(value: String): String =
        if (Validation.deviceText(value) == null) value.trim() else GENERIC_MODEL

    fun release(value: String): String =
        if (Validation.androidRelease(value) == null) value.trim() else GENERIC_RELEASE
}
