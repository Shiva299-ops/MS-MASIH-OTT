package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.WifiOff
import androidx.core.content.ContextCompat
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.UserSettings
import com.example.di.AppContainer
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.domain.model.CatalogItem
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.NotificationNavigationTarget
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastSessionHandoffPolicy
import com.example.domain.model.SmartDiscoveryEngine
import com.example.ui.components.CastDevicePickerSheet
import com.example.ui.components.CastMiniControllerBar
import com.example.ui.components.HeaderNotificationBell
import com.example.ui.components.MsOfficialHeaderLogo
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.theme.WarningAmber
import com.example.ui.screens.AccountActivationScreen
import com.example.ui.screens.ContentDetailScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ContactSupportScreen
import com.example.ui.screens.HelpFaqScreen
import com.example.ui.screens.HelpSupportCenterScreen
import com.example.ui.screens.HelpTopicDetailScreen
import com.example.ui.screens.HelpTopicsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.NewHotScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SetupStatusScreen
import com.example.ui.screens.SubscriptionStatusScreen
import com.example.ui.screens.TermsConditionsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchHistoryScreen
import com.example.ui.viewmodel.DownloadsViewModel
import com.example.data.notifications.MsMasihNotificationManager
import com.example.ui.screens.ManageDevicesScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.TvActivationPreviewScreen
import com.example.ui.tv.LocalTvEnvironment
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.NotificationViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.MyListViewModel
import com.example.ui.viewmodel.NewHotViewModel
import com.example.ui.viewmodel.ProfileViewModel
import androidx.compose.material3.SnackbarResult
import androidx.media3.common.util.UnstableApi
import com.example.domain.model.DownloadQualityOption
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.ui.components.DownloadQualityPickerSheet
import com.example.ui.components.PlaybackReportsScreen
import com.example.ui.components.ReportPlaybackProblemSheet
import com.example.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

data class PendingNotificationTap(
    val notificationId: String?,
    val contentId: String?,
    val isKidsEligible: Boolean,
    val openCenter: Boolean,
    val openDownloads: Boolean = false,
    val notificationType: com.example.domain.model.NotificationType? = null,
    val resumePlayback: Boolean = false,
)

object OttRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val NEW_HOT = "new_hot"
    const val DOWNLOADS = "downloads"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val NOTIFICATION_SETTINGS = "notification_settings"
    const val WATCH_HISTORY = "watch_history"
    const val MY_LIST = "my_list"
    const val SUBSCRIPTION = "subscription"
    const val ACTIVATION = "activation"
    const val TV_ACTIVATION = "tv_activation"
    const val MANAGE_DEVICES = "manage_devices"
    const val HELP = "help"
    const val HELP_FAQ = "help_faq?category={category}"
    const val HELP_TOPICS = "help_topics"
    const val HELP_TOPIC_DETAIL = "help_topic/{topicId}"
    const val CONTACT_SUPPORT = "contact_support"
    const val PLAYBACK_REPORTS = "playback_reports"
    const val PRIVACY = "privacy"
    const val TERMS = "terms"
    const val SETUP_STATUS = "setup_status"
    const val DETAIL = "detail/{contentId}"
    const val PLAYER = "player/{contentId}/{isTrailer}?startFromBeginning={startFromBeginning}"

    fun helpFaq(category: FaqCategory? = null) =
        if (category == null) "help_faq" else "help_faq?category=${category.id}"
    fun helpTopicDetail(topicId: String) = "help_topic/$topicId"
    fun detail(contentId: String) = "detail/$contentId"
    fun player(contentId: String, isTrailer: Boolean = false, startFromBeginning: Boolean = false) =
        "player/$contentId/$isTrailer?startFromBeginning=$startFromBeginning"
}

/**
 * Routes that redirect to Downloads when the device is offline.
 * Smart Offline Mode redirects the primary online browsing tabs (Home, Search, New & Hot)
 * and TV pairing (TV Activation) to Downloads while keeping all local Room/DataStore and
 * bundled screens (Profile, Watch History, My List, Notifications, Notification Settings,
 * Subscription Info, Account & Sign In, Manage Devices, Privacy Policy, Terms & Conditions,
 * Setup Status, Help/Support, Playback Reports, Downloads, and offline-capable Detail/Player)
 * accessible without a network connection.
 */
internal val MOBILE_ONLINE_ONLY_ROUTES: Set<String> = setOf(
    OttRoutes.HOME,
    OttRoutes.SEARCH,
    OttRoutes.NEW_HOT,
    OttRoutes.TV_ACTIVATION,
)

internal fun shouldRedirectToDownloadsWhenOffline(
    isOffline: Boolean,
    currentRoute: String,
): Boolean = isOffline && currentRoute in MOBILE_ONLINE_ONLY_ROUTES

