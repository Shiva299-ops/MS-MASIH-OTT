package com.example.data.repository

import android.content.Context
import android.util.Base64
import androidx.annotation.OptIn
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import com.example.data.downloads.Media3DownloadEngine
import com.example.data.downloads.MsMasihDownloadService
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.DeviceStorageSummary
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.DownloadQualityOption
import com.example.domain.model.DownloadStatus
import com.example.domain.model.UrlValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Bridge abstracting Media3 DownloadService commands so unit tests can run deterministically on JVM.
 */
@OptIn(UnstableApi::class)
interface DownloadServiceBridge {
    fun enqueue(
        contentId: String,
        streamUrl: String,
        mimeType: String?,
        streamKeys: List<StreamKey> = emptyList(),
        keySetId: ByteArray? = null,
    )
    fun pause(contentId: String)
    fun resume(contentId: String)
    fun pauseAll() {}
    fun resumeAll() {}
    fun remove(contentId: String)
    fun updateWifiOnlyRequirement(wifiOnly: Boolean)
}

@OptIn(UnstableApi::class)
class Media3ServiceBridge(private val context: Context) : DownloadServiceBridge {
    override fun enqueue(
        contentId: String,
        streamUrl: String,
        mimeType: String?,
        streamKeys: List<StreamKey>,
        keySetId: ByteArray?,
    ) {
        MsMasihDownloadService.enqueueDownload(
            context = context,
            contentId = contentId,
            streamUrl = streamUrl,
            mimeType = mimeType,
            keySetId = keySetId,
            streamKeys = streamKeys,
        )
    }

    override fun pause(contentId: String) {
        MsMasihDownloadService.pauseDownload(context, contentId)
    }

    override fun resume(contentId: String) {
        MsMasihDownloadService.resumeDownload(context, contentId)
    }

    override fun pauseAll() {
        MsMasihDownloadService.pauseAllDownloads(context)
    }

    override fun resumeAll() {
        MsMasihDownloadService.resumeAllDownloads(context)
    }

    override fun remove(contentId: String) {
        MsMasihDownloadService.removeDownload(context, contentId)
    }

    override fun updateWifiOnlyRequirement(wifiOnly: Boolean) {
        MsMasihDownloadService.updateRequirements(context, wifiOnly)
    }
}

/**
 * Manages per-profile download lists backed by shared, verified Media3 app-private storage.
 * Media files and cached sidecar subtitles are purged from disk only when the last profile referencing a title deletes it.
 */
