package com.example.domain.model

import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Honest Cast availability state.
 * The player MUST hide the Cast button completely when state is [Unavailable].
 */
sealed interface CastAvailabilityState {
    data object Unavailable : CastAvailabilityState
    data object NoDevicesFound : CastAvailabilityState
    data class Available(val deviceNames: List<String>) : CastAvailabilityState
    data class Connecting(val deviceName: String) : CastAvailabilityState
    data class Connected(val deviceName: String) : CastAvailabilityState
    data class Error(val message: String) : CastAvailabilityState

    val shouldShowCastButton: Boolean
        get() = this is Available || this is Connecting || this is Connected
}

/**
 * Abstraction over official Google Cast SDK integration (`media3-cast` + Google Cast Framework).
 */
interface CastController {
    val state: StateFlow<CastAvailabilityState>
    val isCastSdkIntegrated: Boolean

    val devices: StateFlow<List<CastDeviceInfo>>
        get() = MutableStateFlow(emptyList())

    val playbackState: StateFlow<CastPlaybackState>
        get() = MutableStateFlow(CastPlaybackState())

    val handbackEvent: StateFlow<CastHandbackEvent?>
        get() = MutableStateFlow(null)

    fun startDiscovery() = Unit
    fun stopDiscovery() = Unit
    fun refreshDevices() = Unit

    fun connect(deviceName: String): Result<Unit>
    fun connectDevice(deviceId: String, pendingPayload: CastMediaPayload? = null): Result<Unit> =
        connect(deviceId)

    fun loadMedia(payload: CastMediaPayload): Result<Unit> =
        Result.failure(IllegalStateException("Google Cast is unavailable in this build."))

    fun play() = Unit
    fun pause() = Unit
    fun togglePlayPause() = Unit
    fun seekTo(positionMs: Long) = Unit
    fun seekBy(deltaMs: Long) = Unit
    fun setVolume(volume: Float) = Unit
    fun setMuted(muted: Boolean) = Unit
    fun toggleMute() = Unit
    fun selectTextTrack(trackId: Long?) = Unit
    fun selectAudioTrack(trackId: Long) = Unit
    fun clearHandbackEvent() = Unit
    fun clearError() = Unit
    fun disconnect()
    fun release() = Unit
}

/**
 * Honest default controller used when Google Cast SDK / Play Services are unavailable.
 */
class UnavailableCastController : CastController {
    private val _state = MutableStateFlow<CastAvailabilityState>(CastAvailabilityState.Unavailable)
    override val state: StateFlow<CastAvailabilityState> = _state.asStateFlow()
    override val isCastSdkIntegrated: Boolean = false

    override fun connect(deviceName: String): Result<Unit> =
        Result.failure(IllegalStateException("Google Cast is unavailable in this build."))

    override fun disconnect() = Unit
}

/**
 * Secure TV Activation workflow state.
 * Never stores account passwords on the TV and never simulates successful pairing.
 */
sealed interface TvActivationState {
    data class NotConfigured(
        val reason: String = "Backend activation service is not connected in this build.",
    ) : TvActivationState

    data object RequestingCode : TvActivationState

    data class WaitingForApproval(
        val code: String,
        val verificationUrl: String,
        val issuedAtEpochMs: Long,
        val expiresAtEpochMs: Long,
        val used: Boolean = false,
        val pollIntervalMs: Long = TvActivationCodePolicy.DEFAULT_POLL_INTERVAL_MS,
        val qrDeepLinkUrl: String = "",
    ) : TvActivationState {
        fun isExpired(nowEpochMs: Long): Boolean = nowEpochMs >= expiresAtEpochMs
        fun isUsable(nowEpochMs: Long): Boolean = code.isNotBlank() && !used && !isExpired(nowEpochMs)
    }

    data class Authorized(val deviceSessionId: String) : TvActivationState
    data object Expired : TvActivationState
    data class Error(val message: String) : TvActivationState
}

/**
 * Contract for a future secure backend TV activation service (Firebase Cloud Functions + Firestore).
 */
