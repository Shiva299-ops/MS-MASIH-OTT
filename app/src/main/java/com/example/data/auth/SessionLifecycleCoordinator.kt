package com.example.data.auth

import com.example.domain.model.DeviceSessionRepository
import com.example.domain.model.MultiDeviceSessionPolicy
import com.example.domain.model.SessionAccountTransition
import com.example.domain.model.SessionRevocationEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates authentication lifecycle transitions with local/future-remote device session state.
 *
 * Guarantees:
 * - Reacts cleanly to GUEST_TO_ACCOUNT, ACCOUNT_TO_GUEST, and ACCOUNT_SWITCH transitions.
 * - Clears only remote `SERVER_VERIFIED` session cache and account-binding DataStore metadata
 *   on sign-out or account switch — never deletes local Guest Mode data or `installation_id`.
 * - Throttles future backend heartbeat syncs via [MultiDeviceSessionPolicy.shouldSendHeartbeat].
 * - Listens to dormant future revocation signals from [DeviceSessionRepository.remoteRevocationEvents]
 *   and forces safe local sign-out + notice when the backend explicitly revokes this installation.
 * - Performs zero simulated remote calls while the backend is unconnected.
 */
class SessionLifecycleCoordinator(
    private val authRepository: AuthRepository,
    private val deviceSessionRepository: DeviceSessionRepository,
    private val readLastBoundAccountUid: suspend () -> String?,
    private val writeLastBoundAccountUid: suspend (String?) -> Unit,
    private val readLastSessionSyncEpochMs: suspend () -> Long,
    private val writeLastSessionSyncEpochMs: suspend (Long) -> Unit,
    private val clearAccountSessionMetadata: suspend () -> Unit,
    private val heartbeatIntervalMs: Long = MultiDeviceSessionPolicy.DEFAULT_HEARTBEAT_INTERVAL_MS,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val lifecycleLock = Any()
    private var authCollectorJob: Job? = null
    private var revocationCollectorJob: Job? = null
    private var started = false
    private var lastObservedUid: String? = null

    private val _revocationNotice = MutableStateFlow<String?>(null)
    val revocationNotice: StateFlow<String?> = _revocationNotice.asStateFlow()

    fun start(scope: CoroutineScope) {
        synchronized(lifecycleLock) {
            if (started) return
            started = true
        }
        val newAuthJob = scope.launch {
            // Hydrate persisted last-bound UID so cross-restart account switches are detected safely.
            lastObservedUid = readLastBoundAccountUid()
            authRepository.currentUser.collect { user ->
                handleAccountState(user?.uid)
            }
        }
        val newRevocationJob = scope.launch {
            deviceSessionRepository.remoteRevocationEvents.collect { event ->
                if (event != null) {
                    handleRemoteRevocation(event)
                }
            }
        }
        synchronized(lifecycleLock) {
            if (!started) {
                newAuthJob.cancel()
                newRevocationJob.cancel()
                return
            }
            authCollectorJob = newAuthJob
            revocationCollectorJob = newRevocationJob
        }
    }

    fun stop() {
        val jobs = synchronized(lifecycleLock) {
            if (!started) return
            started = false
            val pair = authCollectorJob to revocationCollectorJob
            authCollectorJob = null
            revocationCollectorJob = null
            pair
        }
        jobs.first?.cancel()
        jobs.second?.cancel()
    }

    fun consumeRevocationNotice() {
        _revocationNotice.value = null
    }

    internal suspend fun handleAccountState(nextUid: String?) {
        try {
            val transition = MultiDeviceSessionPolicy.classifyAccountTransition(
                previousUid = lastObservedUid,
                nextUid = nextUid,
            )
            when (transition) {
                SessionAccountTransition.None -> {
                    deviceSessionRepository.bindAccount(nextUid)
                    maybeSyncHeartbeat(nextUid)
                }
                is SessionAccountTransition.GuestToAccount -> {
                    deviceSessionRepository.bindAccount(transition.newUid)
                    writeLastBoundAccountUid(transition.newUid)
                    lastObservedUid = transition.newUid
                    maybeSyncHeartbeat(transition.newUid)
                }
                is SessionAccountTransition.AccountToGuest -> {
                    deviceSessionRepository.clearRemoteSessionCache()
                    deviceSessionRepository.bindAccount(null)
                    clearAccountSessionMetadata()
                    lastObservedUid = null
                }
                is SessionAccountTransition.AccountSwitch -> {
                    // Purge previous account's verified remote devices before exposing the new account.
                    deviceSessionRepository.clearRemoteSessionCache()
                    clearAccountSessionMetadata()
                    deviceSessionRepository.bindAccount(transition.newUid)
                    writeLastBoundAccountUid(transition.newUid)
                    lastObservedUid = transition.newUid
                    maybeSyncHeartbeat(transition.newUid)
                }
            }
        } catch (e: CancellationException) {
            throw e
        }
    }

    internal suspend fun handleRemoteRevocation(event: SessionRevocationEvent) {
        val currentSnapshot = deviceSessionRepository.snapshot.value
        val currentInstallId = currentSnapshot.currentInstallationId
        val activeUid = authRepository.currentUser.value?.uid ?: lastObservedUid
        val targetsCurrentDevice = MultiDeviceSessionPolicy.isRevocationTargetingCurrentDevice(
            event = event,
            currentInstallationId = currentInstallId,
            activeAccountUid = activeUid,
        )
        deviceSessionRepository.consumeRemoteRevocationEvent()
        if (!targetsCurrentDevice) return

        // Revoked remotely: sign out locally, purge remote cache, preserve Guest Mode data.
        deviceSessionRepository.clearRemoteSessionCache()
        deviceSessionRepository.bindAccount(null)
        clearAccountSessionMetadata()
        lastObservedUid = null
        authRepository.signOut()
        _revocationNotice.value = event.reason.userMessage
    }

    private suspend fun maybeSyncHeartbeat(uid: String?) {
        if (uid.isNullOrBlank()) return
        val currentSnapshot = deviceSessionRepository.snapshot.value
        if (!currentSnapshot.isCloudSynced || !currentSnapshot.isRemoteAuthAvailable) return
        val lastSync = readLastSessionSyncEpochMs()
        val now = clock()
        if (MultiDeviceSessionPolicy.shouldSendHeartbeat(lastSync, now, heartbeatIntervalMs)) {
            deviceSessionRepository.refreshSessions()
            writeLastSessionSyncEpochMs(now)
        }
    }
}
