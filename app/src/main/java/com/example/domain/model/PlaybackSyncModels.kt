package com.example.domain.model

import androidx.compose.runtime.Immutable
import com.example.ui.player.PlayerPlaybackLogic
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class SyncRecordStatus(val id: String, val label: String) {
    LOCAL_ONLY("local_only", "Local Only"),
    PENDING_UPLOAD("pending_upload", "Pending Sync"),
    PENDING_DELETE("pending_delete", "Pending Removal"),
    SYNCED("synced", "Synced"),
    CONFLICT("conflict", "Needs Sync Review");

    val isPending: Boolean get() = this == PENDING_UPLOAD || this == PENDING_DELETE || this == CONFLICT

    companion object {
        fun fromId(raw: String?): SyncRecordStatus =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: LOCAL_ONLY
    }
}

enum class SyncEntityKind(val id: String, val label: String) {
    WATCH_HISTORY("watch_history", "Watch History"),
    CONTINUE_WATCHING("continue_watching", "Continue Watching"),
    PLAYBACK_POSITION("playback_position", "Playback Position"),
    RECENTLY_WATCHED("recently_watched", "Recently Watched"),
    MY_LIST("my_list", "My List"),
}

enum class SyncResolutionWinner {
    KEEP_LOCAL,
    ACCEPT_REMOTE,
}

@Immutable
data class SyncConflictResolution<T>(
    val winner: SyncResolutionWinner,
    val resolved: T,
    val reason: String,
)

@Immutable
data class WatchHistorySyncRecord(
    val contentId: String,
    val contentType: String,
    val episodeId: String?,
    val seriesId: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val title: String,
    val categoryId: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long,
    val completed: Boolean,
    val updatedAtMillis: Long,
    val syncStatus: SyncRecordStatus,
    val isDeleted: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
)

@Immutable
data class MyListSyncRecord(
    val contentId: String,
    val title: String,
    val categoryId: String,
    val contentType: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val artistOrCreator: String,
    val durationSeconds: Long,
    val addedAt: Long,
    val updatedAtMillis: Long,
    val syncStatus: SyncRecordStatus,
    val isDeleted: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
)

@Immutable
data class PlaybackSyncSummary(
    val isBackendConfigured: Boolean = false,
    val isCloudSyncActive: Boolean = false,
    val pendingHistoryChanges: Int = 0,
    val pendingMyListChanges: Int = 0,
    val lastSyncedAtMillis: Long? = null,
) {
    val totalPendingChanges: Int get() = pendingHistoryChanges + pendingMyListChanges
}

/**
 * Honest outcome returned by future multi-device sync coordination.
 */
sealed interface SyncBatchResult {
    data class BackendDisabled(val reason: String) : SyncBatchResult
    data class Completed(
        val pushedHistoryCount: Int,
        val mergedHistoryCount: Int,
        val pushedMyListCount: Int,
        val mergedMyListCount: Int,
        val syncedAtMillis: Long,
    ) : SyncBatchResult
    data class Failed(val message: String) : SyncBatchResult
}

/**
 * Future backend-ready contract for multi-device synchronization of Watch History,
 * Continue Watching, Playback Position, Recently Watched, and My List.
 * No live backend is connected in this build.
 */
interface PlaybackSyncGateway {
    val isBackendConfigured: Boolean
    val isAuthenticated: Boolean
    suspend fun pushWatchHistoryChanges(records: List<WatchHistorySyncRecord>): Result<List<String>>
    suspend fun pullWatchHistoryChanges(sinceEpochMs: Long): Result<List<WatchHistorySyncRecord>>
    suspend fun pushMyListChanges(records: List<MyListSyncRecord>): Result<List<String>>
    suspend fun pullMyListChanges(sinceEpochMs: Long): Result<List<MyListSyncRecord>>
}

/**
 * Honest default gateway when no backend or Firebase project is connected.
 * Never claims cross-device synchronization works.
 */