internal fun resolveLogoutFeedbackMessage(
    pendingLogoutFeedback: Boolean,
    authState: com.example.ui.viewmodel.AuthUiState,
): String? {
    if (!pendingLogoutFeedback || authState.isLoading) return null
    return authState.errorMessage ?: authState.statusMessage
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val PrimaryTabs = listOf(
    BottomNavTab(OttRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(OttRoutes.SEARCH, R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
    BottomNavTab(OttRoutes.NEW_HOT, R.string.nav_new_hot, Icons.Rounded.LocalFireDepartment, Icons.Outlined.LocalFireDepartment, "nav_new_hot"),
    BottomNavTab(OttRoutes.DOWNLOADS, R.string.nav_downloads, Icons.Rounded.DownloadForOffline, Icons.Outlined.DownloadForOffline, "nav_downloads"),
    BottomNavTab(OttRoutes.PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
)

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MsMasihApp(
    appContainer: AppContainer,
    pendingNotificationTap: PendingNotificationTap? = null,
    onNotificationTapHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: OttRoutes.HOME

    val networkSnapshot by appContainer.connectivityMonitor.snapshot.collectAsStateWithLifecycle()
    val isOffline = networkSnapshot.isOffline
    val tvEnv = LocalTvEnvironment.current
    val castState by appContainer.castController.state.collectAsStateWithLifecycle()
    val castDevices by appContainer.castController.devices.collectAsStateWithLifecycle()
    val castPlayback by appContainer.castController.playbackState.collectAsStateWithLifecycle()
    var showGlobalCastPicker by remember { mutableStateOf(false) }
    val tvActivationState by appContainer.tvActivationGateway.state.collectAsStateWithLifecycle()
    val tvPairingInputState by appContainer.tvActivationGateway.pairingInputState.collectAsStateWithLifecycle()
    val deviceSnapshot by appContainer.deviceSessionRepository.snapshot.collectAsStateWithLifecycle()
    val revocationNotice by appContainer.sessionLifecycleCoordinator.revocationNotice.collectAsStateWithLifecycle()

    LaunchedEffect(revocationNotice) {
        val message = revocationNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        appContainer.sessionLifecycleCoordinator.consumeRevocationNotice()
    }

    // Track OFFLINE -> ONLINE transitions to refresh catalog, re-verify files, and show "Back Online" notice
    var previouslyOffline by remember { mutableStateOf(isOffline) }
    LaunchedEffect(isOffline) {
        if (previouslyOffline && !isOffline) {
            appContainer.contentRepository.refresh()
            appContainer.downloadRepository.verifyCompletedDownloads()
            val action = snackbarHostState.showSnackbar(
                message = context.getString(R.string.offline_back_online_title) + " · " +
                    context.getString(R.string.offline_back_online_message),
                actionLabel = context.getString(R.string.nav_home),
            )
            if (action == SnackbarResult.ActionPerformed && currentRoute != OttRoutes.HOME) {
                navController.navigate(OttRoutes.HOME) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
        previouslyOffline = isOffline
    }

    // Automatically switch to Downloads when offline; preserve local screens and active offline Player
    LaunchedEffect(isOffline, currentRoute) {
        if (shouldRedirectToDownloadsWhenOffline(isOffline, currentRoute)) {
            navController.navigate(OttRoutes.DOWNLOADS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    val isPrimaryTabRoute = PrimaryTabs.any { it.route == currentRoute }
    val showBottomBar = !isOffline && isPrimaryTabRoute
    val showTopBar = currentRoute != OttRoutes.HOME &&
        !currentRoute.startsWith("player/") &&
        !currentRoute.startsWith("detail/")
    val isPrimaryTab = if (isOffline) currentRoute == OttRoutes.DOWNLOADS else isPrimaryTabRoute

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
    val myListViewModel: MyListViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MyListViewModel(
                    userDataRepository = appContainer.userDataRepository,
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
    val profileViewModel: ProfileViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    contentRepository = appContainer.contentRepository,
                    userDataRepository = appContainer.userDataRepository,
                    notificationRepository = appContainer.notificationRepository,
                    preferences = appContainer.preferences,
                    onWifiOnlyChanged = { enabled -> appContainer.downloadRepository.updateWifiRequirement(enabled) },
                    authUserFlow = appContainer.authRepository.currentUser,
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
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val downloadsUiState by downloadsViewModel.uiState.collectAsStateWithLifecycle()
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val notificationUiState by notificationViewModel.uiState.collectAsStateWithLifecycle()
    val playbackReports by appContainer.playbackReportRepository.reports.collectAsStateWithLifecycle(emptyList())
    val playbackReportCount by appContainer.playbackReportRepository.reportCount.collectAsStateWithLifecycle(0)
    val supportMessages by appContainer.supportRepository.messages.collectAsStateWithLifecycle(emptyList())
    val supportMessageCount by appContainer.supportRepository.messageCount.collectAsStateWithLifecycle(0)
    var showHelpReportSheet by remember { mutableStateOf(false) }

    var hasNotifPermission by remember { mutableStateOf(MsMasihNotificationManager.hasNotificationPermission(context)) }
    val centerPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        hasNotifPermission = MsMasihNotificationManager.hasNotificationPermission(context)
    }
    LaunchedEffect(currentRoute) {
        hasNotifPermission = MsMasihNotificationManager.hasNotificationPermission(context)
    }
    val shellCatalogItems by appContainer.contentRepository.items.collectAsStateWithLifecycle()
    LaunchedEffect(pendingNotificationTap) {
        val tap = pendingNotificationTap ?: return@LaunchedEffect
        if (tap.openDownloads) {
            navController.navigate(OttRoutes.DOWNLOADS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        } else {
            tap.notificationId?.let { notificationViewModel.markAsRead(it) }
            val availableIds = shellCatalogItems.map { it.contentId }.toSet()
            val resumableIds = homeUiState.continueWatching.map { it.contentId }.toSet()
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
                    navController.navigate(OttRoutes.player(target.contentId, isTrailer = false)) {
                        launchSingleTop = true
                    }
                }
                is NotificationNavigationTarget.OpenContentDetail -> {
                    navController.navigate(OttRoutes.detail(target.contentId)) {
                        launchSingleTop = true
                    }
                }
                is NotificationNavigationTarget.UnavailableContent -> {
                    snackbarHostState.showSnackbar(target.message)
                    if (!isOffline) {
                        navController.navigate(OttRoutes.NOTIFICATIONS) {
                            launchSingleTop = true
                        }
                    }
                }
                NotificationNavigationTarget.StayInInbox -> {
                    if (!isOffline) {
                        navController.navigate(OttRoutes.NOTIFICATIONS) {
                            launchSingleTop = true
                        }
                    }
                }
            }
        }
        onNotificationTapHandled()
    }

    var pendingLogoutFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(profileUiState.feedbackMessage) {
        val message = profileUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        profileViewModel.clearFeedback()
    }

    LaunchedEffect(
        pendingLogoutFeedback,
        authUiState.isLoading,
        authUiState.statusMessage,
        authUiState.errorMessage,
    ) {
        val message = resolveLogoutFeedbackMessage(pendingLogoutFeedback, authUiState)
            ?: return@LaunchedEffect
        pendingLogoutFeedback = false
        snackbarHostState.showSnackbar(message)
        authViewModel.clearMessages()
    }
    LaunchedEffect(downloadsUiState.feedbackMessage) {
        val message = downloadsUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        downloadsViewModel.clearFeedback()
    }
    LaunchedEffect(homeUiState.feedbackMessage) {
        val message = homeUiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        homeViewModel.clearFeedback()
    }

    var pendingReminderTarget by remember { mutableStateOf<CatalogItem?>(null) }
    val reminderPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        val pending = pendingReminderTarget
        pendingReminderTarget = null
        if (pending != null) {
            homeViewModel.toggleReminder(pending)
        }
    }
    val triggerReminderToggle: (CatalogItem) -> Unit = { target ->
        val alreadySet = homeUiState.reminderIds.contains(target.contentId)
        val hasFutureDate = (target.expectedReleaseDateMillis ?: 0L) > System.currentTimeMillis()
        val needsNotificationPermission = !alreadySet && hasFutureDate &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission) {
            pendingReminderTarget = target
            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            homeViewModel.toggleReminder(target)
        }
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
        if (target.isLocalPreview && !target.hasValidStream) {
            scope.launch {
                snackbarHostState.showSnackbar("LOCAL PREVIEW title: live downloads activate once authorized HTTPS/HLS/DASH URLs are connected via Firebase.")
            }
        } else if (!target.hasValidStream) {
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
                    val fetched = appContainer.downloadRepository.fetchQualityOptions(target.playableUrl)
                    qualityPickerOptions = fetched
                    qualityPickerLoading = false
                }
            }
        }
    }

    qualityPickerTarget?.let { pickerItem ->
        DownloadQualityPickerSheet(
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

    if (showHelpReportSheet) {
        ReportPlaybackProblemSheet(
            diagnostics = remember {
                PlaybackDiagnosticsSnapshot(
                    contentId = "general_playback",
                    contentTitle = "General Playback Issue",
                    playbackSessionId = "HELP-${java.util.UUID.randomUUID().toString().take(8).uppercase()}",
                    playerState = "Reported from Help & Support",
                    appVersion = com.example.BuildConfig.VERSION_NAME,
                    androidOsVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                )
            },
            onSubmit = { category, description, onDone ->
                scope.launch {
                    val result = appContainer.playbackReportRepository.submitManualReport(
                        diagnostics = PlaybackDiagnosticsSnapshot(
                            contentId = "general_playback",
                            contentTitle = "General Playback Issue",
                            playbackSessionId = "HELP-${java.util.UUID.randomUUID().toString().take(8).uppercase()}",
                            playerState = "Reported from Help & Support",
                            appVersion = com.example.BuildConfig.VERSION_NAME,
                            androidOsVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        ),
                        category = category,
                        description = description,
                    )
                    onDone(result)
                }
            },
            onDismiss = { showHelpReportSheet = false },
        )
    }

    if (showGlobalCastPicker && !tvEnv.isTelevision) {
        CastDevicePickerSheet(
            castState = castState,
            devices = castDevices,
            playbackState = castPlayback,
            onSelectDevice = { device ->
                val result = appContainer.castController.connectDevice(device.id, pendingPayload = null)
                if (result.isFailure) {
                    val safeMsg = CastSessionHandoffPolicy.sanitizeErrorMessage(result.exceptionOrNull()?.message)
                    scope.launch { snackbarHostState.showSnackbar(safeMsg) }
                }
                showGlobalCastPicker = false
            },
            onDisconnect = { appContainer.castController.disconnect() },
            onRefresh = { appContainer.castController.refreshDevices() },
            onDismiss = { showGlobalCastPicker = false },
        )
    }

    val isOnPlayerRoute = currentRoute.startsWith("player/")
    val showTopBarCastButton = CastSessionHandoffPolicy.shouldShowTopBarCastButton(
        castSdkIntegrated = appContainer.castController.isCastSdkIntegrated,
        castState = castState,
        isTelevision = tvEnv.isTelevision,
        isOffline = isOffline,
    )
    val showCastMiniController = CastSessionHandoffPolicy.shouldShowMiniController(
        castPlayback = castPlayback,
        isTelevision = tvEnv.isTelevision,
        isOnPlayerRoute = isOnPlayerRoute,
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                horizontal = tvEnv.overscanHorizontalPadding,
                vertical = tvEnv.overscanVerticalPadding,
            ),
    ) {
        val useRail = maxWidth >= 600.dp || tvEnv.isTelevision

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showBottomBar) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    PrimaryTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.04f)
                                .testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (showTopBar) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                            navigationIcon = {
                                if (!isPrimaryTab) {
                                    IconButton(onClick = { navController.popBackStack() }) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                                    }
                                }
                            },
                            title = {
                                when (currentRoute) {
                                    OttRoutes.SEARCH -> Text("Search", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.NEW_HOT -> Text("New & Hot", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.DOWNLOADS -> if (isOffline) MsOfficialHeaderLogo() else Text("Downloads", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.PROFILE -> Text("Profile", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.NOTIFICATIONS -> Text(stringResource(R.string.notif_center_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.NOTIFICATION_SETTINGS -> Text(stringResource(R.string.notif_settings_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.MY_LIST -> Text("My List", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.WATCH_HISTORY -> Text("Watch History", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.SUBSCRIPTION -> Text("Membership", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.ACTIVATION -> Text("Account & Activation", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.TV_ACTIVATION -> Text(stringResource(R.string.tv_activation_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.MANAGE_DEVICES -> Text(stringResource(R.string.tv_manage_devices_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.HELP -> Text(stringResource(R.string.help_support_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.HELP_FAQ -> Text(stringResource(R.string.help_faq_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.HELP_TOPICS -> Text(stringResource(R.string.help_topics_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.HELP_TOPIC_DETAIL -> Text("Help Guide", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.CONTACT_SUPPORT -> Text(stringResource(R.string.help_contact_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.PLAYBACK_REPORTS -> Text(stringResource(R.string.report_history_title), style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.PRIVACY -> Text("Privacy Policy", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.TERMS -> Text("Terms & Conditions", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.SETUP_STATUS -> Text("Setup Status", style = MaterialTheme.typography.titleLarge)
                                    else -> MsOfficialHeaderLogo()
                                }
                            },
                            actions = {
                                if (currentRoute == OttRoutes.DOWNLOADS && isOffline) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = WarningAmber.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.65f)),
                                        modifier = Modifier.padding(end = 4.dp).testTag("topbar_offline_pill"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(13.dp))
                                            Text(
                                                text = "OFFLINE",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = WarningAmber,
                                            )
                                        }
                                    }
                                    ProfileAvatarBadge(
                                        avatarUri = profileUiState.activeProfile.avatarUri,
                                        name = profileUiState.activeProfile.name,
                                        size = 30.dp,
                                        shape = RoundedCornerShape(10.dp),
                                        borderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.padding(end = 10.dp).testTag("offline_profile_avatar_badge"),
                                    )
                                } else if (isPrimaryTab) {
                                    if (showTopBarCastButton) {
                                        IconButton(
                                            onClick = {
                                                appContainer.castController.refreshDevices()
                                                showGlobalCastPicker = true
                                            },
                                            modifier = Modifier.testTag("topbar_cast_button"),
                                        ) {
                                            Icon(
                                                imageVector = if (castState is CastAvailabilityState.Connected) {
                                                    Icons.Rounded.CastConnected
                                                } else {
                                                    Icons.Rounded.Cast
                                                },
                                                contentDescription = stringResource(R.string.cd_cast),
                                                tint = when (castState) {
                                                    is CastAvailabilityState.Connected -> MaterialTheme.colorScheme.primary
                                                    is CastAvailabilityState.Connecting -> WarningAmber
                                                    else -> MaterialTheme.colorScheme.onBackground
                                                },
                                            )
                                        }
                                    }
                                    HeaderNotificationBell(
                                        unreadCount = notificationUiState.unreadCount,
                                        onClick = {
                                            navController.navigate(OttRoutes.NOTIFICATIONS) {
                                                launchSingleTop = true
                                            }
                                        },
                                    )
                                }
                            },
                        )
                    }
                },
                bottomBar = {
                    val showNavBar = !useRail && showBottomBar
                    if (showNavBar || showCastMiniController) {
                        Column {
                            AnimatedVisibility(
                                visible = showCastMiniController,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                            ) {
                                CastMiniControllerBar(
                                    playbackState = castPlayback,
                                    onOpenRemote = {
                                        val targetId = castPlayback.contentId
                                        if (!targetId.isNullOrBlank()) {
                                            navController.navigate(OttRoutes.player(targetId, false)) {
                                                launchSingleTop = true
                                            }
                                        } else {
                                            appContainer.castController.refreshDevices()
                                            showGlobalCastPicker = true
                                        }
                                    },
                                    onTogglePlayPause = { appContainer.castController.togglePlayPause() },
                                    onDisconnect = { appContainer.castController.disconnect() },
                                    modifier = if (!showNavBar) Modifier.navigationBarsPadding() else Modifier,
                                )
                            }
                            if (showNavBar) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                                    PrimaryTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = stringResource(tab.labelRes)) },
                                            label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag(tab.testTag),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = OttRoutes.HOME,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                ) {
                    composable(OttRoutes.HOME) {
                        HomeScreen(
                            uiState = homeUiState,
                            onSelectCategoryFilter = homeViewModel::selectFilter,
                            onWatchNow = { featured ->
                                if (featured != null && (featured.hasValidStream || featured.isLocalPreview)) {
                                    navController.navigate(OttRoutes.player(featured.contentId, false))
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("Connect your existing Firebase project to stream published titles.") }
                                    navController.navigate(OttRoutes.SETUP_STATUS)
                                }
                            },
                            onToggleHeroMyList = { featured ->
                                if (featured != null) {
                                    homeViewModel.toggleMyList(featured)
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("Connect Firebase to save titles to My List.") }
                                }
                            },
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onResumeItem = { id -> navController.navigate(OttRoutes.player(id, false)) },
                            onToggleMyList = homeViewModel::toggleMyList,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetryBackend = homeViewModel::refresh,
                            onOpenWatchHistory = { navController.navigate(OttRoutes.WATCH_HISTORY) },
                            onRemoveContinueWatching = homeViewModel::removeFromContinueWatching,
                            onBrowseGenre = { genre ->
                                searchViewModel.applyBrowsePreset(genre = genre)
                                navController.navigate(OttRoutes.SEARCH) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onBrowseLanguage = { language ->
                                searchViewModel.applyBrowsePreset(language = language)
                                navController.navigate(OttRoutes.SEARCH) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onToggleReminder = triggerReminderToggle,
                        )
                    }

                    composable(OttRoutes.SEARCH) {
                        val state by searchViewModel.uiState.collectAsStateWithLifecycle()
                        SearchScreen(
                            state = state,
                            onQueryChange = searchViewModel::onQueryChange,
                            onSelectCategory = searchViewModel::selectCategory,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onToggleMyList = searchViewModel::toggleMyList,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = homeViewModel::refresh,
                            onSubmitSearch = { searchViewModel.submitSearch() },
                            onRemoveRecentSearch = searchViewModel::removeRecentSearch,
                            onClearRecentSearches = searchViewModel::clearRecentSearches,
                            onSelectMediaType = searchViewModel::selectMediaType,
                            onSelectLanguage = searchViewModel::selectLanguage,
                            onSelectGenre = searchViewModel::selectGenre,
                            onSelectReleaseYear = searchViewModel::selectReleaseYear,
                            onSelectContentRating = searchViewModel::selectContentRating,
                            onClearFilters = searchViewModel::clearAllFilters,
                            onLoadMore = searchViewModel::loadMore,
                        )
                    }

                    composable(OttRoutes.NEW_HOT) {
                        val state by newHotViewModel.uiState.collectAsStateWithLifecycle()
                        NewHotScreen(
                            state = state,
                            onSelectTab = newHotViewModel::selectTab,
                            onWatchNow = { item -> navController.navigate(OttRoutes.player(item.contentId, false)) },
                            onOpenInfo = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onToggleMyList = newHotViewModel::toggleMyList,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = newHotViewModel::refresh,
                            onToggleReminder = triggerReminderToggle,
                        )
                    }

                    composable(OttRoutes.DOWNLOADS) {
                        DownloadsScreen(
                            state = downloadsUiState,
                            onPlayDownload = { download ->
                                navController.navigate(OttRoutes.player(download.contentId, isTrailer = false, startFromBeginning = false))
                            },
                            onPause = downloadsViewModel::pause,
                            onResume = downloadsViewModel::resume,
                            onDelete = downloadsViewModel::delete,
                            onPauseAll = downloadsViewModel::pauseAll,
                            onResumeAll = downloadsViewModel::resumeAll,
                            onDeleteSeries = downloadsViewModel::deleteSeries,
                            onDeleteWatched = downloadsViewModel::deleteWatched,
                            onDeleteAll = downloadsViewModel::deleteAll,
                            onRefreshVerification = downloadsViewModel::refreshVerification,
                        )
                    }

                    composable(OttRoutes.PROFILE) {
                        ProfileSettingsScreen(
                            state = profileUiState,
                            downloadCount = downloadsUiState.library.allPlayableItems.size,
                            onUpdateActiveProfile = profileViewModel::updateActiveProfile,
                            onToggleAutoplay = profileViewModel::setAutoplayNext,
                            onToggleWifiDownloads = profileViewModel::setWifiOnlyDownloads,
                            onToggleSubtitles = profileViewModel::setPreferSubtitles,
                            onToggleHighQuality = profileViewModel::setHighQualityPlayback,
                            onToggleNotifications = profileViewModel::setNotificationsEnabled,
                            unreadNotificationCount = notificationUiState.unreadCount,
                            onOpenNotifications = { navController.navigate(OttRoutes.NOTIFICATIONS) },
                            onOpenNotificationSettings = { navController.navigate(OttRoutes.NOTIFICATION_SETTINGS) },
                            onOpenWatchHistory = { navController.navigate(OttRoutes.WATCH_HISTORY) },
                            onOpenMyList = { navController.navigate(OttRoutes.MY_LIST) },
                            onOpenDownloads = {
                                navController.navigate(OttRoutes.DOWNLOADS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSubscription = { navController.navigate(OttRoutes.SUBSCRIPTION) },
                            onOpenActivation = { navController.navigate(OttRoutes.ACTIVATION) },
                            onOpenManageDevices = { navController.navigate(OttRoutes.MANAGE_DEVICES) },
                            onOpenTvActivationPreview = { navController.navigate(OttRoutes.TV_ACTIVATION) },
                            onOpenHelpCenter = { navController.navigate(OttRoutes.HELP) },
                            playbackReportCount = playbackReportCount,
                            onOpenPlaybackReports = { navController.navigate(OttRoutes.PLAYBACK_REPORTS) },
                            onOpenPrivacyPolicy = { navController.navigate(OttRoutes.PRIVACY) },
                            onOpenTerms = { navController.navigate(OttRoutes.TERMS) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onClearHistory = { profileViewModel.clearHistory() },
                            onLogout = {
                                if (!authUiState.isLoading) {
                                    pendingLogoutFeedback = true
                                    authViewModel.signOut()
                                }
                            },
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
                    }

                    composable(OttRoutes.NOTIFICATIONS) {
                        val availableIds = remember(shellCatalogItems) {
                            shellCatalogItems.map { it.contentId }.toSet()
                        }
                        val resumableIds = remember(homeUiState.continueWatching) {
                            homeUiState.continueWatching.map { it.contentId }.toSet()
                        }
                        NotificationCenterScreen(
                            state = notificationUiState,
                            hasNotificationPermission = hasNotifPermission,
                            onBack = { navController.popBackStack() },
                            onRequestPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    centerPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    MsMasihNotificationManager.openSystemNotificationSettings(context)
                                }
                            },
                            onOpenChannelSettings = { MsMasihNotificationManager.openSystemNotificationSettings(context) },
                            onOpenSettings = { navController.navigate(OttRoutes.NOTIFICATION_SETTINGS) },
                            onNotificationClick = { notif ->
                                notificationViewModel.markAsRead(notif.notificationId)
                                when (val target = NotificationPolicy.resolveNavigationTarget(notif, availableIds, resumableIds)) {
                                    is NotificationNavigationTarget.ResumePlayback ->
                                        navController.navigate(OttRoutes.player(target.contentId, isTrailer = false))
                                    is NotificationNavigationTarget.OpenContentDetail ->
                                        navController.navigate(OttRoutes.detail(target.contentId))
                                    is NotificationNavigationTarget.UnavailableContent ->
                                        scope.launch { snackbarHostState.showSnackbar(target.message) }
                                    NotificationNavigationTarget.StayInInbox -> Unit
                                }
                            },
                            onMarkRead = notificationViewModel::markAsRead,
                            onMarkUnread = notificationViewModel::markAsUnread,
                            onMarkAllRead = notificationViewModel::markAllRead,
                            onDeleteNotification = notificationViewModel::deleteNotification,
                            onClearAll = notificationViewModel::clearAll,
                            onSelectReadFilter = notificationViewModel::selectReadFilter,
                            onSelectCategory = notificationViewModel::selectCategory,
                            onDismissError = notificationViewModel::clearError,
                            onOpenReminderContent = { contentId ->
                                if (contentId in availableIds) {
                                    navController.navigate(OttRoutes.detail(contentId))
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.notif_content_unavailable)) }
                                }
                            },
                            onCancelReminder = notificationViewModel::cancelComingSoonReminder,
                        )
                    }

                    composable(OttRoutes.NOTIFICATION_SETTINGS) {
                        NotificationSettingsScreen(
                            state = notificationUiState,
                            hasNotificationPermission = hasNotifPermission,
                            onBack = { navController.popBackStack() },
                            onRequestPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    centerPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    MsMasihNotificationManager.openSystemNotificationSettings(context)
                                }
                            },
                            onOpenChannelSettings = { MsMasihNotificationManager.openSystemNotificationSettings(context) },
                            onUpdatePreferences = notificationViewModel::updatePreferences,
                        )
                    }

                    composable(OttRoutes.WATCH_HISTORY) {
                        val syncSummary by appContainer.userDataRepository.syncSummary.collectAsStateWithLifecycle(
                            initialValue = com.example.domain.model.PlaybackSyncSummary(),
                        )
                        WatchHistoryScreen(
                            entries = profileUiState.watchHistory,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onResumeItem = { id -> navController.navigate(OttRoutes.player(id, false)) },
                            onWatchAgain = { id -> navController.navigate(OttRoutes.player(id, false, startFromBeginning = true)) },
                            onRemoveItem = profileViewModel::removeHistoryItem,
                            onClearAll = profileViewModel::clearHistory,
                            pendingSyncCount = syncSummary.pendingHistoryChanges,
                        )
                    }

                    composable(OttRoutes.MY_LIST) {
                        val savedItems by myListViewModel.savedItems.collectAsStateWithLifecycle()
                        val syncSummary by appContainer.userDataRepository.syncSummary.collectAsStateWithLifecycle(
                            initialValue = com.example.domain.model.PlaybackSyncSummary(),
                        )
                        val historyMap by appContainer.userDataRepository.watchHistoryMap.collectAsStateWithLifecycle(
                            initialValue = emptyMap(),
                        )
                        MyListScreen(
                            items = savedItems,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onRemoveItem = myListViewModel::removeItem,
                            onClearAll = myListViewModel::clearAll,
                            pendingSyncCount = syncSummary.pendingMyListChanges,
                            watchHistoryMap = historyMap,
                        )
                    }

                    composable(OttRoutes.SUBSCRIPTION) {
                        SubscriptionStatusScreen(onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) })
                    }

                    composable(OttRoutes.ACTIVATION) {
                        AccountActivationScreen(
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onOpenTvActivationPreview = { navController.navigate(OttRoutes.TV_ACTIVATION) },
                            authState = authUiState,
                            onSignInWithGoogle = { authViewModel.signInWithGoogle(context) },
                            onSignOut = { authViewModel.signOut() },
                        )
                    }

                    composable(OttRoutes.TV_ACTIVATION) {
                        TvActivationPreviewScreen(
                            activationState = tvActivationState,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onBack = { navController.popBackStack() },
                            isBackendConfigured = appContainer.tvActivationGateway.isBackendConfigured,
                            isSignedIn = authUiState.isSignedIn,
                            pairingInputState = tvPairingInputState,
                            onLookupCode = { code ->
                                scope.launch {
                                    appContainer.tvActivationGateway.lookupCode(code)
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "TV code verification unavailable.")
                                        }
                                }
                            },
                            onApproveCode = { code, label ->
                                scope.launch {
                                    appContainer.tvActivationGateway.approveCode(code, label)
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "TV pairing approval unavailable.")
                                        }
                                }
                            },
                            onResetPairing = { appContainer.tvActivationGateway.resetPairingInput() },
                        )
                    }

                    composable(OttRoutes.MANAGE_DEVICES) {
                        ManageDevicesScreen(
                            snapshot = deviceSnapshot,
                            onRefresh = {
                                scope.launch { appContainer.deviceSessionRepository.refreshSessions() }
                            },
                            onRenameDevice = { deviceId, newName ->
                                scope.launch {
                                    appContainer.deviceSessionRepository.renameDevice(deviceId, newName)
                                        .onSuccess {
                                            snackbarHostState.showSnackbar("Device renamed.")
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Unable to rename device.")
                                        }
                                }
                            },
                            onRemoveDevice = { deviceId ->
                                scope.launch {
                                    appContainer.deviceSessionRepository.removeDevice(deviceId)
                                        .onSuccess {
                                            snackbarHostState.showSnackbar("Device record removed.")
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Unable to remove device.")
                                        }
                                }
                            },
                            onSignOutDevice = { deviceId ->
                                scope.launch {
                                    appContainer.deviceSessionRepository.signOutDevice(deviceId)
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Unable to sign out device.")
                                        }
                                }
                            },
                            onSignOutOtherDevices = {
                                scope.launch {
                                    appContainer.deviceSessionRepository.signOutAllOtherDevices()
                                        .onSuccess { count ->
                                            snackbarHostState.showSnackbar("Signed out $count other device(s).")
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar(err.message ?: "Unable to sign out other devices.")
                                        }
                                }
                            },
                            onOpenTvActivationPreview = { navController.navigate(OttRoutes.TV_ACTIVATION) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                        )
                    }

                    composable(OttRoutes.HELP) {
                        HelpSupportCenterScreen(
                            playbackReportCount = playbackReportCount,
                            supportMessageCount = supportMessageCount,
                            onOpenFaq = { category -> navController.navigate(OttRoutes.helpFaq(category)) },
                            onOpenHelpTopics = { navController.navigate(OttRoutes.HELP_TOPICS) },
                            onOpenTopicDetail = { topicId -> navController.navigate(OttRoutes.helpTopicDetail(topicId)) },
                            onOpenContactSupport = { navController.navigate(OttRoutes.CONTACT_SUPPORT) },
                            onOpenReportProblem = { showHelpReportSheet = true },
                            onOpenPlaybackReports = { navController.navigate(OttRoutes.PLAYBACK_REPORTS) },
                        )
                    }
                    composable(
                        route = OttRoutes.HELP_FAQ,
                        arguments = listOf(
                            navArgument("category") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                        ),
                    ) { entry ->
                        val catId = entry.arguments?.getString("category")
                        val initialCategory = remember(catId) {
                            if (catId.isNullOrBlank()) null else FaqCategory.fromId(catId)
                        }
                        HelpFaqScreen(
                            initialCategory = initialCategory,
                            onOpenContactSupport = { navController.navigate(OttRoutes.CONTACT_SUPPORT) },
                        )
                    }
                    composable(OttRoutes.HELP_TOPICS) {
                        HelpTopicsScreen(
                            onOpenTopic = { topicId -> navController.navigate(OttRoutes.helpTopicDetail(topicId)) },
                        )
                    }
                    composable(
                        route = OttRoutes.HELP_TOPIC_DETAIL,
                        arguments = listOf(navArgument("topicId") { type = NavType.StringType }),
                    ) { entry ->
                        val topicId = entry.arguments?.getString("topicId").orEmpty()
                        HelpTopicDetailScreen(
                            topic = remember(topicId) { HelpSupportContent.findTopicById(topicId) },
                            onOpenReportProblem = { showHelpReportSheet = true },
                            onOpenContactSupport = { navController.navigate(OttRoutes.CONTACT_SUPPORT) },
                        )
                    }
                    composable(OttRoutes.CONTACT_SUPPORT) {
                        ContactSupportScreen(
                            messages = supportMessages,
                            onSubmitMessage = { subject, message, onDone ->
                                scope.launch {
                                    onDone(appContainer.supportRepository.submitMessage(subject, message))
                                }
                            },
                            onDeleteMessage = { messageId ->
                                scope.launch { appContainer.supportRepository.deleteMessage(messageId) }
                            },
                            onDeleteAll = {
                                scope.launch { appContainer.supportRepository.deleteAllMessages() }
                            },
                            onOpenReportProblem = { showHelpReportSheet = true },
                        )
                    }
                    composable(OttRoutes.PLAYBACK_REPORTS) {
                        PlaybackReportsScreen(
                            reports = playbackReports,
                            onDeleteReport = { reportId ->
                                scope.launch {
                                    appContainer.playbackReportRepository.deleteReport(reportId)
                                }
                            },
                            onDeleteAll = {
                                scope.launch {
                                    appContainer.playbackReportRepository.deleteAllReports()
                                }
                            },
                        )
                    }
                    composable(OttRoutes.PRIVACY) { PrivacyPolicyScreen() }
                    composable(OttRoutes.TERMS) { TermsConditionsScreen() }

                    composable(OttRoutes.SETUP_STATUS) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        SetupStatusScreen(
                            config = state.configStatus,
                            backendState = state.backendState,
                            onRetry = profileViewModel::refreshBackend,
                        )
                    }

                    composable(
                        route = OttRoutes.DETAIL,
                        arguments = listOf(navArgument("contentId") { type = NavType.StringType }),
                    ) { entry ->
                        val contentId = entry.arguments?.getString("contentId").orEmpty()
                        val allItems by appContainer.contentRepository.items.collectAsStateWithLifecycle()
                        val activeProfile by appContainer.userDataRepository.activeProfile.collectAsStateWithLifecycle(
                            com.example.domain.model.UserProfile(com.example.data.repository.UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true),
                        )
                        val myListIds by appContainer.userDataRepository.myListIds.collectAsStateWithLifecycle(emptySet())
                        val watchHistoryMap by appContainer.userDataRepository.watchHistoryMap.collectAsStateWithLifecycle(emptyMap())
                        val reminderIds by appContainer.discoveryRepository
                            .observeReminderIds(activeProfile.profileId)
                            .collectAsStateWithLifecycle(emptySet())
                        val item = remember(allItems, contentId) { appContainer.contentRepository.findById(contentId) }
                        val episodes = remember(allItems, item) {
                            val seriesKey = item?.seriesId ?: item?.contentId.orEmpty()
                            if (seriesKey.isBlank()) emptyList() else appContainer.contentRepository.episodesForSeries(seriesKey)
                        }
                        val similar = remember(allItems, item) {
                            if (item == null) emptyList() else SmartDiscoveryEngine.computeSimilar(item, allItems, limit = 10)
                        }
                        val downloadsMap = remember(downloadsUiState.downloads) {
                            downloadsUiState.downloads.associateBy { it.contentId }
                        }
                        ContentDetailScreen(
                            item = item,
                            episodes = episodes,
                            similarItems = similar,
                            isSaved = myListIds.contains(contentId),
                            myListIds = myListIds,
                            watchHistoryMap = watchHistoryMap,
                            downloadsMap = downloadsMap,
                            isReminded = reminderIds.contains(contentId),
                            onToggleReminder = triggerReminderToggle,
                            onBack = { navController.popBackStack() },
                            onWatch = { target, isTrailer -> navController.navigate(OttRoutes.player(target.contentId, isTrailer, startFromBeginning = false)) },
                            onWatchFromBeginning = { target -> navController.navigate(OttRoutes.player(target.contentId, isTrailer = false, startFromBeginning = true)) },
                            onToggleSave = { target ->
                                scope.launch { appContainer.userDataRepository.toggleMyList(target, activeProfile.profileId) }
                            },
                            onDownload = startDownloadFlow,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                        )
                    }

                    composable(
                        route = OttRoutes.PLAYER,
                        arguments = listOf(
                            navArgument("contentId") { type = NavType.StringType },
                            navArgument("isTrailer") { type = NavType.BoolType },
                            navArgument("startFromBeginning") {
                                type = NavType.BoolType
                                defaultValue = false
                            },
                        ),
                    ) { entry ->
                        val contentId = entry.arguments?.getString("contentId").orEmpty()
                        val isTrailer = entry.arguments?.getBoolean("isTrailer") ?: false
                        val startFromBeginning = entry.arguments?.getBoolean("startFromBeginning") ?: false
                        val allItems by appContainer.contentRepository.items.collectAsStateWithLifecycle()
                        val userSettings by appContainer.preferences.settings.collectAsStateWithLifecycle(UserSettings())
                        val activeProfile by appContainer.userDataRepository.activeProfile.collectAsStateWithLifecycle(
                            com.example.domain.model.UserProfile(com.example.data.repository.UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true),
                        )
                        var verifiedOfflineDownload by remember(contentId, activeProfile.profileId, isTrailer) {
                            mutableStateOf<DownloadItem?>(null)
                        }
                        LaunchedEffect(contentId, activeProfile.profileId, isTrailer) {
                            verifiedOfflineDownload = if (isTrailer) {
                                null
                            } else {
                                appContainer.downloadRepository.findVerifiedOfflineDownload(activeProfile.profileId, contentId)
                            }
                        }
                        val item = remember(allItems, contentId, verifiedOfflineDownload) {
                            appContainer.contentRepository.findById(contentId)
                                ?: verifiedOfflineDownload?.let { DownloadPolicy.toCatalogItem(it) }
                        }
                        var resumeMs by remember(contentId, activeProfile.profileId, isTrailer, startFromBeginning) { mutableLongStateOf(0L) }
                        var resumeLoaded by remember(contentId, activeProfile.profileId, isTrailer, startFromBeginning) { mutableStateOf(false) }
                        LaunchedEffect(contentId, activeProfile.profileId, isTrailer, startFromBeginning) {
                            resumeMs = if (isTrailer || startFromBeginning) {
                                0L
                            } else {
                                appContainer.userDataRepository.getSavedPositionMs(contentId, activeProfile.profileId)
                            }
                            resumeLoaded = true
                        }
                        val episodeNav = remember(allItems, item, isTrailer) {
                            PlayerPlaybackLogic.resolveEpisodeNavigation(allItems, item, isTrailer)
                        }
                        VideoPlayerScreen(
                            item = item,
                            isTrailer = isTrailer,
                            initialPositionMs = resumeMs,
                            resumeLoaded = resumeLoaded,
                            startFromBeginning = startFromBeginning,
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
                                navController.navigate(OttRoutes.player(prev.contentId, false, startFromBeginning = false)) {
                                    popUpTo(OttRoutes.PLAYER) { inclusive = true }
                                }
                            },
                            onPlayNext = { next ->
                                navController.navigate(OttRoutes.player(next.contentId, false, startFromBeginning = false)) {
                                    popUpTo(OttRoutes.PLAYER) { inclusive = true }
                                }
                            },
                            offlineDownload = verifiedOfflineDownload,
                            offlineMode = isOffline,
                            castState = castState,
                            castController = appContainer.castController,
                            onCastClick = {
                                appContainer.castController.refreshDevices()
                            },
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
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
