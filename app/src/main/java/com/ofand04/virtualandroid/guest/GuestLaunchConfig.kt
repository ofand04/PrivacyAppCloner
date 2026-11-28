package com.ofand04.virtualandroid.guest

import android.content.Intent
import com.ofand04.virtualandroid.model.GuestDefaults
import com.ofand04.virtualandroid.model.IdentityProfile
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import com.ofand04.virtualandroid.model.Validation
import com.ofand04.virtualandroid.model.ViewportPreset
import com.ofand04.virtualandroid.runtime.Ids

/**
 * The only data a guest process receives. The guest never opens the encrypted vault, so it cannot read other
 * environments' configuration or any other host setting through the app's own code paths.
 */
data class GuestLaunchConfig(
    val envId: String,
    val envName: String,
    val deviceModel: String,
    val androidRelease: String,
    val languageTag: String,
    val locationPolicy: LocationPolicy,
    val latitude: Double?,
    val longitude: Double?,
    val networkPolicy: NetworkPolicy,
    val proxy: ProxySettings,
    val timeZoneId: String = "",
    val textZoomPercent: Int = 100,
    val viewportWidthDp: Int = 0,
    val uiFontScale: Float = 1f,
    val uiScale: Float = 1f
) {
    override fun toString(): String = "GuestLaunchConfig(env=$envId, policy=$networkPolicy, proxy=$proxy)"

    fun writeTo(intent: Intent) {
        intent.putExtra(K_ID, envId).putExtra(K_NAME, envName).putExtra(K_MODEL, deviceModel)
            .putExtra(K_RELEASE, androidRelease).putExtra(K_LANG, languageTag)
            .putExtra(K_LOC, locationPolicy.name).putExtra(K_NET, networkPolicy.name)
            .putExtra(K_PENABLED, proxy.enabled).putExtra(K_PPROTO, proxy.protocol.name)
            .putExtra(K_PHOST, proxy.host).putExtra(K_PPORT, proxy.port)
            .putExtra(K_PUSER, proxy.username).putExtra(K_PPASS, proxy.password)
        intent.putExtra(K_TZ, timeZoneId).putExtra(K_ZOOM, textZoomPercent).putExtra(K_VW, viewportWidthDp)
            .putExtra(K_UIF, uiFontScale).putExtra(K_UIS, uiScale)
        if (latitude != null) intent.putExtra(K_LAT, latitude)
        if (longitude != null) intent.putExtra(K_LON, longitude)
    }

    companion object {
        private const val K_ID = "env_id"
        private const val K_NAME = "env_name"
        private const val K_MODEL = "model"
        private const val K_RELEASE = "release"
        private const val K_LANG = "lang"
        private const val K_LOC = "loc_policy"
        private const val K_LAT = "lat"
        private const val K_LON = "lon"
        private const val K_NET = "net_policy"
        private const val K_PENABLED = "p_enabled"
        private const val K_PPROTO = "p_proto"
        private const val K_PHOST = "p_host"
        private const val K_PPORT = "p_port"
        private const val K_PUSER = "p_user"
        private const val K_PPASS = "p_pass"
        private const val K_TZ = "tz"
        private const val K_ZOOM = "zoom"
        private const val K_VW = "vw"
        private const val K_UIF = "ui_font"
        private const val K_UIS = "ui_scale"
        private val ALLOWED_VIEWPORTS = ViewportPreset.entries.map { it.widthDp }.toSet()

        /** Replaces invalid virtual device values with the fixed generic ones, never with host values. */
        fun fromProfile(p: IdentityProfile, uiFontScale: Float = 1f, uiScale: Float = 1f) = GuestLaunchConfig(
            envId = p.id,
            envName = p.name,
            deviceModel = GuestDefaults.model(p.model),
            androidRelease = GuestDefaults.release(p.androidRelease),
            languageTag = if (Validation.languageTag(p.languageTag) == null) p.languageTag.trim() else "en-US",
            locationPolicy = p.locationPolicy,
            latitude = p.latitude,
            longitude = p.longitude,
            networkPolicy = p.networkPolicy,
            proxy = p.proxy,
            timeZoneId = if (Validation.timeZone(p.timeZoneId) == null) p.timeZoneId.trim() else "",
            textZoomPercent = p.textZoomPercent.coerceIn(50, 200),
            viewportWidthDp = p.viewport.widthDp,
            uiFontScale = uiFontScale.coerceIn(0.8f, 1.6f),
            uiScale = uiScale.coerceIn(0.8f, 1.6f)
        )

        /** Strictly validates an incoming launch request; returns null (guest refuses to start) on any problem. */
        fun fromIntent(intent: Intent): GuestLaunchConfig? {
            val id = intent.getStringExtra(K_ID) ?: return null
            if (!Ids.isValid(id)) return null
            val model = intent.getStringExtra(K_MODEL) ?: return null
            val release = intent.getStringExtra(K_RELEASE) ?: return null
            val lang = intent.getStringExtra(K_LANG) ?: return null
            if (Validation.deviceText(model) != null || Validation.androidRelease(release) != null ||
                Validation.languageTag(lang) != null
            ) return null
            val loc = runCatching { LocationPolicy.valueOf(intent.getStringExtra(K_LOC) ?: "") }.getOrNull() ?: return null
            val net = runCatching { NetworkPolicy.valueOf(intent.getStringExtra(K_NET) ?: "") }.getOrNull() ?: return null
            val proto = runCatching { ProxyProtocol.valueOf(intent.getStringExtra(K_PPROTO) ?: "") }.getOrNull() ?: return null
            val lat = if (intent.hasExtra(K_LAT)) intent.getDoubleExtra(K_LAT, Double.NaN) else null
            val lon = if (intent.hasExtra(K_LON)) intent.getDoubleExtra(K_LON, Double.NaN) else null
            if (loc == LocationPolicy.FIXED_VIRTUAL && (Validation.latitude(lat) != null || Validation.longitude(lon) != null)) return null
            val tz = intent.getStringExtra(K_TZ) ?: ""
            val zoom = intent.getIntExtra(K_ZOOM, 100)
            val vw = intent.getIntExtra(K_VW, 0)
            val uiFont = intent.getFloatExtra(K_UIF, 1f)
            val uiScale = intent.getFloatExtra(K_UIS, 1f)
            if (Validation.timeZone(tz) != null || Validation.textZoom(zoom) != null || vw !in ALLOWED_VIEWPORTS ||
                Validation.uiScale(uiFont) != null || Validation.uiScale(uiScale) != null
            ) return null
            val name = (intent.getStringExtra(K_NAME) ?: "").filter { !it.isISOControl() }.take(40)
            return GuestLaunchConfig(
                envId = id, envName = name, deviceModel = model.trim(), androidRelease = release.trim(),
                languageTag = lang.trim(), locationPolicy = loc, latitude = lat, longitude = lon, networkPolicy = net,
                proxy = ProxySettings(
                    enabled = intent.getBooleanExtra(K_PENABLED, false),
                    protocol = proto,
                    host = intent.getStringExtra(K_PHOST) ?: "",
                    port = intent.getIntExtra(K_PPORT, 0),
                    username = intent.getStringExtra(K_PUSER) ?: "",
                    password = intent.getStringExtra(K_PPASS) ?: ""
                ),
                timeZoneId = tz.trim(), textZoomPercent = zoom, viewportWidthDp = vw, uiFontScale = uiFont, uiScale = uiScale
            )
        }
    }
}
