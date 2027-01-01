package com.example.ui.tv

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.data.local.UserSettings
import com.example.data.repository.UserDataRepository
import com.example.di.AppContainer
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.DownloadQualityOption
import com.example.domain.model.NotificationNavigationTarget
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.SmartDiscoveryEngine
import com.example.domain.model.UserProfile
import com.example.ui.navigation.PendingNotificationTap
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.screens.AccountActivationScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.MidnightNavy
import com.example.ui.tv.screens.TvActivationScreen
import com.example.ui.tv.screens.TvCatalogGridScreen
import com.example.ui.tv.screens.TvContactSupportScreen
import com.example.ui.tv.screens.TvContentDetailScreen
import com.example.ui.tv.screens.TvDownloadQualityDialog
import com.example.ui.tv.screens.TvDownloadsScreen
import com.example.ui.tv.screens.TvGenreBrowseScreen
import com.example.ui.tv.screens.TvHelpSupportScreen
import com.example.ui.tv.screens.TvHomeScreen
import com.example.ui.tv.screens.TvManageDevicesScreen
import com.example.ui.tv.screens.TvNavigationRail
import com.example.ui.tv.screens.TvNewHotScreen
import com.example.ui.tv.screens.TvNotificationSettingsScreen
import com.example.ui.tv.screens.TvNotificationsScreen
import com.example.ui.tv.screens.TvPlaybackReportsScreen
import com.example.ui.tv.screens.TvPrivacyPolicyScreen
import com.example.ui.tv.screens.TvProfileScreen
import com.example.ui.tv.screens.TvProfileSettingsScreen
import com.example.ui.tv.screens.TvSearchScreen
import com.example.ui.tv.screens.TvSubScreenHeader
import com.example.ui.tv.screens.TvTermsConditionsScreen
import com.example.ui.tv.screens.TvWatchHistoryScreen
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.DownloadsViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.NewHotViewModel
import com.example.ui.viewmodel.NotificationViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

