package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CatalogDao
import com.example.data.local.LocalCatalogEntity
import com.example.data.remote.ContentRepository
import com.example.data.remote.HybridContentRepository
import com.example.di.AppContainer
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoroutineLifecycleTest {

    @Test
    fun hybridRepository_ownedScope_collectsAndStopsCleanly() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val remote = FakeContentRepository(
            initialState = BackendState.NotConfigured("No Firebase configured"),
        )
        val dao = FakeCatalogDao(listOf(sampleEntity("local_1", "Local Film")))
        val repo = HybridContentRepository(
            firebaseRepository = remote,
            catalogDao = dao,
            dispatcher = dispatcher,
        )

        advanceUntilIdle()
        assertTrue(repo.isCollecting)
        assertTrue(repo.isOwnedScopeActive)
        assertEquals(listOf("local_1"), repo.items.value.map { it.contentId })
        assertTrue(repo.backendState.value is BackendState.LocalPreview)
        assertEquals(1, dao.activeCollectors.get())

        repo.stopListening()
        advanceUntilIdle()

        assertFalse(repo.isCollecting)
        assertFalse(repo.isOwnedScopeActive)
        assertEquals(1, remote.stopCalls)
        assertEquals(0, dao.activeCollectors.get())

        // Upstream updates after shutdown must not mutate stopped repository state
        val afterStopItem = CatalogItem(contentId = "remote_after_stop", title = "After Stop")
        remote.emit(
            state = BackendState.Ready(1, "db", "content"),
            items = listOf(afterStopItem),
        )
        advanceUntilIdle()
        assertEquals(listOf("local_1"), repo.items.value.map { it.contentId })
    }

    @Test
    fun hybridRepository_stopListening_isIdempotent() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val remote = FakeContentRepository()
        val dao = FakeCatalogDao(emptyList())
        val repo = HybridContentRepository(
            firebaseRepository = remote,
            catalogDao = dao,
            dispatcher = dispatcher,
        )
        advanceUntilIdle()

        repo.stopListening()
        repo.stopListening()
        repo.stopListening()
        advanceUntilIdle()

        assertFalse(repo.isCollecting)
        assertFalse(repo.isOwnedScopeActive)
        assertEquals(0, dao.activeCollectors.get())
        assertEquals(3, remote.stopCalls)
    }

    @Test
    fun hybridRepository_restartDoesNotLeakOldCollectors() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val remote = FakeContentRepository(
            initialState = BackendState.NotConfigured("Preview"),
        )
        val dao = FakeCatalogDao(listOf(sampleEntity("local_1", "Local One")))
        val repo = HybridContentRepository(
            firebaseRepository = remote,
            catalogDao = dao,
            dispatcher = dispatcher,
        )
        advanceUntilIdle()
        assertEquals(1, dao.activeCollectors.get())

        // Calling startListening repeatedly while active must not duplicate collectors
        repo.startListening()
        repo.startListening()
        advanceUntilIdle()
        assertEquals(1, dao.activeCollectors.get())

        // Stop and restart cleanly
        repo.stopListening()
        advanceUntilIdle()
        assertEquals(0, dao.activeCollectors.get())
        assertFalse(repo.isOwnedScopeActive)

        repo.startListening()
        advanceUntilIdle()
        assertTrue(repo.isCollecting)
        assertTrue(repo.isOwnedScopeActive)
        assertEquals(1, dao.activeCollectors.get())

        val remoteItem = CatalogItem(contentId = "remote_1", title = "Live Item")
        remote.emit(
            state = BackendState.Ready(1, "db", "content"),
            items = listOf(remoteItem),
        )
        advanceUntilIdle()
        assertEquals(listOf("remote_1"), repo.items.value.map { it.contentId })

        repo.stopListening()
        advanceUntilIdle()
        assertEquals(0, dao.activeCollectors.get())
    }

    @Test
    fun hybridRepository_sharedExternalScope_isNotCancelledByStopListening() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sharedScope = TestScope(SupervisorJob() + dispatcher)
        var siblingCancelled = false
        val siblingJob = sharedScope.launch {
            try {
                awaitCancellation()
            } catch (e: CancellationException) {
                siblingCancelled = true
                throw e
            }
        }

        val remote = FakeContentRepository(
            initialState = BackendState.NotConfigured("Preview"),
        )
        val dao = FakeCatalogDao(listOf(sampleEntity("local_1", "Local Shared")))
        val repo = HybridContentRepository(
            firebaseRepository = remote,
            catalogDao = dao,
            externalScope = sharedScope,
            dispatcher = dispatcher,
        )
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(repo.isCollecting)
        assertEquals(1, dao.activeCollectors.get())

        repo.stopListening()
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(repo.isCollecting)
        assertEquals(0, dao.activeCollectors.get())
        assertTrue("Shared scope owned by caller must stay active", sharedScope.isActive)
        assertTrue("Sibling coroutine on shared scope must stay active", siblingJob.isActive)
        assertFalse(siblingCancelled)

        // Restarting on the still-active shared scope works without duplicating collectors
        repo.startListening()
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(repo.isCollecting)
        assertEquals(1, dao.activeCollectors.get())

        // Clean up caller-owned shared scope
        siblingJob.cancel()
        repo.stopListening()
    }

    @Test
    fun hybridRepository_cancelledExternalScope_doesNotLaunchOrCrash() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val deadScope = TestScope(SupervisorJob() + dispatcher)
        deadScope.coroutineContext[Job]?.cancel()

        val remote = FakeContentRepository()
        val dao = FakeCatalogDao(emptyList())
        val repo = HybridContentRepository(
            firebaseRepository = remote,
            catalogDao = dao,
            externalScope = deadScope,
            dispatcher = dispatcher,
        )
        repo.startListening()
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(repo.isCollecting)
        assertEquals(0, dao.activeCollectors.get())
    }

    @Test
    fun hybridRepository_recreatingInstanceAfterStop_leavesSingleCollector() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val remote = FakeContentRepository(
            initialState = BackendState.NotConfigured("Preview"),
        )
        val dao = FakeCatalogDao(listOf(sampleEntity("local_1", "Local")))

        val first = HybridContentRepository(remote, dao, dispatcher = dispatcher)
        advanceUntilIdle()
        assertEquals(1, dao.activeCollectors.get())

        first.stopListening()
        advanceUntilIdle()
        assertEquals(0, dao.activeCollectors.get())

        val second = HybridContentRepository(remote, dao, dispatcher = dispatcher)
        advanceUntilIdle()
        assertEquals(1, dao.activeCollectors.get())
        assertFalse(first.isCollecting)
        assertTrue(second.isCollecting)

        second.stopListening()
        advanceUntilIdle()
        assertEquals(0, dao.activeCollectors.get())
    }

    @Test
    fun appContainer_stopCancelsOwnedScopeAndContentCollector() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)
        try {
            assertTrue(container.isScopeActive)
            assertFalse(container.isStarted)
            assertFalse(container.isStopped)

            container.start()
            assertTrue(container.isStarted)
            assertFalse(container.isStopped)
            assertTrue(container.isScopeActive)
            assertTrue(container.isContentRepositoryInitialized)
            assertTrue(container.isContentRepositoryCollecting)

            // Repeated start() calls while active remain safely ignored
            container.start()
            assertTrue(container.isStarted)

            container.stop()
            assertFalse(container.isScopeActive)
            assertFalse(container.isStarted)
            assertTrue(container.isStopped)
            assertFalse(container.isContentRepositoryCollecting)

            // Repeated stop() calls are safe and idempotent
            container.stop()
            assertFalse(container.isScopeActive)
            assertTrue(container.isStopped)

            // Calling start() after stop() on the same instance does not resurrect cancelled scope
            container.start()
            assertFalse(container.isStarted)
            assertTrue(container.isStopped)
            assertFalse(container.isScopeActive)
            assertFalse(container.isContentRepositoryCollecting)
        } finally {
            container.stop()
        }
    }

    @Test
    fun appContainer_stopBeforeStart_cancelsScopeWithoutInitializingContentRepository() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)

        assertFalse(container.isContentRepositoryInitialized)
        container.stop()

        assertFalse(container.isScopeActive)
        assertTrue(container.isStopped)
        assertFalse(container.isContentRepositoryInitialized)
    }

    @Test
    fun appContainer_recreatingContainerStartsFreshScopeWhilePreviousStaysCancelled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = AppContainer(context)
        val second = AppContainer(context)
        try {
            first.start()
            assertTrue(first.isScopeActive)
            first.stop()
            assertFalse(first.isScopeActive)
            assertFalse(first.isContentRepositoryCollecting)

            second.start()
            assertTrue(second.isScopeActive)
            assertTrue(second.isContentRepositoryCollecting)
            assertFalse(first.isScopeActive)
        } finally {
            first.stop()
            second.stop()
        }
    }

    private fun sampleEntity(contentId: String, title: String) = LocalCatalogEntity(
        contentId = contentId,
        title = title,
        description = "Test description",
        categoryId = "christian_movies",
        contentType = "movie",
        language = "English",
        genre = "Drama",
        ageRating = "U",
        artistOrCreator = "MS Studio",
        releaseYear = 2025,
        durationSeconds = 3600L,
        seasonNumber = null,
        episodeNumber = null,
        seriesId = null,
        collectionTagsCsv = "",
        isFeatured = false,
        isTrending = false,
        isUpcoming = false,
        isDownloadable = false,
        isFamilyFriendly = true,
        localBackdropKey = "backdrop_grace",
        createdAtMillis = 1_750_000_000_000L,
    )

    private class FakeContentRepository(
        initialState: BackendState = BackendState.Loading,
        initialItems: List<CatalogItem> = emptyList(),
    ) : ContentRepository {
        private val _items = MutableStateFlow(initialItems)
        override val items: StateFlow<List<CatalogItem>> = _items

        private val _backendState = MutableStateFlow(initialState)
        override val backendState: StateFlow<BackendState> = _backendState

        override val configStatus: AppConfigStatus = AppConfigStatus(
            hasGoogleServicesApp = false,
            hasNamedDatabaseId = false,
            activeCollection = "content",
        )

        var startCalls = 0
        var stopCalls = 0

        fun emit(state: BackendState, items: List<CatalogItem>) {
            _items.value = items
            _backendState.value = state
        }

        override fun startListening() {
            startCalls++
        }

        override fun refresh() {
            stopCalls++
            startCalls++
        }

        override fun stopListening() {
            stopCalls++
        }

        override fun findById(contentId: String): CatalogItem? =
            _items.value.firstOrNull { it.contentId == contentId }

        override fun episodesForSeries(seriesId: String): List<CatalogItem> =
            _items.value.filter { it.seriesId == seriesId }
    }

    private class FakeCatalogDao(
        initial: List<LocalCatalogEntity>,
    ) : CatalogDao {
        private val state = MutableStateFlow(initial)
        val activeCollectors = AtomicInteger(0)

        override fun observeAll(): Flow<List<LocalCatalogEntity>> = state
            .onStart { activeCollectors.incrementAndGet() }
            .onCompletion { activeCollectors.decrementAndGet() }

        override suspend fun getAll(): List<LocalCatalogEntity> = state.value

        override suspend fun count(): Int = state.value.size

        override suspend fun upsertAll(items: List<LocalCatalogEntity>) {
            state.value = items
        }

        override suspend fun updateSegmentTimestampsIfMissing(
            contentId: String,
            introStartMs: Long?,
            introEndMs: Long?,
            recapStartMs: Long?,
            recapEndMs: Long?,
        ) = Unit
    }
}
