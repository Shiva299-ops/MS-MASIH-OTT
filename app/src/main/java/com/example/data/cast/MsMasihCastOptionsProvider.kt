package com.example.data.cast

import android.content.Context
import com.example.MainActivity
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.MediaIntentReceiver
import com.google.android.gms.cast.framework.media.NotificationOptions

/**
 * Custom Google Cast OptionsProvider for MS MASIH PLAY.
 *
 * Uses Google's official Default Media Receiver (`CC1AD845`) until a registered branded
 * receiver application ID is configured, and wires system Cast notifications to reopen
 * [MainActivity] with remote playback transport controls.
 */
class MsMasihCastOptionsProvider : OptionsProvider {

    override fun getCastOptions(context: Context): CastOptions {
        val notificationActions = listOf(
            MediaIntentReceiver.ACTION_REWIND,
            MediaIntentReceiver.ACTION_TOGGLE_PLAYBACK,
            MediaIntentReceiver.ACTION_FORWARD,
            MediaIntentReceiver.ACTION_STOP_CASTING,
        )
        val compatButtonIndices = intArrayOf(1, 3)

        val notificationOptions = NotificationOptions.Builder()
            .setActions(notificationActions, compatButtonIndices)
            .setSkipStepMs(SKIP_STEP_MS)
            .setTargetActivityClassName(MainActivity::class.java.name)
            .build()

        val mediaOptions = CastMediaOptions.Builder()
            .setNotificationOptions(notificationOptions)
            .setExpandedControllerActivityClassName(MainActivity::class.java.name)
            .build()

        return CastOptions.Builder()
            .setReceiverApplicationId(RECEIVER_APPLICATION_ID)
            .setCastMediaOptions(mediaOptions)
            .setStopReceiverApplicationWhenEndingSession(true)
            .setResumeSavedSession(true)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null

    companion object {
        const val RECEIVER_APPLICATION_ID: String =
            CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
        const val SKIP_STEP_MS: Long = 10_000L
        const val EXTRA_OPEN_CAST_REMOTE: String = "extra_open_cast_remote"
    }
}
