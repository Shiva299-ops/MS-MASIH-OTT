package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.UserSettings
import com.example.data.network.ConnectivityMonitor
import com.example.data.network.NetworkSnapshot
import com.example.data.remote.ContentRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.AuthUserSummary
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.DeviceStorageSummary
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.OfflineLibraryGroups
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.ProfileOperationResult
import com.example.domain.model.SmartDiscoveryEngine
import com.example.domain.model.SmartPersonalizationPolicy
import com.example.domain.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import com.example.data.repository.DiscoveryRepository
import com.example.domain.model.FilterFacets
import com.example.domain.model.SearchFilterState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

data class SearchUiState(
    val filters: SearchFilterState = SearchFilterState(),
    val facets: FilterFacets = FilterFacets(),
    val suggestions: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val backendState: BackendState = BackendState.Loading,
    val results: List<CatalogItem> = emptyList(),
    val similarItems: List<CatalogItem> = emptyList(),
    val totalMatches: Int = 0,
    val hasMoreResults: Boolean = false,
    val myListIds: Set<String> = emptySet(),
    val activeProfileId: String = UserDataRepository.DEFAULT_PROFILE_ID,
    val isOffline: Boolean = false,
) {
    val query: String get() = filters.query
    val selectedCategory: ContentCategory? get() = filters.selectedCategory
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
    private val discoveryRepository: DiscoveryRepository? = null,
    private val connectivityMonitor: ConnectivityMonitor? = null,
) : ViewModel() {

    private val _filters = MutableStateFlow(SearchFilterState())
    private val _debouncedQuery = MutableStateFlow("")
    private val _page = MutableStateFlow(1)

    init {
        viewModelScope.launch {
            _filters
                .combine(MutableStateFlow(Unit)) { f, _ -> f.query }
                .debounce(180L)
                .collect { q -> _debouncedQuery.value = q }
        }
    }

    private val recentSearchesFlow = if (discoveryRepository != null) {
        userDataRepository.activeProfile.flatMapLatest { profile ->
            discoveryRepository.observeRecentSearches(profile.profileId)
        }
    } else {
        MutableStateFlow(emptyList())
    }

    private val offlineFlow = connectivityMonitor?.snapshot?.let { snap ->
        snap.combine(MutableStateFlow(Unit)) { net, _ -> net.isOffline }
    } ?: MutableStateFlow(false)

    val uiState: StateFlow<SearchUiState> = combine(
        combine(_filters, _debouncedQuery, _page) { f, dq, p ->
            SearchQueryTuple(f, dq, p)
        },
        combine(
            contentRepository.backendState,
            contentRepository.items,
            userDataRepository.myListIds,
            userDataRepository.activeProfile,
        ) { backend, items, savedIds, profile ->
            SearchBackendTuple(
                backend = backend,
                items = items,
                savedIds = savedIds,
                profileId = profile.profileId,
            )
        },
        combine(recentSearchesFlow, offlineFlow) { recent, isOffline -> recent to isOffline },
    ) { qt, tuple, (recent, isOffline) ->
        if (isOffline) {
            return@combine SearchUiState(
                filters = qt.filters,
                recentSearches = recent,
                backendState = tuple.backend,
                myListIds = tuple.savedIds,
                activeProfileId = tuple.profileId,
                isOffline = true,
            )
        }
        val activeFilters = qt.filters.copy(query = if (qt.filters.query.isBlank()) "" else qt.debouncedQuery)
        val facets = SmartDiscoveryEngine.extractFilterFacets(tuple.items)
        val pageResult = SmartDiscoveryEngine.searchAndFilter(
            items = tuple.items,
            filters = activeFilters,
            page = qt.page,
            pageSize = SmartDiscoveryEngine.DEFAULT_SEARCH_PAGE_SIZE,
        )
        val suggestions = SmartDiscoveryEngine.buildSuggestions(
            query = qt.filters.query,
            items = tuple.items,
        )
        val seedForSimilar = if (activeFilters.hasAnyFilterOrQuery) {
            pageResult.visibleItems.firstOrNull()
        } else {
            null
        }
        val similarItems = if (seedForSimilar != null) {
            val visibleIds = pageResult.visibleItems.map { it.contentId }.toSet()
            SmartDiscoveryEngine.computeSimilar(seedForSimilar, tuple.items, limit = 10)
                .filter { it.contentId !in visibleIds }
                .take(8)
        } else {
            emptyList()
        }
        SearchUiState(
            filters = qt.filters,
            facets = facets,
            suggestions = suggestions,
            recentSearches = recent,
            backendState = tuple.backend,
            results = pageResult.visibleItems,
            similarItems = similarItems,
            totalMatches = pageResult.totalCount,
            hasMoreResults = pageResult.hasMore,
            myListIds = tuple.savedIds,
            activeProfileId = tuple.profileId,
            isOffline = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(value: String) {
        _page.value = 1
        _filters.value = _filters.value.copy(query = value)
        if (value.isBlank()) _debouncedQuery.value = ""
    }

    fun submitSearch(rawQuery: String = _filters.value.query) {
        val clean = rawQuery.trim()
        _page.value = 1
        _filters.value = _filters.value.copy(query = clean)
        _debouncedQuery.value = clean
        if (clean.length >= 2 && discoveryRepository != null && !uiState.value.isOffline) {
            viewModelScope.launch {
                discoveryRepository.recordSearch(uiState.value.activeProfileId, clean)
            }
        }
    }

    fun removeRecentSearch(query: String) {
        val repo = discoveryRepository ?: return
        viewModelScope.launch {
            repo.removeRecentSearch(uiState.value.activeProfileId, query)
        }
    }

    fun clearRecentSearches() {
        val repo = discoveryRepository ?: return
        viewModelScope.launch {
            repo.clearRecentSearches(uiState.value.activeProfileId)
        }
    }

    fun selectCategory(category: ContentCategory?) {
        _page.value = 1
        val next = if (_filters.value.selectedCategory == category) null else category
        _filters.value = _filters.value.copy(selectedCategory = next)
    }

    fun selectMediaType(mediaType: com.example.domain.model.MediaTypeFilter) {
        _page.value = 1
        _filters.value = _filters.value.copy(mediaType = mediaType)
    }

    fun selectLanguage(language: String?) {
        _page.value = 1
        val next = if (_filters.value.language.equals(language, ignoreCase = true)) null else language
        _filters.value = _filters.value.copy(language = next)
    }

    fun selectGenre(genre: String?) {
        _page.value = 1
        val next = if (_filters.value.genre.equals(genre, ignoreCase = true)) null else genre
        _filters.value = _filters.value.copy(genre = next)
    }

    fun selectReleaseYear(year: Int?) {
        _page.value = 1
        val next = if (_filters.value.releaseYear == year) null else year
        _filters.value = _filters.value.copy(releaseYear = next)
    }

    fun selectContentRating(rating: String?) {
        _page.value = 1
        val next = if (_filters.value.contentRating.equals(rating, ignoreCase = true)) null else rating
        _filters.value = _filters.value.copy(contentRating = next)
    }

    fun applyBrowsePreset(genre: String? = null, language: String? = null) {
        _page.value = 1
        _debouncedQuery.value = ""
        _filters.value = SearchFilterState(
            genre = genre,
            language = language,
        )
    }

    fun clearAllFilters() {
        _page.value = 1
        _debouncedQuery.value = ""
        _filters.value = SearchFilterState()
    }

    fun loadMore() {
        if (uiState.value.hasMoreResults) {
            _page.value += 1
        }
    }

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch {
            userDataRepository.toggleMyList(item, uiState.value.activeProfileId)
        }
    }

    private data class SearchQueryTuple(
        val filters: SearchFilterState,
        val debouncedQuery: String,
        val page: Int,
    )

    private data class SearchBackendTuple(
        val backend: BackendState,
        val items: List<CatalogItem>,
        val savedIds: Set<String>,
        val profileId: String,
    )
}

enum class NewHotTab(val label: String) {
    NEW_MOVIES("New Movies"),
    LATEST_EPISODES("Latest Episodes"),
    TRENDING("Trending"),
    UPCOMING("Upcoming"),
    FEATURED("Featured"),
}

data class NewHotUiState(
    val backendState: BackendState = BackendState.Loading,
    val selectedTab: NewHotTab = NewHotTab.NEW_MOVIES,
    val items: List<CatalogItem> = emptyList(),
    val myListIds: Set<String> = emptySet(),
    val reminderIds: Set<String> = emptySet(),
    val activeProfileId: String = UserDataRepository.DEFAULT_PROFILE_ID,
)

@OptIn(ExperimentalCoroutinesApi::class)
class NewHotViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
    private val discoveryRepository: DiscoveryRepository? = null,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(NewHotTab.NEW_MOVIES)

    private val reminderIdsFlow: Flow<Set<String>> = if (discoveryRepository != null) {
        userDataRepository.activeProfile.flatMapLatest { profile ->
            discoveryRepository.observeReminderIds(profile.profileId)
        }
    } else {
        MutableStateFlow(emptySet())
    }

    val uiState: StateFlow<NewHotUiState> = combine(
        _selectedTab,
        combine(
            contentRepository.backendState,
            contentRepository.items,
            userDataRepository.myListIds,
            userDataRepository.activeProfile,
            reminderIdsFlow,
        ) { backend, rawAll, savedIds, profile, reminders ->
            NewHotTuple(backend, rawAll, savedIds, profile, reminders)
        },
    ) { tab, tuple ->
        val all = tuple.rawAll
        val filtered = when (tab) {
            NewHotTab.NEW_MOVIES -> all
                .filter { it.category == ContentCategory.CHRISTIAN_MOVIES }
                .sortedByDescending { it.createdAtMillis }
            NewHotTab.LATEST_EPISODES -> all
                .filter { it.contentType == ContentType.EPISODE || it.category == ContentCategory.AI_BIBLE_SERIES }
                .sortedByDescending { it.createdAtMillis }
            NewHotTab.TRENDING -> all.filter { it.isTrending }
            NewHotTab.UPCOMING -> all.filter { it.isUpcoming }
            NewHotTab.FEATURED -> all.filter { it.isFeatured }
        }
        NewHotUiState(
            backendState = tuple.backend,
            selectedTab = tab,
            items = filtered,
            myListIds = tuple.savedIds,
            reminderIds = tuple.reminderIds,
            activeProfileId = tuple.profile.profileId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NewHotUiState(),
    )

    fun selectTab(tab: NewHotTab) {
        _selectedTab.value = tab
    }

    fun refresh() = contentRepository.refresh()

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch {
            userDataRepository.toggleMyList(item, uiState.value.activeProfileId)
        }
    }

    private data class NewHotTuple(
        val backend: BackendState,
        val rawAll: List<CatalogItem>,
        val savedIds: Set<String>,
        val profile: UserProfile,
        val reminderIds: Set<String>,
    )
}

