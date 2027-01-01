package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.SmartPersonalizationPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.ottDataStore: DataStore<Preferences> by preferencesDataStore(name = "ms_masih_play_prefs")

data class UserSettings(
    val autoplayNextEpisode: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val preferSubtitlesWhenAvailable: Boolean = true,
    val highQualityPlayback: Boolean = true,
    val defaultDownloadQuality: String = "auto",
    val preferredStreamingQuality: String = "auto",
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next_episode")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val PREFER_SUBTITLES = booleanPreferencesKey("prefer_subtitles")
        val HIGH_QUALITY = booleanPreferencesKey("high_quality_playback")
        val DEFAULT_DOWNLOAD_QUALITY = stringPreferencesKey("default_download_quality")
        val PREFERRED_STREAMING_QUALITY = stringPreferencesKey("preferred_streaming_quality")
        val INSTALLATION_ID = stringPreferencesKey("installation_id")
        val LAST_CATALOG_SYNC_MILLIS = longPreferencesKey("last_catalog_sync_millis")
        val LAST_BOUND_ACCOUNT_UID = stringPreferencesKey("last_bound_account_uid")
        val LAST_SESSION_SYNC_EPOCH_MS = longPreferencesKey("last_session_sync_epoch_ms")
        val PERSONALIZATION_ENABLED = booleanPreferencesKey("personalization_enabled")
        val PREFERRED_GENRES = stringSetPreferencesKey("preferred_genres")
        val PREFERRED_LANGUAGES = stringSetPreferencesKey("preferred_languages")
        val PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        val PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
    }

    val settings: Flow<UserSettings> = context.ottDataStore.data.map { prefs ->
        UserSettings(
            autoplayNextEpisode = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: true,
            preferSubtitlesWhenAvailable = prefs[Keys.PREFER_SUBTITLES] ?: true,
            highQualityPlayback = prefs[Keys.HIGH_QUALITY] ?: true,
            defaultDownloadQuality = prefs[Keys.DEFAULT_DOWNLOAD_QUALITY] ?: "auto",
            preferredStreamingQuality = prefs[Keys.PREFERRED_STREAMING_QUALITY] ?: "auto",
        )
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setPreferSubtitles(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.PREFER_SUBTITLES] = enabled }
    }

    suspend fun setHighQualityPlayback(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.HIGH_QUALITY] = enabled }
    }

    suspend fun setDefaultDownloadQuality(qualityId: String) {
        context.ottDataStore.edit { it[Keys.DEFAULT_DOWNLOAD_QUALITY] = qualityId.ifBlank { "auto" } }
    }

    suspend fun setPreferredStreamingQuality(qualityId: String) {
        context.ottDataStore.edit { it[Keys.PREFERRED_STREAMING_QUALITY] = qualityId.ifBlank { "auto" } }
    }

    suspend fun getOrCreateInstallationId(generator: () -> String): String {
        val existing = context.ottDataStore.data.first()[Keys.INSTALLATION_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = generator().trim()
        var resolved = created
        context.ottDataStore.edit { prefs ->
            val current = prefs[Keys.INSTALLATION_ID]
            if (!current.isNullOrBlank()) {
                resolved = current
            } else {
                prefs[Keys.INSTALLATION_ID] = created
            }
        }
        return resolved
    }

    suspend fun getLastCatalogSyncMillis(): Long =
        context.ottDataStore.data.first()[Keys.LAST_CATALOG_SYNC_MILLIS] ?: 0L

    suspend fun setLastCatalogSyncMillis(epochMillis: Long) {
        context.ottDataStore.edit { it[Keys.LAST_CATALOG_SYNC_MILLIS] = epochMillis.coerceAtLeast(0L) }
    }

    suspend fun getLastBoundAccountUid(): String? =
        context.ottDataStore.data.first()[Keys.LAST_BOUND_ACCOUNT_UID]?.trim()?.takeIf { it.isNotEmpty() }

    suspend fun setLastBoundAccountUid(uid: String?) {
        val cleaned = uid?.trim()?.takeIf { it.isNotEmpty() }
        context.ottDataStore.edit { prefs ->
            if (cleaned == null) {
                prefs.remove(Keys.LAST_BOUND_ACCOUNT_UID)
            } else {
                prefs[Keys.LAST_BOUND_ACCOUNT_UID] = cleaned
            }
        }
    }

    suspend fun getLastSessionSyncEpochMs(): Long =
        context.ottDataStore.data.first()[Keys.LAST_SESSION_SYNC_EPOCH_MS] ?: 0L

    suspend fun setLastSessionSyncEpochMs(epochMillis: Long) {
        context.ottDataStore.edit { it[Keys.LAST_SESSION_SYNC_EPOCH_MS] = epochMillis.coerceAtLeast(0L) }
    }

    /**
     * Clears only account-scoped session binding metadata on sign-out or account switch.
     * Preserves installation_id and all local Guest Mode viewer preferences.
     */
    suspend fun clearAccountSessionMetadata() {
        context.ottDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_BOUND_ACCOUNT_UID)
            prefs.remove(Keys.LAST_SESSION_SYNC_EPOCH_MS)
        }
    }

    val personalizationPreferences: Flow<PersonalizationPreferences> = context.ottDataStore.data.map { prefs ->
        SmartPersonalizationPolicy.normalizePreferences(
            PersonalizationPreferences(
                personalizationEnabled = prefs[Keys.PERSONALIZATION_ENABLED] ?: true,
                preferredGenres = prefs[Keys.PREFERRED_GENRES] ?: emptySet(),
                preferredLanguages = prefs[Keys.PREFERRED_LANGUAGES] ?: emptySet(),
                preferredAudioLanguage = prefs[Keys.PREFERRED_AUDIO_LANGUAGE].orEmpty(),
                preferredSubtitleLanguage = prefs[Keys.PREFERRED_SUBTITLE_LANGUAGE].orEmpty(),
                defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
            ),
        )
    }

    suspend fun setPersonalizationEnabled(enabled: Boolean) {
        context.ottDataStore.edit { it[Keys.PERSONALIZATION_ENABLED] = enabled }
    }

    suspend fun setPreferredGenres(genres: Set<String>) {
        val cleaned = SmartPersonalizationPolicy.normalizeStringSet(
            genres,
            SmartPersonalizationPolicy.MAX_PREFERRED_GENRES,
        )
        context.ottDataStore.edit { it[Keys.PREFERRED_GENRES] = cleaned }
    }

    suspend fun setPreferredLanguages(languages: Set<String>) {
        val cleaned = SmartPersonalizationPolicy.normalizeStringSet(
            languages,
            SmartPersonalizationPolicy.MAX_PREFERRED_LANGUAGES,
        )
        context.ottDataStore.edit { it[Keys.PREFERRED_LANGUAGES] = cleaned }
    }

    suspend fun setPreferredAudioLanguage(language: String) {
        context.ottDataStore.edit { it[Keys.PREFERRED_AUDIO_LANGUAGE] = language.trim() }
    }

    suspend fun setPreferredSubtitleLanguage(language: String) {
        context.ottDataStore.edit { it[Keys.PREFERRED_SUBTITLE_LANGUAGE] = language.trim() }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.ottDataStore.edit {
            it[Keys.DEFAULT_PLAYBACK_SPEED] = SmartPersonalizationPolicy.normalizePlaybackSpeed(speed)
        }
    }

    /**
     * Resets only single-profile taste & personal playback preferences.
     * Preserves installation_id, account session metadata, Wi-Fi-only downloads, and all Room data.
     */
    suspend fun resetPersonalizationPreferences() {
        context.ottDataStore.edit { prefs ->
            prefs.remove(Keys.PREFERRED_GENRES)
            prefs.remove(Keys.PREFERRED_LANGUAGES)
            prefs.remove(Keys.PREFERRED_AUDIO_LANGUAGE)
            prefs.remove(Keys.PREFERRED_SUBTITLE_LANGUAGE)
            prefs.remove(Keys.DEFAULT_PLAYBACK_SPEED)
        }
    }
}
