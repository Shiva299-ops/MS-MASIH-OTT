package com.example.domain.model

/**
 * Represents whether the current device session is operating in local Guest Mode
 * or bound to an authenticated account UID.
 *
 * Only stores an opaque account UID — never credentials, passwords, or tokens.
 */
sealed interface AccountSessionBinding {
    data object Guest : AccountSessionBinding

    data class Authenticated(
        val uid: String,
        val boundAtEpochMs: Long = 0L,
    ) : AccountSessionBinding

    val uidOrNull: String?
        get() = (this as? Authenticated)?.uid
}

/**
 * Deterministic transition between authentication states observed by [SessionLifecycleCoordinator].
 */
sealed interface SessionAccountTransition {
    data object None : SessionAccountTransition
    data class GuestToAccount(val newUid: String) : SessionAccountTransition
    data class AccountToGuest(val previousUid: String) : SessionAccountTransition
    data class AccountSwitch(val previousUid: String, val newUid: String) : SessionAccountTransition
}

/**
 * Reason supplied by a future live backend when revoking a device session.
 */
enum class SessionRevocationReason(val id: String, val userMessage: String) {
    REMOTE_SIGN_OUT(
        id = "remote_sign_out",
        userMessage = "This device was signed out remotely. Continuing in Guest Mode.",
    ),
    SIGN_OUT_OTHER_DEVICES(
        id = "sign_out_other_devices",
        userMessage = "Your account signed out all other devices. Continuing in Guest Mode.",
    ),
    ACCOUNT_DISABLED(
        id = "account_disabled",
        userMessage = "This account session is no longer active. Continuing in Guest Mode.",
    ),
    UNKNOWN(
        id = "unknown",
        userMessage = "Your session ended. Continuing in Guest Mode.",
    );

