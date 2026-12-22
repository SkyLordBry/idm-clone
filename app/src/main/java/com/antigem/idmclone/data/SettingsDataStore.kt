package com.antigem.idmclone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val theme: String = "SYSTEM",
    val sortMode: String = "DATE_DESC",
    val maxConcurrent: Int = 3,
    val maxParts: Int = 8,
    val speedLimitKb: Int = 0,
    val wifiOnly: Boolean = false,
    val retryCount: Int = 3,
    val retryDelaySec: Int = 3,
    val notifications: Boolean = true,
    val soundOnComplete: Boolean = true,
    val vibrateOnComplete: Boolean = true,
    val calculateChecksum: Boolean = false,
    val hideFiles: Boolean = false,
    val incognito: Boolean = false,
    val adBlocker: Boolean = true,
    /** SAF tree Uri for direct-to-SD-card downloads. Empty means the default folder. */
    val downloadDirUri: String = "",
    val proxyEnabled: Boolean = false,
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val proxyUser: String = "",
    val proxyPass: String = "",
    val userAgent: String = "1DM Clone/1.0"
)

private object Keys {
    val THEME = stringPreferencesKey("theme")
    val SORT = stringPreferencesKey("sort_mode")
    val CONCURRENT = intPreferencesKey("max_concurrent")
    val PARTS = intPreferencesKey("max_parts")
    val SPEED_LIMIT = intPreferencesKey("speed_limit_kb")
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val RETRY = intPreferencesKey("retry_count")
    val RETRY_DELAY = intPreferencesKey("retry_delay_sec")
    val NOTIFICATIONS = booleanPreferencesKey("notifications")
    val SOUND = booleanPreferencesKey("sound")
    val VIBRATE = booleanPreferencesKey("vibrate")
    val CHECKSUM = booleanPreferencesKey("checksum")
    val HIDE = booleanPreferencesKey("hide_files")
    val INCOGNITO = booleanPreferencesKey("incognito")
    val AD_BLOCK = booleanPreferencesKey("ad_blocker")
    val DOWNLOAD_DIR = stringPreferencesKey("download_dir_uri")
    val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
    val PROXY_HOST = stringPreferencesKey("proxy_host")
    val PROXY_PORT = intPreferencesKey("proxy_port")
    val PROXY_USER = stringPreferencesKey("proxy_user")
    val PROXY_PASS = stringPreferencesKey("proxy_pass")
    val USER_AGENT = stringPreferencesKey("user_agent")
}

class SettingsDataStore(private val context: Context) {
    private val store = context.settingsDataStore

    val flow: Flow<AppSettings> = store.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            AppSettings(
                theme = p[Keys.THEME] ?: "SYSTEM",
                sortMode = p[Keys.SORT] ?: "DATE_DESC",
                maxConcurrent = p[Keys.CONCURRENT] ?: 3,
                maxParts = p[Keys.PARTS] ?: 8,
                speedLimitKb = p[Keys.SPEED_LIMIT] ?: 0,
                wifiOnly = p[Keys.WIFI_ONLY] ?: false,
                retryCount = p[Keys.RETRY] ?: 3,
                retryDelaySec = p[Keys.RETRY_DELAY] ?: 3,
                notifications = p[Keys.NOTIFICATIONS] ?: true,
                soundOnComplete = p[Keys.SOUND] ?: true,
                vibrateOnComplete = p[Keys.VIBRATE] ?: true,
                calculateChecksum = p[Keys.CHECKSUM] ?: false,
                hideFiles = p[Keys.HIDE] ?: false,
                incognito = p[Keys.INCOGNITO] ?: false,
                adBlocker = p[Keys.AD_BLOCK] ?: true,
                downloadDirUri = p[Keys.DOWNLOAD_DIR] ?: "",
                proxyEnabled = p[Keys.PROXY_ENABLED] ?: false,
                proxyHost = p[Keys.PROXY_HOST] ?: "",
                proxyPort = p[Keys.PROXY_PORT] ?: 8080,
                proxyUser = p[Keys.PROXY_USER] ?: "",
                proxyPass = p[Keys.PROXY_PASS] ?: "",
                userAgent = p[Keys.USER_AGENT] ?: "1DM Clone/1.0"
            )
        }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(block: (AppSettings) -> AppSettings) {
        val s = block(current())
        store.edit { p ->
            p[Keys.THEME] = s.theme
            p[Keys.SORT] = s.sortMode
            p[Keys.CONCURRENT] = s.maxConcurrent.coerceIn(1, 30)
            p[Keys.PARTS] = s.maxParts.coerceIn(1, 32)
            p[Keys.SPEED_LIMIT] = s.speedLimitKb.coerceAtLeast(0)
            p[Keys.WIFI_ONLY] = s.wifiOnly
            p[Keys.RETRY] = s.retryCount.coerceIn(0, 100)
            p[Keys.RETRY_DELAY] = s.retryDelaySec.coerceIn(0, 3600)
            p[Keys.NOTIFICATIONS] = s.notifications
            p[Keys.SOUND] = s.soundOnComplete
            p[Keys.VIBRATE] = s.vibrateOnComplete
            p[Keys.CHECKSUM] = s.calculateChecksum
            p[Keys.HIDE] = s.hideFiles
            p[Keys.INCOGNITO] = s.incognito
            p[Keys.AD_BLOCK] = s.adBlocker
            p[Keys.DOWNLOAD_DIR] = s.downloadDirUri
            p[Keys.PROXY_ENABLED] = s.proxyEnabled
            p[Keys.PROXY_HOST] = s.proxyHost
            p[Keys.PROXY_PORT] = s.proxyPort.coerceIn(1, 65535)
            p[Keys.PROXY_USER] = s.proxyUser
            p[Keys.PROXY_PASS] = s.proxyPass
            p[Keys.USER_AGENT] = s.userAgent
        }
    }
}
