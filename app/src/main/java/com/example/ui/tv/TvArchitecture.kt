package com.example.ui.tv

import android.view.KeyEvent
import androidx.compose.runtime.Immutable

/**
 * Shared platform experience selector.
 * Both experiences share the exact same AppContainer, Room database, single profile,
 * SmartDiscoveryEngine, Watch History, Continue Watching, Downloads, CastController,
 * and Media3 ExoPlayer engine—prepared for one shared future backend.
 */
enum class SharedOttExperience {
    MOBILE_TOUCH,
    TV_LEANBACK,
}

object PlatformExperienceResolver {
    fun resolve(isTelevision: Boolean): SharedOttExperience =
        if (isTelevision) SharedOttExperience.TV_LEANBACK else SharedOttExperience.MOBILE_TOUCH
}

/**
 * Primary left-rail destinations for the dedicated Android TV / Google TV interface.
 */
enum class TvDestination(val routeKey: String, val label: String, val testTag: String) {
    HOME("tv_home", "Home", "tv_nav_home"),
    SEARCH("tv_search", "Search", "tv_nav_search"),
    NEW_HOT("tv_new_hot", "New & Hot", "tv_nav_new_hot"),
    MOVIES("tv_movies", "Movies", "tv_nav_movies"),
    SERIES("tv_series", "Series", "tv_nav_series"),
    GENRES("tv_genres", "Genres", "tv_nav_genres"),
    MY_LIST("tv_my_list", "My List", "tv_nav_my_list"),
    PROFILE("tv_profile", "Profile", "tv_nav_profile"),
}

/**
 * Secondary Android TV / Google TV screens reachable from Profile without cluttering the left rail.
 */
enum class TvProfileSubScreen(val routeKey: String, val label: String) {
    DOWNLOADS("tv_downloads", "Downloads"),
    WATCH_HISTORY("tv_watch_history", "Watch History"),
    NOTIFICATIONS("tv_notifications", "Notifications"),
    NOTIFICATION_SETTINGS("tv_notification_settings", "Notification Settings"),
    ACCOUNT("tv_account", "Account & Sign In"),
    TV_ACTIVATION("tv_activation", "TV Activation"),
    HELP_SUPPORT("tv_help_support", "Help & Support"),
    PLAYBACK_REPORTS("tv_playback_reports", "Playback Reports"),
    CONTACT_SUPPORT("tv_contact_support", "Contact Support"),
    MANAGE_DEVICES("tv_manage_devices", "Manage Devices"),
    PROFILE_SETTINGS("tv_profile_settings", "Profile Settings"),
    PRIVACY_POLICY("tv_privacy_policy", "Privacy Policy"),
    TERMS_CONDITIONS("tv_terms_conditions", "Terms & Conditions"),
}

/**
 * Type-safe route representation for TV backstack and focus restoration.
 */
@Immutable
sealed interface TvRoute {
    data class Tab(val destination: TvDestination) : TvRoute

    data class SubScreen(
        val screen: TvProfileSubScreen,
        val returnDestination: TvDestination = TvDestination.PROFILE,
    ) : TvRoute

    data class Detail(
        val contentId: String,
        val returnDestination: TvDestination = TvDestination.HOME,
    ) : TvRoute

    data class Player(
        val contentId: String,
        val isTrailer: Boolean = false,
        val startFromBeginning: Boolean = false,
        val returnDetailContentId: String? = null,
    ) : TvRoute
}

/**
 * Pure, deterministic focus-memory & backstack controller for Android TV / Google TV.
 * Remembers the last focused card per destination/row so returning from Detail or Player
 * smoothly restores focus to the exact item the viewer selected.
 */
