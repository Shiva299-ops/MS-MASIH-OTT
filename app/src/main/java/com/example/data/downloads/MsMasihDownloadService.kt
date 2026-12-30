package com.example.data.downloads

import android.app.Notification
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.exoplayer.scheduler.Scheduler
import com.example.R

/**
 * Background Media3 DownloadService displaying real transfer progress notifications.
 * Runs with foregroundServiceType="dataSync" for Android 14+ / Google Play compliance.
 */
@OptIn(UnstableApi::class)
class MsMasihDownloadService : DownloadService(
    Media3DownloadEngine.FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    Media3DownloadEngine.NOTIFICATION_CHANNEL_ID,
    R.string.download_channel_name,
    R.string.download_channel_description,
) {
    override fun getDownloadManager(): DownloadManager = Media3DownloadEngine.getDownloadManager(this)

    override fun getScheduler(): Scheduler = PlatformScheduler(this, JOB_ID)

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int,
    ): Notification {
        val helper = Media3DownloadEngine.getNotificationHelper(this)
        val message = when {
            notMetRequirements and Requirements.NETWORK_UNMETERED != 0 ->
                getString(R.string.download_waiting_wifi)
            notMetRequirements and Requirements.NETWORK != 0 ->
                getString(R.string.download_waiting_network)
            downloads.size == 1 ->
                getString(R.string.download_in_progress_single)
            else ->
                getString(R.string.download_in_progress_multi, downloads.size)
        }
        return helper.buildProgressNotification(
            this,
            R.drawable.ic_stat_download,
            Media3DownloadEngine.buildDownloadsPendingIntent(this),
            message,
            downloads,
            notMetRequirements,
        )
    }

    companion object {
        private const val TAG = "MsMasihDownloadService"
        private const val JOB_ID = 4101

        fun enqueueDownload(
            context: Context,
            contentId: String,
            streamUrl: String,
            mimeType: String? = null,
            keySetId: ByteArray? = null,
            streamKeys: List<StreamKey> = emptyList(),
        ) {
            val builder = DownloadRequest.Builder(contentId, Uri.parse(streamUrl))
            if (!mimeType.isNullOrBlank()) {
                builder.setMimeType(mimeType)
            }
            if (keySetId != null && keySetId.isNotEmpty()) {
                builder.setKeySetId(keySetId)
            }
            if (streamKeys.isNotEmpty()) {
                builder.setStreamKeys(streamKeys)
            }
            try {
                sendAddDownload(
                    context,
                    MsMasihDownloadService::class.java,
                    builder.build(),
                    false,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to dispatch add download: ${t.message}")
            }
        }

        fun pauseDownload(context: Context, contentId: String) {
            try {
                sendSetStopReason(
                    context,
                    MsMasihDownloadService::class.java,
                    contentId,
                    Media3DownloadEngine.STOP_REASON_USER_PAUSED,
                    false,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to pause download: ${t.message}")
            }
        }

        fun resumeDownload(context: Context, contentId: String) {
            try {
                sendSetStopReason(
                    context,
                    MsMasihDownloadService::class.java,
                    contentId,
                    Download.STOP_REASON_NONE,
                    false,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to resume download: ${t.message}")
            }
        }

        fun pauseAllDownloads(context: Context) {
            try {
                sendPauseDownloads(context, MsMasihDownloadService::class.java, false)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to pause all downloads: ${t.message}")
            }
        }

        fun resumeAllDownloads(context: Context) {
            try {
                sendResumeDownloads(context, MsMasihDownloadService::class.java, false)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to resume all downloads: ${t.message}")
            }
        }

        fun removeDownload(context: Context, contentId: String) {
            try {
                sendRemoveDownload(
                    context,
                    MsMasihDownloadService::class.java,
                    contentId,
                    false,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to remove download: ${t.message}")
            }
        }

        fun updateRequirements(context: Context, wifiOnly: Boolean) {
            Media3DownloadEngine.setWifiOnlyRequirement(context, wifiOnly)
            val flags = if (wifiOnly) {
                Requirements.NETWORK or Requirements.NETWORK_UNMETERED
            } else {
                Requirements.NETWORK
            }
            try {
                sendSetRequirements(
                    context,
                    MsMasihDownloadService::class.java,
                    Requirements(flags),
                    false,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to update download requirements: ${t.message}")
            }
        }
    }
}
