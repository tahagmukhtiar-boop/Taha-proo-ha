package com.taha.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object TahaPrefs {
    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "taha_secure_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    fun get(context: Context, key: String, fallback: String = ""): String =
        runCatching { prefs(context).getString(key, fallback) ?: fallback }.getOrDefault(fallback)
    fun save(context: Context, values: Map<String, String>) {
        prefs(context).edit().apply { values.forEach { (k, v) -> putString(k, v) } }.apply()
    }
}
