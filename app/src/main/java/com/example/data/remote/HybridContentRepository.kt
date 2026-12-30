package com.example.data.remote

import com.example.data.local.CatalogDao
import com.example.data.local.LocalCatalogSeeder.toDomain
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.ui.player.PlayerPlaybackLogic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Modular repository switching transparently between Room offline preview storage and the
 * preserved FirebaseContentRepository. Once google-services.json and firestore_database_id
 * are configured and return published data, live Firestore automatically takes precedence.
 */
class HybridContentRepository(
    private val firebaseRepository: ContentRepository,
    private val catalogDao: CatalogDao,
    private val externalScope: CoroutineScope? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ContentRepository {

    private val lifecycleLock = Any()
    private val ownsScope: Boolean = externalScope == null
    private var ownedScope: CoroutineScope? = null
    private var collectionJob: Job? = null

    private val _items = MutableStateFlow<List<CatalogItem>>(emptyList())
    override val items: StateFlow<List<CatalogItem>> = _items.asStateFlow()

    private val _backendState = MutableStateFlow<BackendState>(BackendState.Loading)
    override val backendState: StateFlow<BackendState> = _backendState.asStateFlow()

    override val configStatus: AppConfigStatus
        get() = firebaseRepository.configStatus

    internal val isCollecting: Boolean
        get() = synchronized(lifecycleLock) { collectionJob?.isActive == true }

    internal val isOwnedScopeActive: Boolean
        get() = synchronized(lifecycleLock) { ownedScope?.isActive == true }

    init {
        ensureCollecting()
    }

    private fun resolveActiveScopeLocked(): CoroutineScope? {
        if (externalScope != null) {
            return if (externalScope.isActive) externalScope else null
        }
        val current = ownedScope
        if (current != null && current.isActive) {
            return current
        }
        return CoroutineScope(SupervisorJob() + dispatcher).also { ownedScope = it }
    }

    private fun ensureCollecting() {
        synchronized(lifecycleLock) {
            if (collectionJob?.isActive == true) return
            val activeScope = resolveActiveScopeLocked() ?: return
            collectionJob = activeScope.launch {
                combine(
                    firebaseRepository.backendState,
                    firebaseRepository.items,
                    catalogDao.observeAll(),
                ) { remoteState, remoteItems, localEntities ->
                    val localItems = localEntities.map { it.toDomain() }
                    when {
                        remoteState is BackendState.Ready && remoteItems.isNotEmpty() -> remoteItems to remoteState
                        remoteState is BackendState.NotConfigured || remoteState is BackendState.Error -> {
                            if (localItems.isNotEmpty()) {
                                localItems to BackendState.LocalPreview(
                                    itemCount = localItems.size,
                                    note = "Offline Room Preview Mode · Connect your existing Firebase project anytime for live streaming.",
                                )
                            } else {
                                emptyList<CatalogItem>() to remoteState
                            }
                        }
                        else -> {
                            if (localItems.isNotEmpty() && remoteItems.isEmpty()) {
                                localItems to BackendState.LocalPreview(
                                    itemCount = localItems.size,
                                    note = "Offline Room Preview Mode · Ready to switch to live Firebase automatically.",
                                )
                            } else {
                                remoteItems to remoteState
                            }
                        }
                    }
                }.collect { (resolvedItems, resolvedState) ->
                    _items.value = resolvedItems
                    _backendState.value = resolvedState
                }
            }
        }
    }

    override fun startListening() {
        ensureCollecting()
        firebaseRepository.startListening()
    }

    override fun refresh() {
        firebaseRepository.refresh()
    }

    override fun stopListening() {
        val jobToCancel: Job?
        val scopeToCancel: CoroutineScope?
        synchronized(lifecycleLock) {
            jobToCancel = collectionJob
            collectionJob = null
            if (ownsScope) {
                scopeToCancel = ownedScope
                ownedScope = null
            } else {
                scopeToCancel = null
            }
        }
        jobToCancel?.cancel()
        scopeToCancel?.cancel()
        firebaseRepository.stopListening()
    }

    override fun findById(contentId: String): CatalogItem? =
        _items.value.firstOrNull { it.contentId == contentId }

    override fun episodesForSeries(seriesId: String): List<CatalogItem> =
        PlayerPlaybackLogic.orderSeriesEpisodes(_items.value, seriesId)
}
