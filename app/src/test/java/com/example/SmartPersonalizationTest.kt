package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.OttDatabase
import com.example.data.remote.ContentRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.BecauseYouWatchedSection
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.HomeDiscoverySections
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.RecommendationResult
import com.example.domain.model.SmartDiscoveryEngine
import com.example.domain.model.SmartPersonalizationPolicy
import com.example.domain.model.UserProfile
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MobilePersonalizationSettingsSection
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.TvDestination
import com.example.ui.tv.TvNavigationStateHolder
import com.example.ui.tv.screens.TvHomeScreen
import com.example.ui.tv.screens.TvPersonalizationSettingsSection
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.ProfileUiState
import com.example.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPersonalizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private lateinit var preferences: AppPreferences
    private lateinit var userDataRepository: UserDataRepository
    private lateinit var discoveryRepository: DiscoveryRepository
    private lateinit var notificationRepository: NotificationRepository

    private val sampleCatalog = listOf(
        CatalogItem(
            contentId = "mov_drama_en",
            title = "Hope Rising",
            category = ContentCategory.CHRISTIAN_MOVIES,
            contentType = ContentType.MOVIE,
            genre = "Drama · Hope",
            language = "English",
            releaseYear = 2026,
            isFeatured = true,
            isTrending = true,
        ),
        CatalogItem(
            contentId = "mov_drama_en_2",
            title = "Grace Valley",
            category = ContentCategory.CHRISTIAN_MOVIES,
            contentType = ContentType.MOVIE,
            genre = "Drama · Family",
            language = "English",
            releaseYear = 2025,
        ),
        CatalogItem(
            contentId = "mov_doc_hi",
            title = "Light of Punjab",
            category = ContentCategory.CHRISTIAN_MOVIES,
            contentType = ContentType.MOVIE,
            genre = "Documentary",
            language = "Hindi",
            releaseYear = 2026,
        ),
        CatalogItem(
            contentId = "ser_bible_hi",
            title = "Parables Journey",
            category = ContentCategory.AI_BIBLE_SERIES,
            contentType = ContentType.SERIES,
            genre = "Drama · Bible",
            language = "Hindi",
            releaseYear = 2026,
        ),
        CatalogItem(
            contentId = "ser_music_en",
            title = "Worship Sessions",
            category = ContentCategory.MASIH_MUSIC,
            contentType = ContentType.SERIES,
            genre = "Worship",
            language = "English",
            releaseYear = 2024,
        ),
    )

    private val defaultConfig = AppConfigStatus(
        hasGoogleServicesApp = false,
        hasNamedDatabaseId = false,
        activeCollection = "content",
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = AppPreferences(context)
        userDataRepository = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
            clock = { 1_760_000_000_000L },
        )
        discoveryRepository = DiscoveryRepository(
            recentSearchDao = database.recentSearchDao(),
            reminderDao = database.comingSoonReminderDao(),
            onScheduleReminder = { _, _, _ -> },
            onCancelReminder = {},
            clock = { 1_760_000_000_000L },
        )
        notificationRepository = NotificationRepository(
            notificationDao = database.notificationDao(),
            preferencesDao = database.notificationPreferencesDao(),
            catalogSeenStateDao = database.catalogSeenStateDao(),
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            reminderDao = database.comingSoonReminderDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun entry(
        contentId: String,
        title: String,
        category: ContentCategory = ContentCategory.CHRISTIAN_MOVIES,
        positionMs: Long = 100_000L,
        durationMs: Long = 600_000L,
        lastWatchedAt: Long = 1_000L,
        completed: Boolean = false,
    ) = ContinueWatchingEntry(
        contentId = contentId,
        profileId = UserDataRepository.DEFAULT_PROFILE_ID,
        seriesId = null,
        title = title,
        category = category,
        posterUrl = "",
        thumbnailUrl = "",
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt,
        completed = completed,
    )

    @Test
    fun policy_normalizesPlaybackSpeedAndFormatsLabels() {
        assertEquals(1.0f, SmartPersonalizationPolicy.normalizePlaybackSpeed(Float.NaN))
        assertEquals(1.0f, SmartPersonalizationPolicy.normalizePlaybackSpeed(Float.POSITIVE_INFINITY))
        assertEquals(1.0f, SmartPersonalizationPolicy.normalizePlaybackSpeed(0f))
        assertEquals(0.75f, SmartPersonalizationPolicy.normalizePlaybackSpeed(0.2f))
        assertEquals(2.0f, SmartPersonalizationPolicy.normalizePlaybackSpeed(4.5f))
        assertEquals(1.25f, SmartPersonalizationPolicy.normalizePlaybackSpeed(1.24f))
        assertEquals("1.0x (Normal)", SmartPersonalizationPolicy.formatPlaybackSpeed(1.0f))
        assertEquals("1.5x", SmartPersonalizationPolicy.formatPlaybackSpeed(1.5f))
        assertEquals("2x", SmartPersonalizationPolicy.formatPlaybackSpeed(2.0f))
    }

    @Test
    fun policy_togglesAndCapsPreferenceSets() {
        val afterAdd = SmartPersonalizationPolicy.togglePreferenceValue(emptySet(), "  Drama  ", maxCount = 2)
        assertEquals(setOf("Drama"), afterAdd)

        val afterSecond = SmartPersonalizationPolicy.togglePreferenceValue(afterAdd, "Worship", maxCount = 2)
        assertEquals(setOf("Drama", "Worship"), afterSecond)

        val afterCap = SmartPersonalizationPolicy.togglePreferenceValue(afterSecond, "Documentary", maxCount = 2)
        assertEquals(setOf("Drama", "Worship"), afterCap)

        val afterRemove = SmartPersonalizationPolicy.togglePreferenceValue(afterSecond, "drama", maxCount = 2)
        assertEquals(setOf("Worship"), afterRemove)
    }

    @Test
    fun policy_buildTasteSummary_isHonestAcrossStates() {
        val offSummary = SmartPersonalizationPolicy.buildTasteSummary(
            prefs = PersonalizationPreferences(personalizationEnabled = false),
            watchHistoryCount = 4,
            myListCount = 2,
        )
        assertTrue(offSummary.contains("Personalization is off"))

        val emptySummary = SmartPersonalizationPolicy.buildTasteSummary(
            prefs = PersonalizationPreferences(),
            watchHistoryCount = 0,
            myListCount = 0,
        )
        assertTrue(emptySummary.contains("General picks"))

        val activeSummary = SmartPersonalizationPolicy.buildTasteSummary(
            prefs = PersonalizationPreferences(
                preferredGenres = setOf("Drama", "Hope"),
                preferredLanguages = setOf("Hindi"),
            ),
            watchHistoryCount = 3,
            myListCount = 1,
        )
        assertTrue(activeSummary.contains("2 genres"))
        assertTrue(activeSummary.contains("1 language"))
        assertTrue(activeSummary.contains("3 watched"))
        assertTrue(activeSummary.contains("1 saved"))
    }

    @Test
    fun policy_buildBecauseYouWatched_usesRealAnchorAndNeverFabricates() {
        val emptyResult = SmartPersonalizationPolicy.buildBecauseYouWatched(
            catalog = sampleCatalog,
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )
        assertFalse(emptyResult.isAvailable)

        val missingAnchorResult = SmartPersonalizationPolicy.buildBecauseYouWatched(
            catalog = sampleCatalog,
            watchHistory = listOf(entry("deleted_item", "Gone", positionMs = 10_000L, durationMs = 60_000L, lastWatchedAt = 500L)),
            continueWatching = emptyList(),
        )
        assertFalse(missingAnchorResult.isAvailable)

        val validResult = SmartPersonalizationPolicy.buildBecauseYouWatched(
            catalog = sampleCatalog,
            watchHistory = listOf(entry("mov_drama_en", "Hope Rising", positionMs = 300_000L, durationMs = 1_800_000L, lastWatchedAt = 900L)),
            continueWatching = emptyList(),
        )
        assertTrue(validResult.isAvailable)
        assertEquals("mov_drama_en", validResult.anchorContentId)
        assertEquals("Hope Rising", validResult.anchorTitle)
        assertFalse(validResult.items.any { it.contentId == "mov_drama_en" })
        assertEquals("mov_drama_en_2", validResult.items.first().contentId)
    }

    @Test
    fun policy_formatContinueWatchingDisplay_returnsHonestRemainingTime() {
        val twoHoursLeft = SmartPersonalizationPolicy.formatContinueWatchingDisplay(
            entry("c1", "Film", positionMs = 10 * 60_000L, durationMs = 135 * 60_000L),
        )
        assertEquals("2h 5m left", twoHoursLeft.remainingLabel)

        val underMinute = SmartPersonalizationPolicy.formatContinueWatchingDisplay(
            entry("c2", "Short", positionMs = 100_000L, durationMs = 130_000L),
        )
        assertEquals("< 1m left", underMinute.remainingLabel)

        val unknownDuration = SmartPersonalizationPolicy.formatContinueWatchingDisplay(
            entry("c3", "Stream", positionMs = 60_000L, durationMs = 0L),
        )
        assertEquals("", unknownDuration.remainingLabel)

        val completed = SmartPersonalizationPolicy.formatContinueWatchingDisplay(
            entry("c4", "Done", positionMs = 60_000L, durationMs = 60_000L, completed = true),
        )
        assertEquals("", completed.remainingLabel)
    }

    @Test
    fun discoveryEngine_boostsExplicitPreferencesAndRespectsToggleOff() {
        val boosted = SmartDiscoveryEngine.buildHomeDiscovery(
            items = sampleCatalog,
            watchHistory = emptyList(),
            continueWatching = emptyList(),
            myListIds = emptySet(),
            personalization = PersonalizationPreferences(
                personalizationEnabled = true,
                preferredGenres = setOf("Documentary"),
                preferredLanguages = setOf("Hindi"),
            ),
        )
        assertTrue(boosted.recommended.isPersonalized)
        assertEquals("mov_doc_hi", boosted.recommended.items.first().contentId)
        assertTrue(boosted.recommendedMovies.any { it.contentId == "mov_doc_hi" })
        assertTrue(boosted.recommendedSeries.any { it.contentId == "ser_bible_hi" })
        assertTrue(boosted.topRated.isEmpty())

        val disabled = SmartDiscoveryEngine.buildHomeDiscovery(
            items = sampleCatalog,
            watchHistory = listOf(entry("mov_drama_en", "Hope Rising")),
            continueWatching = emptyList(),
            myListIds = setOf("mov_doc_hi"),
            personalization = PersonalizationPreferences(
                personalizationEnabled = false,
                preferredGenres = setOf("Documentary"),
                preferredLanguages = setOf("Hindi"),
            ),
        )
        assertFalse(disabled.recommended.isPersonalized)
        assertTrue(disabled.recommended.basisSummary.contains("Personalization is off"))
        assertFalse(disabled.becauseYouWatched.isAvailable)
        assertTrue(disabled.topRated.isEmpty())
    }

    @Test
    fun appPreferences_persistsAndResetsOnlyPersonalizationKeys() = runBlocking {
        val installId = preferences.getOrCreateInstallationId { "test-install-id-1234" }
        preferences.setWifiOnlyDownloads(false)
        preferences.setPersonalizationEnabled(false)
        preferences.setPreferredGenres(setOf("Drama", "Worship"))
        preferences.setPreferredLanguages(setOf("Hindi"))
        preferences.setPreferredAudioLanguage("Hindi")
        preferences.setPreferredSubtitleLanguage("English")
        preferences.setDefaultPlaybackSpeed(1.5f)

        val saved = preferences.personalizationPreferences.first()
        assertFalse(saved.personalizationEnabled)
        assertEquals(setOf("Drama", "Worship"), saved.preferredGenres)
        assertEquals(setOf("Hindi"), saved.preferredLanguages)
        assertEquals("Hindi", saved.preferredAudioLanguage)
        assertEquals("English", saved.preferredSubtitleLanguage)
        assertEquals(1.5f, saved.defaultPlaybackSpeed)

        preferences.resetPersonalizationPreferences()

        val afterReset = preferences.personalizationPreferences.first()
        // Privacy-respecting: explicit opt-out toggle is preserved while taste & playback defaults reset
        assertFalse(afterReset.personalizationEnabled)
        assertTrue(afterReset.preferredGenres.isEmpty())
        assertTrue(afterReset.preferredLanguages.isEmpty())
        assertEquals("", afterReset.preferredAudioLanguage)
        assertEquals("", afterReset.preferredSubtitleLanguage)
        assertEquals(1.0f, afterReset.defaultPlaybackSpeed)
        assertEquals(installId, preferences.getOrCreateInstallationId { "should-not-be-used" })
        assertFalse(preferences.settings.first().wifiOnlyDownloads)
    }

    @Test
    fun profileViewModel_resetAllPersonalization_keepsMyListAndSingleProfile() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        userDataRepository.ensureDefaultProfile()
        userDataRepository.toggleMyList(sampleCatalog[0], UserDataRepository.DEFAULT_PROFILE_ID)
        userDataRepository.saveWatchProgress(sampleCatalog[1], 120_000L, 600_000L, UserDataRepository.DEFAULT_PROFILE_ID)
        discoveryRepository.recordSearch("Grace", UserDataRepository.DEFAULT_PROFILE_ID)

        val vm = ProfileViewModel(
            contentRepository = FakeCatalogRepo(sampleCatalog, defaultConfig),
            userDataRepository = userDataRepository,
            notificationRepository = notificationRepository,
            preferences = preferences,
            discoveryRepository = discoveryRepository,
        )
        val collectJob = launch { vm.uiState.collect {} }
        try {
            withTimeout(5_000L) { vm.uiState.first { !it.isLoading } }

            vm.togglePreferredGenre("Drama")
            vm.togglePreferredLanguage("Hindi")
            vm.setDefaultPlaybackSpeed(1.25f)
            withTimeout(5_000L) {
                vm.uiState.first {
                    it.personalization.preferredGenres == setOf("Drama") &&
                        it.personalization.preferredLanguages == setOf("Hindi") &&
                        it.personalization.defaultPlaybackSpeed == 1.25f
                }
            }

            assertEquals(UserDataRepository.DEFAULT_PROFILE_ID, vm.uiState.value.activeProfile.profileId)

            vm.resetAllPersonalization()
            withTimeout(5_000L) {
                vm.uiState.first {
                    it.personalization.preferredGenres.isEmpty() &&
                        it.personalization.preferredLanguages.isEmpty() &&
                        it.personalization.defaultPlaybackSpeed == 1.0f &&
                        it.watchHistory.isEmpty() &&
                        it.recentSearchCount == 0
                }
            }

            val afterReset = vm.uiState.value
            assertEquals(UserDataRepository.DEFAULT_PROFILE_ID, afterReset.activeProfile.profileId)
            assertTrue(userDataRepository.watchHistory.first().isEmpty())
            assertTrue(discoveryRepository.observeRecentSearches(UserDataRepository.DEFAULT_PROFILE_ID).first().isEmpty())
            // My List stays safe!
            assertEquals(
                setOf("mov_drama_en"),
                userDataRepository.myListIds.first(),
            )
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun mobilePersonalizationSection_interactionsAndConfirmDialog_noForbiddenMultiProfileCopy() {
        var toggledGenre: String? = null
        var selectedSpeed: Float? = null
        var resetAllCalled = false

        val state = ProfileUiState(
            isLoading = false,
            configStatus = defaultConfig,
            personalization = PersonalizationPreferences(
                personalizationEnabled = true,
                preferredGenres = setOf("Drama"),
                defaultPlaybackSpeed = 1.0f,
            ),
            availableGenres = listOf("Drama", "Documentary"),
            availableLanguages = listOf("English", "Hindi"),
            recentSearchCount = 2,
            myListCount = 1,
            tasteSummary = "Personalized using 1 genre · 1 saved",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    MobilePersonalizationSettingsSection(
                        state = state,
                        onTogglePersonalization = {},
                        onTogglePreferredGenre = { toggledGenre = it },
                        onTogglePreferredLanguage = {},
                        onSelectAudioLanguage = {},
                        onSelectSubtitleLanguage = {},
                        onSelectDefaultPlaybackSpeed = { selectedSpeed = it },
                        onClearRecentSearches = {},
                        onResetTastePreferences = {},
                        onResetAllPersonalization = { resetAllCalled = true },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("personalization_settings_section").assertIsDisplayed()
        composeRule.onNodeWithTag("personalization_genres_row")
            .performScrollTo()
            .performScrollToNode(hasTestTag("personalization_genre_documentary"))
        composeRule.onNodeWithTag("personalization_genre_documentary").performClick()
        assertEquals("Documentary", toggledGenre)

        composeRule.onNodeWithTag("personalization_speed_row")
            .performScrollTo()
            .performScrollToNode(hasTestTag("personalization_speed_1_5"))
        composeRule.onNodeWithTag("personalization_speed_1_5").performClick()
        assertEquals(1.5f, selectedSpeed)

        composeRule.onNodeWithTag("personalization_reset_all_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Reset All Personalization?").assertIsDisplayed()
        composeRule.onNodeWithTag("personalization_reset_all_confirm_button").performClick()
        assertTrue(resetAllCalled)

        assertTrue(composeRule.onAllNodesWithText("Kids Profile", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Profile PIN", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Family Profile", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tvPersonalizationSection_cyclesPreferencesAndConfirmsReset() {
        var nextAudio: String? = null
        var nextSpeed: Float? = null
        var resetAllCalled = false

        val state = ProfileUiState(
            isLoading = false,
            configStatus = defaultConfig,
            personalization = PersonalizationPreferences(
                personalizationEnabled = true,
                preferredAudioLanguage = "",
                defaultPlaybackSpeed = 1.0f,
            ),
            availableGenres = listOf("Drama", "Worship"),
            availableLanguages = listOf("English", "Hindi"),
            tasteSummary = "General picks · Watch, save titles, or pick genres and languages below",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TvPersonalizationSettingsSection(
                        state = state,
                        onTogglePersonalization = {},
                        onTogglePreferredGenre = {},
                        onTogglePreferredLanguage = {},
                        onSelectAudioLanguage = { nextAudio = it },
                        onSelectSubtitleLanguage = {},
                        onSelectDefaultPlaybackSpeed = { nextSpeed = it },
                        onClearRecentSearches = {},
                        onResetTastePreferences = {},
                        onResetAllPersonalization = { resetAllCalled = true },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tv_personalization_section").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_personalization_cyclers_row")
            .performScrollTo()
            .performScrollToNode(hasTestTag("tv_personalization_audio_cycle"))
        composeRule.onNodeWithTag("tv_personalization_audio_cycle").performClick()
        assertEquals("English", nextAudio)

        composeRule.onNodeWithTag("tv_personalization_cyclers_row")
            .performScrollToNode(hasTestTag("tv_personalization_speed_cycle"))
        composeRule.onNodeWithTag("tv_personalization_speed_cycle").performClick()
        assertEquals(1.25f, nextSpeed)

        composeRule.onNodeWithTag("tv_personalization_actions_row")
            .performScrollTo()
            .performScrollToNode(hasTestTag("tv_personalization_reset_all_button"))
        composeRule.onNodeWithTag("tv_personalization_reset_all_button").performClick()
        composeRule.onNodeWithText("Reset All Personalization?").assertIsDisplayed()
        composeRule.onNodeWithText("Reset All").performClick()
        assertTrue(resetAllCalled)
    }

    @Test
    fun homeScreens_showBecauseYouWatchedOnlyWithRealAnchor() {
        val withAnchor = HomeUiState(
            backendState = BackendState.LocalPreview(sampleCatalog.size, "Local preview"),
            activeProfile = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true, isPrimary = true),
            featuredItem = sampleCatalog.first(),
            featuredItems = listOf(sampleCatalog.first()),
            discovery = HomeDiscoverySections(
                recommended = RecommendationResult(
                    items = listOf(sampleCatalog[1]),
                    isPersonalized = true,
                    basisSummary = "Personalized using 1 genre",
                ),
                becauseYouWatched = BecauseYouWatchedSection(
                    anchorContentId = "mov_drama_en",
                    anchorTitle = "Hope Rising",
                    items = listOf(sampleCatalog[1]),
                    basisSummary = "Similar Drama & Hope · English titles in the catalog",
                ),
            ),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                HomeScreen(
                    uiState = withAnchor,
                    onSelectCategoryFilter = {},
                    onWatchNow = {},
                    onToggleHeroMyList = {},
                    onOpenItem = {},
                    onResumeItem = {},
                    onToggleMyList = {},
                    onOpenSetupStatus = {},
                    onRetryBackend = {},
                )
            }
        }

        composeRule.onNodeWithTag("home_screen").performScrollToNode(hasText("Because You Watched Hope Rising"))
        assertTrue(composeRule.onAllNodesWithText("Because You Watched Hope Rising").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun tvHomeScreen_rendersBecauseYouWatchedAndRecommendedBasisSummary() {
        val navState = TvNavigationStateHolder(TvDestination.HOME)
        val uiState = HomeUiState(
            backendState = BackendState.LocalPreview(sampleCatalog.size, "Local preview"),
            activeProfile = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true, isPrimary = true),
            featuredItem = sampleCatalog.first(),
            featuredItems = listOf(sampleCatalog.first()),
            discovery = HomeDiscoverySections(
                recommended = RecommendationResult(
                    items = listOf(sampleCatalog[1]),
                    isPersonalized = true,
                    basisSummary = "Personalized using 1 language",
                ),
                becauseYouWatched = BecauseYouWatchedSection(
                    anchorContentId = "mov_drama_en",
                    anchorTitle = "Hope Rising",
                    items = listOf(sampleCatalog[1]),
                    basisSummary = "Similar Drama & Hope · English titles in the catalog",
                ),
            ),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvHomeScreen(
                    uiState = uiState,
                    allItems = sampleCatalog,
                    navigationState = navState,
                    restoreFocusTrigger = 0,
                    onWatchNow = {},
                    onOpenDetail = { _, _, _ -> },
                    onToggleMyList = {},
                    onSelectGenre = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_home_screen").performScrollToNode(hasText("Personalized using 1 language"))
        assertTrue(composeRule.onAllNodesWithText("Personalized using 1 language").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithTag("tv_home_screen").performScrollToNode(hasText("Because You Watched Hope Rising"))
        assertTrue(composeRule.onAllNodesWithText("Because You Watched Hope Rising").fetchSemanticsNodes().isNotEmpty())
    }

    private class FakeCatalogRepo(
        catalog: List<CatalogItem>,
        override val configStatus: AppConfigStatus,
    ) : ContentRepository {
        override val items: StateFlow<List<CatalogItem>> = MutableStateFlow(catalog)
        override val backendState: StateFlow<BackendState> =
            MutableStateFlow(BackendState.LocalPreview(catalog.size, "Local test preview"))
        override fun startListening() {}
        override fun refresh() {}
        override fun stopListening() {}
        override fun findById(contentId: String): CatalogItem? =
            items.value.firstOrNull { it.contentId == contentId }
        override fun episodesForSeries(seriesId: String): List<CatalogItem> =
            items.value.filter { it.seriesId == seriesId }
    }
}