@OptIn(UnstableApi::class)
class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val serviceBridge: DownloadServiceBridge = Media3ServiceBridge(context),
    private val mediaVerifier: (contentId: String, streamUrl: String) -> Boolean = { id, url ->
        Media3DownloadEngine.hasVerifiedCachedMedia(context, id, url)
    },
    private val storageReader: () -> Pair<Long, Long> = {
        Media3DownloadEngine.readAppStorageBytes(context)
    },
    private val appBytesReader: () -> Long = {
        Media3DownloadEngine.getTotalAppDownloadsBytes(context)
    },
    private val subtitleCacher: suspend (contentId: String, subtitleUrl: String) -> String? = { id, url ->
        Media3DownloadEngine.cacheSidecarSubtitle(context, id, url)
    },
    private val subtitleDeleter: (contentId: String) -> Unit = { id ->
        Media3DownloadEngine.deleteSidecarSubtitle(context, id)
    },
    private val terminalNotifier: (contentId: String, title: String, completed: Boolean, error: String?) -> Unit = { id, title, completed, err ->
        Media3DownloadEngine.postTerminalNotification(context, id, title, completed, err)
    },
    private val requestKeysReader: (contentId: String) -> List<StreamKey> = { id ->
        Media3DownloadEngine.getMedia3Download(context, id)?.request?.streamKeys.orEmpty()
    },
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private var media3Listener: DownloadManager.Listener? = null
    private var pollJob: Job? = null
    private val notifiedTerminalKeys = mutableSetOf<String>()

    fun observeDownloadsForProfile(profileId: String): Flow<List<DownloadItem>> =
        downloadDao.observeDownloadsForProfile(profileId).map { list -> list.map { it.toDomain() } }

    fun observeAllDownloads(): Flow<List<DownloadItem>> =
        downloadDao.observeAllDownloads().map { list -> list.map { it.toDomain() } }

    suspend fun getDownloadForProfile(profileId: String, contentId: String): DownloadItem? =
        downloadDao.getForProfile(profileId, contentId)?.toDomain()

    suspend fun fetchQualityOptions(streamUrl: String): List<DownloadQualityOption> =
        Media3DownloadEngine.fetchAvailableQualityOptions(context, streamUrl)

    suspend fun findVerifiedOfflineDownload(profileId: String, contentId: String): DownloadItem? {
        val item = getDownloadForProfile(profileId, contentId) ?: return null
        if (!DownloadPolicy.isPlayableOffline(item, clock())) return null
        val verifiedOnDisk = mediaVerifier(item.contentId, item.streamUrl)
        if (!verifiedOnDisk) {
            downloadDao.updateTransferForAllOwners(
                contentId = item.contentId,
                status = DownloadStatus.FAILED.raw,
                bytesDownloaded = 0L,
                totalBytes = item.totalBytes,
                isVerified = false,
                localPath = "",
                errorMessage = "Local file missing or corrupted. Re-download required.",
                updatedAt = clock(),
                percentDownloaded = -1f,
            )
            return null
        }
        return item
    }

    fun readDeviceStorage(currentDownloads: List<DownloadItem>): DeviceStorageSummary {
        val (available, total) = storageReader()
        val diskBytes = try {
            appBytesReader().coerceAtLeast(0L)
        } catch (_: Throwable) {
            0L
        }
        // Prefer real on-disk cache size; fall back to distinct tracked content bytes if cache empty in tests
        val trackedUniqueBytes = currentDownloads
            .distinctBy { it.contentId }
            .sumOf { it.displayBytes }
        val appUsed = if (diskBytes > 0L) diskBytes else trackedUniqueBytes
        return DeviceStorageSummary(
            appDownloadsBytes = appUsed,
            availableDeviceBytes = available.coerceAtLeast(0L),
            totalDeviceBytes = total.coerceAtLeast(0L),
        )
    }

    suspend fun queueIfLicensed(
        item: CatalogItem,
        profileId: String = UserDataRepository.DEFAULT_PROFILE_ID,
        seriesTitle: String = "",
        wifiOnlyDownloads: Boolean = true,
        isWifiConnected: Boolean = true,
        estimatedBytes: Long = 0L,
        expiresAtMillis: Long? = null,
        isDrmProtected: Boolean = false,
        qualityOption: DownloadQualityOption? = null,
        drmKeySetId: String = "",
        drmLicenseUrl: String = "",
        asyncScope: CoroutineScope? = null,
    ): Result<Unit> {
        if (!item.isDownloadable) {
            return Result.failure(IllegalStateException("This title is not cleared for offline download."))
        }
        if (item.isLocalPreview && !item.hasValidStream) {
            return Result.failure(IllegalStateException("LOCAL PREVIEW title: live downloads activate once an authorized HTTPS/HLS/DASH URL is connected."))
        }
        if (!item.hasValidStream) {
            return Result.failure(IllegalStateException("No authorized HTTPS/HLS/DASH URL is available for download."))
        }
        val (availableBytes, _) = storageReader()
        if (availableBytes > 0L && !DownloadPolicy.hasEnoughStorage(availableBytes, estimatedBytes)) {
            return Result.failure(IllegalStateException("Insufficient storage space. Free up at least 100 MB to download."))
        }

        val now = clock()
        val existingForContent = downloadDao.getAllForContent(item.contentId)
        val verifiedShared = existingForContent.firstOrNull { row ->
            row.status == DownloadStatus.COMPLETED.raw &&
                row.isVerified &&
                row.bytesDownloaded > 0L &&
                !DownloadPolicy.isExpired(row.expiresAtMillis, now) &&
                mediaVerifier(row.contentId, row.streamUrl)
        }
        val nextOrder = (downloadDao.maxQueueOrder(profileId) ?: 0) + 1
        val inferredMime = inferMimeType(item.playableUrl)
        val resolvedSeriesTitle = seriesTitle.ifBlank { item.seriesId.orEmpty() }
        val resolvedQualityLabel = qualityOption?.label.orEmpty()

        if (verifiedShared != null) {
            // Reuse shared verified file storage while keeping independent per-profile ownership in Room
            downloadDao.upsert(
                DownloadEntity(
                    profileId = profileId,
                    contentId = item.contentId,
                    title = item.title,
                    categoryId = item.category.id,
                    posterUrl = item.primaryImageUrl,
                    streamUrl = item.playableUrl,
                    bytesDownloaded = verifiedShared.bytesDownloaded,
                    totalBytes = verifiedShared.totalBytes,
                    status = DownloadStatus.COMPLETED.raw,
                    isRightsCleared = true,
                    updatedAt = now,
                    contentType = item.contentType.raw,
                    seriesId = item.seriesId,
                    seriesTitle = resolvedSeriesTitle,
                    seasonNumber = item.seasonNumber,
                    episodeNumber = item.episodeNumber,
                    durationSeconds = item.durationSeconds,
                    localPath = verifiedShared.localPath,
                    mimeType = verifiedShared.mimeType.ifBlank { inferredMime },
                    expiresAtMillis = expiresAtMillis ?: verifiedShared.expiresAtMillis,
                    isDrmProtected = isDrmProtected || verifiedShared.isDrmProtected,
                    isVerified = true,
                    errorMessage = null,
                    queueOrder = nextOrder,
                    isKidsEligible = item.isKidsEligible ?: item.isFamilyFriendly,
                    percentDownloaded = 100f,
                    qualityLabel = verifiedShared.qualityLabel.ifBlank { resolvedQualityLabel },
                    subtitleLocalUri = verifiedShared.subtitleLocalUri,
                    drmKeySetId = verifiedShared.drmKeySetId.ifBlank { drmKeySetId },
                    drmLicenseUrl = verifiedShared.drmLicenseUrl.ifBlank { drmLicenseUrl },
                ),
            )
            return Result.success(Unit)
        }

        // Leave status as QUEUED (not user-PAUSED) when Wi-Fi Only blocks cellular transfer so Media3
        // Requirements + PlatformScheduler automatically resume as soon as Wi-Fi connects.
        val wifiBlocked = DownloadPolicy.isWifiRequiredBlocked(wifiOnlyDownloads, isWifiConnected)
        val initialError = if (wifiBlocked) "Waiting for Wi-Fi connection (Wi-Fi Only is enabled)." else null
        clearTerminalKeys(item.contentId)

        downloadDao.upsert(
            DownloadEntity(
                profileId = profileId,
                contentId = item.contentId,
                title = item.title,
                categoryId = item.category.id,
                posterUrl = item.primaryImageUrl,
                streamUrl = item.playableUrl,
                bytesDownloaded = 0L,
                totalBytes = estimatedBytes.coerceAtLeast(0L),
                status = DownloadStatus.QUEUED.raw,
                isRightsCleared = true,
                updatedAt = now,
                contentType = item.contentType.raw,
                seriesId = item.seriesId,
                seriesTitle = resolvedSeriesTitle,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber,
                durationSeconds = item.durationSeconds,
                localPath = "",
                mimeType = inferredMime,
                expiresAtMillis = expiresAtMillis,
                isDrmProtected = isDrmProtected,
                isVerified = false,
                errorMessage = initialError,
                queueOrder = nextOrder,
                isKidsEligible = item.isKidsEligible ?: item.isFamilyFriendly,
                percentDownloaded = -1f,
                qualityLabel = resolvedQualityLabel,
                subtitleLocalUri = "",
                drmKeySetId = drmKeySetId,
                drmLicenseUrl = drmLicenseUrl,
            ),
        )
        serviceBridge.updateWifiOnlyRequirement(wifiOnlyDownloads)
        serviceBridge.enqueue(
            contentId = item.contentId,
            streamUrl = item.playableUrl,
            mimeType = inferredMime.ifBlank { null },
            streamKeys = qualityOption?.streamKeys.orEmpty(),
            keySetId = decodeKeySetId(drmKeySetId),
        )

        if (UrlValidator.isSafeMediaUrl(item.subtitleUrl) && !wifiBlocked) {
            if (asyncScope != null) {
                asyncScope.launch(Dispatchers.IO) {
                    val cachedUri = subtitleCacher(item.contentId, item.subtitleUrl)
                    if (!cachedUri.isNullOrBlank()) {
                        downloadDao.updateSubtitleLocalUriForAllOwners(item.contentId, cachedUri, clock())
                    }
                }
            }
        }
        return Result.success(Unit)
    }

    suspend fun pauseDownload(profileId: String, contentId: String) {
        downloadDao.updateStatusForProfile(
            profileId = profileId,
            contentId = contentId,
            status = DownloadStatus.PAUSED.raw,
            errorMessage = null,
            updatedAt = clock(),
        )
        serviceBridge.pause(contentId)
    }

    suspend fun pauseAll(profileId: String): Int {
        val now = clock()
        val activeRows = downloadDao.getAll().filter {
            it.profileId == profileId &&
                (it.status == DownloadStatus.DOWNLOADING.raw || it.status == DownloadStatus.QUEUED.raw)
        }
        activeRows.forEach { row ->
            downloadDao.updateStatusForProfile(
                profileId = profileId,
                contentId = row.contentId,
                status = DownloadStatus.PAUSED.raw,
                errorMessage = null,
                updatedAt = now,
            )
            serviceBridge.pause(row.contentId)
        }
        return activeRows.size
    }

    suspend fun resumeAll(
        profileId: String,
        wifiOnlyDownloads: Boolean = true,
        isWifiConnected: Boolean = true,
    ): Result<Int> {
        val resumable = downloadDao.getAll().filter {
            it.profileId == profileId &&
                (it.status == DownloadStatus.PAUSED.raw || it.status == DownloadStatus.FAILED.raw)
        }
        var count = 0
        var firstError: Throwable? = null
        resumable.forEach { row ->
            val result = resumeDownload(profileId, row.contentId, wifiOnlyDownloads, isWifiConnected)
            if (result.isSuccess) {
                count += 1
            } else if (firstError == null) {
                firstError = result.exceptionOrNull()
            }
        }
        return if (count == 0 && firstError != null) {
            Result.failure(firstError)
        } else {
            Result.success(count)
        }
    }

    suspend fun resumeDownload(
        profileId: String,
        contentId: String,
        wifiOnlyDownloads: Boolean = true,
        isWifiConnected: Boolean = true,
    ): Result<Unit> {
        val existing = downloadDao.getForProfile(profileId, contentId)
            ?: return Result.failure(IllegalStateException("Download entry not found."))
        val (availableBytes, _) = storageReader()
        val remaining = (existing.totalBytes - existing.bytesDownloaded).coerceAtLeast(0L)
        if (availableBytes > 0L && !DownloadPolicy.hasEnoughStorage(availableBytes, remaining)) {
            downloadDao.updateStatusForProfile(
                profileId = profileId,
                contentId = contentId,
                status = DownloadStatus.FAILED.raw,
                errorMessage = "Insufficient storage space to resume.",
                updatedAt = clock(),
            )
            return Result.failure(IllegalStateException("Insufficient storage space to resume download."))
        }

        val wifiBlocked = DownloadPolicy.isWifiRequiredBlocked(wifiOnlyDownloads, isWifiConnected)
        clearTerminalKeys(contentId)
        downloadDao.updateStatusForProfile(
            profileId = profileId,
            contentId = contentId,
            status = DownloadStatus.QUEUED.raw,
            errorMessage = if (wifiBlocked) "Waiting for Wi-Fi connection (Wi-Fi Only is enabled)." else null,
            updatedAt = clock(),
        )
        serviceBridge.updateWifiOnlyRequirement(wifiOnlyDownloads)
        if (existing.status == DownloadStatus.FAILED.raw) {
            // Re-enqueue once while preserving previously selected HLS/DASH streamKeys
            serviceBridge.enqueue(
                contentId = existing.contentId,
                streamUrl = existing.streamUrl,
                mimeType = existing.mimeType.ifBlank { null },
                streamKeys = requestKeysReader(existing.contentId),
                keySetId = decodeKeySetId(existing.drmKeySetId),
            )
        } else {
            serviceBridge.resume(contentId)
        }
        return Result.success(Unit)
    }

    suspend fun deleteDownload(profileId: String, contentId: String) {
        downloadDao.deleteForProfile(profileId, contentId)
        purgeUnreferencedMedia(contentId)
    }

    suspend fun deleteSeries(profileId: String, seriesId: String): Long {
        val matching = downloadDao.getAll().filter { it.profileId == profileId && it.seriesId == seriesId }
        downloadDao.deleteSeriesForProfile(profileId, seriesId)
        var freedBytes = 0L
        matching.distinctBy { it.contentId }.forEach { row ->
            if (purgeUnreferencedMedia(row.contentId)) {
                freedBytes += row.bytesDownloaded.coerceAtLeast(0L)
            }
        }
        return freedBytes
    }

    suspend fun deleteWatched(profileId: String, watchedContentIds: Set<String>): Pair<Int, Long> {
        if (watchedContentIds.isEmpty()) return 0 to 0L
        val matching = downloadDao.getAll().filter {
            it.profileId == profileId &&
                it.status == DownloadStatus.COMPLETED.raw &&
                watchedContentIds.contains(it.contentId)
        }
        var freedBytes = 0L
        matching.forEach { row ->
            downloadDao.deleteForProfile(profileId, row.contentId)
            if (purgeUnreferencedMedia(row.contentId)) {
                freedBytes += row.bytesDownloaded.coerceAtLeast(0L)
            }
        }
        return matching.size to freedBytes
    }

    suspend fun clearProfileDownloads(profileId: String): Long {
        val owned = downloadDao.getAll().filter { it.profileId == profileId }
        downloadDao.clearForProfile(profileId)
        var freedBytes = 0L
        owned.forEach { row ->
            if (purgeUnreferencedMedia(row.contentId)) {
                freedBytes += row.bytesDownloaded.coerceAtLeast(0L)
            }
        }
        return freedBytes
    }

    private suspend fun purgeUnreferencedMedia(contentId: String): Boolean {
        // Reference-counted cleanup: only purge underlying Media3 file and subtitle when no profile still owns it
        if (downloadDao.countReferences(contentId) == 0) {
            serviceBridge.remove(contentId)
            subtitleDeleter(contentId)
            clearTerminalKeys(contentId)
            return true
        }
        return false
    }

    private fun clearTerminalKeys(contentId: String) {
        notifiedTerminalKeys.remove("done_$contentId")
        notifiedTerminalKeys.remove("fail_$contentId")
    }

    suspend fun verifyCompletedDownloads() {
        val now = clock()
        val rows = downloadDao.getAll().filter { it.status == DownloadStatus.COMPLETED.raw }
        rows.forEach { row ->
            val exists = mediaVerifier(row.contentId, row.streamUrl)
            if (!exists || row.bytesDownloaded <= 0L) {
                downloadDao.updateTransferForAllOwners(
                    contentId = row.contentId,
                    status = DownloadStatus.FAILED.raw,
                    bytesDownloaded = 0L,
                    totalBytes = row.totalBytes,
                    isVerified = false,
                    localPath = "",
                    errorMessage = "Local file missing or incomplete. Please re-download.",
                    updatedAt = now,
                    percentDownloaded = -1f,
                )
            }
        }
    }

    fun updateWifiRequirement(wifiOnly: Boolean) {
        serviceBridge.updateWifiOnlyRequirement(wifiOnly)
    }

    fun startObservingMedia3(scope: CoroutineScope) {
        if (media3Listener != null) return
        val manager = try {
            Media3DownloadEngine.getDownloadManager(context)
        } catch (_: Throwable) {
            return
        }
        val listener = object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?,
            ) {
                scope.launch(Dispatchers.IO) {
                    syncDownloadState(download, finalException, scope)
                }
                ensurePolling(downloadManager, scope)
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                ensurePolling(downloadManager, scope)
            }
        }
        media3Listener = listener
        manager.addListener(listener)
        // Reconcile persisted Media3 index rows that changed state while the app process was stopped
        scope.launch(Dispatchers.IO) {
            reconcileMedia3Downloads(Media3DownloadEngine.getAllMedia3Downloads(context), scope)
        }
        ensurePolling(manager, scope)
    }

    internal suspend fun reconcileMedia3Downloads(
        downloads: List<Download>,
        scope: CoroutineScope? = null,
    ) {
        downloads.forEach { dl ->
            syncDownloadState(dl, null, scope)
        }
    }

    fun stopObservingMedia3() {
        pollJob?.cancel()
        pollJob = null
        val listener = media3Listener ?: return
        try {
            Media3DownloadEngine.getDownloadManager(context).removeListener(listener)
        } catch (_: Throwable) {
            // Safe teardown
        }
        media3Listener = null
    }

    private fun ensurePolling(manager: DownloadManager, scope: CoroutineScope) {
        val hasActive = manager.currentDownloads.any { it.state == Download.STATE_DOWNLOADING }
        if (!hasActive) {
            pollJob?.cancel()
            pollJob = null
            return
        }
        if (pollJob?.isActive == true) return
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val active = manager.currentDownloads
                if (active.none { it.state == Download.STATE_DOWNLOADING }) break
                active.forEach { syncDownloadState(it, null, scope) }
                delay(1_000L)
            }
        }
    }

    internal suspend fun syncDownloadState(
        download: Download,
        finalException: Exception?,
        scope: CoroutineScope? = null,
    ) {
        val now = clock()
        val contentId = download.request.id
        val streamUrl = download.request.uri.toString()
        val downloadedBytes = download.bytesDownloaded.coerceAtLeast(0L)
        val totalBytes = download.contentLength.takeIf { it > 0L } ?: 0L
        val percent = download.percentDownloaded.takeIf { it >= 0f && it <= 100f } ?: -1f

        val (status, verified, localPath, errorMsg) = when (download.state) {
            Download.STATE_COMPLETED -> {
                val ok = downloadedBytes > 0L && mediaVerifier(contentId, streamUrl)
                if (ok) {
                    TransferState(
                        status = DownloadStatus.COMPLETED,
                        verified = true,
                        localPath = "media3://$contentId",
                        error = null,
                    )
                } else {
                    TransferState(
                        status = DownloadStatus.FAILED,
                        verified = false,
                        localPath = "",
                        error = "Download verification failed. File incomplete or unreadable.",
                    )
                }
            }
            Download.STATE_DOWNLOADING -> TransferState(DownloadStatus.DOWNLOADING, false, "", null)
            Download.STATE_QUEUED, Download.STATE_RESTARTING -> {
                val existingMsg = downloadDao.getAllForContent(contentId).firstOrNull()?.errorMessage
                TransferState(
                    DownloadStatus.QUEUED,
                    false,
                    "",
                    existingMsg?.takeIf { it.contains("Wi-Fi", ignoreCase = true) },
                )
            }
            Download.STATE_STOPPED -> TransferState(
                status = DownloadStatus.PAUSED,
                verified = false,
                localPath = "",
                error = null,
            )
            Download.STATE_FAILED -> TransferState(
                status = DownloadStatus.FAILED,
                verified = false,
                localPath = "",
                error = finalException?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Download interrupted. Check connection and retry.",
            )
            else -> return
        }

        val previousRows = downloadDao.getAllForContent(contentId)
        val previousStatus = previousRows.firstOrNull()?.status
        val title = previousRows.firstOrNull()?.title ?: contentId

        downloadDao.updateTransferForAllOwners(
            contentId = contentId,
            status = status.raw,
            bytesDownloaded = downloadedBytes,
            totalBytes = totalBytes,
            isVerified = verified,
            localPath = localPath,
            errorMessage = errorMsg,
            updatedAt = now,
            percentDownloaded = if (status == DownloadStatus.COMPLETED) 100f else percent,
        )

        if (status == DownloadStatus.COMPLETED && previousStatus != DownloadStatus.COMPLETED.raw && notifiedTerminalKeys.add("done_$contentId")) {
            terminalNotifier(contentId, title, true, null)
        } else if (status == DownloadStatus.FAILED && previousStatus != DownloadStatus.FAILED.raw && notifiedTerminalKeys.add("fail_$contentId")) {
            terminalNotifier(contentId, title, false, errorMsg)
        }
    }

    private fun decodeKeySetId(encoded: String): ByteArray? {
        if (encoded.isBlank()) return null
        return try {
            Base64.decode(encoded, Base64.DEFAULT).takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun inferMimeType(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains(".m3u8") -> "application/x-mpegURL"
            lower.contains(".mpd") -> "application/dash+xml"
            lower.contains(".mp4") -> "video/mp4"
            else -> ""
        }
    }

    private fun DownloadEntity.toDomain(): DownloadItem {
        val cat = ContentCategory.fromRaw(categoryId)
        return DownloadItem(
            contentId = contentId,
            title = title,
            category = cat,
            posterUrl = posterUrl,
            streamUrl = streamUrl,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            status = DownloadStatus.fromRaw(status),
            isRightsCleared = isRightsCleared,
            updatedAt = updatedAt,
            profileId = profileId,
            contentType = ContentType.fromRaw(contentType, cat),
            seriesId = seriesId,
            seriesTitle = seriesTitle,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            durationSeconds = durationSeconds,
            localPath = localPath,
            mimeType = mimeType,
            expiresAtMillis = expiresAtMillis,
            isDrmProtected = isDrmProtected,
            isVerified = isVerified,
            errorMessage = errorMessage,
            queueOrder = queueOrder,
            isKidsEligible = isKidsEligible,
            percentDownloaded = percentDownloaded,
            qualityLabel = qualityLabel,
            subtitleLocalUri = subtitleLocalUri,
            drmKeySetId = drmKeySetId,
            drmLicenseUrl = drmLicenseUrl,
        )
    }

    private data class TransferState(
        val status: DownloadStatus,
        val verified: Boolean,
        val localPath: String,
        val error: String?,
    )
}