data class DownloadsUiState(
    val downloads: List<DownloadItem> = emptyList(),
    val library: OfflineLibraryGroups = OfflineLibraryGroups(),
    val storage: DeviceStorageSummary = DeviceStorageSummary(0L, 0L, 0L),
    val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    val activeProfile: UserProfile = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true, isPrimary = true),
    val wifiOnlyDownloads: Boolean = true,
    val defaultDownloadQuality: String = "auto",
    val watchedContentIds: Set<String> = emptySet(),
    val feedbackMessage: String? = null,
) {
    val watchedDownloadCount: Int
        get() = library.allPlayableItems.count { watchedContentIds.contains(it.contentId) }
    val watchedDownloadBytes: Long
        get() = library.allPlayableItems
            .filter { watchedContentIds.contains(it.contentId) }
            .distinctBy { it.contentId }
            .sumOf { it.displayBytes }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
    private val userDataRepository: UserDataRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val profileDownloads = userDataRepository.activeProfile.flatMapLatest { profile ->
        downloadRepository.observeDownloadsForProfile(profile.profileId)
    }

    private val watchedIdsFlow: Flow<Set<String>> = userDataRepository.watchHistory.combine(MutableStateFlow(Unit)) { entries, _ ->
        entries.filter { it.completed }.map { it.contentId }.toSet()
    }

    val uiState: StateFlow<DownloadsUiState> = combine(
        profileDownloads,
        watchedIdsFlow,
        userDataRepository.activeProfile,
        connectivityMonitor.snapshot,
        combine(preferences.settings, _feedbackMessage) { settings, feedback -> settings to feedback },
    ) { rawList, watchedIds, profile, net, (settings, feedback) ->
        DownloadsUiState(
            downloads = rawList,
            library = DownloadPolicy.groupDownloads(rawList, offlineMode = net.isOffline),
            storage = downloadRepository.readDeviceStorage(rawList),
            networkSnapshot = net,
            activeProfile = profile,
            wifiOnlyDownloads = settings.wifiOnlyDownloads,
            defaultDownloadQuality = settings.defaultDownloadQuality,
            watchedContentIds = watchedIds,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DownloadsUiState(
            storage = downloadRepository.readDeviceStorage(emptyList()),
            networkSnapshot = connectivityMonitor.snapshot.value,
        ),
    )

    fun pause(contentId: String) {
        viewModelScope.launch {
            downloadRepository.pauseDownload(uiState.value.activeProfile.profileId, contentId)
        }
    }

    fun pauseAll() {
        viewModelScope.launch {
            val count = downloadRepository.pauseAll(uiState.value.activeProfile.profileId)
            _feedbackMessage.value = if (count > 0) "Paused $count download(s)." else "No active downloads to pause."
        }
    }

    fun resume(contentId: String) {
        viewModelScope.launch {
            val state = uiState.value
            downloadRepository.resumeDownload(
                profileId = state.activeProfile.profileId,
                contentId = contentId,
                wifiOnlyDownloads = state.wifiOnlyDownloads,
                isWifiConnected = state.networkSnapshot.isWifi,
            ).onFailure { err ->
                _feedbackMessage.value = err.message ?: "Unable to resume download."
            }
        }
    }

    fun resumeAll() {
        viewModelScope.launch {
            val state = uiState.value
            downloadRepository.resumeAll(
                profileId = state.activeProfile.profileId,
                wifiOnlyDownloads = state.wifiOnlyDownloads,
                isWifiConnected = state.networkSnapshot.isWifi,
            ).onSuccess { count ->
                _feedbackMessage.value = when {
                    count == 0 -> "No paused or failed downloads to resume."
                    state.wifiOnlyDownloads && !state.networkSnapshot.isWifi ->
                        "Queued $count download(s) — waiting for Wi-Fi."
                    else -> "Resumed $count download(s)."
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Unable to resume downloads."
            }
        }
    }

    fun delete(contentId: String) {
        viewModelScope.launch {
            downloadRepository.deleteDownload(uiState.value.activeProfile.profileId, contentId)
            _feedbackMessage.value = "Removed from Downloads."
        }
    }

    fun deleteSeries(seriesId: String, seriesTitle: String) {
        viewModelScope.launch {
            val freed = downloadRepository.deleteSeries(uiState.value.activeProfile.profileId, seriesId)
            _feedbackMessage.value = if (freed > 0L) {
                "Removed $seriesTitle (${formatFreedBytes(freed)} freed)."
            } else {
                "Removed $seriesTitle from downloads."
            }
        }
    }

    fun deleteWatched() {
        viewModelScope.launch {
            val state = uiState.value
            val (count, freed) = downloadRepository.deleteWatched(
                profileId = state.activeProfile.profileId,
                watchedContentIds = state.watchedContentIds,
            )
            _feedbackMessage.value = when {
                count == 0 -> "No watched downloads found."
                freed > 0L -> "Deleted $count watched download(s) (${formatFreedBytes(freed)} freed)."
                else -> "Deleted $count watched download(s)."
            }
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            val state = uiState.value
            val freed = downloadRepository.clearProfileDownloads(state.activeProfile.profileId)
            _feedbackMessage.value = if (freed > 0L) {
                "Cleared downloads (${formatFreedBytes(freed)} freed)."
            } else {
                "Cleared downloads."
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun refreshVerification() {
        viewModelScope.launch {
            downloadRepository.verifyCompletedDownloads()
            connectivityMonitor.refreshNow()
            if (connectivityMonitor.snapshot.value.isOffline) {
                _feedbackMessage.value = "Still offline. Check Wi-Fi or mobile data and try again."
            }
        }
    }

    private fun formatFreedBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f GB", gb)
        } else {
            val mb = bytes / (1024.0 * 1024.0)
            if (mb >= 1.0) String.format(java.util.Locale.US, "%.0f MB", mb) else "< 1 MB"
        }
    }
}

class MyListViewModel(
    private val userDataRepository: UserDataRepository,
) : ViewModel() {
    val savedItems: StateFlow<List<CatalogItem>> = userDataRepository.myListItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val activeProfileId = userDataRepository.activeProfile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true),
    )

    fun removeItem(contentId: String) {
        viewModelScope.launch {
            userDataRepository.removeFromMyList(contentId, activeProfileId.value.profileId)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            userDataRepository.clearMyList(activeProfileId.value.profileId)
        }
    }
}

data class ProfileUiState(
    val isLoading: Boolean = true,
    val settings: UserSettings = UserSettings(),
    val activeProfile: UserProfile = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true, isPrimary = true),
    val watchHistory: List<ContinueWatchingEntry> = emptyList(),
    val continueWatching: List<ContinueWatchingEntry> = emptyList(),
    val configStatus: AppConfigStatus,
    val backendState: BackendState = BackendState.Loading,
    val feedbackMessage: String? = null,
    val ownerAuthAvailable: Boolean = false,
    val currentUser: AuthUserSummary? = null,
    val notificationsEnabled: Boolean = true,
    val personalization: PersonalizationPreferences = PersonalizationPreferences(),
    val availableGenres: List<String> = emptyList(),
    val availableLanguages: List<String> = emptyList(),
    val recentSearchCount: Int = 0,
    val myListCount: Int = 0,
    val tasteSummary: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
    private val notificationRepository: NotificationRepository,
    private val preferences: AppPreferences,
    private val onWifiOnlyChanged: (Boolean) -> Unit = {},
    private val authUserFlow: StateFlow<AuthUserSummary?>? = null,
    private val discoveryRepository: DiscoveryRepository? = null,
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private val fallbackAuthFlow = MutableStateFlow<AuthUserSummary?>(null)

    private val notificationPreferences = userDataRepository.activeProfile.flatMapLatest { profile ->
        notificationRepository.observePreferences(profile.profileId)
    }

    private val recentSearchesFlow = if (discoveryRepository != null) {
        userDataRepository.activeProfile.flatMapLatest { profile ->
            discoveryRepository.observeRecentSearches(profile.profileId)
        }
    } else {
        MutableStateFlow(emptyList())
    }

    private val resolvedAuthFlow: StateFlow<AuthUserSummary?>
        get() = authUserFlow ?: fallbackAuthFlow

    val uiState: StateFlow<ProfileUiState> = combine(
        combine(
            preferences.settings,
            userDataRepository.activeProfile,
            notificationPreferences,
            preferences.personalizationPreferences,
        ) { settings, active, notifPrefs, personalization ->
            ProfileSettingsTuple(settings, active, notifPrefs, personalization)
        },
        combine(
            userDataRepository.watchHistory,
            userDataRepository.continueWatching,
            contentRepository.backendState,
            contentRepository.items,
        ) { history, continueList, backend, catalog ->
            ProfileDataTuple(history, continueList, backend, catalog)
        },
        combine(
            _feedbackMessage,
            resolvedAuthFlow,
            recentSearchesFlow,
            userDataRepository.myListIds,
        ) { feedback, authUser, recentSearches, myListIds ->
            ProfileMetaTuple(feedback, authUser, recentSearches.size, myListIds.size)
        },
    ) { settingsTuple, data, meta ->
        val signedIn = contentRepository.configStatus.hasGoogleServicesApp && meta.authUser != null
        val facets = SmartDiscoveryEngine.extractFilterFacets(data.catalog)
        val tasteSummary = SmartPersonalizationPolicy.buildTasteSummary(
            prefs = settingsTuple.personalization,
            watchHistoryCount = data.history.size,
            myListCount = meta.myListCount,
        )
        ProfileUiState(
            isLoading = false,
            settings = settingsTuple.settings,
            activeProfile = settingsTuple.active,
            watchHistory = data.history,
            continueWatching = data.continueList,
            configStatus = contentRepository.configStatus,
            backendState = data.backend,
            feedbackMessage = meta.feedback,
            ownerAuthAvailable = signedIn,
            currentUser = meta.authUser,
            notificationsEnabled = settingsTuple.notifPrefs.masterEnabled,
            personalization = settingsTuple.personalization,
            availableGenres = facets.genres,
            availableLanguages = facets.languages,
            recentSearchCount = meta.recentSearchCount,
            myListCount = meta.myListCount,
            tasteSummary = tasteSummary,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState(
            configStatus = contentRepository.configStatus,
            ownerAuthAvailable = if (authUserFlow != null) authUserFlow.value != null else false,
            currentUser = authUserFlow?.value,
        ),
    )

    private data class ProfileDataTuple(
        val history: List<ContinueWatchingEntry>,
        val continueList: List<ContinueWatchingEntry>,
        val backend: BackendState,
        val catalog: List<CatalogItem>,
    )

    private data class ProfileSettingsTuple(
        val settings: UserSettings,
        val active: UserProfile,
        val notifPrefs: com.example.domain.model.ProfileNotificationPreferences,
        val personalization: PersonalizationPreferences,
    )

    private data class ProfileMetaTuple(
        val feedback: String?,
        val authUser: AuthUserSummary?,
        val recentSearchCount: Int,
        val myListCount: Int,
    )

    fun updateActiveProfile(name: String, avatarUri: String) {
        viewModelScope.launch {
            val target = uiState.value.activeProfile
            when (
                val result = userDataRepository.updateProfile(
                    target.copy(
                        profileId = UserDataRepository.DEFAULT_PROFILE_ID,
                        name = name,
                        avatarUri = avatarUri,
                        isKids = false,
                        isActive = true,
                        isPrimary = true,
                    ),
                )
            ) {
                ProfileOperationResult.Success -> _feedbackMessage.value = "Profile updated."
                is ProfileOperationResult.Error -> _feedbackMessage.value = result.message
            }
        }
    }

    fun removeHistoryItem(contentId: String) {
        viewModelScope.launch {
            userDataRepository.removeFromHistory(contentId, uiState.value.activeProfile.profileId)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoplayNext(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setWifiOnlyDownloads(enabled)
            onWifiOnlyChanged(enabled)
        }
    }

    fun setPreferSubtitles(enabled: Boolean) {
        viewModelScope.launch { preferences.setPreferSubtitles(enabled) }
    }

    fun setHighQualityPlayback(enabled: Boolean) {
        viewModelScope.launch { preferences.setHighQualityPlayback(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val profileId = uiState.value.activeProfile.profileId
            val current = notificationRepository.getPreferences(profileId)
            notificationRepository.updatePreferences(current.copy(masterEnabled = enabled))
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            userDataRepository.clearHistory(UserDataRepository.DEFAULT_PROFILE_ID)
            _feedbackMessage.value = "Watch history cleared."
        }
    }

    fun setPersonalizationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPersonalizationEnabled(enabled)
            _feedbackMessage.value = if (enabled) {
                "Smart personalization turned on."
            } else {
                "Personalization turned off. Showing general catalog picks."
            }
        }
    }

    fun togglePreferredGenre(genre: String) {
        viewModelScope.launch {
            val updated = SmartPersonalizationPolicy.togglePreferenceValue(
                current = uiState.value.personalization.preferredGenres,
                value = genre,
                maxCount = SmartPersonalizationPolicy.MAX_PREFERRED_GENRES,
            )
            preferences.setPreferredGenres(updated)
        }
    }

    fun togglePreferredLanguage(language: String) {
        viewModelScope.launch {
            val updated = SmartPersonalizationPolicy.togglePreferenceValue(
                current = uiState.value.personalization.preferredLanguages,
                value = language,
                maxCount = SmartPersonalizationPolicy.MAX_PREFERRED_LANGUAGES,
            )
            preferences.setPreferredLanguages(updated)
        }
    }

    fun setPreferredAudioLanguage(language: String) {
        viewModelScope.launch { preferences.setPreferredAudioLanguage(language) }
    }

    fun setPreferredSubtitleLanguage(language: String) {
        viewModelScope.launch { preferences.setPreferredSubtitleLanguage(language) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { preferences.setDefaultPlaybackSpeed(speed) }
    }

    fun clearRecentSearches() {
        val repo = discoveryRepository ?: return
        viewModelScope.launch {
            repo.clearRecentSearches(UserDataRepository.DEFAULT_PROFILE_ID)
            _feedbackMessage.value = "Recent searches cleared."
        }
    }

    fun resetTastePreferences() {
        viewModelScope.launch {
            preferences.resetPersonalizationPreferences()
            _feedbackMessage.value = "Taste preferences reset to defaults."
        }
    }

    fun resetAllPersonalization() {
        viewModelScope.launch {
            preferences.resetPersonalizationPreferences()
            discoveryRepository?.clearRecentSearches(UserDataRepository.DEFAULT_PROFILE_ID)
            userDataRepository.clearHistory(UserDataRepository.DEFAULT_PROFILE_ID)
            _feedbackMessage.value = "All personalization reset. My List and Downloads were kept."
        }
    }

    fun refreshBackend() = contentRepository.refresh()
}