class UnconnectedPlaybackSyncGateway : PlaybackSyncGateway {
    override val isBackendConfigured: Boolean = false
    override val isAuthenticated: Boolean = false

    override suspend fun pushWatchHistoryChanges(records: List<WatchHistorySyncRecord>): Result<List<String>> =
        Result.failure(IllegalStateException("Watch history sync requires a connected account backend."))

    override suspend fun pullWatchHistoryChanges(sinceEpochMs: Long): Result<List<WatchHistorySyncRecord>> =
        Result.failure(IllegalStateException("Watch history sync requires a connected account backend."))

    override suspend fun pushMyListChanges(records: List<MyListSyncRecord>): Result<List<String>> =
        Result.failure(IllegalStateException("My List sync requires a connected account backend."))

    override suspend fun pullMyListChanges(sinceEpochMs: Long): Result<List<MyListSyncRecord>> =
        Result.failure(IllegalStateException("My List sync requires a connected account backend."))
}

/**
 * Deterministic policies for checkpoint throttling, Continue Watching series deduplication,
 * completion rules, conflict resolution, and watch-date formatting.
 */
object PlaybackSyncPolicy {
    const val CHECKPOINT_INTERVAL_MS = 5_000L
    const val CHECKPOINT_MIN_DELTA_MS = 2_000L
    const val CLOCK_SKEW_GUARD_MS = 2_000L

    fun shouldSaveCheckpoint(
        lastSavedPosMs: Long,
        lastSavedAtMs: Long,
        currentPosMs: Long,
        currentDurMs: Long,
        nowMs: Long,
        force: Boolean = false,
    ): Boolean {
        if (currentDurMs <= 0L) return false
        if (force) return currentPosMs >= 0L
        if (currentPosMs < PlayerPlaybackLogic.MIN_RESUME_POSITION_MS) return false
        val justCompleted = PlayerPlaybackLogic.isPlaybackCompleted(currentPosMs, currentDurMs) &&
            !PlayerPlaybackLogic.isPlaybackCompleted(lastSavedPosMs, currentDurMs)
        if (justCompleted) return true
        val elapsedMs = nowMs - lastSavedAtMs
        val posDeltaMs = abs(currentPosMs - lastSavedPosMs)
        return elapsedMs >= CHECKPOINT_INTERVAL_MS && posDeltaMs >= CHECKPOINT_MIN_DELTA_MS
    }

    /**
     * Keeps Continue Watching focused and duplicate-free:
     * - Filters out completed items and items below the minimum resume threshold.
     * - Preserves episode-level progress in `watch_history`, while showing only the most
     *   recently watched unfinished episode per series in Continue Watching.
     */
    fun deduplicateContinueWatchingBySeries(
        entries: List<ContinueWatchingEntry>,
    ): List<ContinueWatchingEntry> {
        val eligible = entries
            .filter { PlayerPlaybackLogic.shouldOfferResume(it) }
            .sortedByDescending { it.lastWatchedAt }
        val seenContentIds = mutableSetOf<String>()
        val seenSeriesIds = mutableSetOf<String>()
        val result = mutableListOf<ContinueWatchingEntry>()
        for (entry in eligible) {
            if (!seenContentIds.add(entry.contentId)) continue
            val sid = entry.seriesId?.takeIf { it.isNotBlank() }
            if (sid != null) {
                if (!seenSeriesIds.add(sid)) continue
            }
            result += entry
        }
        return result
    }

    /**
     * Builds a clean Recently Watched shelf ordered newest-first, avoiding duplicate IDs
     * already highlighted in Continue Watching when [excludeContentIds] is supplied.
     */
    fun buildRecentlyWatched(
        history: List<ContinueWatchingEntry>,
        excludeContentIds: Set<String> = emptySet(),
        limit: Int = 15,
    ): List<ContinueWatchingEntry> {
        if (history.isEmpty() || limit <= 0) return emptyList()
        return history
            .asSequence()
            .filter { it.contentId !in excludeContentIds }
            .sortedByDescending { it.lastWatchedAt }
            .distinctBy { it.contentId }
            .take(limit)
            .toList()
    }

