package com.example.data.remote

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.example.data.remote.FirebaseSchemaAdapter.toCatalogItemOrNull
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow

interface ContentRepository {
    val items: StateFlow<List<CatalogItem>>
    val backendState: StateFlow<BackendState>
    val configStatus: AppConfigStatus

    fun startListening()
    fun refresh()
    fun stopListening()
    fun findById(contentId: String): CatalogItem?
    fun episodesForSeries(seriesId: String): List<CatalogItem>
}

/**
 * Read-only Cloud Firestore repository for published MS MASIH OTT content.
 * Preserves existing website data: never performs catalog writes or exposes admin actions.
 * Reports NotConfigured honestly if google-services.json or named database ID is missing.
 */
class FirebaseContentRepository(
    private val context: Context,
    private val collectionName: String = FirebaseSchemaAdapter.DEFAULT_CONTENT_COLLECTION,
) : ContentRepository {

    private val _items = MutableStateFlow<List<CatalogItem>>(emptyList())
    override val items: StateFlow<List<CatalogItem>> = _items.asStateFlow()

    private val _backendState = MutableStateFlow<BackendState>(BackendState.Loading)
    override val backendState: StateFlow<BackendState> = _backendState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    private val hasInternetPermission: Boolean =
        context.checkSelfPermission(android.Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED

    private val namedDatabaseId: String? = resolveConfiguredDatabaseId(context)

    private val hasGoogleServicesApp: Boolean
        get() = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }

    override val configStatus: AppConfigStatus
        get() = AppConfigStatus(
            hasGoogleServicesApp = hasGoogleServicesApp,
            hasNamedDatabaseId = !namedDatabaseId.isNullOrBlank(),
            activeCollection = collectionName,
            hasInternetPermission = hasInternetPermission,
        )

    override fun startListening() {
        if (listenerRegistration != null) return

        val databaseId = namedDatabaseId
        if (!hasGoogleServicesApp || databaseId.isNullOrBlank()) {
            _items.value = emptyList()
            _backendState.value = BackendState.NotConfigured(
                reason = buildMissingConfigMessage(hasGoogleServicesApp, databaseId),
            )
            return
        }

        _backendState.value = BackendState.Loading
        try {
            val firestore = FirebaseFirestore.getInstance(databaseId)
            listenerRegistration = firestore
                .collection(collectionName)
                .whereEqualTo(
                    FirebaseSchemaAdapter.FIELD_PUBLISH_STATUS,
                    FirebaseSchemaAdapter.PUBLISHED_VALUE,
                )
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Firestore read error on $collectionName: ${error.code}", error)
                        _backendState.value = BackendState.Error(
                            message = error.localizedMessage ?: "Unable to read published content from Firestore.",
                        )
                        return@addSnapshotListener
                    }

                    val mapped = snapshot?.documents
                        ?.mapNotNull { doc ->
                            try {
                                doc.toCatalogItemOrNull()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w(TAG, "Skipping malformed content doc ${doc.id}", e)
                                null
                            }
                        }
                        ?.sortedByDescending { it.updatedAtMillis }
                        .orEmpty()

                    _items.value = mapped
                    _backendState.value = BackendState.Ready(
                        itemCount = mapped.size,
                        databaseId = databaseId,
                        collectionName = collectionName,
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firestore listener", e)
            _backendState.value = BackendState.Error(
                message = e.localizedMessage ?: "Firestore initialization failed.",
            )
        }
    }

    override fun refresh() {
        stopListening()
        startListening()
    }

    override fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
    }

    override fun findById(contentId: String): CatalogItem? =
        _items.value.firstOrNull { it.contentId == contentId }

    override fun episodesForSeries(seriesId: String): List<CatalogItem> =
        _items.value
            .filter { it.seriesId == seriesId }
            .sortedWith(compareBy({ it.seasonNumber ?: 1 }, { it.episodeNumber ?: 0 }))

    private fun buildMissingConfigMessage(hasApp: Boolean, dbId: String?): String = when {
        !hasApp && dbId.isNullOrBlank() ->
            "Missing google-services.json and firestore_database_id. Share your existing Firebase project ID and collection schema to connect."
        !hasApp ->
            "Missing app/google-services.json for Firebase project initialization."
        else ->
            "Missing firestore_database_id resource in firebase_applet_config.xml."
    }

    companion object {
        private const val TAG = "ContentRepository"

        private fun resolveConfiguredDatabaseId(context: Context): String? {
            return try {
                val resId = context.resources.getIdentifier(
                    "firestore_database_id",
                    "string",
                    context.packageName,
                )
                if (resId == 0) {
                    null
                } else {
                    context.getString(resId).trim().takeIf { it.isNotEmpty() }
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
