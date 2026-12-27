package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ottDataStore: DataStore<Preferences> by preferencesDataStore(name = "ms_masih_prefs")

data class UserSettings(
    val autoplayNextEpisode: Boolean = true,
    val wifiOnlyDownloadsHint: Boolean = true,
    val preferSubtitlesWhenAvailable: Boolean = true,
    val highQualityPlayback: Boolean = true,
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next_episode")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_hint")
        val PREFER_SUBTITLES = booleanPreferencesKey("prefer_subtitles")
        val HIGH_QUALITY = booleanPreferencesKey("high_quality_playback")
    }

    val settings: Flow<UserSettings> = context.ottDataStore.data.map { prefs ->
        UserSettings(
            autoplayNextEpisode = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            wifiOnlyDownloadsHint = prefs[Keys.WIFI_ONLY] ?: true,
            preferSubtitlesWhenAvailable = prefs[Keys.PREFER_SUBTITLES] ?: true,
            highQualityPlayback = prefs[Keys.HIGH_QUALITY] ?: true,
        )
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setWifiOnlyHint(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setPreferSubtitles(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.PREFER_SUBTITLES] = enabled }
    }

    suspend fun setHighQualityPlayback(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.HIGH_QUALITY] = enabled }
    }
}