    /**
     * Formats remaining playback duration concisely for Continue Watching cards.
     */
    fun formatRemainingLabel(positionMs: Long, durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        if (remainingMs == 0L) return "Completed"
        val totalSeconds = remainingMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m left"
            minutes > 0L -> "${minutes}m left"
            else -> "${seconds.coerceAtLeast(1L)}s left"
        }
    }

    /**
     * Last-write-wins conflict resolution with sensible playback safeguards:
     * 1. Explicit deletions (tombstones) win when strictly newer than the other record.
     * 2. Within a small clock-skew guard window, completion wins over incomplete, and
     *    further progress wins over an earlier checkpoint.
     * 3. Outside the skew window, the newer `updatedAtMillis` wins — except a stale
     *    incomplete record cannot downgrade a completed record with the same or newer watch time.
     */
    fun resolveWatchHistoryConflict(
        local: WatchHistorySyncRecord,
        remote: WatchHistorySyncRecord,
    ): SyncConflictResolution<WatchHistorySyncRecord> {
        val diff = remote.updatedAtMillis - local.updatedAtMillis
        // Within clock-skew window: apply deterministic progress/completion safeguard
        if (abs(diff) <= CLOCK_SKEW_GUARD_MS) {
            return when {
                local.isDeleted != remote.isDeleted -> {
                    if (remote.updatedAtMillis > local.updatedAtMillis) {
                        SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Remote deletion is newer")
                    } else {
                        SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Local state preserved on tie")
                    }
                }
                remote.completed && !local.completed ->
                    SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Completed remote progress wins skew tie")
                local.completed && !remote.completed ->
                    SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Completed local progress wins skew tie")
                remote.positionMs > local.positionMs ->
                    SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Further remote position wins skew tie")
                else ->
                    SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Local position preserved")
            }
        }
        if (diff > 0L) {
            if (local.completed && !remote.completed && !remote.isDeleted && remote.lastWatchedAt < local.lastWatchedAt) {
                return SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Guarded completed local record against older incomplete update")
            }
            return SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Remote update is newer")
        }
        return SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Local update is newer")
    }

    /**
     * Last-write-wins resolution for My List respecting soft-delete tombstones.
     * On exact timestamp ties, keeps a saved (non-deleted) item to avoid accidental loss.
     */
    fun resolveMyListConflict(
        local: MyListSyncRecord,
        remote: MyListSyncRecord,
    ): SyncConflictResolution<MyListSyncRecord> {
        return when {
            remote.updatedAtMillis > local.updatedAtMillis ->
                SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Remote My List change is newer")
            local.updatedAtMillis > remote.updatedAtMillis ->
                SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Local My List change is newer")
            !local.isDeleted && remote.isDeleted ->
                SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Kept saved local item on tie")
            local.isDeleted && !remote.isDeleted ->
                SyncConflictResolution(SyncResolutionWinner.ACCEPT_REMOTE, remote, "Kept saved remote item on tie")
            else ->
                SyncConflictResolution(SyncResolutionWinner.KEEP_LOCAL, local, "Local My List record preserved")
        }
    }

    fun formatEpisodeLabel(seasonNumber: Int?, episodeNumber: Int?): String = when {
        seasonNumber != null && seasonNumber > 0 && episodeNumber != null && episodeNumber > 0 ->
            "S$seasonNumber · E$episodeNumber"
        episodeNumber != null && episodeNumber > 0 -> "E$episodeNumber"
        else -> ""
    }

    fun formatLastWatchedDate(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs <= 0L) return "Unknown date"
        val delta = nowMs - epochMs
        if (delta in 0L..59_999L) return "Just now"
        val targetCal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val sameYear = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val sameDay = sameYear && targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return "Today, ${timeFmt.format(Date(epochMs))}"
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = targetCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        if (isYesterday) return "Yesterday, ${timeFmt.format(Date(epochMs))}"
        val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return dateFmt.format(Date(epochMs))
    }
}
