package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalCatalogSeeder
import com.example.data.local.LocalCatalogSeeder.toDomain
import com.example.data.local.OttDatabase
import com.example.data.repository.UserDataRepository
import com.example.domain.model.ContentType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerRoomPersistenceTest {

    private lateinit var database: OttDatabase
    private lateinit var userDataRepository: UserDataRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        userDataRepository = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun seededPreviewCatalog_assignsSegmentTimestampsOnlyToEpisodes() = runTest {
        LocalCatalogSeeder.seedIfEmpty(database.catalogDao())
        val items = database.catalogDao().observeAll().first().map { it.toDomain() }

        val episodes = items.filter { it.contentType == ContentType.EPISODE }
        val nonEpisodes = items.filter { it.contentType != ContentType.EPISODE }

        assertEquals(3, episodes.size)
        episodes.forEach { ep ->
            assertTrue("Expected preview flag on ${ep.contentId}", ep.isLocalPreview)
            assertTrue("Expected valid intro range on ${ep.contentId}", ep.hasValidIntroRange)
        }
        assertFalse(episodes.first { it.contentId == "prev_ep_cof_s1e1" }.hasValidRecapRange)
        assertTrue(episodes.first { it.contentId == "prev_ep_cof_s1e2" }.hasValidRecapRange)
        assertTrue(episodes.first { it.contentId == "prev_ep_cof_s2e1" }.hasValidRecapRange)

        nonEpisodes.forEach { item ->
            assertNull("Movie/non-episode ${item.contentId} must not have introStartMs", item.introStartMs)
            assertNull("Movie/non-episode ${item.contentId} must not have recapStartMs", item.recapStartMs)
        }
    }

    @Test
    fun watchProgress_restoresForSingleProfileAndExcludesCompleted() = runTest {
        LocalCatalogSeeder.seedIfEmpty(database.catalogDao())
        userDataRepository.ensureDefaultProfile()

        val ep1 = database.catalogDao().observeAll().first()
            .map { it.toDomain() }
            .first { it.contentId == "prev_ep_cof_s1e1" }

        // Save mid-playback position for the single profile
        userDataRepository.saveWatchProgress(
            item = ep1,
            positionMs = 120_000L,
            durationMs = 1_000_000L,
            profileId = UserDataRepository.DEFAULT_PROFILE_ID,
        )
        assertEquals(120_000L, userDataRepository.getSavedPositionMs(ep1.contentId, UserDataRepository.DEFAULT_PROFILE_ID))

        // Mark entry completed (>= 92%); must NOT return as unfinished resume
        userDataRepository.saveWatchProgress(
            item = ep1,
            positionMs = 950_000L,
            durationMs = 1_000_000L,
            profileId = UserDataRepository.DEFAULT_PROFILE_ID,
        )
        assertEquals(0L, userDataRepository.getSavedPositionMs(ep1.contentId, UserDataRepository.DEFAULT_PROFILE_ID))

        val continueList = database.watchHistoryDao().observeContinueWatching(UserDataRepository.DEFAULT_PROFILE_ID).first()
        assertTrue(continueList.isEmpty())
    }
}