interface TvActivationGateway {
    val state: StateFlow<TvActivationState>
    val pairingInputState: StateFlow<TvPairingInputState>
        get() = MutableStateFlow(TvPairingInputState.Idle)
    val isBackendConfigured: Boolean
    suspend fun requestActivationCode()
    suspend fun pollApprovalStatus()
    suspend fun lookupCode(rawCode: String): Result<TvPairingPreview> =
        Result.failure(IllegalStateException("TV code verification requires a connected backend."))
    suspend fun approveCode(rawCode: String, deviceLabel: String = ""): Result<Unit> =
        Result.failure(IllegalStateException("TV code approval requires authentication and a connected backend."))
    fun resetPairingInput() = Unit
    fun cancel()
}

/**
 * Honest default gateway: never generates fake codes and never reports fake activation success.
 */
class PreviewOnlyTvActivationGateway : TvActivationGateway {
    private val _state = MutableStateFlow<TvActivationState>(TvActivationState.NotConfigured())
    override val state: StateFlow<TvActivationState> = _state.asStateFlow()
    private val _pairingInputState = MutableStateFlow<TvPairingInputState>(TvPairingInputState.Idle)
    override val pairingInputState: StateFlow<TvPairingInputState> = _pairingInputState.asStateFlow()
    override val isBackendConfigured: Boolean = false

    override suspend fun requestActivationCode() {
        _state.value = TvActivationState.NotConfigured(
            "Single-use TV activation codes require a connected Firebase project and secure server verification endpoint.",
        )
    }

    override suspend fun pollApprovalStatus() {
        _state.value = TvActivationState.NotConfigured()
    }

    override suspend fun lookupCode(rawCode: String): Result<TvPairingPreview> {
        val message = "TV code verification requires a connected Firebase backend and Cloud Functions endpoint."
        _pairingInputState.value = TvPairingInputState.Unavailable(message)
        return Result.failure(IllegalStateException(message))
    }

    override suspend fun approveCode(rawCode: String, deviceLabel: String): Result<Unit> {
        val message = "TV pairing approval requires Google Sign-In and a connected verification backend."
        _pairingInputState.value = TvPairingInputState.Unavailable(message)
        return Result.failure(IllegalStateException(message))
    }

    override fun resetPairingInput() {
        _pairingInputState.value = TvPairingInputState.Idle
    }

    override fun cancel() {
        _state.value = TvActivationState.NotConfigured()
        _pairingInputState.value = TvPairingInputState.Idle
    }
}

enum class DevicePlatform(val id: String, val label: String) {
    ANDROID_PHONE("android_phone", "Android Mobile"),
    ANDROID_TABLET("android_tablet", "Android Tablet"),
    ANDROID_TV("android_tv", "Android TV"),
    GOOGLE_TV("google_tv", "Google TV"),
    WEB("web", "Web Browser"),
    OTHER("other", "Authorized Device");

