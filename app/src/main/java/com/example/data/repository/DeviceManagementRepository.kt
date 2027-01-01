package com.example.data.repository

import com.example.data.local.RegisteredDeviceDao
import com.example.data.local.RegisteredDeviceEntity
import com.example.domain.model.AccountSessionBinding
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceRegistrationSource
import com.example.domain.model.DeviceSession
import com.example.domain.model.DeviceSessionRepository
import com.example.domain.model.LocalGuestDeviceSessionRepository
import com.example.domain.model.MultiDeviceSessionPolicy
import com.example.domain.model.RemoteDeviceRegistryGateway
import com.example.domain.model.SessionRevocationEvent
import com.example.domain.model.TvMultiDevicePolicy
import com.example.domain.model.UnconnectedRemoteDeviceRegistryGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Room-backed local device registration repository prepared for future account backend sync.
 *
 * - Generates and reuses a privacy-safe non-hardware installation identifier.
 * - Stores local device metadata in Room (`registered_devices`, schema v16 unchanged).
 * - Clearly distinguishes local installation records from server-verified account devices.
 * - Protects the current device session from accidental removal.
 * - Supports safe account-binding transitions and sign-out remote cache cleanup without
 *   touching Guest Mode local data.
 * - Never invents secondary devices, online presence, timestamps, or subscription limits.
 */
