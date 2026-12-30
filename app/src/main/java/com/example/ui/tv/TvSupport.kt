package com.example.ui.tv

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.DevicePlatform
import com.example.ui.theme.LightBlue

@Immutable
data class TvEnvironment(
    val isTelevision: Boolean = false,
    val overscanHorizontalPadding: Dp = 0.dp,
    val overscanVerticalPadding: Dp = 0.dp,
)

val LocalTvEnvironment = staticCompositionLocalOf { TvEnvironment() }

/**
 * Detects Android TV / Google TV via UiModeManager and leanback system feature.
 */
fun detectTvEnvironment(context: Context): TvEnvironment {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isUiModeTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val isTelevision = isUiModeTv || hasLeanback
    return if (isTelevision) {
        TvEnvironment(
            isTelevision = true,
            overscanHorizontalPadding = 28.dp,
            overscanVerticalPadding = 18.dp,
        )
    } else {
        TvEnvironment(isTelevision = false)
    }
}

fun detectDevicePlatform(context: Context): DevicePlatform {
    val tvEnv = detectTvEnvironment(context)
    if (tvEnv.isTelevision) {
        val pm = context.packageManager
        val hasGoogleTvFeature = pm.hasSystemFeature("com.google.android.tv.installed") ||
            pm.hasSystemFeature("com.google.android.feature.GOOGLE_TV")
        val hint = "${android.os.Build.MODEL.orEmpty()} ${android.os.Build.PRODUCT.orEmpty()}".lowercase()
        val isGoogleTv = hasGoogleTvFeature || hint.contains("google tv") || hint.contains("chromecast")
        return if (isGoogleTv) DevicePlatform.GOOGLE_TV else DevicePlatform.ANDROID_TV
    }
    val screenLayout = context.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
    return if (screenLayout >= Configuration.SCREENLAYOUT_SIZE_LARGE) {
        DevicePlatform.ANDROID_TABLET
    } else {
        DevicePlatform.ANDROID_PHONE
    }
}

/**
 * Adds crisp TV remote / D-pad focus highlight with animated border ring and subtle scale.
 * Safe on mobile touch devices (remains dormant unless focused by keyboard, trackpad, or D-pad).
 */
fun Modifier.tvFocusHighlight(
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.035f,
    focusedBorderWidth: Dp = 2.5.dp,
    enableFocusable: Boolean = false,
    customFocusedColor: Color? = null,
): Modifier = composed {
    val highlightColor = customFocusedColor ?: LightBlue
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "tv_focus_scale",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) focusedBorderWidth else 0.dp,
        animationSpec = tween(durationMillis = 140),
        label = "tv_focus_border_width",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) highlightColor else Color.Transparent,
        animationSpec = tween(durationMillis = 140),
        label = "tv_focus_border_color",
    )

    val base = this
        .onFocusChanged { focusState -> isFocused = focusState.isFocused }
        .scale(scale)
        .border(width = borderWidth, color = borderColor, shape = shape)

    if (enableFocusable) base.focusable() else base
}

/**
 * Pure D-pad / TV remote action mapping for the Video Player container.
 */
enum class PlayerRemoteAction {
    NONE,
    TOGGLE_PLAY_PAUSE,
    PLAY,
    PAUSE,
    SEEK_BACKWARD,
    SEEK_FORWARD,
    SHOW_CONTROLS,
    DISMISS_SETTINGS,
    HIDE_CONTROLS,
    NAVIGATE_BACK,
}

object PlayerRemoteKeyPolicy {
    fun resolveKeyAction(
        keyCode: Int,
        action: Int,
        controlsVisible: Boolean,
        settingsSheetOpen: Boolean,
    ): PlayerRemoteAction {
        if (action != KeyEvent.ACTION_DOWN) return PlayerRemoteAction.NONE

        return when (keyCode) {
            KeyEvent.KEYCODE_BACK -> when {
                settingsSheetOpen -> PlayerRemoteAction.DISMISS_SETTINGS
                controlsVisible -> PlayerRemoteAction.HIDE_CONTROLS
                else -> PlayerRemoteAction.NAVIGATE_BACK
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> PlayerRemoteAction.TOGGLE_PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY -> PlayerRemoteAction.PLAY
            KeyEvent.KEYCODE_MEDIA_PAUSE -> PlayerRemoteAction.PAUSE
            KeyEvent.KEYCODE_MEDIA_REWIND -> PlayerRemoteAction.SEEK_BACKWARD
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> PlayerRemoteAction.SEEK_FORWARD
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                if (!controlsVisible) PlayerRemoteAction.TOGGLE_PLAY_PAUSE else PlayerRemoteAction.NONE
            KeyEvent.KEYCODE_DPAD_LEFT ->
                if (!controlsVisible) PlayerRemoteAction.SEEK_BACKWARD else PlayerRemoteAction.NONE
            KeyEvent.KEYCODE_DPAD_RIGHT ->
                if (!controlsVisible) PlayerRemoteAction.SEEK_FORWARD else PlayerRemoteAction.NONE
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN ->
                if (!controlsVisible) PlayerRemoteAction.SHOW_CONTROLS else PlayerRemoteAction.NONE
            else -> PlayerRemoteAction.NONE
        }
    }
}