/**
 * Dedicated Android TV / Google TV root shell.
 *
 * Shares the exact same [AppContainer], repositories, Room DB, single unified profile,
 * SmartDiscoveryEngine, ViewModels, Google Cast controller, and Media3 VideoPlayerScreen
 * as the mobile [com.example.ui.navigation.MsMasihApp]—zero duplicate playback engines.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MsMasihTvApp(
    appContainer: AppContainer,
    pendingNotificationTap: PendingNotificationTap? = null,
    onNotificationTapHandled: () -> Unit = {},
) {
    val tvEnv = LocalTvEnvironment.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val navState = remember { TvNavigationStateHolder(TvDestination.HOME) }
    var currentRoute by remember { mutableStateOf(navState.currentRoute) }
    var restoreFocusTrigger by remember { mutableIntStateOf(0) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var openManualReportOnEnter by remember { mutableStateOf(false) }

    val homeViewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    contentRepository = appContainer.contentRepository,
                    userDataRepository = appContainer.userDataRepository,
                    discoveryRepository = appContainer.discoveryRepository,
                    connectivityMonitor = appContainer.connectivityMonitor,
                    preferences = appContainer.preferences,
                )
            }
        },
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    contentRepository = appContainer.contentRepository,
                    userDataRepository = appContainer.userDataRepository,
                    discoveryRepository = appContainer.discoveryRepository,
                    connectivityMonitor = appContainer.connectivityMonitor,
                )
            }
        },
    )
    val newHotViewModel: NewHotViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                NewHotViewModel(
                    contentRepository = appContainer.contentRepository,
                    userDataRepository = appContainer.userDataRepository,
                    discoveryRepository = appContainer.discoveryRepository,
                )
            }
        },
    )
    val notificationViewModel: NotificationViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                NotificationViewModel(
                    notificationRepository = appContainer.notificationRepository,
                    discoveryRepository = appContainer.discoveryRepository,
                    userDataRepository = appContainer.userDataRepository,
                    connectivityMonitor = appContainer.connectivityMonitor,
                )
            }
        },
    )

    val downloadsViewModel: DownloadsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                DownloadsViewModel(
                    downloadRepository = appContainer.downloadRepository,
                    userDataRepository = appContainer.userDataRepository,
                    connectivityMonitor = appContainer.connectivityMonitor,
                    preferences = appContainer.preferences,
                )
            }
        },
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    contentRepository = appContainer.contentRepository,
                    userDataRepository = appContainer.userDataRepository,
                    notificationRepository = appContainer.notificationRepository,
                    preferences = appContainer.preferences,
                    onWifiOnlyChanged = { enabled ->
                        appContainer.downloadRepository.updateWifiRequirement(enabled)
                    },
                    authUserFlow = appContainer.authRepository.currentUser,
                    discoveryRepository = appContainer.discoveryRepository,
                )
            }
        },
    )

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AuthViewModel(
                    authRepository = appContainer.authRepository,
                )
            }
        },
    )

    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val searchUiState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val newHotUiState by newHotViewModel.uiState.collectAsStateWithLifecycle()
    val notifUiState by notificationViewModel.uiState.collectAsStateWithLifecycle()
    val downloadsUiState by downloadsViewModel.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val deviceSnapshot by appContainer.deviceSessionRepository.snapshot.collectAsStateWithLifecycle()
    val revocationNotice by appContainer.sessionLifecycleCoordinator.revocationNotice.collectAsStateWithLifecycle()
    val tvActivationState by appContainer.tvActivationGateway.state.collectAsStateWithLifecycle()

    LaunchedEffect(revocationNotice) {
        val message = revocationNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        appContainer.sessionLifecycleCoordinator.consumeRevocationNotice()
    }
    val playbackReportCount by appContainer.playbackReportRepository.reportCount.collectAsStateWithLifecycle(0)
    val playbackReports by appContainer.playbackReportRepository.reports.collectAsStateWithLifecycle(emptyList())
    val supportMessages by appContainer.supportRepository.messages.collectAsStateWithLifecycle(emptyList())
    val supportMessageCount by appContainer.supportRepository.messageCount.collectAsStateWithLifecycle(0)

    val allItems by appContainer.contentRepository.items.collectAsStateWithLifecycle()
    val myListItems by appContainer.userDataRepository.myListItems.collectAsStateWithLifecycle(emptyList())
    val myListIds by appContainer.userDataRepository.myListIds.collectAsStateWithLifecycle(emptySet())
    val watchHistory by appContainer.userDataRepository.watchHistory.collectAsStateWithLifecycle(emptyList())
    val watchHistoryMap by appContainer.userDataRepository.watchHistoryMap.collectAsStateWithLifecycle(emptyMap())
    val activeProfile by appContainer.userDataRepository.activeProfile.collectAsStateWithLifecycle(
        UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true),
    )
    val userSettings by appContainer.preferences.settings.collectAsStateWithLifecycle(UserSettings())
    val castState by appContainer.castController.state.collectAsStateWithLifecycle()
    val networkSnapshot by appContainer.connectivityMonitor.snapshot.collectAsStateWithLifecycle()

    fun syncRoute(next: TvRoute, restored: Boolean = false) {
        currentRoute = next
        if (restored) restoreFocusTrigger++
    }

    LaunchedEffect(pendingNotificationTap) {
        val tap = pendingNotificationTap ?: return@LaunchedEffect
        if (tap.openDownloads) {
            syncRoute(navState.openSubScreen(TvProfileSubScreen.DOWNLOADS))
        } else {
            tap.notificationId?.let { notificationViewModel.markAsRead(it) }
            val availableIds = allItems.map { it.contentId }.toSet()
            val resumableIds = watchHistoryMap
                .filterValues { !it.completed && it.positionMs >= NotificationPolicy.MIN_MEANINGFUL_PROGRESS_MS }
                .keys
            when (
                val target = NotificationPolicy.resolvePendingTap(
                    contentId = tap.contentId,
                    notificationType = tap.notificationType,
                    resumePlayback = tap.resumePlayback,
                    availableContentIds = availableIds,
                    resumableContentIds = resumableIds,
                )
            ) {
                is NotificationNavigationTarget.ResumePlayback -> {
                    syncRoute(navState.openPlayer(target.contentId, isTrailer = false))
                }
                is NotificationNavigationTarget.OpenContentDetail -> {
                    syncRoute(navState.openDetail(target.contentId))
                }
                is NotificationNavigationTarget.UnavailableContent -> {
                    snackbarHostState.showSnackbar(target.message)
                    syncRoute(navState.openSubScreen(TvProfileSubScreen.NOTIFICATIONS))
                }
                NotificationNavigationTarget.StayInInbox -> {
                    if (tap.openCenter) {
                        syncRoute(navState.openSubScreen(TvProfileSubScreen.NOTIFICATIONS))
                    }
                }
            }
        }
        onNotificationTapHandled()
    }

    LaunchedEffect(homeUiState.feedbackMessage) {
        val msg = homeUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        homeViewModel.clearFeedback()
    }

    LaunchedEffect(downloadsUiState.feedbackMessage) {
        val msg = downloadsUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        downloadsViewModel.clearFeedback()
    }

    LaunchedEffect(profileUiState.feedbackMessage) {
        val msg = profileUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        profileViewModel.clearFeedback()
    }

    var pendingDownloadTarget by remember { mutableStateOf<CatalogItem?>(null) }
    var pendingDownloadQualityOption by remember { mutableStateOf<DownloadQualityOption?>(null) }
    var qualityPickerTarget by remember { mutableStateOf<CatalogItem?>(null) }
    var qualityPickerOptions by remember { mutableStateOf<List<DownloadQualityOption>>(emptyList()) }
    var qualityPickerLoading by remember { mutableStateOf(false) }

    val enqueueTargetDownload: (CatalogItem, DownloadQualityOption?) -> Unit = { target, option ->
        scope.launch {
            val all = appContainer.contentRepository.items.value
            val seriesTitle = target.seriesId?.let { sid ->
                all.firstOrNull { it.contentId == sid || it.seriesId == sid }?.title
            }.orEmpty()
            appContainer.downloadRepository.queueIfLicensed(
                item = target,
                profileId = profileUiState.activeProfile.profileId,
                seriesTitle = seriesTitle,
                wifiOnlyDownloads = profileUiState.settings.wifiOnlyDownloads,
                isWifiConnected = networkSnapshot.isWifi,
                qualityOption = option,
                asyncScope = scope,
            ).onSuccess {
                if (option != null && !option.isSingleFormat) {
                    appContainer.preferences.setDefaultDownloadQuality(option.id)
                }
                val message = if (profileUiState.settings.wifiOnlyDownloads && !networkSnapshot.isWifi) {
                    "Queued — waiting for Wi-Fi."
                } else {
                    "Added to Downloads queue."
                }
                snackbarHostState.showSnackbar(message)
            }.onFailure {
                snackbarHostState.showSnackbar(it.message ?: "Download unavailable.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        val pending = pendingDownloadTarget
        val pendingOption = pendingDownloadQualityOption
        pendingDownloadTarget = null
        pendingDownloadQualityOption = null
        if (pending != null) {
            enqueueTargetDownload(pending, pendingOption)
        }
    }

    val requestDownloadWithPermission: (CatalogItem, DownloadQualityOption?) -> Unit = { target, option ->
        val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission) {
            pendingDownloadTarget = target
            pendingDownloadQualityOption = option
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            enqueueTargetDownload(target, option)
        }
    }

    val startDownloadFlow: (CatalogItem) -> Unit = { target ->
        if (!target.hasValidStream) {
            scope.launch {
                snackbarHostState.showSnackbar("No authorized HTTPS/HLS/DASH URL is available for download.")
            }
        } else {
            val lower = target.playableUrl.lowercase()
            val isAdaptive = lower.contains(".m3u8") || lower.contains(".mpd")
            if (!isAdaptive) {
                requestDownloadWithPermission(
                    target,
                    DownloadQualityOption(
                        id = "single_format",
                        label = context.getString(R.string.download_quality_single_format),
                        isSingleFormat = true,
                    ),
                )
            } else {
                qualityPickerTarget = target
                qualityPickerLoading = true
                qualityPickerOptions = emptyList()
                scope.launch {
                    qualityPickerOptions = appContainer.downloadRepository.fetchQualityOptions(target.playableUrl)
                    qualityPickerLoading = false
                }
            }
        }
    }

    qualityPickerTarget?.let { pickerItem ->
        TvDownloadQualityDialog(
            title = pickerItem.title,
            options = qualityPickerOptions,
            isLoading = qualityPickerLoading,
            preferredQualityId = profileUiState.settings.defaultDownloadQuality,
            onConfirm = { chosen ->
                qualityPickerTarget = null
                requestDownloadWithPermission(pickerItem, chosen)
            },
            onDismiss = {
                qualityPickerTarget = null
            },
        )
    }

    val isFullScreenPlayer = currentRoute is TvRoute.Player

    // Unified TV Back handling with focus restoration on return from Detail / Player / SubScreen
    BackHandler(enabled = currentRoute !is TvRoute.Tab || (currentRoute as TvRoute.Tab).destination != TvDestination.HOME) {
        val wasNested = currentRoute is TvRoute.Detail ||
            currentRoute is TvRoute.Player ||
            currentRoute is TvRoute.SubScreen
        if (navState.navigateBack()) {
            syncRoute(navState.currentRoute, restored = wasNested)
        }
    }

    Scaffold(
        containerColor = MidnightNavy,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .onPreviewKeyEvent { event ->
                val action = TvBrowseKeyPolicy.resolveKeyAction(
                    keyCode = event.nativeKeyEvent.keyCode,
                    action = event.nativeKeyEvent.action,
                )
                if (!isFullScreenPlayer && action == TvBrowseKeyAction.OPEN_SEARCH) {
                    syncRoute(navState.selectTab(TvDestination.SEARCH))
                    true
                } else {
                    false
                }
            }
            .testTag("ms_masih_tv_app"),
    ) { innerPadding ->
        if (isFullScreenPlayer) {
            val playerRoute = currentRoute as TvRoute.Player
            val item = remember(allItems, playerRoute.contentId) {
                appContainer.contentRepository.findById(playerRoute.contentId)
            }
            var resumeMs by remember(playerRoute.contentId, activeProfile.profileId, playerRoute.isTrailer, playerRoute.startFromBeginning) {
                mutableLongStateOf(0L)
            }
            var resumeLoaded by remember(playerRoute.contentId, activeProfile.profileId, playerRoute.isTrailer, playerRoute.startFromBeginning) {
                mutableStateOf(false)
            }
            LaunchedEffect(playerRoute.contentId, activeProfile.profileId, playerRoute.isTrailer, playerRoute.startFromBeginning) {
                resumeMs = if (playerRoute.isTrailer || playerRoute.startFromBeginning) {
                    0L
                } else {
                    appContainer.userDataRepository.getSavedPositionMs(playerRoute.contentId, activeProfile.profileId)
                }
                resumeLoaded = true
            }
            val episodeNav = remember(allItems, item, playerRoute.isTrailer) {
                PlayerPlaybackLogic.resolveEpisodeNavigation(allItems, item, playerRoute.isTrailer)
            }
            // Reuses the exact same Media3 VideoPlayerScreen (zero duplicate playback engine!)
            VideoPlayerScreen(
                item = item,
                isTrailer = playerRoute.isTrailer,
                initialPositionMs = resumeMs,
                resumeLoaded = resumeLoaded,
                startFromBeginning = playerRoute.startFromBeginning,
                previousEpisode = episodeNav.previous,
                nextEpisode = episodeNav.next,
                autoplayNextEpisode = userSettings.autoplayNextEpisode,
                onToggleAutoplayNext = { enabled ->
                    scope.launch { appContainer.preferences.setAutoplayNext(enabled) }
                },
                onSaveProgress = { pos, dur ->
                    if (item != null) {
                        scope.launch {
                            appContainer.userDataRepository.saveWatchProgress(item, pos, dur, activeProfile.profileId)
                        }
                    }
                },
                onPlayPrevious = { prev ->
                    syncRoute(navState.replacePlayer(prev.contentId, false, false))
                },
                onPlayNext = { next ->
                    syncRoute(navState.replacePlayer(next.contentId, false, false))
                },
                offlineMode = networkSnapshot.isOffline,
                castState = castState,
                castController = appContainer.castController,
                onCastClick = { appContainer.castController.refreshDevices() },
                preferredStreamingQuality = userSettings.preferredStreamingQuality,
                onSelectPreferredStreamingQuality = { qualityId ->
                    scope.launch { appContainer.preferences.setPreferredStreamingQuality(qualityId) }
                },
                highQualityPlayback = userSettings.highQualityPlayback,
                defaultPlaybackSpeed = profileUiState.personalization.defaultPlaybackSpeed,
                preferSubtitles = userSettings.preferSubtitlesWhenAvailable,
                preferredAudioLanguage = profileUiState.personalization.preferredAudioLanguage,
                preferredSubtitleLanguage = profileUiState.personalization.preferredSubtitleLanguage,
                defaultPlaybackSpeed = profileUiState.personalization.defaultPlaybackSpeed,
                preferSubtitles = userSettings.preferSubtitlesWhenAvailable,
                preferredAudioLanguage = profileUiState.personalization.preferredAudioLanguage,
                preferredSubtitleLanguage = profileUiState.personalization.preferredSubtitleLanguage,
                onSubmitPlaybackReport = { diagnostics, category, description, onResult ->
                    scope.launch {
                        val result = appContainer.playbackReportRepository.submitManualReport(
                            diagnostics = diagnostics,
                            category = category,
                            description = description,
                        )
                        onResult(result)
                    }
                },
                onAutoReportPlaybackError = { diagnostics, errorCode, errorName, message ->
                    scope.launch {
                        appContainer.playbackReportRepository.recordAutomaticPlayerError(
                            diagnostics = diagnostics,
                            errorCode = errorCode,
                            errorName = errorName,
                            rawErrorMessage = message,
                        )
                    }
                },
                onBack = {
                    if (navState.navigateBack()) {
                        syncRoute(navState.currentRoute, restored = true)
                    }
                },
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        horizontal = tvEnv.overscanHorizontalPadding.coerceAtLeast(16.dp),
                        vertical = tvEnv.overscanVerticalPadding.coerceAtLeast(12.dp),
                    ),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TvNavigationRail(
                    selectedDestination = navState.currentDestination,
                    onSelectDestination = { destination ->
                        syncRoute(navState.selectTab(destination))
                    },
                    unreadNotificationsCount = notifUiState.unreadCount,
                )

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val route = currentRoute) {
                        is TvRoute.Tab -> when (route.destination) {
                            TvDestination.HOME -> TvHomeScreen(
                                uiState = homeUiState,
                                allItems = allItems,
                                navigationState = navState,
                                restoreFocusTrigger = restoreFocusTrigger,
                                onWatchNow = { featured ->
                                    syncRoute(navState.openPlayer(featured.contentId, isTrailer = false))
                                },
                                onOpenDetail = { item, rowKey, itemKey ->
                                    syncRoute(navState.openDetail(item.contentId, rowKey, itemKey))
                                },
                                onToggleMyList = { item -> homeViewModel.toggleMyList(item) },
                                onSelectGenre = { genre ->
                                    selectedGenre = genre
                                    syncRoute(navState.selectTab(TvDestination.GENRES))
                                },
                                onRemoveContinueWatching = homeViewModel::removeFromContinueWatching,
                            )

                            TvDestination.SEARCH -> TvSearchScreen(
                                uiState = searchUiState,
                                onQueryChange = searchViewModel::onQueryChange,
                                onSubmitSearch = searchViewModel::submitSearch,
                                onSelectMediaType = searchViewModel::selectMediaType,
                                onClearFilters = searchViewModel::clearAllFilters,
                                onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                                onRemoveRecentSearch = searchViewModel::removeRecentSearch,
                                onClearRecentSearches = searchViewModel::clearRecentSearches,
                                onSelectLanguage = searchViewModel::selectLanguage,
                                onSelectGenre = searchViewModel::selectGenre,
                                onSelectReleaseYear = searchViewModel::selectReleaseYear,
                                onSelectContentRating = searchViewModel::selectContentRating,
                                onLoadMore = searchViewModel::loadMore,
                            )

                            TvDestination.NEW_HOT -> TvNewHotScreen(
                                uiState = newHotUiState,
                                onSelectTab = newHotViewModel::selectTab,
                                onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                            )

                            TvDestination.MOVIES -> {
                                val movies = remember(allItems) {
                                    allItems.filter { it.isMovieLike || it.category == ContentCategory.CHRISTIAN_MOVIES }
                                        .distinctBy { it.contentId }
                                }
                                TvCatalogGridScreen(
                                    title = "Movies",
                                    items = movies,
                                    emptyMessage = "No movies available right now.",
                                    onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                                    testTag = "tv_movies_screen",
                                )
                            }

                            TvDestination.SERIES -> {
                                val series = remember(allItems) {
                                    allItems.filter {
                                        it.isSeriesLike ||
                                            it.contentType == ContentType.SERIES ||
                                            it.category == ContentCategory.AI_BIBLE_SERIES
                                    }.distinctBy { it.contentId }
                                }
                                TvCatalogGridScreen(
                                    title = "Series",
                                    items = series,
                                    emptyMessage = "No series available right now.",
                                    onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                                    testTag = "tv_series_screen",
                                )
                            }

                            TvDestination.GENRES -> {
                                val genres = remember(allItems) {
                                    SmartDiscoveryEngine.extractFilterFacets(allItems).genres
                                }
                                val filtered = remember(allItems, selectedGenre) {
                                    if (selectedGenre.isNullOrBlank()) allItems
                                    else allItems.filter { item ->
                                        SmartDiscoveryEngine.extractGenreTokens(item.genre)
                                            .any { it.equals(selectedGenre, ignoreCase = true) }
                                    }
                                }
                                TvGenreBrowseScreen(
                                    genres = genres,
                                    selectedGenre = selectedGenre,
                                    matchingItems = filtered,
                                    onSelectGenre = { selectedGenre = it },
                                    onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                                )
                            }

                            TvDestination.MY_LIST -> TvCatalogGridScreen(
                                title = "My List",
                                items = myListItems,
                                emptyMessage = "Titles you save to My List appear here across mobile and TV.",
                                onOpenDetail = { item -> syncRoute(navState.openDetail(item.contentId)) },
                                testTag = "tv_mylist_screen",
                            )

                            TvDestination.PROFILE -> TvProfileScreen(
                                activeProfile = activeProfile,
                                myListCount = myListItems.size,
                                downloadsCount = downloadsUiState.downloads.size,
                                watchHistoryCount = watchHistory.size,
                                unreadNotificationsCount = notifUiState.unreadCount,
                                onOpenMyList = { syncRoute(navState.selectTab(TvDestination.MY_LIST)) },
                                onOpenDownloads = { syncRoute(navState.openSubScreen(TvProfileSubScreen.DOWNLOADS)) },
                                onOpenNotifications = { syncRoute(navState.openSubScreen(TvProfileSubScreen.NOTIFICATIONS)) },
                                onOpenManageDevices = { syncRoute(navState.openSubScreen(TvProfileSubScreen.MANAGE_DEVICES)) },
                                onOpenHelpSupport = { syncRoute(navState.openSubScreen(TvProfileSubScreen.HELP_SUPPORT)) },
                                onOpenProfileSettings = { syncRoute(navState.openSubScreen(TvProfileSubScreen.PROFILE_SETTINGS)) },
                                onOpenWatchHistory = { syncRoute(navState.openSubScreen(TvProfileSubScreen.WATCH_HISTORY)) },
                                onOpenPrivacyPolicy = { syncRoute(navState.openSubScreen(TvProfileSubScreen.PRIVACY_POLICY)) },
                                onOpenTermsConditions = { syncRoute(navState.openSubScreen(TvProfileSubScreen.TERMS_CONDITIONS)) },
                                accountSubtitle = authUiState.currentUser?.let { user ->
                                    user.email.ifBlank { user.displayName.ifBlank { "Signed in with Google" } }
                                } ?: "Guest Mode · Optional Google Sign-In",
                                onOpenAccount = { syncRoute(navState.openSubScreen(TvProfileSubScreen.ACCOUNT)) },
                                onOpenTvActivation = { syncRoute(navState.openSubScreen(TvProfileSubScreen.TV_ACTIVATION)) },
                            )
                        }

                        is TvRoute.SubScreen -> {
                            val returnFromSubScreen = {
                                if (navState.navigateBack()) {
                                    syncRoute(navState.currentRoute, restored = true)
                                }
                            }
                            when (route.screen) {
                                TvProfileSubScreen.DOWNLOADS -> TvDownloadsScreen(
                                    state = downloadsUiState,
                                    onBack = returnFromSubScreen,
                                    onPlayDownload = { contentId ->
                                        syncRoute(navState.openPlayer(contentId, isTrailer = false))
                                    },
                                    onPauseDownload = downloadsViewModel::pause,
                                    onResumeDownload = downloadsViewModel::resume,
                                    onDeleteDownload = downloadsViewModel::delete,
                                    onPauseAll = downloadsViewModel::pauseAll,
                                    onResumeAll = downloadsViewModel::resumeAll,
                                    onDeleteAll = downloadsViewModel::deleteAll,
                                )

                                TvProfileSubScreen.WATCH_HISTORY -> {
                                    val syncSummary by appContainer.userDataRepository.syncSummary.collectAsStateWithLifecycle(
                                        initialValue = com.example.domain.model.PlaybackSyncSummary(),
                                    )
                                    TvWatchHistoryScreen(
                                        entries = profileUiState.watchHistory,
                                        pendingSyncCount = syncSummary.pendingHistoryChanges,
                                        onBack = returnFromSubScreen,
                                        onOpenItem = { contentId -> syncRoute(navState.openDetail(contentId)) },
                                        onResumeItem = { contentId -> syncRoute(navState.openPlayer(contentId, isTrailer = false)) },
                                        onWatchAgain = { contentId ->
                                            syncRoute(navState.openPlayer(contentId, isTrailer = false, startFromBeginning = true))
                                        },
                                        onRemoveItem = profileViewModel::removeHistoryItem,
                                        onClearAll = profileViewModel::clearHistory,
                                    )
                                }

                                TvProfileSubScreen.NOTIFICATIONS -> {
                                    val availableIds = remember(allItems) {
                                        allItems.map { it.contentId }.toSet()
                                    }
                                    val resumableIds = remember(watchHistoryMap) {
                                        watchHistoryMap.filterValues { !it.completed && it.positionMs >= NotificationPolicy.MIN_MEANINGFUL_PROGRESS_MS }.keys
                                    }
                                    TvNotificationsScreen(
                                        state = notifUiState,
                                        onBack = returnFromSubScreen,
                                        onMarkAsRead = notificationViewModel::markAsRead,
                                        onMarkAsUnread = notificationViewModel::markAsUnread,
                                        onMarkAllRead = notificationViewModel::markAllRead,
                                        onDelete = notificationViewModel::deleteNotification,
                                        onClearAll = notificationViewModel::clearAll,
                                        onOpenTarget = { targetId ->
                                            if (targetId in availableIds) {
                                                syncRoute(navState.openDetail(targetId))
                                            } else {
                                                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.notif_content_unavailable)) }
                                            }
                                        },
                                        onUpdatePreferences = notificationViewModel::updatePreferences,
                                        onSelectReadFilter = notificationViewModel::selectReadFilter,
                                        onSelectCategory = notificationViewModel::selectCategory,
                                        onOpenSettings = {
                                            syncRoute(navState.openSubScreen(TvProfileSubScreen.NOTIFICATION_SETTINGS))
                                        },
                                        onOpenReminderContent = { contentId ->
                                            if (contentId in availableIds) {
                                                syncRoute(navState.openDetail(contentId))
                                            } else {
                                                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.notif_content_unavailable)) }
                                            }
                                        },
                                        onCancelReminder = notificationViewModel::cancelComingSoonReminder,
                                        onDismissError = notificationViewModel::clearError,
                                        onNotificationSelected = { notif ->
                                            notificationViewModel.markAsRead(notif.notificationId)
                                            when (val target = NotificationPolicy.resolveNavigationTarget(notif, availableIds, resumableIds)) {
                                                is NotificationNavigationTarget.ResumePlayback ->
                                                    syncRoute(navState.openPlayer(target.contentId, isTrailer = false))
                                                is NotificationNavigationTarget.OpenContentDetail ->
                                                    syncRoute(navState.openDetail(target.contentId))
                                                is NotificationNavigationTarget.UnavailableContent ->
                                                    scope.launch { snackbarHostState.showSnackbar(target.message) }
                                                NotificationNavigationTarget.StayInInbox -> Unit
                                            }
                                        },
                                    )
                                }

                                TvProfileSubScreen.NOTIFICATION_SETTINGS -> TvNotificationSettingsScreen(
                                    state = notifUiState,
                                    onBack = returnFromSubScreen,
                                    onUpdatePreferences = notificationViewModel::updatePreferences,
                                )

                                TvProfileSubScreen.ACCOUNT -> {
                                    androidx.compose.foundation.layout.Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("tv_account_screen"),
                                    ) {
                                        androidx.compose.foundation.layout.Box(
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                        ) {
                                            TvSubScreenHeader(
                                                title = "Account & Sign In",
                                                subtitle = if (authUiState.isSignedIn) "Signed in with Google" else "Guest Mode · Optional Google Sign-In",
                                                onBack = returnFromSubScreen,
                                                testTag = "tv_account",
                                            )
                                        }
                                        AccountActivationScreen(
                                            onOpenSetupStatus = {},
                                            onOpenTvActivationPreview = {
                                                syncRoute(navState.openSubScreen(TvProfileSubScreen.TV_ACTIVATION))
                                            },
                                            authState = authUiState,
                                            onSignInWithGoogle = { authViewModel.signInWithGoogle(context) },
                                            onSignOut = { authViewModel.signOut() },
                                            showSetupAction = false,
                                            showTvActivationPreviewAction = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                TvProfileSubScreen.TV_ACTIVATION -> TvActivationScreen(
                                    activationState = tvActivationState,
                                    isBackendConfigured = appContainer.tvActivationGateway.isBackendConfigured,
                                    onCheckStatus = {
                                        scope.launch {
                                            appContainer.tvActivationGateway.requestActivationCode()
                                            if (!appContainer.tvActivationGateway.isBackendConfigured) {
                                                snackbarHostState.showSnackbar("Live TV activation codes require connecting the backend.")
                                            }
                                        }
                                    },
                                    onOpenManageDevices = {
                                        syncRoute(navState.openSubScreen(TvProfileSubScreen.MANAGE_DEVICES))
                                    },
                                    onBack = returnFromSubScreen,
                                )

                                TvProfileSubScreen.HELP_SUPPORT -> TvHelpSupportScreen(
                                    playbackReportCount = playbackReportCount,
                                    appVersion = com.example.BuildConfig.VERSION_NAME,
                                    onBack = returnFromSubScreen,
                                    supportMessageCount = supportMessageCount,
                                    onOpenPlaybackReports = {
                                        openManualReportOnEnter = false
                                        syncRoute(navState.openSubScreen(TvProfileSubScreen.PLAYBACK_REPORTS))
                                    },
                                    onOpenReportIssue = {
                                        openManualReportOnEnter = true
                                        syncRoute(navState.openSubScreen(TvProfileSubScreen.PLAYBACK_REPORTS))
                                    },
                                    onOpenContactSupport = {
                                        syncRoute(navState.openSubScreen(TvProfileSubScreen.CONTACT_SUPPORT))
                                    },
                                )

                                TvProfileSubScreen.PLAYBACK_REPORTS -> TvPlaybackReportsScreen(
                                    reports = playbackReports,
                                    appVersion = com.example.BuildConfig.VERSION_NAME,
                                    initialShowManualForm = openManualReportOnEnter,
                                    onBack = {
                                        openManualReportOnEnter = false
                                        returnFromSubScreen()
                                    },
                                    onSubmitManualReport = { diagnostics, category, description, onResult ->
                                        scope.launch {
                                            val result = appContainer.playbackReportRepository.submitManualReport(
                                                diagnostics = diagnostics,
                                                category = category,
                                                description = description,
                                            )
                                            onResult(result)
                                        }
                                    },
                                    onDeleteReport = { reportId ->
                                        scope.launch {
                                            appContainer.playbackReportRepository.deleteReport(reportId)
                                            snackbarHostState.showSnackbar("Playback report deleted.")
                                        }
                                    },
                                    onDeleteAllReports = {
                                        scope.launch {
                                            appContainer.playbackReportRepository.deleteAllReports()
                                            snackbarHostState.showSnackbar("All local playback reports cleared.")
                                        }
                                    },
                                )

                                TvProfileSubScreen.CONTACT_SUPPORT -> TvContactSupportScreen(
                                    messages = supportMessages,
                                    onBack = returnFromSubScreen,
                                    onSaveDraft = { subject, message, onResult ->
                                        scope.launch {
                                            val result = appContainer.supportRepository.submitMessage(
                                                subject = subject,
                                                message = message,
                                            )
                                            onResult(result)
                                        }
                                    },
                                    onDeleteMessage = { messageId ->
                                        scope.launch {
                                            appContainer.supportRepository.deleteMessage(messageId)
                                            snackbarHostState.showSnackbar("Support draft deleted.")
                                        }
                                    },
                                    onDeleteAllMessages = {
                                        scope.launch {
                                            appContainer.supportRepository.deleteAllMessages()
                                            snackbarHostState.showSnackbar("All local support drafts cleared.")
                                        }
                                    },
                                )

                                TvProfileSubScreen.MANAGE_DEVICES -> TvManageDevicesScreen(
                                    snapshot = deviceSnapshot,
                                    onBack = returnFromSubScreen,
                                    onRefresh = {
                                        scope.launch {
                                            appContainer.deviceSessionRepository.refreshSessions()
                                            snackbarHostState.showSnackbar("Device info refreshed.")
                                        }
                                    },
                                    onRenameDevice = { deviceId, newName ->
                                        scope.launch {
                                            val result = appContainer.deviceSessionRepository.renameDevice(deviceId, newName)
                                            snackbarHostState.showSnackbar(
                                                result.fold(
                                                    onSuccess = { "Device name updated." },
                                                    onFailure = { it.message ?: "Could not rename device." },
                                                ),
                                            )
                                        }
                                    },
                                    onRemoveDevice = { deviceId ->
                                        scope.launch {
                                            val result = appContainer.deviceSessionRepository.removeDevice(deviceId)
                                            snackbarHostState.showSnackbar(
                                                result.fold(
                                                    onSuccess = { "Device record removed." },
                                                    onFailure = { it.message ?: "Unable to remove device." },
                                                ),
                                            )
                                        }
                                    },
                                    onSignOutDevice = { deviceId ->
                                        scope.launch {
                                            val result = appContainer.deviceSessionRepository.signOutDevice(deviceId)
                                            snackbarHostState.showSnackbar(
                                                result.fold(
                                                    onSuccess = { "Remote device signed out." },
                                                    onFailure = { it.message ?: "Unable to sign out device." },
                                                ),
                                            )
                                        }
                                    },
                                    onSignOutOtherDevices = {
                                        scope.launch {
                                            val result = appContainer.deviceSessionRepository.signOutAllOtherDevices()
                                            snackbarHostState.showSnackbar(
                                                result.fold(
                                                    onSuccess = { count -> "Signed out $count other device(s)." },
                                                    onFailure = { it.message ?: "Unable to sign out other devices." },
                                                ),
                                            )
                                        }
                                    },
                                    onOpenTvActivation = {
                                        syncRoute(navState.openSubScreen(TvProfileSubScreen.TV_ACTIVATION))
                                    },
                                )

                                TvProfileSubScreen.PROFILE_SETTINGS -> TvProfileSettingsScreen(
                                    state = profileUiState,
                                    onBack = returnFromSubScreen,
                                    onUpdateProfileName = { newName ->
                                        profileViewModel.updateActiveProfile(newName, profileUiState.activeProfile.avatarUri)
                                    },
                                    onUpdateProfileAvatar = { avatarKey ->
                                        profileViewModel.updateActiveProfile(profileUiState.activeProfile.name, avatarKey)
                                    },
                                    onToggleAutoplay = profileViewModel::setAutoplayNext,
                                    onToggleSubtitles = profileViewModel::setPreferSubtitles,
                                    onToggleHighQuality = profileViewModel::setHighQualityPlayback,
                                    onToggleWifiDownloads = profileViewModel::setWifiOnlyDownloads,
                                    onToggleNotifications = profileViewModel::setNotificationsEnabled,
                                    onClearHistory = profileViewModel::clearHistory,
                                    onTogglePersonalization = profileViewModel::setPersonalizationEnabled,
                                    onTogglePreferredGenre = profileViewModel::togglePreferredGenre,
                                    onTogglePreferredLanguage = profileViewModel::togglePreferredLanguage,
                                    onSelectAudioLanguage = profileViewModel::setPreferredAudioLanguage,
                                    onSelectSubtitleLanguage = profileViewModel::setPreferredSubtitleLanguage,
                                    onSelectDefaultPlaybackSpeed = profileViewModel::setDefaultPlaybackSpeed,
                                    onClearRecentSearches = profileViewModel::clearRecentSearches,
                                    onResetTastePreferences = profileViewModel::resetTastePreferences,
                                    onResetAllPersonalization = profileViewModel::resetAllPersonalization,
                                )

                                TvProfileSubScreen.PRIVACY_POLICY -> TvPrivacyPolicyScreen(
                                    onBack = returnFromSubScreen,
                                )

                                TvProfileSubScreen.TERMS_CONDITIONS -> TvTermsConditionsScreen(
                                    onBack = returnFromSubScreen,
                                )
                            }
                        }

                        is TvRoute.Detail -> {
                            val item = remember(allItems, route.contentId) {
                                appContainer.contentRepository.findById(route.contentId)
                            }
                            val episodes = remember(allItems, item) {
                                if (item == null) emptyList()
                                else {
                                    val sid = item.seriesId ?: item.contentId
                                    allItems.filter {
                                        (it.contentType == ContentType.EPISODE && it.seriesId == sid) ||
                                            (it.contentId != item.contentId && it.seriesId != null && it.seriesId == item.seriesId)
                                    }.sortedWith(compareBy({ it.seasonNumber ?: 1 }, { it.episodeNumber ?: 1 }))
                                }
                            }
                            val similar = remember(allItems, item) {
                                if (item == null) emptyList()
                                else SmartDiscoveryEngine.computeSimilar(item, allItems, limit = 10)
                            }
                            TvContentDetailScreen(
                                item = item,
                                episodes = episodes,
                                similarItems = similar,
                                watchHistoryMap = watchHistoryMap,
                                isSaved = item != null && myListIds.contains(item.contentId),
                                isReminded = item != null && homeUiState.reminderIds.contains(item.contentId),
                                onBack = {
                                    if (navState.navigateBack()) {
                                        syncRoute(navState.currentRoute, restored = true)
                                    }
                                },
                                onWatch = { target, isTrailer, startFromBeginning ->
                                    syncRoute(navState.openPlayer(target.contentId, isTrailer, startFromBeginning))
                                },
                                onToggleMyList = { homeViewModel.toggleMyList(it) },
                                onToggleReminder = { homeViewModel.toggleReminder(it) },
                                onOpenSimilar = { sim -> syncRoute(navState.openDetail(sim.contentId)) },
                                onDownload = startDownloadFlow,
                            )
                        }

                        is TvRoute.Player -> Unit
                    }
                }
            }
        }
    }
}
