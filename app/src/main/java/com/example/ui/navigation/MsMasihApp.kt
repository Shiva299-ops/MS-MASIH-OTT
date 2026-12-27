package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import com.example.di.AppContainer
import com.example.domain.model.ContentCategory
import com.example.ui.components.MsMasihWordmark
import com.example.ui.screens.CategoryBrowseScreen
import com.example.ui.screens.ContentDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SetupStatusScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.viewmodel.CatalogViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.MyListViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

object OttRoutes {
    const val HOME = "home"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val MUSIC = "music"
    const val MY_LIST = "my_list"
    const val SEARCH = "search"
    const val PROFILE = "profile"
    const val STORIES_HUB = "stories_hub"
    const val SETUP_STATUS = "setup_status"
    const val DETAIL = "detail/{contentId}"
    const val PLAYER = "player/{contentId}/{isTrailer}"

    fun detail(contentId: String) = "detail/$contentId"
    fun player(contentId: String, isTrailer: Boolean = false) = "player/$contentId/$isTrailer"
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
    BottomNavTab(OttRoutes.MOVIES, R.string.nav_movies, Icons.Rounded.Movie, Icons.Outlined.Movie, "nav_movies"),
    BottomNavTab(OttRoutes.SERIES, R.string.nav_series, Icons.Rounded.LiveTv, Icons.Outlined.LiveTv, "nav_series"),
    BottomNavTab(OttRoutes.MUSIC, R.string.nav_music, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_music"),
    BottomNavTab(OttRoutes.MY_LIST, R.string.nav_my_list, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_my_list"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MsMasihApp(appContainer: AppContainer) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: OttRoutes.HOME

    val showChrome = !currentRoute.startsWith("player/") && !currentRoute.startsWith("detail/")
    val isPrimaryTab = PrimaryTabs.any { it.route == currentRoute }

    val homeViewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer { HomeViewModel(appContainer.contentRepository, appContainer.userDataRepository) }
        },
    )
    val catalogViewModel: CatalogViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CatalogViewModel(appContainer.contentRepository, appContainer.userDataRepository) }
        },
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SearchViewModel(appContainer.contentRepository, appContainer.userDataRepository) }
        },
    )
    val myListViewModel: MyListViewModel = viewModel(
        factory = viewModelFactory {
            initializer { MyListViewModel(appContainer.userDataRepository) }
        },
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    appContainer.contentRepository,
                    appContainer.userDataRepository,
                    appContainer.preferences,
                )
            }
        },
    )

    val navigateToCategory: (ContentCategory) -> Unit = { category ->
        when (category) {
            ContentCategory.CHRISTIAN_MOVIES -> navController.navigate(OttRoutes.MOVIES) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            ContentCategory.AI_BIBLE_SERIES -> navController.navigate(OttRoutes.SERIES) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            ContentCategory.MASIH_MUSIC -> navController.navigate(OttRoutes.MUSIC) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            ContentCategory.ANIMATED_STORIES -> navController.navigate(OttRoutes.STORIES_HUB)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showChrome) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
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
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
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

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (showChrome) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                            navigationIcon = {
                                if (!isPrimaryTab) {
                                    IconButton(onClick = { navController.popBackStack() }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_back),
                                        )
                                    }
                                }
                            },
                            title = {
                                when (currentRoute) {
                                    OttRoutes.SEARCH -> Text("Search", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.PROFILE -> Text("Profile", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.STORIES_HUB -> Text("3D Animated Stories", style = MaterialTheme.typography.titleLarge)
                                    OttRoutes.SETUP_STATUS -> Text("Setup Status", style = MaterialTheme.typography.titleLarge)
                                    else -> MsMasihWordmark()
                                }
                            },
                            actions = {
                                if (currentRoute != OttRoutes.SEARCH) {
                                    IconButton(
                                        onClick = { navController.navigate(OttRoutes.SEARCH) },
                                        modifier = Modifier.testTag("topbar_search_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = stringResource(R.string.cd_search),
                                            tint = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }
                                }
                                if (currentRoute != OttRoutes.PROFILE) {
                                    IconButton(
                                        onClick = { navController.navigate(OttRoutes.PROFILE) },
                                        modifier = Modifier.testTag("topbar_profile_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = stringResource(R.string.cd_profile),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            },
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && showChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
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
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                        )
                                    },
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
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = OttRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(OttRoutes.HOME) {
                        val state by homeViewModel.uiState.collectAsStateWithLifecycle()
                        HomeScreen(
                            uiState = state,
                            onWatchNow = { featured ->
                                if (featured != null && featured.hasValidStream) {
                                    navController.navigate(OttRoutes.player(featured.contentId, false))
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Connect Firebase and publish a valid video URL to start streaming.")
                                    }
                                    navController.navigate(OttRoutes.SETUP_STATUS)
                                }
                            },
                            onMoreInfo = { featured ->
                                if (featured != null) {
                                    navController.navigate(OttRoutes.detail(featured.contentId))
                                } else {
                                    navController.navigate(OttRoutes.SETUP_STATUS)
                                }
                            },
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onResumeItem = { id -> navController.navigate(OttRoutes.player(id, false)) },
                            onToggleMyList = { homeViewModel.toggleMyList(it) },
                            onNavigateCategory = navigateToCategory,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetryBackend = { homeViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.MOVIES) {
                        val state by remember { catalogViewModel.observeCategory(ContentCategory.CHRISTIAN_MOVIES) }
                            .collectAsStateWithLifecycle()
                        CategoryBrowseScreen(
                            category = ContentCategory.CHRISTIAN_MOVIES,
                            state = state,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onPlayItem = { item -> navController.navigate(OttRoutes.player(item.contentId, false)) },
                            onToggleMyList = { catalogViewModel.toggleMyList(it) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = { catalogViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.SERIES) {
                        val state by remember { catalogViewModel.observeCategory(ContentCategory.AI_BIBLE_SERIES) }
                            .collectAsStateWithLifecycle()
                        CategoryBrowseScreen(
                            category = ContentCategory.AI_BIBLE_SERIES,
                            state = state,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onPlayItem = { item -> navController.navigate(OttRoutes.player(item.contentId, false)) },
                            onToggleMyList = { catalogViewModel.toggleMyList(it) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = { catalogViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.MUSIC) {
                        val state by remember { catalogViewModel.observeCategory(ContentCategory.MASIH_MUSIC) }
                            .collectAsStateWithLifecycle()
                        CategoryBrowseScreen(
                            category = ContentCategory.MASIH_MUSIC,
                            state = state,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onPlayItem = { item -> navController.navigate(OttRoutes.player(item.contentId, false)) },
                            onToggleMyList = { catalogViewModel.toggleMyList(it) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = { catalogViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.STORIES_HUB) {
                        val state by remember { catalogViewModel.observeCategory(ContentCategory.ANIMATED_STORIES) }
                            .collectAsStateWithLifecycle()
                        CategoryBrowseScreen(
                            category = ContentCategory.ANIMATED_STORIES,
                            state = state,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onPlayItem = { item -> navController.navigate(OttRoutes.player(item.contentId, false)) },
                            onToggleMyList = { catalogViewModel.toggleMyList(it) },
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                            onRetry = { catalogViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.MY_LIST) {
                        val savedItems by myListViewModel.savedItems.collectAsStateWithLifecycle()
                        MyListScreen(
                            items = savedItems,
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                            onRemoveItem = { myListViewModel.removeItem(it) },
                            onClearAll = { myListViewModel.clearAll() },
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
                            onRetry = { catalogViewModel.refresh() },
                        )
                    }

                    composable(OttRoutes.PROFILE) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        ProfileScreen(
                            state = state,
                            onResumeItem = { id -> navController.navigate(OttRoutes.player(id, false)) },
                            onToggleAutoplay = profileViewModel::setAutoplayNext,
                            onToggleWifiHint = profileViewModel::setWifiOnlyHint,
                            onToggleSubtitles = profileViewModel::setPreferSubtitles,
                            onToggleHighQuality = profileViewModel::setHighQualityPlayback,
                            onClearHistory = profileViewModel::clearHistory,
                            onOpenSetupStatus = { navController.navigate(OttRoutes.SETUP_STATUS) },
                        )
                    }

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
                        val myListIds by appContainer.userDataRepository.myListIds.collectAsStateWithLifecycle(emptySet())
                        val item = remember(allItems, contentId) { appContainer.contentRepository.findById(contentId) }
                        val episodes = remember(allItems, item) {
                            val seriesKey = item?.seriesId ?: item?.contentId.orEmpty()
                            if (seriesKey.isBlank()) emptyList() else appContainer.contentRepository.episodesForSeries(seriesKey)
                        }
                        val similar = remember(allItems, item) {
                            if (item == null) {
                                emptyList()
                            } else {
                                allItems.filter { it.category == item.category && it.contentId != item.contentId }.take(10)
                            }
                        }
                        ContentDetailScreen(
                            item = item,
                            episodes = episodes,
                            similarItems = similar,
                            isSaved = myListIds.contains(contentId),
                            myListIds = myListIds,
                            onBack = { navController.popBackStack() },
                            onWatch = { target, isTrailer ->
                                navController.navigate(OttRoutes.player(target.contentId, isTrailer))
                            },
                            onToggleSave = { target ->
                                scope.launch { appContainer.userDataRepository.toggleMyList(target) }
                            },
                            onOpenItem = { id -> navController.navigate(OttRoutes.detail(id)) },
                        )
                    }

                    composable(
                        route = OttRoutes.PLAYER,
                        arguments = listOf(
                            navArgument("contentId") { type = NavType.StringType },
                            navArgument("isTrailer") { type = NavType.BoolType },
                        ),
                    ) { entry ->
                        val contentId = entry.arguments?.getString("contentId").orEmpty()
                        val isTrailer = entry.arguments?.getBoolean("isTrailer") ?: false
                        val item = remember(contentId) { appContainer.contentRepository.findById(contentId) }
                        var resumeMs by remember(contentId) { mutableLongStateOf(0L) }
                        LaunchedEffect(contentId) {
                            resumeMs = appContainer.userDataRepository.getSavedPositionMs(contentId)
                        }
                        val nextEp = remember(item) {
                            val sId = item?.seriesId ?: return@remember null
                            val eps = appContainer.contentRepository.episodesForSeries(sId)
                            val idx = eps.indexOfFirst { it.contentId == item.contentId }
                            if (idx >= 0 && idx + 1 < eps.size) eps[idx + 1] else null
                        }
                        VideoPlayerScreen(
                            item = item,
                            isTrailer = isTrailer,
                            initialPositionMs = resumeMs,
                            nextEpisode = nextEp,
                            onSaveProgress = { pos, dur ->
                                if (item != null) {
                                    scope.launch {
                                        appContainer.userDataRepository.saveWatchProgress(item, pos, dur)
                                    }
                                }
                            },
                            onPlayNext = { next ->
                                navController.navigate(OttRoutes.player(next.contentId, false)) {
                                    popUpTo(OttRoutes.PLAYER) { inclusive = true }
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