    companion object {
        fun fromId(raw: String?): SessionRevocationReason =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

/**
 * Event contract emitted by a future live backend when a device session is revoked.
 * Remains dormant while the backend is unconnected.
 */
data class SessionRevocationEvent(
    val targetDeviceId: String,
    val accountUid: String? = null,
    val reason: SessionRevocationReason = SessionRevocationReason.UNKNOWN,
    val revokedAtEpochMs: Long = 0L,
)

/**
 * Backend-driven concurrent session limit classification.
 * Never invents a numeric cap when [maxDevicesLimit] is null.
 */
enum class DeviceLimitStatus {
    NOT_SPECIFIED,
    WITHIN_LIMIT,
    AT_LIMIT,
    OVER_LIMIT,
}

/**
 * Pure, deterministic domain policies for Multi-Device Login and Session Management.
 * Safe to invoke on the JVM with no Android or Firebase dependencies.
 */
object MultiDeviceSessionPolicy {
    const val DEFAULT_HEARTBEAT_INTERVAL_MS: Long = 15L * 60L * 1000L

    /**
     * Classifies an authentication transition from [previousUid] to [nextUid].
     * Blank or whitespace-only UIDs are normalized to null (Guest Mode).
     */
    fun classifyAccountTransition(
        previousUid: String?,
        nextUid: String?,
    ): SessionAccountTransition {
        val prev = previousUid?.trim()?.takeIf { it.isNotEmpty() }
        val next = nextUid?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            prev == next -> SessionAccountTransition.None
            prev == null && next != null -> SessionAccountTransition.GuestToAccount(next)
            prev != null && next == null -> SessionAccountTransition.AccountToGuest(prev)
            else -> SessionAccountTransition.AccountSwitch(previousUid = prev!!, newUid = next!!)
        }
    }

    /**
     * Throttles future backend heartbeat writes to at most once per [intervalMs].
     */
    fun shouldSendHeartbeat(
        lastSentEpochMs: Long,
        nowEpochMs: Long,
        intervalMs: Long = DEFAULT_HEARTBEAT_INTERVAL_MS,
    ): Boolean {
        if (nowEpochMs <= 0L) return false
        if (lastSentEpochMs <= 0L) return true
        if (intervalMs <= 0L) return true
        if (nowEpochMs < lastSentEpochMs) return false
        return (nowEpochMs - lastSentEpochMs) >= intervalMs
    }

    /**
     * Merges local installation authority with server-verified remote sessions.
     *
     * - The local record matching [currentInstallationId] remains strictly authoritative
     *   for `isCurrentDevice = true`.
     * - Remote sessions never override another device into `isCurrentDevice = true`.
     * - Duplicate IDs resolve in favor of the merged current record when matching this installation,
     *   or the server-verified record for other devices.
     * - Orders current device first, then most recently active descending.
     */
    fun mergeSessions(
        localCurrent: DeviceSession?,
        remoteSessions: List<DeviceSession>,
        currentInstallationId: String,
        nowEpochMs: Long = 0L,
    ): List<DeviceSession> {
        val installId = currentInstallationId.trim()
        val byId = LinkedHashMap<String, DeviceSession>()

        if (localCurrent != null) {
            val normalizedLocal = localCurrent.copy(
                isCurrentDevice = installId.isBlank() || localCurrent.deviceId == installId,
                registrationSource = localCurrent.registrationSource,
            )
            byId[normalizedLocal.deviceId] = if (nowEpochMs > 0L) {
                normalizedLocal.copy(
                    status = TvMultiDevicePolicy.resolveDeviceStatus(normalizedLocal, nowEpochMs = nowEpochMs),
                )
            } else {
                normalizedLocal
            }
        }

        remoteSessions.forEach { remote ->
            if (remote.deviceId.isBlank()) return@forEach
            val isThisInstallation = installId.isNotEmpty() && remote.deviceId == installId
            val existingLocal = byId[remote.deviceId]
            val normalizedRemote = if (isThisInstallation && existingLocal != null) {
                existingLocal.copy(
                    deviceName = existingLocal.deviceName.ifBlank { remote.deviceName },
                    deviceModel = existingLocal.deviceModel.ifBlank { remote.deviceModel },
                    osVersion = existingLocal.osVersion.ifBlank { remote.osVersion },
                    appVersion = existingLocal.appVersion.ifBlank { remote.appVersion },
                    registeredAtEpochMs = if (existingLocal.hasRegisteredTimestamp) {
                        existingLocal.registeredAtEpochMs
                    } else {
                        remote.registeredAtEpochMs
                    },
                    lastActiveEpochMs = maxOf(existingLocal.lastActiveEpochMs, remote.lastActiveEpochMs),
                    isCurrentDevice = true,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    isLocalGuestOnly = false,
                    isOnlineVerified = remote.isOnlineVerified,
                )
            } else {
                remote.copy(
                    isCurrentDevice = isThisInstallation,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    isLocalGuestOnly = false,
                )
            }
            byId[normalizedRemote.deviceId] = if (nowEpochMs > 0L) {
                normalizedRemote.copy(
                    status = TvMultiDevicePolicy.resolveDeviceStatus(normalizedRemote, nowEpochMs = nowEpochMs),
                )
            } else {
                normalizedRemote
            }
        }

        return byId.values.sortedWith(
            compareByDescending<DeviceSession> { it.isCurrentDevice }
                .thenByDescending { it.lastActiveEpochMs },
        )
    }

    /**
     * Returns true strictly when all prerequisites for bulk remote sign-out are satisfied:
     * connected backend, authenticated remote session, signed-in user, and at least one
     * other server-verified session.
     */
    fun canSignOutAllOtherDevices(
        sessions: List<DeviceSession>,
        isCloudSynced: Boolean,
        isRemoteAuthAvailable: Boolean,
        isSignedIn: Boolean = isRemoteAuthAvailable,
    ): Boolean {
        if (!isCloudSynced || !isRemoteAuthAvailable || !isSignedIn) return false
        return sessions.any { other ->
            !other.isCurrentDevice &&
                other.registrationSource == DeviceRegistrationSource.SERVER_VERIFIED
        }
    }

    /**
     * Counts non-current server-verified devices eligible for remote sign-out.
     */
    fun countOtherVerifiedDevices(sessions: List<DeviceSession>): Int =
        sessions.count { session ->
            !session.isCurrentDevice &&
                session.registrationSource == DeviceRegistrationSource.SERVER_VERIFIED
        }

    /**
     * Evaluates backend-supplied concurrent device limits honestly.
     * Returns [DeviceLimitStatus.NOT_SPECIFIED] when [maxDevicesLimit] is null or <= 0.
     */
    fun evaluateDeviceLimit(
        activeVerifiedCount: Int,
        maxDevicesLimit: Int?,
    ): DeviceLimitStatus {
        if (maxDevicesLimit == null || maxDevicesLimit <= 0) return DeviceLimitStatus.NOT_SPECIFIED
        return when {
            activeVerifiedCount < maxDevicesLimit -> DeviceLimitStatus.WITHIN_LIMIT
            activeVerifiedCount == maxDevicesLimit -> DeviceLimitStatus.AT_LIMIT
            else -> DeviceLimitStatus.OVER_LIMIT
        }
    }

    /**
     * Determines whether a future backend [event] revokes the current installation's session.
     */
    fun isRevocationTargetingCurrentDevice(
        event: SessionRevocationEvent?,
        currentInstallationId: String,
        activeAccountUid: String?,
    ): Boolean {
        if (event == null) return false
        val installId = currentInstallationId.trim()
        if (installId.isEmpty() || event.targetDeviceId.trim() != installId) return false
        val eventUid = event.accountUid?.trim()?.takeIf { it.isNotEmpty() }
        val currentUid = activeAccountUid?.trim()?.takeIf { it.isNotEmpty() }
        return eventUid == null || currentUid == null || eventUid == currentUid
    }
}
