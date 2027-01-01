package com.example.di

import android.content.Context
import com.example.data.auth.AuthRepository
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.SessionLifecycleCoordinator
import com.example.data.local.AppPreferences
import com.example.data.local.LocalCatalogSeeder
import com.example.data.local.OttDatabase
import com.example.data.network.ConnectivityMonitor
import com.example.data.notifications.ComingSoonReminderScheduler
import com.example.data.notifications.MsMasihNotificationManager
import com.example.data.remote.CatalogSyncPolicy
import com.example.data.remote.ContentRepository
import com.example.data.remote.FirebaseContentRepository
import com.example.data.remote.HybridContentRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.LocalDeviceSessionRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.PlaybackReportRepository
import com.example.data.repository.SupportRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.BackendState
import com.example.domain.model.CastController
import com.example.domain.model.DeviceSessionRepository
import com.example.domain.model.TvMultiDevicePolicy
import com.example.domain.model.UnconnectedRemoteDeviceRegistryGateway
import com.example.data.cast.GoogleCastController
import com.example.domain.model.PreviewOnlyTvActivationGateway
import com.example.domain.model.TvActivationGateway
import com.example.ui.tv.detectDevicePlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manual dependency container keeping lifecycle-safe singletons without annotation-processing DI.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleLock = Any()
    private var started = false
    private var stopped = false
    private var startupJob: Job? = null
    private var catalogUpdateJob: Job? = null

    val database: OttDatabase by lazy { OttDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    private val connectivityMonitorDelegate = lazy { ConnectivityMonitor(appContext, appScope) }
    val connectivityMonitor: ConnectivityMonitor by connectivityMonitorDelegate
    private val firebaseRepository: ContentRepository by lazy {
        FirebaseContentRepository(
            context = appContext,
            firestoreEnabled = false,
            catalogDao = database.catalogDao(),
            getLastSyncMillis = { preferences.getLastCatalogSyncMillis() },
            setLastSyncMillis = { epochMillis -> preferences.setLastCatalogSyncMillis(epochMillis) },
            syncTtlMillis = CatalogSyncPolicy.DEFAULT_SYNC_TTL_MILLIS,
            authUserProvider = { authRepository.currentUser.value },
        )
    }
    private val contentRepositoryDelegate = lazy<ContentRepository> {
        HybridContentRepository(
            firebaseRepository = firebaseRepository,
            catalogDao = database.catalogDao(),
        )
    }
    val contentRepository: ContentRepository by contentRepositoryDelegate
    private val downloadRepositoryDelegate = lazy {
        DownloadRepository(
            context = appContext,
            downloadDao = database.downloadDao(),
        )
    }
    val downloadRepository: DownloadRepository by downloadRepositoryDelegate
    val playbackReportRepository: PlaybackReportRepository by lazy {
        PlaybackReportRepository(dao = database.playbackReportDao())
    }
    val supportRepository: SupportRepository by lazy {
        SupportRepository(dao = database.supportMessageDao())
    }
    private val castControllerDelegate = lazy<CastController> { GoogleCastController(appContext, appScope) }
    val castController: CastController by castControllerDelegate
    private val authRepositoryDelegate = lazy<AuthRepository> { FirebaseAuthRepository(appContext) }
    val authRepository: AuthRepository by authRepositoryDelegate
    val tvActivationGateway: TvActivationGateway by lazy { PreviewOnlyTvActivationGateway() }
    val deviceSessionRepository: DeviceSessionRepository by lazy {
        LocalDeviceSessionRepository(
            dao = database.registeredDeviceDao(),
            installationIdProvider = {
                preferences.getOrCreateInstallationId { TvMultiDevicePolicy.generateInstallationId() }
            },
            currentPlatform = detectDevicePlatform(appContext),
            appVersion = com.example.BuildConfig.VERSION_NAME,
            remoteGateway = UnconnectedRemoteDeviceRegistryGateway(),
            scope = appScope,
        )
    }
    private val sessionLifecycleCoordinatorDelegate = lazy {
        SessionLifecycleCoordinator(
            authRepository = authRepository,
            deviceSessionRepository = deviceSessionRepository,
            readLastBoundAccountUid = { preferences.getLastBoundAccountUid() },
            writeLastBoundAccountUid = { uid -> preferences.setLastBoundAccountUid(uid) },
            readLastSessionSyncEpochMs = { preferences.getLastSessionSyncEpochMs() },
            writeLastSessionSyncEpochMs = { epochMs -> preferences.setLastSessionSyncEpochMs(epochMs) },
            clearAccountSessionMetadata = { preferences.clearAccountSessionMetadata() },
        )
    }
    val sessionLifecycleCoordinator: SessionLifecycleCoordinator by sessionLifecycleCoordinatorDelegate
    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(
            notificationDao = database.notificationDao(),
            preferencesDao = database.notificationPreferencesDao(),
            catalogSeenStateDao = database.catalogSeenStateDao(),
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            reminderDao = database.comingSoonReminderDao(),
            onPostSystemNotification = { notification ->
                MsMasihNotificationManager.postNotification(appContext, notification)
            },
            onScheduleComingSoon = { profileId, contentId, title, isKidsEligible, triggerAt ->
                ComingSoonReminderScheduler.schedule(
                    context = appContext,
                    contentId = contentId,
                    title = title,
                    triggerAtMillis = triggerAt,
                    profileId = profileId,
                    isKidsEligible = isKidsEligible,
                )
            },
            onCancelComingSoon = { profileId, contentId ->
                ComingSoonReminderScheduler.cancel(appContext, contentId, profileId)
            },
            onScheduleContinueWatching = { profileId, contentId, title, posterUrl, isKidsEligible, triggerAt ->
                MsMasihNotificationManager.scheduleContinueWatching(
                    context = appContext,
                    profileId = profileId,
                    contentId = contentId,
                    title = title,
                    posterUrl = posterUrl,
                    isKidsEligible = isKidsEligible,
                    triggerAtMillis = triggerAt,
                )
            },
            onCancelContinueWatching = { profileId, contentId ->
                MsMasihNotificationManager.cancelContinueWatching(appContext, profileId, contentId)
            },
            // Keep false until Firebase Cloud Messaging (FCM) is integrated.
            remotePushConfigured = false,
            resolveIsKidsEligible = { contentId ->
                val cached = database.catalogDao().getAll().firstOrNull { it.contentId == contentId }
                cached?.let { it.isKidsEligible ?: it.isFamilyFriendly } ?: false
            },
        )
    }
    val discoveryRepository: DiscoveryRepository by lazy {
        DiscoveryRepository(
            recentSearchDao = database.recentSearchDao(),
            reminderDao = database.comingSoonReminderDao(),
            onScheduleReminder = { id, title, triggerAt ->
                ComingSoonReminderScheduler.schedule(appContext, id, title, triggerAt)
            },
            onCancelReminder = { id ->
                ComingSoonReminderScheduler.cancel(appContext, id)
            },
            onScheduleProfileReminder = { profileId, item, triggerAt ->
                appScope.launch {
                    val prefs = notificationRepository.getPreferences(profileId)
                    if (prefs.masterEnabled && prefs.comingSoonEnabled) {
                        ComingSoonReminderScheduler.schedule(
                            context = appContext,
                            contentId = item.contentId,
                            title = item.title,
                            triggerAtMillis = triggerAt,
                            profileId = profileId,
                            isKidsEligible = item.isKidsEligible ?: item.isFamilyFriendly,
                        )
                    }
                }
            },
            onCancelProfileReminder = { profileId, contentId ->
                ComingSoonReminderScheduler.cancel(appContext, contentId, profileId)
            },
        )
    }
    val userDataRepository: UserDataRepository by lazy {
        UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
            onProgressSaved = { profileId, item, positionMs, durationMs, completed ->
                notificationRepository.handlePlaybackProgressSaved(
                    profileId = profileId,
                    item = item,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    completed = completed,
                )
            },
        )
    }

    internal val isScopeActive: Boolean
        get() = appScope.isActive

    internal val isStarted: Boolean
        get() = synchronized(lifecycleLock) { started }

    internal val isStopped: Boolean
        get() = synchronized(lifecycleLock) { stopped }

    internal val isContentRepositoryInitialized: Boolean
        get() = contentRepositoryDelegate.isInitialized()

    internal val isContentRepositoryCollecting: Boolean
        get() = (contentRepositoryDelegate.isInitialized()) &&
            (contentRepositoryDelegate.value as? HybridContentRepository)?.isCollecting == true

    /**
     * Starts container background monitors and collectors.
     * Single-lifecycle per instance: repeated calls while running are ignored, and calls after
     * [stop] are safely ignored because the owned [appScope] has been cancelled.
     */
    fun start() {
        synchronized(lifecycleLock) {
            if (stopped || started) return
            started = true
        }
        connectivityMonitor.start()
        MsMasihNotificationManager.ensureChannels(appContext)
        val newStartupJob = appScope.launch {
            userDataRepository.ensureDefaultProfile()
            deviceSessionRepository.ensureCurrentDeviceRegistered()
            LocalCatalogSeeder.seedIfEmpty(database.catalogDao())
            val settings = preferences.settings.first()
            downloadRepository.updateWifiRequirement(settings.wifiOnlyDownloads)
            downloadRepository.verifyCompletedDownloads()
            ensureActive()
            downloadRepository.startObservingMedia3(appScope)
        }
        // Evaluate genuine production catalog updates strictly when backendState is Ready
        val newCatalogUpdateJob = appScope.launch {
            combine(contentRepository.backendState, contentRepository.items) { state, items ->
                state to items
            }.collect { (state, items) ->
                if (state is BackendState.Ready) {
                    notificationRepository.evaluateProductionCatalogUpdate(state, items)
                }
            }
        }
        val shouldCancelImmediately = synchronized(lifecycleLock) {
            if (stopped) {
                true
            } else {
                startupJob = newStartupJob
                catalogUpdateJob = newCatalogUpdateJob
                false
            }
        }
        if (shouldCancelImmediately) {
            newStartupJob.cancel()
            newCatalogUpdateJob.cancel()
            return
        }
        contentRepository.startListening()
        sessionLifecycleCoordinator.start(appScope)
    }

    /**
     * Stops initialized background components and cancels the owned [appScope].
     * Safe to call multiple times or before [start].
     */
    fun stop() {
        val jobsToCancel = synchronized(lifecycleLock) {
            if (stopped) return
            stopped = true
            started = false
            val pair = startupJob to catalogUpdateJob
            startupJob = null
            catalogUpdateJob = null
            pair
        }
        jobsToCancel.first?.cancel()
        jobsToCancel.second?.cancel()
        if (castControllerDelegate.isInitialized()) {
            castControllerDelegate.value.release()
        }
        if (connectivityMonitorDelegate.isInitialized()) {
            connectivityMonitorDelegate.value.stop()
        }
        if (downloadRepositoryDelegate.isInitialized()) {
            downloadRepositoryDelegate.value.stopObservingMedia3()
        }
        if (contentRepositoryDelegate.isInitialized()) {
            contentRepositoryDelegate.value.stopListening()
        }
        if (sessionLifecycleCoordinatorDelegate.isInitialized()) {
            sessionLifecycleCoordinatorDelegate.value.stop()
        }
        if (authRepositoryDelegate.isInitialized()) {
            authRepositoryDelegate.value.stop()
        }
        appScope.cancel()
    }
}
