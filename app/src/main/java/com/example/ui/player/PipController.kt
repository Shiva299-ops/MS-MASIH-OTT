package com.example.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lifecycle-safe Picture-in-Picture bridge shared between MainActivity and the VideoPlayerScreen.
 */
class PipController(
    private val activity: Activity? = null,
) {
    val isSupported: Boolean
        get() = activity != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    @Volatile
    private var autoPipEnabled: Boolean = false

    fun setAutoPipEnabled(enabled: Boolean) {
        autoPipEnabled = enabled
        val act = activity ?: return
        if (isSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                act.setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .setAutoEnterEnabled(enabled)
                        .build(),
                )
            }
        }
    }

    fun onUserLeaveHint() {
        if (!autoPipEnabled || !isSupported) return
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            enterPip()
        }
    }

    fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        _isInPipMode.value = isInPictureInPictureMode
    }

    fun enterPip(): Boolean {
        val act = activity ?: return false
        if (!isSupported || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(autoPipEnabled)
            }
            act.enterPictureInPictureMode(builder.build())
        }.getOrDefault(false)
    }
}

val LocalPipController = staticCompositionLocalOf { PipController(null) }
