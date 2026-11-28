package com.ofand04.virtualandroid.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.ofand04.virtualandroid.model.EnvironmentState
import com.ofand04.virtualandroid.model.IdentityProfile
import com.ofand04.virtualandroid.model.LocationPolicy
import com.ofand04.virtualandroid.model.NetworkPolicy
import com.ofand04.virtualandroid.model.ProxyProtocol
import com.ofand04.virtualandroid.model.ProxySettings
import com.ofand04.virtualandroid.model.ViewportPreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM vault backed by an Android Keystore key. Proxy passwords live only inside this vault. */
class EncryptedProfileStore(context: Context) {
    private val file = File(context.filesDir, "profiles.vault")
    private val alias = "virtual_android_profile_key_v1"

    @Synchronized
    fun load(): List<IdentityProfile> {
        if (!file.exists()) return emptyList()
        val bytes = file.readBytes()
        require(bytes.size > 13) { "Encrypted profile store is damaged" }
        val ivSize = bytes[0].toInt() and 0xff
        require(ivSize in 12..16 && bytes.size > 1 + ivSize) {
            "Encrypted profile store has an invalid header"
        }
        val iv = bytes.copyOfRange(1, 1 + ivSize)
        val ciphertext = bytes.copyOfRange(1 + ivSize, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plaintext = cipher.doFinal(ciphertext)
        val array = JSONArray(plaintext.toString(Charsets.UTF_8))
        return buildList {
            for (index in 0 until array.length()) add(array.getJSONObject(index).toProfile())
        }
    }

    @Synchronized
    fun save(profiles: List<IdentityProfile>) {
        val payload = JSONArray().apply {
            profiles.forEach { put(it.toJson()) }
        }.toString().toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(payload)
        val iv = cipher.iv
        require(iv.size <= 255) { "Unexpected encryption IV length" }
        val output = byteArrayOf(iv.size.toByte()) + iv + encrypted

        val temporary = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temporary).use { stream ->
            stream.write(output)
            stream.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            temporary.delete()
            throw IllegalStateException("Unable to commit encrypted profile store", failure)
        }
    }

    /** Destroys the vault file and its Keystore key. Used only by the explicit "reset storage" action. */
    @Synchronized
    fun destroy() {
        file.delete()
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun IdentityProfile.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("manufacturer", manufacturer)
        put("model", model)
        put("androidRelease", androidRelease)
        put("wifiName", wifiName)
        put("operatorLabel", operatorLabel)
        put("languageTag", languageTag)
        put("timeZoneId", timeZoneId)
        put("textZoomPercent", textZoomPercent)
        put("viewport", viewport.name)
        put("directAcknowledged", directAcknowledged)
        put("locationPolicy", locationPolicy.name)
        put("latitude", latitude ?: JSONObject.NULL)
        put("longitude", longitude ?: JSONObject.NULL)
        put("networkPolicy", networkPolicy.name)
        put("proxy", JSONObject().apply {
            put("enabled", proxy.enabled)
            put("protocol", proxy.protocol.name)
            put("host", proxy.host)
            put("port", proxy.port)
            put("username", proxy.username)
            put("password", proxy.password)
        })
        put("state", state.name)
        put("lastStartedAtEpochMs", lastStartedAtEpochMs ?: JSONObject.NULL)
        put("lastError", lastError ?: JSONObject.NULL)
        put("createdAtEpochMs", createdAtEpochMs)
    }

    private fun JSONObject.toProfile(): IdentityProfile {
        val proxyJson = optJSONObject("proxy") ?: JSONObject()
        val persistedState = runCatching {
            EnvironmentState.valueOf(optString("state", EnvironmentState.STOPPED.name))
        }.getOrDefault(EnvironmentState.STOPPED)
        return IdentityProfile(
            id = getString("id"),
            name = getString("name"),
            manufacturer = optString("manufacturer", "Virtual"),
            model = optString("model", "Guest Device"),
            androidRelease = optString("androidRelease", "14"),
            wifiName = optString("wifiName", ""),
            operatorLabel = optString("operatorLabel", "Unavailable"),
            languageTag = optString("languageTag", "en-US"),
            timeZoneId = optString("timeZoneId", ""),
            textZoomPercent = optInt("textZoomPercent", 100).coerceIn(50, 200),
            viewport = runCatching {
                ViewportPreset.valueOf(optString("viewport", ViewportPreset.AUTO.name))
            }.getOrDefault(ViewportPreset.AUTO),
            directAcknowledged = optBoolean("directAcknowledged", false),
            locationPolicy = runCatching {
                LocationPolicy.valueOf(optString("locationPolicy", LocationPolicy.BLOCKED.name))
            }.getOrDefault(LocationPolicy.BLOCKED),
            latitude = if (isNull("latitude")) null else optDouble("latitude"),
            longitude = if (isNull("longitude")) null else optDouble("longitude"),
            networkPolicy = runCatching {
                NetworkPolicy.valueOf(optString("networkPolicy", NetworkPolicy.PROXY_ONLY.name))
            }.getOrDefault(NetworkPolicy.PROXY_ONLY),
            proxy = ProxySettings(
                enabled = proxyJson.optBoolean("enabled", false),
                protocol = runCatching {
                    ProxyProtocol.valueOf(proxyJson.optString("protocol", ProxyProtocol.SOCKS5.name))
                }.getOrDefault(ProxyProtocol.SOCKS5),
                host = proxyJson.optString("host", ""),
                port = proxyJson.optInt("port", 0),
                username = proxyJson.optString("username", ""),
                password = proxyJson.optString("password", "")
            ),
            state = if (persistedState == EnvironmentState.STARTING) EnvironmentState.STOPPED else persistedState,
            lastStartedAtEpochMs = if (isNull("lastStartedAtEpochMs")) null else optLong("lastStartedAtEpochMs"),
            lastError = if (isNull("lastError")) null else optString("lastError"),
            createdAtEpochMs = optLong("createdAtEpochMs", 0L)
        )
    }
}
