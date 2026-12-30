package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalCatalogEntity
import com.example.data.local.OttDatabase
import com.example.data.remote.FirebaseContentRepository
import com.example.data.remote.HybridContentRepository
import com.example.domain.model.BackendState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreDisabledIsolationTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun startListeningAndRefresh_whenDisabledByDefault_stayNotConfiguredWithoutInitializingFirestore() {
        // Ensure a FirebaseApp exists so a missing guard would attempt FirebaseFirestore.getInstance(...)
        ensureTestFirebaseApp()

        val repo = FirebaseContentRepository(context)

        repo.startListening()
        val afterStart = repo.backendState.value
        assertTrue(
            "Expected NotConfigured after startListening(), got $afterStart",
            afterStart is BackendState.NotConfigured,
        )
        assertEquals(
            FirebaseContentRepository.FIRESTORE_DISABLED_REASON,
            (afterStart as BackendState.NotConfigured).reason,
        )
        assertTrue(repo.items.value.isEmpty())

        // refresh() delegates to stopListening() + startListening() and must also stay disabled
        repo.refresh()
        val afterRefresh = repo.backendState.value
        assertTrue(
            "Expected NotConfigured after refresh(), got $afterRefresh",
            afterRefresh is BackendState.NotConfigured,
        )
        assertEquals(
            FirebaseContentRepository.FIRESTORE_DISABLED_REASON,
            (afterRefresh as BackendState.NotConfigured).reason,
        )
        assertTrue(repo.items.value.isEmpty())

        // stopListening() remains safe and idempotent with no active listener
        repo.stopListening()
        repo.stopListening()
    }

    @Test
    fun hybridContentRepository_withDisabledFirestore_servesLocalRoomPreview() = runBlocking {
        ensureTestFirebaseApp()

        database.catalogDao().upsertAll(
            listOf(
                LocalCatalogEntity(
                    contentId = "local_preview_1",
                    title = "Local Preview Title",
                    description = "Offline preview item.",
                    categoryId = "movies",
                    contentType = "movie",
                    language = "Hindi",
                    genre = "Drama",
                    ageRating = "U/A",
                    artistOrCreator = "MS Masih Studio",
                    releaseYear = 2025,
                    durationSeconds = 5_400L,
                    seasonNumber = null,
                    episodeNumber = null,
                    seriesId = null,
                    collectionTagsCsv = "home",
                    isFeatured = false,
                    isTrending = false,
                    isUpcoming = false,
                    isDownloadable = true,
                    isFamilyFriendly = true,
                    localBackdropKey = "preview_key",
                    createdAtMillis = 1_000L,
                    isKidsEligible = true,
                ),
            ),
        )

        val firebaseRepo = FirebaseContentRepository(context)
        val hybridRepo = HybridContentRepository(
            firebaseRepository = firebaseRepo,
            catalogDao = database.catalogDao(),
        )
        try {
            hybridRepo.startListening()

            val state = withTimeout(5_000L) {
                hybridRepo.backendState.first { it is BackendState.LocalPreview }
            }
            assertTrue(state is BackendState.LocalPreview)
            assertEquals(1, hybridRepo.items.value.size)
            assertEquals("local_preview_1", hybridRepo.items.value.first().contentId)
            assertTrue(firebaseRepo.backendState.value is BackendState.NotConfigured)
            assertTrue(firebaseRepo.items.value.isEmpty())
        } finally {
            hybridRepo.stopListening()
        }
    }

    private fun ensureTestFirebaseApp() {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abcdef123456")
                    .setApiKey("test-api-key")
                    .setProjectId("ms-masih-play-test")
                    .build(),
            )
        }
    }
}
