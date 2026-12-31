package com.example

import android.app.Application
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.example.ui.tv.PlatformExperienceResolver
import com.example.ui.tv.SharedOttExperience
import com.example.ui.tv.TvBrowseKeyAction
import com.example.ui.tv.TvBrowseKeyPolicy
import com.example.ui.tv.TvDestination
import com.example.ui.tv.TvNavigationStateHolder
import com.example.ui.tv.TvProfileSubScreen
import com.example.ui.tv.TvRoute
import com.example.ui.tv.detectDevicePlatform
import com.example.domain.model.DevicePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AndroidTvArchitectureTest {

    @Test
    fun platformExperienceResolverSeparatesMobileAndTv() {
        assertEquals(SharedOttExperience.MOBILE_TOUCH, PlatformExperienceResolver.resolve(isTelevision = false))
        assertEquals(SharedOttExperience.TV_LEANBACK, PlatformExperienceResolver.resolve(isTelevision = true))
    }

    @Test
    fun tvNavigationTracksBackstackAndRestoresFocusMemory() {
        val nav = TvNavigationStateHolder(TvDestination.HOME)
        assertEquals(TvRoute.Tab(TvDestination.HOME), nav.currentRoute)
        assertEquals(TvDestination.HOME, nav.currentDestination)
        assertFalse(nav.navigateBack())

        nav.openDetail(
            contentId = "movie_1",
            originRowKey = "trending",
            originItemKey = "movie_1",
        )
        assertEquals(TvRoute.Detail("movie_1", TvDestination.HOME), nav.currentRoute)
        assertEquals("movie_1", nav.getRestoredItemKey(TvDestination.HOME, "trending"))
        assertEquals("trending", nav.getLastFocusedRow(TvDestination.HOME))

        nav.openPlayer(contentId = "ep_1", isTrailer = false, startFromBeginning = false)
        assertEquals(
            TvRoute.Player(contentId = "ep_1", isTrailer = false, startFromBeginning = false, returnDetailContentId = "movie_1"),
            nav.currentRoute,
        )

        nav.replacePlayer(contentId = "ep_2", isTrailer = false, startFromBeginning = false)
        assertEquals("ep_2", (nav.currentRoute as TvRoute.Player).contentId)
        assertEquals("movie_1", (nav.currentRoute as TvRoute.Player).returnDetailContentId)

        // Back from Player -> Detail
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Detail("movie_1", TvDestination.HOME), nav.currentRoute)

        // Back from Detail -> Home with focus memory preserved
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.HOME), nav.currentRoute)
        assertEquals("movie_1", nav.getRestoredItemKey(TvDestination.HOME, "trending"))
    }

    @Test
    fun tvBackFromSecondaryTabReturnsToHomeBeforeExiting() {
        val nav = TvNavigationStateHolder(TvDestination.HOME)
        nav.selectTab(TvDestination.GENRES)
        assertEquals(TvRoute.Tab(TvDestination.GENRES), nav.currentRoute)
        assertNull(nav.getLastFocusedRow(TvDestination.GENRES))

        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.HOME), nav.currentRoute)
        assertFalse(nav.navigateBack())
    }

    @Test
    fun tvBrowseKeyPolicyMapsRemoteKeysOnActionDownOnly() {
        assertEquals(TvBrowseKeyAction.OPEN_SEARCH, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_SEARCH, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.NAVIGATE_BACK, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.CONFIRM_SELECT, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.CONFIRM_SELECT, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_ENTER, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.MOVE_FOCUS_LEFT, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.MOVE_FOCUS_RIGHT, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.MOVE_FOCUS_UP, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.MOVE_FOCUS_DOWN, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.ACTION_DOWN))
        assertEquals(TvBrowseKeyAction.NONE, TvBrowseKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP))
    }

    @Test
    fun mobileEnvironmentRemainsDefaultNonTvInStandardRobolectricContext() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val platform = detectDevicePlatform(app)
        assertTrue(platform == DevicePlatform.ANDROID_PHONE || platform == DevicePlatform.ANDROID_TABLET)
    }

    @Test
    fun tvNavigationIncludesAllRequiredCoreDestinations() {
        val keys = TvDestination.entries.map { it.name }.toSet()
        assertTrue(keys.containsAll(setOf("HOME", "SEARCH", "NEW_HOT", "MOVIES", "SERIES", "GENRES", "MY_LIST", "PROFILE")))
    }

    @Test
    fun tvProfileSubScreensNavigateAndRestoreProperly() {
        val nav = TvNavigationStateHolder(TvDestination.HOME)
        nav.selectTab(TvDestination.PROFILE)
        assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)

        val expectedSubScreens = listOf(
            TvProfileSubScreen.DOWNLOADS,
            TvProfileSubScreen.WATCH_HISTORY,
            TvProfileSubScreen.NOTIFICATIONS,
            TvProfileSubScreen.NOTIFICATION_SETTINGS,
            TvProfileSubScreen.ACCOUNT,
            TvProfileSubScreen.TV_ACTIVATION,
            TvProfileSubScreen.HELP_SUPPORT,
            TvProfileSubScreen.PLAYBACK_REPORTS,
            TvProfileSubScreen.CONTACT_SUPPORT,
            TvProfileSubScreen.MANAGE_DEVICES,
            TvProfileSubScreen.PROFILE_SETTINGS,
            TvProfileSubScreen.PRIVACY_POLICY,
            TvProfileSubScreen.TERMS_CONDITIONS,
        )
        assertEquals(expectedSubScreens.toSet(), TvProfileSubScreen.entries.toSet())

        expectedSubScreens.forEach { screen ->
            nav.openSubScreen(screen)
            assertEquals(TvRoute.SubScreen(screen, TvDestination.PROFILE), nav.currentRoute)
            assertEquals(TvDestination.PROFILE, nav.currentDestination)
            assertTrue(nav.navigateBack())
            assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)
        }

        // Opening Detail from Watch History SubScreen returns back to Watch History -> Profile -> Home
        nav.openSubScreen(TvProfileSubScreen.WATCH_HISTORY)
        nav.openDetail("movie_history_1")
        assertEquals(TvRoute.Detail("movie_history_1", TvDestination.PROFILE), nav.currentRoute)
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.SubScreen(TvProfileSubScreen.WATCH_HISTORY, TvDestination.PROFILE), nav.currentRoute)
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)

        // Opening Detail from Notifications SubScreen returns back to Notifications -> Profile -> Home
        nav.openSubScreen(TvProfileSubScreen.NOTIFICATIONS)
        nav.openDetail("movie_99")
        assertEquals(TvRoute.Detail("movie_99", TvDestination.PROFILE), nav.currentRoute)
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.SubScreen(TvProfileSubScreen.NOTIFICATIONS, TvDestination.PROFILE), nav.currentRoute)
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.HOME), nav.currentRoute)
    }
}
