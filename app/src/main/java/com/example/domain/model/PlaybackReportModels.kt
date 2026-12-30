package com.example.domain.model

import androidx.compose.runtime.Immutable
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

enum class PlaybackIssueCategory(val id: String, val label: String) {
    VIDEO_NOT_PLAYING("video_not_playing", "Video Not Playing"),
    BUFFERING_LOADING("buffering_loading", "Buffering or Loading Problem"),
    AUDIO_PROBLEM("audio_problem", "Audio Problem"),
    SUBTITLE_PROBLEM("subtitle_problem", "Subtitle Problem"),
    VIDEO_QUALITY_PROBLEM("video_quality_problem", "Video Quality Problem"),
    PLAYBACK_FREEZING("playback_freezing", "Playback Freezing"),
    VIDEO_STOPPING("video_stopping", "Video Suddenly Stopping"),
    OTHER("other", "Other Problem");

    companion object {
        fun fromId(raw: String?): PlaybackIssueCategory =
            entries.firstOrNull { it.id == raw } ?: OTHER
    }
}

enum class PlaybackReportStatus(val id: String, val label: String) {
    SAVED_LOCALLY("saved_locally", "Saved Locally"),
    PENDING_SYNC("pending_sync", "Pending Backend Sync"),
    SUBMITTED("submitted", "Submitted");

    companion object {
        fun fromId(raw: String?): PlaybackReportStatus =
            entries.firstOrNull { it.id == raw } ?: SAVED_LOCALLY
    }
}

enum class PlaybackReportSource(val id: String, val label: String) {
    MANUAL_USER("manual", "Manual Report"),
    AUTOMATIC_PLAYER_ERROR("automatic", "Auto-Detected Error");

    companion object {
        fun fromId(raw: String?): PlaybackReportSource =
            entries.firstOrNull { it.id == raw } ?: MANUAL_USER
    }
}

@Immutable
data class PlaybackDiagnosticsSnapshot(
    val contentId: String,
    val contentTitle: String,
    val playbackSessionId: String,
    val playerState: String = "Unknown",
    val selectedVideoQuality: String = "Auto (Adaptive)",
    val selectedAudioLanguage: String = "Default",
    val selectedSubtitleLanguage: String = "Off",
    val errorCode: Int? = null,
    val errorName: String = "",
    val appVersion: String = "1.0",
    val androidOsVersion: String = "",
)

@Immutable
data class PlaybackReport(
    val reportId: String,
    val dedupeKey: String,
    val playbackSessionId: String,
    val contentId: String,
    val contentTitle: String,
    val category: PlaybackIssueCategory,
    val description: String,
    val errorCode: Int?,
    val errorName: String,
    val playerState: String,
    val selectedVideoQuality: String,
    val selectedAudioLanguage: String,
    val selectedSubtitleLanguage: String,
    val appVersion: String,
    val androidOsVersion: String,
    val timestampMillis: Long,
    val status: PlaybackReportStatus = PlaybackReportStatus.SAVED_LOCALLY,
    val source: PlaybackReportSource = PlaybackReportSource.MANUAL_USER,
    val isLocalOnly: Boolean = true,
)

sealed interface ReportValidationResult {
    data class Valid(val sanitizedDescription: String) : ReportValidationResult
    data class Invalid(val message: String) : ReportValidationResult
}

/**
 * Clean contract prepared for future backend playback-report ingestion.
 * No live Firebase or network endpoint is connected in this build.
 */
interface PlaybackReportBackendGateway {
    val isBackendConfigured: Boolean
    suspend fun submitReport(report: PlaybackReport): Result<String>
}

class LocalOnlyPlaybackReportGateway : PlaybackReportBackendGateway {
    override val isBackendConfigured: Boolean = false

    override suspend fun submitReport(report: PlaybackReport): Result<String> =
        Result.failure(
            IllegalStateException(
                "Production support backend is not connected yet. Report saved locally on this device.",
            ),
        )
}

/**
 * Pure policies for Media3 error categorization, validation, privacy scrubbing, and deduplication.
 */
object PlaybackErrorReportPolicy {
    const val MAX_DESCRIPTION_LENGTH = 600

    fun mapMedia3ErrorCodeToCategory(errorCode: Int): PlaybackIssueCategory = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_TIMEOUT,
        -> PlaybackIssueCategory.BUFFERING_LOADING

        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        -> PlaybackIssueCategory.VIDEO_NOT_PLAYING

        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
        -> PlaybackIssueCategory.AUDIO_PROBLEM

        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> PlaybackIssueCategory.VIDEO_QUALITY_PROBLEM

        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
        PlaybackException.ERROR_CODE_REMOTE_ERROR,
        -> PlaybackIssueCategory.VIDEO_STOPPING

        else -> PlaybackIssueCategory.OTHER
    }

    fun formatPlayerState(
        playbackState: Int,
        isPlaying: Boolean,
        isBuffering: Boolean,
        hasError: Boolean = false,
    ): String = when {
        hasError -> "Error"
        isBuffering || playbackState == Player.STATE_BUFFERING -> "Buffering"
        playbackState == Player.STATE_ENDED -> "Ended"
        playbackState == Player.STATE_IDLE -> "Idle"
        isPlaying -> "Playing"
        playbackState == Player.STATE_READY -> "Paused"
        else -> "Ready"
    }

    fun buildAutoDedupeKey(
        playbackSessionId: String,
        contentId: String,
        errorCode: Int,
    ): String = "auto::${playbackSessionId.trim()}::${contentId.trim()}::$errorCode"

    fun validateManualReport(
        contentId: String,
        contentTitle: String,
        description: String,
    ): ReportValidationResult {
        if (contentId.isBlank() || contentTitle.isBlank()) {
            return ReportValidationResult.Invalid("Select a playable title before submitting a report.")
        }
        val cleaned = sanitizeDiagnosticText(description)
        if (cleaned.length > MAX_DESCRIPTION_LENGTH) {
            return ReportValidationResult.Invalid(
                "Please keep the description under $MAX_DESCRIPTION_LENGTH characters.",
            )
        }
        return ReportValidationResult.Valid(cleaned)
    }

    /**
     * Removes URLs, query parameters, tokens, passwords, and auth headers so private data
     * is never persisted in local or future remote playback reports.
     */
    fun sanitizeDiagnosticText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "[redacted-url]")
            .replace(
                Regex("(token|password|passwd|secret|auth|authorization|apikey|api_key|signature)=[^&\\s]+", RegexOption.IGNORE_CASE),
                "$1=[redacted]",
            )
            .replace(Regex("Bearer\\s+\\S+", RegexOption.IGNORE_CASE), "Bearer [redacted]")
            .trim()
    }
}
