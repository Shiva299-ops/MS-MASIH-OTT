package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.network.ConnectivityMonitor
import com.example.data.remote.ContentRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.HomeDiscoverySections
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.PlaybackSyncPolicy
import com.example.domain.model.SmartDiscoveryEngine
import com.example.domain.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val backendState: BackendState = BackendState.Loading,
    val activeProfile: UserProfile = UserProfile(UserDataRepository.DEFAULT_PROFILE_ID, "Main Viewer", isActive = true),
    val selectedFilter: ContentCategory? = null,
    val featuredItem: CatalogItem? = null,
    val featuredItems: List<CatalogItem> = emptyList(),
    val continueWatching: List<ContinueWatchingEntry> = emptyList(),
    val recentlyWatched: List<ContinueWatchingEntry> = emptyList(),
    val discovery: HomeDiscoverySections = HomeDiscoverySections(),
    val reminderIds: Set<String> = emptySet(),
    val myListIds: Set<String> = emptySet(),
    val isOffline: Boolean = false,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
    private val discoveryRepository: DiscoveryRepository? = null,
    private val connectivityMonitor: ConnectivityMonitor? = null,
    private val preferences: AppPreferences? = null,
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow<ContentCategory?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val reminderIdsFlow = if (discoveryRepository != null) {
        userDataRepository.activeProfile.flatMapLatest { profile ->
            discoveryRepository.observeReminderIds(profile.profileId)
        }
    } else {
        MutableStateFlow(emptySet())
    }

    private val offlineFlow = connectivityMonitor?.snapshot?.let { snap ->
        snap.combine(MutableStateFlow(Unit)) { net, _ -> net.isOffline }
    } ?: MutableStateFlow(false)

    private val personalizationFlow = preferences?.personalizationPreferences
        ?: MutableStateFlow(PersonalizationPreferences())

    val uiState: StateFlow<HomeUiState> = combine(
        _selectedFilter,
        combine(
            contentRepository.backendState,
            contentRepository.items,
        ) { backend, items -> backend to items },
        combine(
            userDataRepository.continueWatching,
            userDataRepository.watchHistory,
            userDataRepository.myListIds,
            userDataRepository.activeProfile,
        ) { cont, history, savedIds, profile -> ProfileSignals(cont, history, savedIds, profile) },
        combine(
            reminderIdsFlow,
            offlineFlow,
            _feedbackMessage,
            personalizationFlow,
        ) { reminders, isOffline, feedback, personalization ->
            HomeMetaSignals(reminders, isOffline, feedback, personalization)
        },
    ) { activeFilter, (backend, rawItems), signals, meta ->
        if (meta.isOffline) {
            return@combine HomeUiState(
                backendState = backend,
                activeProfile = signals.profile,
                selectedFilter = activeFilter,
                reminderIds = meta.reminders,
                myListIds = signals.savedIds,
                isOffline = true,
                feedbackMessage = meta.feedback,
            )
        }

        val filteredItems = if (activeFilter == null) {
            rawItems
        } else {
            rawItems.filter { it.category == activeFilter }
        }

        val discovery = SmartDiscoveryEngine.buildHomeDiscovery(
            items = filteredItems,
            myListIds = signals.savedIds,
            watchHistory = signals.watchHistory,
            continueWatching = signals.continueWatching,
            personalization = meta.personalization,
        )
        val continueIds = signals.continueWatching.map { it.contentId }.toSet()
        val recentlyWatched = PlaybackSyncPolicy.buildRecentlyWatched(
            history = signals.watchHistory,
            excludeContentIds = continueIds,
            limit = 15,
        )
        HomeUiState(
            backendState = backend,
            activeProfile = signals.profile,
            selectedFilter = activeFilter,
            featuredItem = discovery.featuredItems.firstOrNull(),
            featuredItems = discovery.featuredItems,
            continueWatching = signals.continueWatching,
            recentlyWatched = recentlyWatched,
            discovery = discovery,
            reminderIds = meta.reminders,
            myListIds = signals.savedIds,
            isOffline = false,
            feedbackMessage = meta.feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun selectFilter(category: ContentCategory?) {
        _selectedFilter.value = if (_selectedFilter.value == category) null else category
    }

    fun refresh() {
        if (uiState.value.isOffline) return
        contentRepository.refresh()
    }

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch {
            userDataRepository.toggleMyList(item, uiState.value.activeProfile.profileId)
        }
    }

    fun removeFromContinueWatching(contentId: String) {
        viewModelScope.launch {
            userDataRepository.removeFromHistory(contentId, uiState.value.activeProfile.profileId)
            _feedbackMessage.value = "Removed from Continue Watching."
        }
    }

    fun toggleReminder(item: CatalogItem) {
        val repo = discoveryRepository ?: return
        viewModelScope.launch {
            val (saved, scheduled) = repo.toggleComingSoonReminder(
                profileId = uiState.value.activeProfile.profileId,
                item = item,
            )
            _feedbackMessage.value = when {
                saved && scheduled -> "Reminder saved with release-date notification for ${item.title}."
                saved -> "Reminder saved locally for ${item.title}. No release date is published yet."
                else -> "Reminder removed for ${item.title}."
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private data class ProfileSignals(
        val continueWatching: List<ContinueWatchingEntry>,
        val watchHistory: List<ContinueWatchingEntry>,
        val savedIds: Set<String>,
        val profile: UserProfile,
    )

    private data class HomeMetaSignals(
        val reminders: Set<String>,
        val isOffline: Boolean,
        val feedback: String?,
        val personalization: PersonalizationPreferences,
    )
}
