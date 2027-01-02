package com.example.domain.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe holder for the currently active viewer data owner UID.
 *
 * Defaults to [DataOwnerPolicy.LOCAL_GUEST_OWNER_UID] and permits only valid viewer owners:
 * exact [DataOwnerPolicy.LOCAL_GUEST_OWNER_UID] or a valid, unaltered Firebase UID.
 * Reserved internal owners ([DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID] and
 * [DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID]) and blank/invalid UIDs are rejected safely.
 */
class ActiveOwnerProvider(
    initialOwnerUid: String = DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
) {
    private val lock = Any()
    private val initialResolved = initialOwnerUid.takeIf {
        DataOwnerPolicy.isValidViewerOwnerUid(it)
    } ?: DataOwnerPolicy.LOCAL_GUEST_OWNER_UID

    private val _ownerUid = MutableStateFlow(initialResolved)
    val ownerUid: StateFlow<String> = _ownerUid.asStateFlow()

    val currentOwnerUid: String
        get() = _ownerUid.value

    /**
     * Synchronously switches the active viewer owner to [candidateOwnerUid] if valid.
     *
     * Rejects [DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID],
     * [DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID], and blank/invalid UIDs without changing
     * the currently active owner.
     *
     * @return `true` if the owner was accepted; `false` if rejected.
     */
    fun switchOwner(candidateOwnerUid: String): Boolean = synchronized(lock) {
        if (!DataOwnerPolicy.isValidViewerOwnerUid(candidateOwnerUid)) {
            return false
        }
        _ownerUid.value = candidateOwnerUid
        return true
    }

    /**
     * Synchronously switches the active viewer owner based on an authentication UID.
     *
     * Passing `null` switches to [DataOwnerPolicy.LOCAL_GUEST_OWNER_UID].
     * Passing a blank, reserved (including `local_guest`, `legacy_unassigned`, `device_local`),
     * or invalid non-null UID is rejected safely without altering the active owner.
     *
     * @return `true` if the switch succeeded; `false` if rejected.
     */
    fun switchToAuthOwner(authUid: String?): Boolean = synchronized(lock) {
        if (authUid == null) {
            _ownerUid.value = DataOwnerPolicy.LOCAL_GUEST_OWNER_UID
            return true
        }
        val validUid = DataOwnerPolicy.resolveAuthenticatedOwnerUidOrNull(authUid) ?: return false
        _ownerUid.value = validUid
        return true
    }

    /**
     * Synchronously resets the active owner to [DataOwnerPolicy.LOCAL_GUEST_OWNER_UID].
     */
    fun switchToGuest() {
        synchronized(lock) {
            _ownerUid.value = DataOwnerPolicy.LOCAL_GUEST_OWNER_UID
        }
    }
}
