package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.UserSettings
import com.example.data.remote.ContentRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogScreenState(
    val backendState: BackendState = BackendState.Loading,
    val items: List<CatalogItem> = emptyList(),
    val featured: CatalogItem? = null,
    val myListIds: Set<String> = emptySet(),
)

class CatalogViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
) : ViewModel() {

    fun observeCategory(category: ContentCategory): StateFlow<CatalogScreenState> = combine(
        contentRepository.backendState,
        contentRepository.items,
        userDataRepository.myListIds,
    ) { backend, all, savedIds ->
        val filtered = all.filter { it.category == category }
        CatalogScreenState(
            backendState = backend,
            items = filtered,
            featured = filtered.firstOrNull { it.isFeatured } ?: filtered.firstOrNull(),
            myListIds = savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CatalogScreenState(),
    )

    fun refresh() = contentRepository.refresh()

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch { userDataRepository.toggleMyList(item) }
    }
}

data class SearchUiState(
    val query: String = "",
    val selectedCategory: ContentCategory? = null,
    val backendState: BackendState = BackendState.Loading,
    val results: List<CatalogItem> = emptyList(),
    val myListIds: Set<String> = emptySet(),
)

class SearchViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedCategory = MutableStateFlow<ContentCategory?>(null)
    val selectedCategory: StateFlow<ContentCategory?> = _selectedCategory.asStateFlow()

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _selectedCategory,
        contentRepository.backendState,
        contentRepository.items,
        userDataRepository.myListIds,
    ) { q, category, backend, items, savedIds ->
        val clean = q.trim().lowercase()
        val filtered = items.filter { item ->
            val categoryMatch = category == null || item.category == category
            val queryMatch = clean.isEmpty() ||
                item.title.lowercase().contains(clean) ||
                item.description.lowercase().contains(clean) ||
                item.artistOrCreator.lowercase().contains(clean) ||
                item.genre.lowercase().contains(clean)
            categoryMatch && queryMatch
        }
        SearchUiState(
            query = q,
            selectedCategory = category,
            backendState = backend,
            results = filtered,
            myListIds = savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun selectCategory(category: ContentCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch { userDataRepository.toggleMyList(item) }
    }
}

class MyListViewModel(
    private val userDataRepository: UserDataRepository,
) : ViewModel() {
    val savedItems: StateFlow<List<CatalogItem>> = userDataRepository.myListItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    fun removeItem(contentId: String) {
        viewModelScope.launch { userDataRepository.removeFromMyList(contentId) }
    }

    fun clearAll() {
        viewModelScope.launch { userDataRepository.clearMyList() }
    }
}

data class ProfileUiState(
    val settings: UserSettings = UserSettings(),
    val watchHistory: List<ContinueWatchingEntry> = emptyList(),
    val continueWatching: List<ContinueWatchingEntry> = emptyList(),
    val configStatus: AppConfigStatus,
    val backendState: BackendState = BackendState.Loading,
)

class ProfileViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    val uiState: StateFlow<ProfileUiState> = combine(
        preferences.settings,
        userDataRepository.watchHistory,
        userDataRepository.continueWatching,
        contentRepository.backendState,
    ) { settings, history, continueList, backend ->
        ProfileUiState(
            settings = settings,
            watchHistory = history,
            continueWatching = continueList,
            configStatus = contentRepository.configStatus,
            backendState = backend,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState(configStatus = contentRepository.configStatus),
    )

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoplayNext(enabled) }
    }

    fun setWifiOnlyHint(enabled: Boolean) {
        viewModelScope.launch { preferences.setWifiOnlyHint(enabled) }
    }

    fun setPreferSubtitles(enabled: Boolean) {
        viewModelScope.launch { preferences.setPreferSubtitles(enabled) }
    }

    fun setHighQualityPlayback(enabled: Boolean) {
        viewModelScope.launch { preferences.setHighQualityPlayback(enabled) }
    }

    fun clearHistory() {
        viewModelScope.launch { userDataRepository.clearHistory() }
    }

    fun refreshBackend() = contentRepository.refresh()
}
