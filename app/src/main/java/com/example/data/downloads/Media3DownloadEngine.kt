package com.example.data.downloads

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.StreamKey
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.scheduler.Requirements
import com.example.MainActivity
import com.example.R
import com.example.domain.model.DownloadQualityOption
import com.example.domain.model.UrlValidator
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Process-wide singleton providing Media3's SimpleCache, DownloadManager, and CacheDataSource factories.
 * All media files and sidecar subtitles stay inside app-private internal storage.
 */
@OptIn(UnstableApi::class)
object Media3DownloadEngine {
    const val NOTIFICATION_CHANNEL_ID = "ms_masih_downloads_channel"
    const val FOREGROUND_NOTIFICATION_ID = 4102
    const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
    const val STOP_REASON_USER_PAUSED = 1

    private const val DOWNLOAD_DIR_NAME = "media_downloads"
    private const val SUBTITLE_DIR_NAME = "download_subtitles"
    private const val MAX_PARALLEL_DOWNLOADS = 2
    private const val TERMINAL_NOTIFICATION_BASE_ID = 4200
    private const val MAX_SUBTITLE_BYTES = 5L * 1024L * 1024L

    @Volatile
    private var databaseProvider: StandaloneDatabaseProvider? = null

    @Volatile
    private var downloadCache: Cache? = null

    @Volatile
    private var downloadManager: DownloadManager? = null

    @Volatile
    private var notificationHelper: DownloadNotificationHelper? = null

    private val downloadExecutor: ExecutorService by lazy {
        Executors.newFixedThreadPool(MAX_PARALLEL_DOWNLOADS) { runnable ->
            Thread(runnable, "ms-masih-download-worker").apply { isDaemon = true }
        }
    }

    fun getDownloadDirectory(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DOWNLOAD_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getSubtitlesDirectory(context: Context): File {
        val dir = File(context.applicationContext.filesDir, SUBTITLE_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getDatabaseProvider(context: Context): StandaloneDatabaseProvider {
        return databaseProvider ?: synchronized(this) {
            databaseProvider ?: StandaloneDatabaseProvider(context.applicationContext).also {
                databaseProvider = it
            }
        }
    }

    fun getDownloadCache(context: Context): Cache {
        return downloadCache ?: synchronized(this) {
            downloadCache ?: SimpleCache(
                getDownloadDirectory(context),
                NoOpCacheEvictor(),
                getDatabaseProvider(context),
            ).also { downloadCache = it }
        }
    }

    fun getNotificationHelper(context: Context): DownloadNotificationHelper {
        return notificationHelper ?: synchronized(this) {
            notificationHelper ?: DownloadNotificationHelper(
                context.applicationContext,
                NOTIFICATION_CHANNEL_ID,
            ).also { notificationHelper = it }
        }
    }

    fun buildDownloadsPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DOWNLOADS, true)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context.applicationContext, FOREGROUND_NOTIFICATION_ID, intent, flags)
    }

    fun postTerminalNotification(
        context: Context,
        contentId: String,
        title: String,
        completed: Boolean,
        errorMessage: String? = null,
    ) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notificationId = TERMINAL_NOTIFICATION_BASE_ID + (contentId.hashCode() and 0x0FFF)
        val body = if (completed) {
            appContext.getString(R.string.download_notif_completed_body, title)
        } else {
            errorMessage?.takeIf { it.isNotBlank() }
                ?: appContext.getString(R.string.download_notif_failed_body, title)
        }
        val header = appContext.getString(
            if (completed) R.string.download_notif_completed_title else R.string.download_notif_failed_title,
        )
        val notification = NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(header)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(buildDownloadsPendingIntent(appContext))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun getHttpDataSourceFactory(): DefaultHttpDataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setUserAgent("MsMasihPlay-Android/1.0")
            .setAllowCrossProtocolRedirects(true)

