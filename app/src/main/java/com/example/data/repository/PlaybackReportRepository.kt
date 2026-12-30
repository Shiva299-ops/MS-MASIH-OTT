package com.example.data.repository

import com.example.data.local.PlaybackReportDao
import com.example.data.local.PlaybackReportEntity
import com.example.domain.model.LocalOnlyPlaybackReportGateway
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackErrorReportPolicy
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReport
import com.example.domain.model.PlaybackReportBackendGateway
import com.example.domain.model.PlaybackReportSource
import com.example.domain.model.PlaybackReportStatus
import com.example.domain.model.ReportValidationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Local-first Room repository for playback error reports.
 * Prepared with [PlaybackReportBackendGateway] for future server ingestion
 * without connecting Firebase or any live backend today.
 */
class PlaybackReportRepository(
    private val dao: PlaybackReportDao,
    private val backendGateway: PlaybackReportBackendGateway = LocalOnlyPlaybackReportGateway(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val reports: Flow<List<PlaybackReport>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val reportCount: Flow<Int> = dao.observeCount()

    val isBackendConfigured: Boolean
        get() = backendGateway.isBackendConfigured

    suspend fun submitManualReport(
        diagnostics: PlaybackDiagnosticsSnapshot,
        category: PlaybackIssueCategory,
        description: String,
    ): Result<PlaybackReport> {
        val validation = PlaybackErrorReportPolicy.validateManualReport(
            contentId = diagnostics.contentId,
            contentTitle = diagnostics.contentTitle,
            description = description,
        )
        if (validation is ReportValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }
        val cleanDescription = (validation as ReportValidationResult.Valid).sanitizedDescription
        val now = clock()
        val reportId = "RPT-${UUID.randomUUID().toString().take(8).uppercase()}"
        val report = PlaybackReport(
            reportId = reportId,
            dedupeKey = "manual::$reportId",
            playbackSessionId = diagnostics.playbackSessionId.ifBlank { "UNKNOWN" },
            contentId = diagnostics.contentId.trim(),
            contentTitle = diagnostics.contentTitle.trim(),
            category = category,
            description = cleanDescription,
            errorCode = diagnostics.errorCode,
            errorName = PlaybackErrorReportPolicy.sanitizeDiagnosticText(diagnostics.errorName),
            playerState = diagnostics.playerState.ifBlank { "Unknown" },
            selectedVideoQuality = diagnostics.selectedVideoQuality.ifBlank { "Auto (Adaptive)" },
            selectedAudioLanguage = diagnostics.selectedAudioLanguage.ifBlank { "Default" },
            selectedSubtitleLanguage = diagnostics.selectedSubtitleLanguage.ifBlank { "Off" },
            appVersion = diagnostics.appVersion.ifBlank { "1.0" },
            androidOsVersion = diagnostics.androidOsVersion.ifBlank { "Android" },
            timestampMillis = now,
            status = PlaybackReportStatus.SAVED_LOCALLY,
            source = PlaybackReportSource.MANUAL_USER,
            isLocalOnly = !backendGateway.isBackendConfigured,
        )
        dao.insert(report.toEntity())
        return Result.success(report)
    }

    /**
     * Records a genuine Media3 player error automatically, deduplicated strictly by
     * `(playbackSessionId, contentId, errorCode)` so retry loops never create duplicates.
     */
    suspend fun recordAutomaticPlayerError(
        diagnostics: PlaybackDiagnosticsSnapshot,
        errorCode: Int,
        errorName: String,
        rawErrorMessage: String? = null,
    ): Result<PlaybackReport?> {
        if (diagnostics.contentId.isBlank() || diagnostics.contentTitle.isBlank()) {
            return Result.success(null)
        }
        val dedupeKey = PlaybackErrorReportPolicy.buildAutoDedupeKey(
            playbackSessionId = diagnostics.playbackSessionId,
            contentId = diagnostics.contentId,
            errorCode = errorCode,
        )
        if (dao.findByDedupeKey(dedupeKey) != null) {
            return Result.success(null)
        }
        val now = clock()
        val category = PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(errorCode)
        val safeMessage = PlaybackErrorReportPolicy.sanitizeDiagnosticText(rawErrorMessage)
            .take(PlaybackErrorReportPolicy.MAX_DESCRIPTION_LENGTH)
        val report = PlaybackReport(
            reportId = "AUTO-${UUID.randomUUID().toString().take(8).uppercase()}",
            dedupeKey = dedupeKey,
            playbackSessionId = diagnostics.playbackSessionId.ifBlank { "UNKNOWN" },
            contentId = diagnostics.contentId.trim(),
            contentTitle = diagnostics.contentTitle.trim(),
            category = category,
            description = safeMessage,
            errorCode = errorCode,
            errorName = PlaybackErrorReportPolicy.sanitizeDiagnosticText(errorName),
            playerState = PlaybackErrorReportPolicy.formatPlayerState(
                playbackState = 0,
                isPlaying = false,
                isBuffering = false,
                hasError = true,
            ),
            selectedVideoQuality = diagnostics.selectedVideoQuality.ifBlank { "Auto (Adaptive)" },
            selectedAudioLanguage = diagnostics.selectedAudioLanguage.ifBlank { "Default" },
            selectedSubtitleLanguage = diagnostics.selectedSubtitleLanguage.ifBlank { "Off" },
            appVersion = diagnostics.appVersion.ifBlank { "1.0" },
            androidOsVersion = diagnostics.androidOsVersion.ifBlank { "Android" },
            timestampMillis = now,
            status = PlaybackReportStatus.SAVED_LOCALLY,
            source = PlaybackReportSource.AUTOMATIC_PLAYER_ERROR,
            isLocalOnly = !backendGateway.isBackendConfigured,
        )
        dao.insert(report.toEntity())
        return Result.success(report)
    }

    suspend fun deleteReport(reportId: String) {
        if (reportId.isNotBlank()) {
            dao.deleteById(reportId)
        }
    }

    suspend fun deleteAllReports() {
        dao.deleteAll()
    }

    private fun PlaybackReportEntity.toDomain(): PlaybackReport = PlaybackReport(
        reportId = reportId,
        dedupeKey = dedupeKey,
        playbackSessionId = playbackSessionId,
        contentId = contentId,
        contentTitle = contentTitle,
        category = PlaybackIssueCategory.fromId(categoryId),
        description = description,
        errorCode = errorCode,
        errorName = errorName,
        playerState = playerState,
        selectedVideoQuality = selectedVideoQuality,
        selectedAudioLanguage = selectedAudioLanguage,
        selectedSubtitleLanguage = selectedSubtitleLanguage,
        appVersion = appVersion,
        androidOsVersion = androidOsVersion,
        timestampMillis = timestampMillis,
        status = PlaybackReportStatus.fromId(statusId),
        source = PlaybackReportSource.fromId(sourceId),
        isLocalOnly = isLocalOnly,
    )

    private fun PlaybackReport.toEntity(): PlaybackReportEntity = PlaybackReportEntity(
        reportId = reportId,
        dedupeKey = dedupeKey,
        playbackSessionId = playbackSessionId,
        contentId = contentId,
        contentTitle = contentTitle,
        categoryId = category.id,
        description = description,
        errorCode = errorCode,
        errorName = errorName,
        playerState = playerState,
        selectedVideoQuality = selectedVideoQuality,
        selectedAudioLanguage = selectedAudioLanguage,
        selectedSubtitleLanguage = selectedSubtitleLanguage,
        appVersion = appVersion,
        androidOsVersion = androidOsVersion,
        timestampMillis = timestampMillis,
        statusId = status.id,
        sourceId = source.id,
        isLocalOnly = isLocalOnly,
    )
}