    companion object {
        fun fromId(raw: String?): DevicePlatform =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class DeviceStatus(val id: String, val label: String) {
    CURRENT_DEVICE("current_device", "Current Device"),
    ACTIVE("active", "Active"),
    INACTIVE("inactive", "Inactive"),
    LAST_ACTIVE("last_active", "Last Active"),
    UNKNOWN("unknown", "Status Unavailable"),
}

enum class DeviceRegistrationSource(val id: String, val label: String) {
    LOCAL_INSTALLATION("local_installation", "Local Device"),
    SERVER_VERIFIED("server_verified", "Verified Account Device");

    companion object {
        fun fromId(raw: String?): DeviceRegistrationSource =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: LOCAL_INSTALLATION
    }
}

/**
 * Represents a device registered locally on this installation or verified by a future account backend.
 * Never stores hardware identifiers (IMEI, MAC, serial, ANDROID_ID) or personal credentials.
 */
data class DeviceSession(
    val deviceId: String,
    val deviceName: String,
    val platform: DevicePlatform,
    val isCurrentDevice: Boolean,
    val lastActiveEpochMs: Long,
    val isLocalGuestOnly: Boolean = false,
    val deviceModel: String = "",
    val osVersion: String = "",
    val appVersion: String = "",
    val registeredAtEpochMs: Long = 0L,
    val registrationSource: DeviceRegistrationSource = if (isLocalGuestOnly) {
        DeviceRegistrationSource.LOCAL_INSTALLATION
    } else {
        DeviceRegistrationSource.SERVER_VERIFIED
    },
    val status: DeviceStatus = if (isCurrentDevice) {
        DeviceStatus.CURRENT_DEVICE
    } else if (lastActiveEpochMs > 0L) {
        DeviceStatus.LAST_ACTIVE
    } else {
        DeviceStatus.UNKNOWN
    },
    val isOnlineVerified: Boolean = false,
) {
    val hasLastActiveTimestamp: Boolean get() = lastActiveEpochMs > 0L
    val hasRegisteredTimestamp: Boolean get() = registeredAtEpochMs > 0L
    val isLocalRecord: Boolean get() = registrationSource == DeviceRegistrationSource.LOCAL_INSTALLATION
}

data class DeviceManagementSnapshot(
    val sessions: List<DeviceSession>,
    val isCloudSynced: Boolean,
    val maxDevicesLimit: Int? = null, // Null means backend has not specified a limit — never invent one.
    val statusNote: String,
    val isRemoteAuthAvailable: Boolean = false,
    val currentInstallationId: String = "",
    val accountBinding: AccountSessionBinding = AccountSessionBinding.Guest,
    val lastSyncedEpochMs: Long = 0L,
    val limitStatus: DeviceLimitStatus = MultiDeviceSessionPolicy.evaluateDeviceLimit(
        activeVerifiedCount = sessions.count { !it.isLocalRecord },
        maxDevicesLimit = maxDevicesLimit,
    ),
) {
    val localDeviceCount: Int get() = sessions.count { it.isLocalRecord }
    val verifiedRemoteDeviceCount: Int get() = MultiDeviceSessionPolicy.countOtherVerifiedDevices(sessions)
    val canSignOutOtherDevices: Boolean
        get() = MultiDeviceSessionPolicy.canSignOutAllOtherDevices(
            sessions = sessions,
            isCloudSynced = isCloudSynced,
            isRemoteAuthAvailable = isRemoteAuthAvailable,
            isSignedIn = accountBinding is AccountSessionBinding.Authenticated,
        )
}

/**
 * Future backend-ready contract for account-based device registration, server-side device lists,
 * remote device logout, account session management, and subscription-driven concurrent limits.
 */
interface RemoteDeviceRegistryGateway {
    val isBackendConfigured: Boolean
    val isAuthenticated: Boolean
    val revocationEvents: StateFlow<SessionRevocationEvent?>
        get() = MutableStateFlow(null)

    suspend fun registerDevice(device: DeviceSession): Result<DeviceSession>
    suspend fun fetchAccountDevices(): Result<List<DeviceSession>>
    suspend fun renameRemoteDevice(deviceId: String, newName: String): Result<Unit>
    suspend fun removeRemoteDevice(deviceId: String): Result<Unit>
    suspend fun signOutRemoteDevice(deviceId: String): Result<Unit>
    suspend fun signOutAllOtherDevices(currentDeviceId: String): Result<Int> =
        Result.failure(IllegalStateException("Signing out other devices requires authentication and a connected backend."))
    suspend fun fetchConcurrentDeviceLimit(): Int?
    fun clearRevocationEvent() = Unit
}

/**
 * Honest default gateway when no account backend or Firebase project is connected.
 * Never simulates server sync, remote logout, revocation events, or subscription device limits.
 */
class UnconnectedRemoteDeviceRegistryGateway : RemoteDeviceRegistryGateway {
    private val _revocationEvents = MutableStateFlow<SessionRevocationEvent?>(null)
    override val revocationEvents: StateFlow<SessionRevocationEvent?> = _revocationEvents.asStateFlow()
    override val isBackendConfigured: Boolean = false
    override val isAuthenticated: Boolean = false

    override suspend fun registerDevice(device: DeviceSession): Result<DeviceSession> =
        Result.failure(IllegalStateException("Account device registration requires a connected backend."))

    override suspend fun fetchAccountDevices(): Result<List<DeviceSession>> =
        Result.failure(IllegalStateException("Server-side device list requires a connected backend."))

    override suspend fun renameRemoteDevice(deviceId: String, newName: String): Result<Unit> =
        Result.failure(IllegalStateException("Remote device renaming requires a connected backend."))

    override suspend fun removeRemoteDevice(deviceId: String): Result<Unit> =
        Result.failure(IllegalStateException("Remote device removal requires a connected account backend."))

    override suspend fun signOutRemoteDevice(deviceId: String): Result<Unit> =
        Result.failure(IllegalStateException("Remote session sign-out requires authentication and a connected backend."))

    override suspend fun signOutAllOtherDevices(currentDeviceId: String): Result<Int> =
        Result.failure(IllegalStateException("Signing out other devices requires authentication and a connected backend."))

    override suspend fun fetchConcurrentDeviceLimit(): Int? = null
}

/**
 * Repository contract for multi-device session listing, renaming, local/remote removal,
 * account-binding cache cleanup, and future remote session sign-out.
 */
interface DeviceSessionRepository {
    val snapshot: StateFlow<DeviceManagementSnapshot>
    val remoteRevocationEvents: StateFlow<SessionRevocationEvent?>
        get() = MutableStateFlow(null)

    suspend fun ensureCurrentDeviceRegistered() = refreshSessions()
    suspend fun refreshSessions()
    suspend fun bindAccount(uid: String?) = Unit
    suspend fun clearRemoteSessionCache() = Unit
    suspend fun renameDevice(deviceId: String, newName: String): Result<Unit> =
        Result.failure(IllegalStateException("Device renaming is unavailable."))
    suspend fun removeDevice(deviceId: String): Result<Unit>
    suspend fun signOutDevice(deviceId: String): Result<Unit> =
        Result.failure(IllegalStateException("Remote sign-out requires authentication and a connected backend."))
    suspend fun signOutAllOtherDevices(): Result<Int> =
        Result.failure(IllegalStateException("Signing out other devices requires authentication and a connected backend."))
    fun consumeRemoteRevocationEvent() = Unit
}

/**
 * Honest in-memory local-only implementation retained for lightweight tests and fallback usage.
 */
class LocalGuestDeviceSessionRepository(
    currentDeviceName: String = defaultDeviceDisplayName(),
    currentPlatform: DevicePlatform = DevicePlatform.ANDROID_PHONE,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : DeviceSessionRepository {

    private val currentSession = DeviceSession(
        deviceId = "local_current_device",
        deviceName = currentDeviceName.ifBlank { "This Android Device" },
        platform = currentPlatform,
        isCurrentDevice = true,
        lastActiveEpochMs = clock(),
        isLocalGuestOnly = true,
        deviceModel = defaultDeviceDisplayName(),
        osVersion = defaultOsVersion(),
        registeredAtEpochMs = clock(),
        registrationSource = DeviceRegistrationSource.LOCAL_INSTALLATION,
        status = DeviceStatus.CURRENT_DEVICE,
    )

    private val _snapshot = MutableStateFlow(
        DeviceManagementSnapshot(
            sessions = listOf(currentSession),
            isCloudSynced = false,
            maxDevicesLimit = null,
            statusNote = "Local device record only · Server-verified multi-device sessions require connecting an account backend.",
            isRemoteAuthAvailable = false,
            currentInstallationId = currentSession.deviceId,
        ),
    )
    override val snapshot: StateFlow<DeviceManagementSnapshot> = _snapshot.asStateFlow()

    override suspend fun refreshSessions() {
        _snapshot.value = _snapshot.value.copy(
            sessions = listOf(currentSession.copy(lastActiveEpochMs = clock())),
        )
    }

    override suspend fun renameDevice(deviceId: String, newName: String): Result<Unit> {
        val sanitized = TvMultiDevicePolicy.sanitizeDeviceName(newName)
            ?: return Result.failure(IllegalArgumentException("Enter a device name between 2 and 40 characters."))
        val target = _snapshot.value.sessions.firstOrNull { it.deviceId == deviceId }
            ?: return Result.failure(IllegalArgumentException("Device record not found."))
        _snapshot.value = _snapshot.value.copy(
            sessions = _snapshot.value.sessions.map {
                if (it.deviceId == target.deviceId) it.copy(deviceName = sanitized) else it
            },
        )
        return Result.success(Unit)
    }

    override suspend fun removeDevice(deviceId: String): Result<Unit> {
        val target = _snapshot.value.sessions.firstOrNull { it.deviceId == deviceId }
            ?: return Result.failure(IllegalArgumentException("Device session not found."))
        if (target.isCurrentDevice) {
            return Result.failure(IllegalStateException("This current device is protected from removal."))
        }
        return Result.failure(IllegalStateException("Remote device removal requires a connected account backend."))
    }

    companion object {
        fun defaultDeviceDisplayName(): String {
            val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            val model = Build.MODEL?.trim().orEmpty()
            return listOf(manufacturer, model).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { "This Android Device" }
        }

        fun defaultOsVersion(): String {
            val release = Build.VERSION.RELEASE?.trim().orEmpty()
            return if (release.isNotBlank()) "Android $release (API ${Build.VERSION.SDK_INT})" else "API ${Build.VERSION.SDK_INT}"
        }
    }
}

/**
 * Pure domain policies for TV activation security, multi-device management, and ABR selection state.
 */
object TvMultiDevicePolicy {
    const val MIN_DEVICE_NAME_LENGTH = 2
    const val MAX_DEVICE_NAME_LENGTH = 40
    const val INACTIVE_THRESHOLD_MS = 30L * 24L * 60L * 60L * 1000L

    fun canActivateWithCode(state: TvActivationState, nowEpochMs: Long): Boolean =
        state is TvActivationState.WaitingForApproval && state.isUsable(nowEpochMs)

    fun canRemotelyRemove(session: DeviceSession, isCloudSynced: Boolean): Boolean =
        !session.isCurrentDevice && isCloudSynced

    fun canRemoveLocalRecord(session: DeviceSession): Boolean =
        !session.isCurrentDevice && session.registrationSource == DeviceRegistrationSource.LOCAL_INSTALLATION

    fun canRemoveDevice(session: DeviceSession, isCloudSynced: Boolean): Boolean =
        canRemoveLocalRecord(session) || canRemotelyRemove(session, isCloudSynced)

    fun canSignOutRemotely(session: DeviceSession, isRemoteAuthAvailable: Boolean): Boolean =
        !session.isCurrentDevice &&
            isRemoteAuthAvailable &&
            session.registrationSource == DeviceRegistrationSource.SERVER_VERIFIED

    fun shouldShowDeviceLimit(limit: Int?): Boolean = limit != null && limit > 0

    fun sanitizeDeviceName(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length < MIN_DEVICE_NAME_LENGTH) return null
        return cleaned.take(MAX_DEVICE_NAME_LENGTH)
    }

    /**
     * Resolves device status strictly from factual fields — never invents online status
     * or timestamps for devices that have not reported to a server.
     */
    fun resolveDeviceStatus(
        session: DeviceSession,
        nowEpochMs: Long,
        inactiveThresholdMs: Long = INACTIVE_THRESHOLD_MS,
    ): DeviceStatus = when {
        session.isCurrentDevice -> DeviceStatus.CURRENT_DEVICE
        session.isOnlineVerified -> DeviceStatus.ACTIVE
        !session.hasLastActiveTimestamp -> DeviceStatus.UNKNOWN
        nowEpochMs > session.lastActiveEpochMs &&
            (nowEpochMs - session.lastActiveEpochMs) >= inactiveThresholdMs -> DeviceStatus.INACTIVE
        else -> DeviceStatus.LAST_ACTIVE
    }

    fun generateInstallationId(): String =
        "inst_${java.util.UUID.randomUUID()}"

    /**
     * Pure helper to determine whether video playback is currently in Auto (Adaptive) mode.
     * Auto is selected when no explicit manual video track override exists.
     */
    fun isAutoVideoQualitySelected(hasExplicitVideoOverride: Boolean): Boolean = !hasExplicitVideoOverride
}