    fun getDownloadManager(context: Context): DownloadManager {
        return downloadManager ?: synchronized(this) {
            downloadManager ?: run {
                val appContext = context.applicationContext
                DownloadManager(
                    appContext,
                    getDatabaseProvider(appContext),
                    getDownloadCache(appContext),
                    getHttpDataSourceFactory(),
                    downloadExecutor,
                ).apply {
                    maxParallelDownloads = MAX_PARALLEL_DOWNLOADS
                    requirements = Requirements(Requirements.NETWORK)
                }.also { downloadManager = it }
            }
        }
    }

    fun setWifiOnlyRequirement(context: Context, wifiOnly: Boolean) {
        val flags = if (wifiOnly) {
            Requirements.NETWORK or Requirements.NETWORK_UNMETERED
        } else {
            Requirements.NETWORK
        }
        getDownloadManager(context).requirements = Requirements(flags)
    }

    /**
     * Read-only CacheDataSource factory used by ExoPlayer.
     * When [offlineOnly] is true, upstream network access is disabled so playback stays strictly local.
     */
    fun buildPlaybackDataSourceFactory(context: Context, offlineOnly: Boolean): DataSource.Factory {
        val appContext = context.applicationContext
        val cache = getDownloadCache(appContext)
        val upstreamFactory: DataSource.Factory = if (offlineOnly) {
            AppPrivateFileOnlyDataSourceFactory(appContext.filesDir)
        } else {
            DefaultDataSource.Factory(appContext, getHttpDataSourceFactory())
        }
        return CacheDataSource.Factory()
            .setCache(cache)
            .setCacheReadDataSourceFactory(FileDataSource.Factory())
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Strict offline fallback DataSource that permits ONLY file:// reads inside app-private filesDir
     * (e.g., cached sidecar .vtt/.srt subtitles) and rejects every network/external URI immediately.
     */
    internal class AppPrivateFileOnlyDataSourceFactory(
        private val allowedRootDir: File,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = AppPrivateFileOnlyDataSource(allowedRootDir)
    }

    private class AppPrivateFileOnlyDataSource(
        private val allowedRootDir: File,
    ) : DataSource {
        private val fileDataSource = FileDataSource()
        private var opened = false

        override fun addTransferListener(transferListener: TransferListener) {
            fileDataSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val uri = dataSpec.uri
            val isLocalFile = uri.scheme.equals("file", ignoreCase = true)
            val path = uri.path.orEmpty()
            val insideRoot = if (isLocalFile && path.isNotBlank()) {
                try {
                    val canonicalRoot = allowedRootDir.canonicalPath
                    val canonicalTarget = File(path).canonicalPath
                    canonicalTarget.startsWith(canonicalRoot + File.separator) || canonicalTarget == canonicalRoot
                } catch (_: IOException) {
                    false
                }
            } else {
                false
            }
            if (!insideRoot) {
                throw IOException("Offline Mode: network and external reads are disabled.")
            }
            opened = true
            return fileDataSource.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            fileDataSource.read(buffer, offset, length)

        override fun getUri(): Uri? = if (opened) fileDataSource.uri else null

        override fun close() {
            if (opened) {
                opened = false
                fileDataSource.close()
            }
        }
    }

    fun getMedia3Download(context: Context, contentId: String): Download? {
        return try {
            getDownloadManager(context).downloadIndex.getDownload(contentId)
        } catch (_: Throwable) {
            null
        }
    }

    fun getAllMedia3Downloads(context: Context): List<Download> {
        return try {
            val cursor = getDownloadManager(context).downloadIndex.getDownloads()
            val list = mutableListOf<Download>()
            cursor.use {
                while (it.moveToNext()) {
                    list.add(it.download)
                }
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Strictly verifies completed downloads via Media3's DownloadIndex.
     * Partial chunks (`getCachedBytes > 0`) are never treated as verified offline media.
     */
    fun hasVerifiedCachedMedia(context: Context, contentId: String, streamUrl: String): Boolean {
        if (contentId.isBlank() || streamUrl.isBlank()) return false
        val dl = getMedia3Download(context, contentId) ?: return false
        return dl.state == Download.STATE_COMPLETED && dl.bytesDownloaded > 0L
    }

    fun readAppStorageBytes(context: Context): Pair<Long, Long> {
        return try {
            val stat = StatFs(context.applicationContext.filesDir.path)
            val total = stat.blockCountLong * stat.blockSizeLong
            val available = stat.availableBlocksLong * stat.blockSizeLong
            available to total
        } catch (_: Throwable) {
            0L to 0L
        }
    }

    fun getTotalAppDownloadsBytes(context: Context): Long {
        val mediaBytes = try {
            getDownloadCache(context).cacheSpace.coerceAtLeast(0L)
        } catch (_: Throwable) {
            computeDirectorySize(getDownloadDirectory(context))
        }
        val subtitleBytes = computeDirectorySize(getSubtitlesDirectory(context))
        return mediaBytes + subtitleBytes
    }

    suspend fun cacheSidecarSubtitle(
        context: Context,
        contentId: String,
        subtitleUrl: String,
    ): String? = withContext(Dispatchers.IO) {
        if (!UrlValidator.isSafeMediaUrl(subtitleUrl)) return@withContext null
        val safeId = contentId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = if (subtitleUrl.lowercase().contains(".vtt")) "vtt" else "srt"
        val outFile = File(getSubtitlesDirectory(context), "$safeId.$ext")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(subtitleUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MsMasihPlay-Android/1.0")
            }
            if (connection.responseCode !in 200..299) return@withContext null
            val totalDeclared = connection.contentLengthLong
            if (totalDeclared > MAX_SUBTITLE_BYTES) return@withContext null
            connection.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_SUBTITLE_BYTES) {
                            output.close()
                            outFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (outFile.exists() && outFile.length() > 0L) Uri.fromFile(outFile).toString() else null
        } catch (_: Throwable) {
            outFile.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun deleteSidecarSubtitle(context: Context, contentId: String) {
        val safeId = contentId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = getSubtitlesDirectory(context)
        listOf("vtt", "srt").forEach { ext ->
            val file = File(dir, "$safeId.$ext")
            if (file.exists()) file.delete()
        }
    }

    /**
     * Queries real stream video tracks via Media3's [DownloadHelper] for adaptive HLS/DASH streams.
     * Single-format progressive MP4 URLs return an honest single-format entry with no fabricated options.
     */
    suspend fun fetchAvailableQualityOptions(
        context: Context,
        streamUrl: String,
    ): List<DownloadQualityOption> {
        if (!UrlValidator.isSafeMediaUrl(streamUrl)) return emptyList()
        val lower = streamUrl.lowercase()
        val isAdaptive = lower.contains(".m3u8") || lower.contains(".mpd")
        if (!isAdaptive) {
            return listOf(
                DownloadQualityOption(
                    id = "single_format",
                    label = "Single Format (Original)",
                    description = "Direct stream file — resolution selection unavailable",
                    isAdaptiveAuto = false,
                    isSingleFormat = true,
                ),
            )
        }
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val helper = try {
                    val item = MediaItem.Builder().setUri(Uri.parse(streamUrl)).build()
                    DownloadHelper.Factory()
                        .setDataSourceFactory(getHttpDataSourceFactory())
                        .create(item)
                } catch (_: Throwable) {
                    cont.resume(
                        listOf(
                            DownloadQualityOption(
                                id = "auto",
                                label = "Auto (Best Available)",
                                description = "Download adaptive stream default tracks",
                                isAdaptiveAuto = true,
                            ),
                        ),
                    )
                    return@suspendCancellableCoroutine
                }
                cont.invokeOnCancellation {
                    try {
                        helper.release()
                    } catch (_: Throwable) {
                        // Safe release
                    }
                }
                helper.prepare(
                    object : DownloadHelper.Callback {
                        override fun onPrepared(helper: DownloadHelper, tracksInfoAvailable: Boolean) {
                            val options = if (tracksInfoAvailable) {
                                extractOptionsFromHelper(helper)
                            } else {
                                listOf(
                                    DownloadQualityOption(
                                        id = "auto",
                                        label = "Auto (Best Available)",
                                        description = "Download adaptive stream default tracks",
                                        isAdaptiveAuto = true,
                                    ),
                                )
                            }
                            try {
                                helper.release()
                            } catch (_: Throwable) {
                                // Safe release
                            }
                            if (cont.isActive) cont.resume(options)
                        }

                        override fun onPrepareError(helper: DownloadHelper, e: IOException) {
                            try {
                                helper.release()
                            } catch (_: Throwable) {
                                // Safe release
                            }
                            if (cont.isActive) {
                                cont.resume(
                                    listOf(
                                        DownloadQualityOption(
                                            id = "auto",
                                            label = "Auto (Best Available)",
                                            description = "Download adaptive stream default tracks",
                                            isAdaptiveAuto = true,
                                        ),
                                    ),
                                )
                            }
                        }
                    },
                )
            }
        }
    }

    private fun extractOptionsFromHelper(helper: DownloadHelper): List<DownloadQualityOption> {
        val byHeight = linkedMapOf<Int, Int>()
        for (periodIndex in 0 until helper.periodCount) {
            val mapped = helper.getMappedTrackInfo(periodIndex)
            for (rendererIndex in 0 until mapped.rendererCount) {
                if (mapped.getRendererType(rendererIndex) != C.TRACK_TYPE_VIDEO) continue
                val groupArray = mapped.getTrackGroups(rendererIndex)
                for (groupIndex in 0 until groupArray.length) {
                    val group = groupArray.get(groupIndex)
                    for (trackIndex in 0 until group.length) {
                        val format = group.getFormat(trackIndex)
                        if (format.height <= 0) continue
                        val existing = byHeight[format.height]
                        val bitrate = format.bitrate.coerceAtLeast(0)
                        if (existing == null || bitrate > existing) {
                            byHeight[format.height] = bitrate
                        }
                    }
                }
            }
        }
        val autoOption = DownloadQualityOption(
            id = "auto",
            label = "Auto (Recommended)",
            description = "Balanced track selection for this stream",
            isAdaptiveAuto = true,
        )
        if (byHeight.size <= 1) {
            return listOf(autoOption)
        }
        val trackOptions = byHeight.entries
            .sortedByDescending { it.key }
            .map { (height, bitrate) ->
                val resolvedKeys = resolveStreamKeysForHeight(helper, height)
                val kbps = bitrate / 1000
                val tier = when {
                    height >= 1080 -> "Full HD"
                    height >= 720 -> "HD"
                    height >= 480 -> "Standard"
                    else -> "Data Saver"
                }
                val desc = if (kbps > 0) "$tier · ~${kbps} kbps video" else tier
                DownloadQualityOption(
                    id = "${height}p",
                    label = "${height}p",
                    description = desc,
                    height = height,
                    bitrateBps = bitrate,
                    streamKeys = resolvedKeys,
                )
            }
        return listOf(autoOption) + trackOptions
    }

    /**
     * Uses Media3's own track selection + DownloadRequest builder so HLS and DASH StreamKeys
     * always use the exact manifest indices instead of renderer-relative group offsets.
     */
    private fun resolveStreamKeysForHeight(helper: DownloadHelper, height: Int): List<StreamKey> {
        return try {
            val params = TrackSelectionParameters.Builder()
                .setMinVideoSize(0, height)
                .setMaxVideoSize(Int.MAX_VALUE, height)
                .setPreferredAudioLanguages("en", "hi")
                .build()
            for (periodIndex in 0 until helper.periodCount) {
                helper.clearTrackSelections(periodIndex)
                helper.addTrackSelection(periodIndex, params)
            }
            helper.getDownloadRequest("quality_probe", null).streamKeys
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun computeDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
