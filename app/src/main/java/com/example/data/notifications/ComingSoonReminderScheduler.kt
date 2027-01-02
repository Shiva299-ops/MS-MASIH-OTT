package com.example.data.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.OttDatabase
import com.example.domain.model.AppNotification
import com.example.domain.model.DataOwnerPolicy
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.NotificationType
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Central Android notification channel, permission, tap-navigation, and inexact alarm helper.
 * Strictly avoids restricted exact-alarm permissions.
 */
object MsMasihNotificationManager {
    const val CHANNEL_RELEASES = "ms_masih_releases_channel"
    const val CHANNEL_COMING_SOON = "ms_masih_coming_soon_channel"
    const val CHANNEL_CONTINUE_WATCHING = "ms_masih_continue_watching_channel"
    const val CHANNEL_ANNOUNCEMENTS = "ms_masih_announcements_channel"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_PROFILE_ID = "extra_profile_id"
    const val EXTRA_CONTENT_ID = "extra_content_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_POSTER_URL = "extra_poster_url"
    const val EXTRA_IS_KIDS_ELIGIBLE = "extra_is_kids_eligible"
    const val EXTRA_OPEN_NOTIFICATION_CENTER = "extra_open_notification_center"
    const val EXTRA_NOTIFICATION_TYPE = "extra_notification_type"
    const val EXTRA_RESUME_PLAYBACK = "extra_resume_playback"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_RELEASES,
                context.getString(R.string.notif_channel_releases_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_releases_desc)
            },
            NotificationChannel(
                CHANNEL_COMING_SOON,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.reminder_channel_description)
            },
            NotificationChannel(
                CHANNEL_CONTINUE_WATCHING,
                context.getString(R.string.notif_channel_continue_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notif_channel_continue_desc)
            },
            NotificationChannel(
                CHANNEL_ANNOUNCEMENTS,
                context.getString(R.string.notif_channel_announcements_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_announcements_desc)
            },
        )
        nm.createNotificationChannels(channels)
    }

    fun channelFor(type: NotificationType): String = when (type) {
        NotificationType.NEW_MOVIE,
        NotificationType.NEW_SERIES,
        NotificationType.NEW_EPISODE,
        NotificationType.WATCHLIST_UPDATE,
        NotificationType.CONTENT_UPDATE,
        -> CHANNEL_RELEASES
        NotificationType.COMING_SOON -> CHANNEL_COMING_SOON
        NotificationType.CONTINUE_WATCHING -> CHANNEL_CONTINUE_WATCHING
        NotificationType.ANNOUNCEMENT,
        NotificationType.ACCOUNT_IMPORTANT,
        -> CHANNEL_ANNOUNCEMENTS
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openSystemNotificationSettings(context: Context, channelId: String? = null) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !channelId.isNullOrBlank()) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Gracefully ignore if OEM settings screen is unavailable
        }
    }

    fun postNotification(context: Context, notification: AppNotification) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notification.notificationId)
            putExtra(EXTRA_PROFILE_ID, notification.profileId)
            putExtra(EXTRA_CONTENT_ID, notification.targetContentId ?: notification.targetSeriesId)
            putExtra(EXTRA_IS_KIDS_ELIGIBLE, notification.isKidsEligible)
            putExtra(EXTRA_OPEN_NOTIFICATION_CENTER, notification.targetContentId.isNullOrBlank() && notification.targetSeriesId.isNullOrBlank())
            putExtra(EXTRA_NOTIFICATION_TYPE, notification.type.raw)
            putExtra(
                EXTRA_RESUME_PLAYBACK,
                notification.type == NotificationType.CONTINUE_WATCHING && !notification.targetContentId.isNullOrBlank(),
            )
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notification.notificationId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val built = NotificationCompat.Builder(context, channelFor(notification.type))
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.message))
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        nm.notify(notification.notificationId.hashCode(), built)
    }

    fun scheduleContinueWatching(
        context: Context,
        profileId: String,
        contentId: String,
        title: String,
        posterUrl: String,
        isKidsEligible: Boolean,
        triggerAtMillis: Long,
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = "cw:$profileId:$contentId".hashCode()
        val intent = Intent(context, ContinueWatchingReminderReceiver::class.java).apply {
            putExtra(EXTRA_PROFILE_ID, profileId)
            putExtra(EXTRA_CONTENT_ID, contentId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POSTER_URL, posterUrl)
            putExtra(EXTRA_IS_KIDS_ELIGIBLE, isKidsEligible)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (_: SecurityException) {
            // Silently ignore if OEM blocks background scheduling
        }
    }

    fun cancelContinueWatching(context: Context, profileId: String, contentId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = "cw:$profileId:$contentId".hashCode()
        val intent = Intent(context, ContinueWatchingReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}

/**
 * Schedules optional inexact release-date reminders for Coming Soon titles
 * only when a real future expectedReleaseDateMillis exists. Never uses exact-alarm permissions.
 */
object ComingSoonReminderScheduler {
    const val CHANNEL_ID = MsMasihNotificationManager.CHANNEL_COMING_SOON
    const val EXTRA_CONTENT_ID = MsMasihNotificationManager.EXTRA_CONTENT_ID
    const val EXTRA_TITLE = MsMasihNotificationManager.EXTRA_TITLE
    const val EXTRA_PROFILE_ID = MsMasihNotificationManager.EXTRA_PROFILE_ID
    const val EXTRA_IS_KIDS_ELIGIBLE = MsMasihNotificationManager.EXTRA_IS_KIDS_ELIGIBLE

    fun schedule(
        context: Context,
        contentId: String,
        title: String,
        triggerAtMillis: Long,
        profileId: String = "",
        isKidsEligible: Boolean = false,
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = requestCode(profileId, contentId)
        val intent = Intent(context, ComingSoonReminderReceiver::class.java).apply {
            putExtra(EXTRA_CONTENT_ID, contentId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_PROFILE_ID, profileId)
            putExtra(EXTRA_IS_KIDS_ELIGIBLE, isKidsEligible)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (_: SecurityException) {
            // Silently keep the local Room reminder flag if system blocks scheduling
        }
    }

    fun cancel(context: Context, contentId: String, profileId: String = "") {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ComingSoonReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode(profileId, contentId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun requestCode(profileId: String, contentId: String): Int =
        if (profileId.isBlank()) contentId.hashCode() else "cs:$profileId:$contentId".hashCode()

    fun showReminderNotification(
        context: Context,
        contentId: String,
        title: String,
        profileId: String = "",
        isKidsEligible: Boolean = false,
    ) {
        val notification = AppNotification(
            notificationId = UUID.randomUUID().toString(),
            profileId = profileId,
            dedupeKey = NotificationPolicy.comingSoonDedupeKey(contentId, System.currentTimeMillis()),
            type = NotificationType.COMING_SOON,
            title = context.getString(R.string.reminder_notification_title),
            message = context.getString(R.string.reminder_notification_body, title),
            targetContentId = contentId,
            isKidsEligible = isKidsEligible,
            createdAtMillis = System.currentTimeMillis(),
        )
        MsMasihNotificationManager.postNotification(context, notification)
    }
}

class ComingSoonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val contentId = intent.getStringExtra(ComingSoonReminderScheduler.EXTRA_CONTENT_ID).orEmpty()
        val title = intent.getStringExtra(ComingSoonReminderScheduler.EXTRA_TITLE).orEmpty()
        val profileId = intent.getStringExtra(ComingSoonReminderScheduler.EXTRA_PROFILE_ID).orEmpty()
        val isKidsEligible = intent.getBooleanExtra(ComingSoonReminderScheduler.EXTRA_IS_KIDS_ELIGIBLE, false)
        if (contentId.isBlank() || title.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = OttDatabase.getInstance(context)
                val prefs = if (profileId.isNotBlank()) db.notificationPreferencesDao().getForProfile(profileId) else null
                val allowed = prefs == null || (prefs.masterEnabled && prefs.comingSoonEnabled)
                if (!allowed) return@launch

                val entity = com.example.data.local.AppNotificationEntity(
                    notificationId = UUID.randomUUID().toString(),
                    profileId = profileId.ifBlank { DataOwnerPolicy.DEFAULT_PROFILE_ID },
                    dedupeKey = NotificationPolicy.comingSoonDedupeKey(contentId, null) + ":fired",
                    type = NotificationType.COMING_SOON.raw,
                    title = context.getString(R.string.reminder_notification_title),
                    message = context.getString(R.string.reminder_notification_body, title),
                    targetContentId = contentId,
                    isKidsEligible = isKidsEligible,
                    createdAtMillis = System.currentTimeMillis(),
                )
                val inserted = db.notificationDao().insertIgnore(entity)
                if (inserted != -1L) {
                    ComingSoonReminderScheduler.showReminderNotification(context, contentId, title, profileId, isKidsEligible)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class ContinueWatchingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val profileId = intent.getStringExtra(MsMasihNotificationManager.EXTRA_PROFILE_ID).orEmpty()
        val contentId = intent.getStringExtra(MsMasihNotificationManager.EXTRA_CONTENT_ID).orEmpty()
        val title = intent.getStringExtra(MsMasihNotificationManager.EXTRA_TITLE).orEmpty()
        val posterUrl = intent.getStringExtra(MsMasihNotificationManager.EXTRA_POSTER_URL).orEmpty()
        val isKidsEligible = intent.getBooleanExtra(MsMasihNotificationManager.EXTRA_IS_KIDS_ELIGIBLE, false)
        if (profileId.isBlank() || contentId.isBlank() || title.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = OttDatabase.getInstance(context)
                val prefs = db.notificationPreferencesDao().getForProfile(profileId)
                if (prefs != null && (!prefs.masterEnabled || !prefs.continueWatchingEnabled)) return@launch

                val history = db.watchHistoryDao().getById(profileId, contentId) ?: return@launch
                if (history.completed || history.positionMs < NotificationPolicy.MIN_MEANINGFUL_PROGRESS_MS) return@launch

                val entity = com.example.data.local.AppNotificationEntity(
                    notificationId = UUID.randomUUID().toString(),
                    profileId = profileId,
                    dedupeKey = NotificationPolicy.continueWatchingDedupeKey(contentId),
                    type = NotificationType.CONTINUE_WATCHING.raw,
                    title = "Finish watching $title",
                    message = "Pick up right where you left off on MS Masih Play.",
                    targetContentId = contentId,
                    targetSeriesId = history.seriesId,
                    posterUrl = posterUrl,
                    isKidsEligible = isKidsEligible,
                    createdAtMillis = System.currentTimeMillis(),
                )
                val inserted = db.notificationDao().insertIgnore(entity)
                if (inserted != -1L) {
                    MsMasihNotificationManager.postNotification(
                        context,
                        AppNotification(
                            notificationId = entity.notificationId,
                            profileId = entity.profileId,
                            dedupeKey = entity.dedupeKey,
                            type = NotificationType.CONTINUE_WATCHING,
                            title = entity.title,
                            message = entity.message,
                            targetContentId = entity.targetContentId,
                            targetSeriesId = entity.targetSeriesId,
                            posterUrl = entity.posterUrl,
                            isKidsEligible = entity.isKidsEligible,
                            createdAtMillis = entity.createdAtMillis,
                        ),
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val db = OttDatabase.getInstance(context)
                val catalogMap = db.catalogDao().getAll()
                val reminders = db.comingSoonReminderDao().getAllFutureReminders(now)
                for (reminder in reminders) {
                    val prefs = db.notificationPreferencesDao().getForProfile(reminder.profileId)
                    if (prefs != null && (!prefs.masterEnabled || !prefs.comingSoonEnabled)) continue
                    val triggerAt = reminder.expectedReleaseDateMillis ?: continue
                    val cached = catalogMap.firstOrNull { it.contentId == reminder.contentId }
                    val isKids = cached?.let { it.isKidsEligible ?: it.isFamilyFriendly } ?: false
                    ComingSoonReminderScheduler.schedule(
                        context = context,
                        contentId = reminder.contentId,
                        title = reminder.title,
                        triggerAtMillis = triggerAt,
                        profileId = reminder.profileId,
                        isKidsEligible = isKids,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
