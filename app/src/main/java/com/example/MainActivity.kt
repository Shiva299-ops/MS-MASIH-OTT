package com.example

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.notifications.MsMasihNotificationManager
import com.example.di.AppContainer
import com.example.ui.navigation.MsMasihApp
import com.example.ui.navigation.PendingNotificationTap
import com.example.ui.player.LocalPipController
import com.example.ui.player.PipController
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.LocalTvEnvironment
import com.example.ui.tv.MsMasihTvApp
import com.example.ui.tv.detectTvEnvironment

class MainActivity : ComponentActivity() {
    private lateinit var appContainer: AppContainer
    private lateinit var pipController: PipController
    private var pendingNotificationTap by mutableStateOf<PendingNotificationTap?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContainer = AppContainer(applicationContext)
        appContainer.start()
        pipController = PipController(this)
        pendingNotificationTap = extractNotificationTap(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        val tvEnvironment = detectTvEnvironment(this)
        setContent {
            MsMasihOttTheme {
                CompositionLocalProvider(
                    LocalPipController provides pipController,
                    LocalTvEnvironment provides tvEnvironment,
                ) {
                    if (tvEnvironment.isTelevision) {
                        MsMasihTvApp(
                            appContainer = appContainer,
                            pendingNotificationTap = pendingNotificationTap,
                            onNotificationTapHandled = { pendingNotificationTap = null },
                        )
                    } else {
                        MsMasihApp(
                            appContainer = appContainer,
                            pendingNotificationTap = pendingNotificationTap,
                            onNotificationTapHandled = { pendingNotificationTap = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationTap = extractNotificationTap(intent)
    }

    private fun extractNotificationTap(intent: Intent?): PendingNotificationTap? {
        if (intent == null) return null
        val notifId = intent.getStringExtra(MsMasihNotificationManager.EXTRA_NOTIFICATION_ID)
        val contentId = intent.getStringExtra(MsMasihNotificationManager.EXTRA_CONTENT_ID)
        val rawType = intent.getStringExtra(MsMasihNotificationManager.EXTRA_NOTIFICATION_TYPE)
        val notificationType = rawType?.takeIf { it.isNotBlank() }?.let {
            com.example.domain.model.NotificationType.fromRaw(it)
        }
        val resumePlayback = intent.getBooleanExtra(MsMasihNotificationManager.EXTRA_RESUME_PLAYBACK, false) ||
            notificationType == com.example.domain.model.NotificationType.CONTINUE_WATCHING
        val openCenter = intent.getBooleanExtra(MsMasihNotificationManager.EXTRA_OPEN_NOTIFICATION_CENTER, false)
        val openDownloads = intent.getBooleanExtra(com.example.data.downloads.Media3DownloadEngine.EXTRA_OPEN_DOWNLOADS, false)
        if (notifId.isNullOrBlank() && contentId.isNullOrBlank() && !openCenter && !openDownloads) return null
        return PendingNotificationTap(
            notificationId = notifId,
            contentId = contentId,
            isKidsEligible = intent.getBooleanExtra(MsMasihNotificationManager.EXTRA_IS_KIDS_ELIGIBLE, false),
            openCenter = openCenter,
            openDownloads = openDownloads,
            notificationType = notificationType,
            resumePlayback = resumePlayback,
        )
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pipController.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipController.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    override fun onDestroy() {
        appContainer.stop()
        super.onDestroy()
    }
}
