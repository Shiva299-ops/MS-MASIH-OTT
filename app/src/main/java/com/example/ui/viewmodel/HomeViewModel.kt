package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ContentRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val backendState: BackendState = BackendState.Loading,
    val featuredItem: CatalogItem? = null,
    val continueWatching: List<ContinueWatchingEntry> = emptyList(),
    val trending: List<CatalogItem> = emptyList(),
    val latestReleases: List<CatalogItem> = emptyList(),
    val christianMovies: List<CatalogItem> = emptyList(),
    val aiBibleSeries: List<CatalogItem> = emptyList(),
    val masihMusic: List<CatalogItem> = emptyList(),
    val animatedStories: List<CatalogItem> = emptyList(),
    val myListIds: Set<String> = emptySet(),
)

class HomeViewModel(
    private val contentRepository: ContentRepository,
    private val userDataRepository: UserDataRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        contentRepository.backendState,
        contentRepository.items,
        userDataRepository.continueWatching,
        userDataRepository.myListIds,
    ) { backend, items, continueWatching, savedIds ->
        val movies = items.filter { it.category == ContentCategory.CHRISTIAN_MOVIES }
        val series = items.filter { it.category == ContentCategory.AI_BIBLE_SERIES }
        val music = items.filter { it.category == ContentCategory.MASIH_MUSIC }
        val stories = items.filter { it.category == ContentCategory.ANIMATED_STORIES }
        val featured = items.firstOrNull { it.isFeatured } ?: items.firstOrNull()
        val trending = items.filter { it.isTrending }.ifEmpty { items.take(10) }
        val latest = items.sortedByDescending { it.createdAtMillis }.take(12)

        HomeUiState(
            backendState = backend,
            featuredItem = featured,
            continueWatching = continueWatching,
            trending = trending,
            latestReleases = latest,
            christianMovies = movies,
            aiBibleSeries = series,
            masihMusic = music,
            animatedStories = stories,
            myListIds = savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun refresh() {
        contentRepository.refresh()
    }

    fun toggleMyList(item: CatalogItem) {
        viewModelScope.launch {
            userDataRepository.toggleMyList(item)
        }
    }
}