class LocalDeviceSessionRepository(
    private val dao: RegisteredDeviceDao,
    private val installationIdProvider: suspend () -> String,
    private val currentPlatform: DevicePlatform = DevicePlatform.ANDROID_PHONE,
    private val currentDeviceModel: String = LocalGuestDeviceSessionRepository.defaultDeviceDisplayName(),
    private val currentOsVersion: String = LocalGuestDeviceSessionRepository.defaultOsVersion(),
    private val appVersion: String = "",
    private val remoteGateway: RemoteDeviceRegistryGateway = UnconnectedRemoteDeviceRegistryGateway(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : DeviceSessionRepository {

    private var cachedInstallationId: String = ""
    private var accountBinding: AccountSessionBinding = AccountSessionBinding.Guest
    private var lastSyncedEpochMs: Long = 0L
    private var maxDevicesLimit: Int? = null

    override val remoteRevocationEvents: StateFlow<SessionRevocationEvent?> =
        remoteGateway.revocationEvents

    private val _snapshot = MutableStateFlow(
        DeviceManagementSnapshot(
            sessions = emptyList(),
            isCloudSynced = remoteGateway.isBackendConfigured,
            maxDevicesLimit = null,
            statusNote = LOCAL_ONLY_STATUS_NOTE,
            isRemoteAuthAvailable = remoteGateway.isBackendConfigured && remoteGateway.isAuthenticated,
            currentInstallationId = "",
            accountBinding = AccountSessionBinding.Guest,
            lastSyncedEpochMs = 0L,
        ),
    )
    override val snapshot: StateFlow<DeviceManagementSnapshot> = _snapshot.asStateFlow()

    init {
        scope.launch {
            dao.observeAll().collect { entities ->
                publishEntities(entities)
            }
        }
    }

    private fun publishEntities(entities: List<RegisteredDeviceEntity>) {
        val now = clock()
        val domainSessions = entities.map { entity ->
            val base = DeviceSession(
                deviceId = entity.deviceId,
                deviceName = entity.deviceName,
                platform = DevicePlatform.fromId(entity.platformId),
                isCurrentDevice = entity.isCurrentDevice,
                lastActiveEpochMs = entity.lastActiveEpochMs,
                isLocalGuestOnly = entity.registrationSourceId == DeviceRegistrationSource.LOCAL_INSTALLATION.id,
                deviceModel = entity.deviceModel,
                osVersion = entity.osVersion,
                appVersion = entity.appVersion,
                registeredAtEpochMs = entity.registeredAtEpochMs,
                registrationSource = DeviceRegistrationSource.fromId(entity.registrationSourceId),
                isOnlineVerified = entity.isOnlineVerified,
            )
            base.copy(status = TvMultiDevicePolicy.resolveDeviceStatus(base, nowEpochMs = now))
        }
        val currentId = cachedInstallationId.ifBlank {
            domainSessions.firstOrNull { it.isCurrentDevice }?.deviceId.orEmpty()
        }
        val isCloudSynced = remoteGateway.isBackendConfigured
        val activeVerifiedCount = domainSessions.count { !it.isLocalRecord }
        _snapshot.value = DeviceManagementSnapshot(
            sessions = domainSessions,
            isCloudSynced = isCloudSynced,
            maxDevicesLimit = maxDevicesLimit,
            statusNote = when {
                isCloudSynced && accountBinding is AccountSessionBinding.Authenticated ->
                    CLOUD_CONNECTED_STATUS_NOTE
                accountBinding is AccountSessionBinding.Authenticated ->
                    SIGNED_IN_LOCAL_STATUS_NOTE
                else ->
                    LOCAL_ONLY_STATUS_NOTE
            },
            isRemoteAuthAvailable = isCloudSynced && remoteGateway.isAuthenticated,
            currentInstallationId = currentId,
            accountBinding = accountBinding,
            lastSyncedEpochMs = lastSyncedEpochMs,
            limitStatus = MultiDeviceSessionPolicy.evaluateDeviceLimit(
                activeVerifiedCount = activeVerifiedCount,
                maxDevicesLimit = maxDevicesLimit,
            ),
        )
    }

    override suspend fun ensureCurrentDeviceRegistered() {
        val installId = installationIdProvider().trim().ifBlank { TvMultiDevicePolicy.generateInstallationId() }
        cachedInstallationId = installId
        val now = clock()
        val existing = dao.getById(installId)
        dao.clearCurrentFlagExcept(installId)
        if (existing == null) {
            val entity = RegisteredDeviceEntity(
                deviceId = installId,
                deviceName = currentDeviceModel.ifBlank { "This Android Device" },
                platformId = currentPlatform.id,
                deviceModel = currentDeviceModel,
                osVersion = currentOsVersion,
                appVersion = appVersion,
                isCurrentDevice = true,
                registeredAtEpochMs = now,
                lastActiveEpochMs = now,
                registrationSourceId = DeviceRegistrationSource.LOCAL_INSTALLATION.id,
                isOnlineVerified = false,
            )
            dao.upsert(entity)
        } else {
            dao.refreshCurrentDevice(
                deviceId = installId,
                lastActiveEpochMs = now,
                appVersion = appVersion,
                osVersion = currentOsVersion,
                deviceModel = currentDeviceModel,
                platformId = currentPlatform.id,
            )
        }
        publishEntities(dao.getAll())
    }

    override suspend fun bindAccount(uid: String?) {
        val cleaned = uid?.trim()?.takeIf { it.isNotEmpty() }
        accountBinding = if (cleaned == null) {
            AccountSessionBinding.Guest
        } else {
            AccountSessionBinding.Authenticated(uid = cleaned, boundAtEpochMs = clock())
        }
        publishEntities(dao.getAll())
    }

    override suspend fun clearRemoteSessionCache() {
        dao.deleteNonCurrentBySource(DeviceRegistrationSource.SERVER_VERIFIED.id)
        dao.resetCurrentDeviceToLocal(DeviceRegistrationSource.LOCAL_INSTALLATION.id)
        lastSyncedEpochMs = 0L
        maxDevicesLimit = null
        publishEntities(dao.getAll())
    }

    override suspend fun refreshSessions() {
        ensureCurrentDeviceRegistered()
        if (remoteGateway.isBackendConfigured && remoteGateway.isAuthenticated) {
            val now = clock()
            val limit = remoteGateway.fetchConcurrentDeviceLimit()
            remoteGateway.fetchAccountDevices().onSuccess { remoteList ->
                val localCurrent = dao.getById(cachedInstallationId)?.let { entity ->
                    DeviceSession(
                        deviceId = entity.deviceId,
                        deviceName = entity.deviceName,
                        platform = DevicePlatform.fromId(entity.platformId),
                        isCurrentDevice = entity.isCurrentDevice,
                        lastActiveEpochMs = entity.lastActiveEpochMs,
                        isLocalGuestOnly = entity.registrationSourceId == DeviceRegistrationSource.LOCAL_INSTALLATION.id,
                        deviceModel = entity.deviceModel,
                        osVersion = entity.osVersion,
                        appVersion = entity.appVersion,
                        registeredAtEpochMs = entity.registeredAtEpochMs,
                        registrationSource = DeviceRegistrationSource.fromId(entity.registrationSourceId),
                        isOnlineVerified = entity.isOnlineVerified,
                    )
                }
                val merged = MultiDeviceSessionPolicy.mergeSessions(
                    localCurrent = localCurrent,
                    remoteSessions = remoteList,
                    currentInstallationId = cachedInstallationId,
                    nowEpochMs = now,
                )
                merged.forEach { session ->
                    dao.upsert(
                        RegisteredDeviceEntity(
                            deviceId = session.deviceId,
                            deviceName = session.deviceName,
                            platformId = session.platform.id,
                            deviceModel = session.deviceModel,
                            osVersion = session.osVersion,
                            appVersion = session.appVersion,
                            isCurrentDevice = session.isCurrentDevice,
                            registeredAtEpochMs = session.registeredAtEpochMs,
                            lastActiveEpochMs = session.lastActiveEpochMs,
                            registrationSourceId = session.registrationSource.id,
                            isOnlineVerified = session.isOnlineVerified,
                        ),
                    )
                }
                lastSyncedEpochMs = now
            }
            maxDevicesLimit = limit
            publishEntities(dao.getAll())
        }
    }

    override suspend fun renameDevice(deviceId: String, newName: String): Result<Unit> {
        val sanitized = TvMultiDevicePolicy.sanitizeDeviceName(newName)
            ?: return Result.failure(
                IllegalArgumentException(
                    "Enter a device name between ${TvMultiDevicePolicy.MIN_DEVICE_NAME_LENGTH} and ${TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH} characters.",
                ),
            )
        val target = dao.getById(deviceId)
            ?: return Result.failure(IllegalArgumentException("Device record not found."))
        if (target.registrationSourceId == DeviceRegistrationSource.SERVER_VERIFIED.id &&
            remoteGateway.isBackendConfigured && remoteGateway.isAuthenticated
        ) {
            val remoteResult = remoteGateway.renameRemoteDevice(deviceId, sanitized)
            if (remoteResult.isFailure) return remoteResult
        }
        dao.updateDeviceName(deviceId, sanitized)
        publishEntities(dao.getAll())
        return Result.success(Unit)
    }

    override suspend fun removeDevice(deviceId: String): Result<Unit> {
        val target = dao.getById(deviceId)
            ?: return Result.failure(IllegalArgumentException("Device record not found."))
        if (target.isCurrentDevice) {
            return Result.failure(
                IllegalStateException("This current device is protected and cannot be removed."),
            )
        }
        if (target.registrationSourceId == DeviceRegistrationSource.SERVER_VERIFIED.id) {
            if (!remoteGateway.isBackendConfigured || !remoteGateway.isAuthenticated) {
                return Result.failure(
                    IllegalStateException("Removing a verified account device requires an active backend connection."),
                )
            }
            val remoteResult = remoteGateway.removeRemoteDevice(deviceId)
            if (remoteResult.isFailure) return remoteResult
        }
        dao.deleteById(deviceId)
        publishEntities(dao.getAll())
        return Result.success(Unit)
    }

    override suspend fun signOutDevice(deviceId: String): Result<Unit> {
        val target = dao.getById(deviceId)
            ?: return Result.failure(IllegalArgumentException("Device record not found."))
        if (target.isCurrentDevice) {
            return Result.failure(
                IllegalStateException("Remote sign-out is not used for the current device session."),
            )
        }
        if (!remoteGateway.isBackendConfigured || !remoteGateway.isAuthenticated) {
            return Result.failure(
                IllegalStateException("Remote sign-out requires authentication and a connected session backend."),
            )
        }
        if (target.registrationSourceId != DeviceRegistrationSource.SERVER_VERIFIED.id) {
            return Result.failure(
                IllegalStateException("Only server-verified account sessions can be signed out remotely."),
            )
        }
        val result = remoteGateway.signOutRemoteDevice(deviceId)
        if (result.isSuccess) {
            dao.deleteById(deviceId)
            publishEntities(dao.getAll())
        }
        return result
    }

    override suspend fun signOutAllOtherDevices(): Result<Int> {
        if (!remoteGateway.isBackendConfigured || !remoteGateway.isAuthenticated) {
            return Result.failure(
                IllegalStateException("Signing out other devices requires authentication and a connected session backend."),
            )
        }
        val currentSnapshot = _snapshot.value
        val otherVerifiedCount = MultiDeviceSessionPolicy.countOtherVerifiedDevices(currentSnapshot.sessions)
        if (otherVerifiedCount == 0) {
            return Result.failure(
                IllegalStateException("No other verified account devices are signed in."),
            )
        }
        val currentId = cachedInstallationId.ifBlank { currentSnapshot.currentInstallationId }
        val result = remoteGateway.signOutAllOtherDevices(currentId)
        if (result.isSuccess) {
            dao.deleteNonCurrentBySource(DeviceRegistrationSource.SERVER_VERIFIED.id)
            publishEntities(dao.getAll())
        }
        return result
    }

    override fun consumeRemoteRevocationEvent() {
        remoteGateway.clearRevocationEvent()
    }

    companion object {
        const val LOCAL_ONLY_STATUS_NOTE =
            "Local device registration active · Records below are stored on this device only and are not server-verified account devices."
        const val SIGNED_IN_LOCAL_STATUS_NOTE =
            "Signed in · Account device sync and remote sign-out stay disabled until the session backend is connected."
        const val CLOUD_CONNECTED_STATUS_NOTE =
            "Connected to account session registry · Showing registered devices for your unified profile."
    }
}
