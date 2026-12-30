package com.example.data.remote

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.example.data.local.CatalogDao
import com.example.data.remote.CatalogSyncPolicy.toLocalEntity
import com.example.data.remote.FirebaseSchemaAdapter.toCatalogItemOrNull
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.ui.player.PlayerPlaybackLogic
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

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

enum class FirestoreOperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Structured JSON logger for Firestore failures without throwing or crashing Guest Mode.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: FirestoreOperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val authInfoJson = JSONObject().apply {
        val currentUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Throwable) {
            null
        }
        val providerInfoList = currentUser?.providerData?.map { provider ->
            JSONObject().apply {
                put("providerId", provider.providerId)
                put("email", provider.email)
            }
        } ?: emptyList()
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val jsonString = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }.toString()

    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

/**
 * Read-only Cloud Firestore repository for published MS MASIH OTT content.
 *
 * Kept disabled by default ([firestoreEnabled] = false) until the owner UID and verified
 * security rules are deployed. When enabled, performs Spark-friendly TTL-gated, incremental
 * one-time get() fetches (no always-on snapshot listener) and optionally upserts into Room.
 */
class FirebaseContentRepository(
    private val context: Context,
    private val collectionName: String = FirebaseSchemaAdapter.DEFAULT_CONTENT_COLLECTION,
    private val firestoreEnabled: Boolean = false,
    private val catalogDao: CatalogDao? = null,
    private val getLastSyncMillis: suspend () -> Long = { 0L },
    private val setLastSyncMillis: suspend (Long) -> Unit = {},
    private val syncTtlMillis: Long = CatalogSyncPolicy.DEFAULT_SYNC_TTL_MILLIS,
    private val pageLimit: Long = CatalogSyncPolicy.DEFAULT_SYNC_PAGE_LIMIT,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ContentRepository {

    private val _items = MutableStateFlow<List<CatalogItem>>(emptyList())
    override val items: StateFlow<List<CatalogItem>> = _items.asStateFlow()

    private val _backendState = MutableStateFlow<BackendState>(BackendState.Loading)
    override val backendState: StateFlow<BackendState> = _backendState.asStateFlow()

    private val lifecycleLock = Any()
    private var syncScope: CoroutineScope? = null
    private var syncJob: Job? = null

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
            firestoreSyncEnabled = firestoreEnabled,
        )

    override fun startListening() {
        performSync(force = false)
    }

    override fun refresh() {
        performSync(force = true)
    }

    private fun performSync(force: Boolean) {
        if (!firestoreEnabled) {
            _items.value = emptyList()
            _backendState.value = BackendState.NotConfigured(
                reason = FIRESTORE_DISABLED_REASON,
            )
            return
        }

        val databaseId = namedDatabaseId
        if (!hasGoogleServicesApp || databaseId.isNullOrBlank()) {
            _items.value = emptyList()
            _backendState.value = BackendState.NotConfigured(
                reason = buildMissingConfigMessage(hasGoogleServicesApp, databaseId),
            )
            return
        }

        val scope: CoroutineScope = synchronized(lifecycleLock) {
            if (syncJob?.isActive == true) return
            syncScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO).also {
                syncScope = it
            }
        }

        val job = scope.launch {
            try {
                val lastSync = getLastSyncMillis()
                val now = clock()
                if (!CatalogSyncPolicy.shouldSync(lastSync, now, force = force, ttlMillis = syncTtlMillis)) {
                    return@launch
                }

                _backendState.value = BackendState.Loading
                val firestore = FirebaseFirestore.getInstance(databaseId)
                var query: Query = firestore
                    .collection(collectionName)
                    .whereEqualTo(
                        FirebaseSchemaAdapter.FIELD_PUBLISH_STATUS,
                        FirebaseSchemaAdapter.PUBLISHED_VALUE,
                    )
                if (lastSync > 0L) {
                    query = query.whereGreaterThan("updatedAt", Timestamp(Date(lastSync)))
                }
                query = query.limit(pageLimit)

                query.get()
                    .addOnSuccessListener { snapshot ->
                        val mapped = snapshot.documents
                            .mapNotNull { doc ->
                                try {
                                    doc.toCatalogItemOrNull()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.w(TAG, "Skipping malformed content doc ${doc.id}", e)
                                    null
                                }
                            }
                            .sortedByDescending { it.updatedAtMillis }

                        scope.launch {
                            try {
                                if (catalogDao != null && mapped.isNotEmpty()) {
                                    catalogDao.upsertAll(mapped.map { it.toLocalEntity() })
                                }
                                val nextWatermark = CatalogSyncPolicy.computeNextWatermark(mapped, lastSync)
                                val safeWatermark = if (mapped.isNotEmpty() && nextWatermark > 0L) {
                                    nextWatermark
                                } else {
                                    (now - WATERMARK_SKEW_BUFFER_MS).coerceAtLeast(lastSync)
                                }
                                setLastSyncMillis(safeWatermark)
                                _items.value = mapped
                                _backendState.value = BackendState.Ready(
                                    itemCount = mapped.size,
                                    databaseId = databaseId,
                                    collectionName = collectionName,
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                handleFirestoreError(e, FirestoreOperationType.WRITE, collectionName)
                                _backendState.value = BackendState.Error(
                                    message = e.localizedMessage ?: "Unable to cache catalog updates locally.",
                                )
                            }
                        }
                    }
                    .addOnFailureListener { error ->
                        handleFirestoreError(error, FirestoreOperationType.LIST, collectionName)
                        _backendState.value = BackendState.Error(
                            message = error.localizedMessage ?: "Unable to read published content from Firestore.",
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, FirestoreOperationType.LIST, collectionName)
                _backendState.value = BackendState.Error(
                    message = e.localizedMessage ?: "Firestore initialization failed.",
                )
            }
        }
        synchronized(lifecycleLock) {
            syncJob = job
        }
    }

    override fun stopListening() {
        val jobToCancel: Job?
        val scopeToCancel: CoroutineScope?
        synchronized(lifecycleLock) {
            jobToCancel = syncJob
            syncJob = null
            scopeToCancel = syncScope
            syncScope = null
        }
        jobToCancel?.cancel()
        scopeToCancel?.cancel()
    }

    override fun findById(contentId: String): CatalogItem? =
        _items.value.firstOrNull { it.contentId == contentId }

    override fun episodesForSeries(seriesId: String): List<CatalogItem> =
        PlayerPlaybackLogic.orderSeriesEpisodes(_items.value, seriesId)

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
        private const val WATERMARK_SKEW_BUFFER_MS = 60_000L
        internal const val FIRESTORE_DISABLED_REASON =
            "Cloud Firestore sync is disabled until the authorized Firestore integration phase."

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
