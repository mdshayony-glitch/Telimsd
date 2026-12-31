package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.alapDataStore: DataStore<Preferences> by preferencesDataStore(name = "alap_prefs")

data class AppSettingsState(
    val darkMode: Boolean = false,
    val wallpaperKey: String = "default", // default, emerald, midnight, sand
    val fontSizeKey: String = "medium", // small, medium, large
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val autoDownloadWifi: Boolean = true,
    val autoDownloadMobile: Boolean = false,
    val messageSound: Boolean = true,
    val callRingtone: Boolean = true,
    val vibrationEnabled: Boolean = true,
) {
    val fontScale: Float
        get() = when (fontSizeKey) {
            "small" -> 0.90f
            "large" -> 1.15f
            else -> 1.0f
        }
}

class UserPreferences(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val WALLPAPER = stringPreferencesKey("wallpaper")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val AUTO_DL_WIFI = booleanPreferencesKey("auto_dl_wifi")
        val AUTO_DL_MOBILE = booleanPreferencesKey("auto_dl_mobile")
        val MSG_SOUND = booleanPreferencesKey("msg_sound")
        val CALL_RING = booleanPreferencesKey("call_ring")
        val VIBRATION = booleanPreferencesKey("vibration")
    }

    val settingsFlow: Flow<AppSettingsState> = context.alapDataStore.data.map { p ->
        AppSettingsState(
            darkMode = p[Keys.DARK_MODE] ?: false,
            wallpaperKey = p[Keys.WALLPAPER] ?: "default",
            fontSizeKey = p[Keys.FONT_SIZE] ?: "medium",
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            appLockPinHash = p[Keys.APP_LOCK_PIN_HASH] ?: "",
            autoDownloadWifi = p[Keys.AUTO_DL_WIFI] ?: true,
            autoDownloadMobile = p[Keys.AUTO_DL_MOBILE] ?: false,
            messageSound = p[Keys.MSG_SOUND] ?: true,
            callRingtone = p[Keys.CALL_RING] ?: true,
            vibrationEnabled = p[Keys.VIBRATION] ?: true,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setWallpaper(key: String) {
        context.alapDataStore.edit { it[Keys.WALLPAPER] = key }
    }

    suspend fun setFontSize(key: String) {
        context.alapDataStore.edit { it[Keys.FONT_SIZE] = key }
    }

    suspend fun setAppLock(enabled: Boolean, rawPin: String? = null) {
        context.alapDataStore.edit {
            it[Keys.APP_LOCK] = enabled
            if (rawPin != null) {
                it[Keys.APP_LOCK_PIN_HASH] = hashPin(rawPin)
            }
        }
    }

    suspend fun setAutoDownloadWifi(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.AUTO_DL_WIFI] = enabled }
    }

    suspend fun setAutoDownloadMobile(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.AUTO_DL_MOBILE] = enabled }
    }

    suspend fun setMessageSound(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.MSG_SOUND] = enabled }
    }

    suspend fun setCallRingtone(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.CALL_RING] = enabled }
    }

    suspend fun setVibration(enabled: Boolean) {
        context.alapDataStore.edit { it[Keys.VIBRATION] = enabled }
    }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }
}