class TvNavigationStateHolder(
    initialDestination: TvDestination = TvDestination.HOME,
) {
    private val backStack = ArrayDeque<TvRoute>().apply {
        addLast(TvRoute.Tab(initialDestination))
    }

    private val focusMemory = mutableMapOf<String, String>()
    private val lastFocusedRowPerTab = mutableMapOf<TvDestination, String>()

    val currentRoute: TvRoute
        get() = backStack.lastOrNull() ?: TvRoute.Tab(TvDestination.HOME)

    val currentDestination: TvDestination
        get() = when (val route = currentRoute) {
            is TvRoute.Tab -> route.destination
            is TvRoute.SubScreen -> route.returnDestination
            is TvRoute.Detail -> route.returnDestination
            is TvRoute.Player -> {
                val parentDetail = backStack.dropLast(1).lastOrNull() as? TvRoute.Detail
                parentDetail?.returnDestination ?: TvDestination.HOME
            }
        }

    val stackDepth: Int
        get() = backStack.size

    fun selectTab(destination: TvDestination): TvRoute {
        backStack.clear()
        val tabRoute = TvRoute.Tab(destination)
        backStack.addLast(tabRoute)
        return tabRoute
    }

    fun openSubScreen(screen: TvProfileSubScreen): TvRoute {
        val originDest = currentDestination
        val route = TvRoute.SubScreen(screen = screen, returnDestination = originDest)
        backStack.addLast(route)
        return route
    }

    fun openDetail(
        contentId: String,
        originRowKey: String? = null,
        originItemKey: String? = null,
    ): TvRoute {
        val originDest = currentDestination
        if (!originRowKey.isNullOrBlank() && !originItemKey.isNullOrBlank()) {
            rememberFocus(originDest, originRowKey, originItemKey)
        }
        val route = TvRoute.Detail(contentId = contentId, returnDestination = originDest)
        backStack.addLast(route)
        return route
    }

    fun openPlayer(
        contentId: String,
        isTrailer: Boolean = false,
        startFromBeginning: Boolean = false,
    ): TvRoute {
        val parentDetailId = (currentRoute as? TvRoute.Detail)?.contentId
        val route = TvRoute.Player(
            contentId = contentId,
            isTrailer = isTrailer,
            startFromBeginning = startFromBeginning,
            returnDetailContentId = parentDetailId,
        )
        backStack.addLast(route)
        return route
    }

    fun replacePlayer(
        contentId: String,
        isTrailer: Boolean = false,
        startFromBeginning: Boolean = false,
    ): TvRoute {
        val current = backStack.lastOrNull()
        val returnDetailId = (current as? TvRoute.Player)?.returnDetailContentId
        if (current is TvRoute.Player) {
            backStack.removeLast()
        }
        val next = TvRoute.Player(
            contentId = contentId,
            isTrailer = isTrailer,
            startFromBeginning = startFromBeginning,
            returnDetailContentId = returnDetailId,
        )
        backStack.addLast(next)
        return next
    }

    /**
     * Navigates back cleanly following Android TV conventions:
     * - Player -> Detail (or originating Tab)
     * - Detail -> originating Tab (with focus memory intact)
     * - SubScreen -> originating Tab (Profile)
     * - Non-Home Tab -> Home Tab
     * - Home Tab -> returns false so system exits cleanly
     */
    fun navigateBack(): Boolean {
        return when (val current = currentRoute) {
            is TvRoute.Player, is TvRoute.Detail, is TvRoute.SubScreen -> {
                if (backStack.size > 1) {
                    backStack.removeLast()
                    true
                } else {
                    backStack.clear()
                    backStack.addLast(TvRoute.Tab(TvDestination.HOME))
                    true
                }
            }
            is TvRoute.Tab -> {
                if (current.destination != TvDestination.HOME) {
                    backStack.clear()
                    backStack.addLast(TvRoute.Tab(TvDestination.HOME))
                    true
                } else {
                    false
                }
            }
        }
    }

    fun rememberFocus(destination: TvDestination, rowKey: String, itemKey: String) {
        if (rowKey.isBlank() || itemKey.isBlank()) return
        focusMemory["${destination.routeKey}::$rowKey"] = itemKey
        lastFocusedRowPerTab[destination] = rowKey
    }

    fun getRestoredItemKey(destination: TvDestination, rowKey: String): String? =
        focusMemory["${destination.routeKey}::$rowKey"]

    fun getLastFocusedRow(destination: TvDestination): String? =
        lastFocusedRowPerTab[destination]
}

/**
 * Pure D-pad / TV remote action mapping for non-player TV browse & detail screens.
 */
enum class TvBrowseKeyAction {
    NONE,
    OPEN_SEARCH,
    NAVIGATE_BACK,
    CONFIRM_SELECT,
    MOVE_FOCUS_LEFT,
    MOVE_FOCUS_RIGHT,
    MOVE_FOCUS_UP,
    MOVE_FOCUS_DOWN,
}

object TvBrowseKeyPolicy {
    fun resolveKeyAction(keyCode: Int, action: Int): TvBrowseKeyAction {
        if (action != KeyEvent.ACTION_DOWN) return TvBrowseKeyAction.NONE
        return when (keyCode) {
            KeyEvent.KEYCODE_SEARCH -> TvBrowseKeyAction.OPEN_SEARCH
            KeyEvent.KEYCODE_BACK -> TvBrowseKeyAction.NAVIGATE_BACK
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> TvBrowseKeyAction.CONFIRM_SELECT
            KeyEvent.KEYCODE_DPAD_LEFT -> TvBrowseKeyAction.MOVE_FOCUS_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> TvBrowseKeyAction.MOVE_FOCUS_RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> TvBrowseKeyAction.MOVE_FOCUS_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> TvBrowseKeyAction.MOVE_FOCUS_DOWN
            else -> TvBrowseKeyAction.NONE
        }
    }
}
