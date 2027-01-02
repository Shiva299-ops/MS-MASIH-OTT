package com.example.domain.model

import java.security.MessageDigest

/**
 * Foundational local data ownership contract for MS MASIH PLAY.
 *
 * Keeps exactly one profile ([DEFAULT_PROFILE_ID]) per owner and guarantees:
 * - Guest Mode uses [LOCAL_GUEST_OWNER_UID].
 * - Pre-existing unattributed legacy data uses [LEGACY_UNASSIGNED_OWNER_UID] and is never
 *   exposed as a normal viewer owner.
 * - Device-level non-viewer metadata uses [DEVICE_LOCAL_OWNER_UID] and is never exposed as a
 *   normal viewer owner.
 * - Authenticated accounts use their exact, unaltered Firebase UID (case-sensitive).
 */
object DataOwnerPolicy {
    const val DEFAULT_PROFILE_ID: String = "default_main_profile"

    const val LOCAL_GUEST_OWNER_UID: String = "local_guest"
    const val LEGACY_UNASSIGNED_OWNER_UID: String = "legacy_unassigned"
    const val DEVICE_LOCAL_OWNER_UID: String = "device_local"

    const val MAX_OWNER_UID_LENGTH: Int = 128

    val RESERVED_OWNER_UIDS: Set<String> = setOf(
        LOCAL_GUEST_OWNER_UID,
        LEGACY_UNASSIGNED_OWNER_UID,
        DEVICE_LOCAL_OWNER_UID,
    )

    private val HEX_CHARS: CharArray = "0123456789abcdef".toCharArray()
    private val FIRESTORE_RESERVED_PATTERN: Regex = Regex("^__.*__$")

    /**
     * Returns `true` if [ownerUid] matches one of the reserved internal owner identifiers
     * (case-insensitive check to guard against accidental collisions or spoofing).
     */
    fun isReservedOwnerUid(ownerUid: String?): Boolean {
        if (ownerUid == null) return false
        return RESERVED_OWNER_UIDS.any { it.equals(ownerUid, ignoreCase = true) }
    }

    /**
     * Returns `true` only for the exact [LEGACY_UNASSIGNED_OWNER_UID] marker.
     */
    fun isLegacyOwner(ownerUid: String?): Boolean =
        ownerUid == LEGACY_UNASSIGNED_OWNER_UID

    /**
     * Returns `true` only for the exact [LOCAL_GUEST_OWNER_UID] marker.
     */
    fun isGuestOwner(ownerUid: String?): Boolean =
        ownerUid == LOCAL_GUEST_OWNER_UID

    /**
     * Returns `true` only for the exact [DEVICE_LOCAL_OWNER_UID] marker.
     */
    fun isDeviceLocalOwner(ownerUid: String?): Boolean =
        ownerUid == DEVICE_LOCAL_OWNER_UID

    /**
     * Validates an authenticated Firebase UID without lowercasing, trimming, or altering it.
     *
     * Rejects null, blank, whitespace-containing, control/non-ASCII, path-separator,
     * reserved internal owner IDs, Firestore-reserved (`__.*__`, `.`, `..`), and overlong IDs.
     */
    fun isValidAuthenticatedUid(uid: String?): Boolean {
        if (uid.isNullOrEmpty() || uid.isBlank()) return false
        if (uid.length > MAX_OWNER_UID_LENGTH) return false
        if (isReservedOwnerUid(uid)) return false
        if (uid == "." || uid == "..") return false
        if (FIRESTORE_RESERVED_PATTERN.matches(uid)) return false
        for (ch in uid) {
            if (ch < '!' || ch > '~') return false
            if (ch == '/' || ch == '\\') return false
        }
        return true
    }

    /**
     * Returns `true` when [ownerUid] is permitted as a normal active viewer owner:
     * either exact [LOCAL_GUEST_OWNER_UID] or a valid authenticated Firebase UID.
     *
     * Explicitly rejects [LEGACY_UNASSIGNED_OWNER_UID] and [DEVICE_LOCAL_OWNER_UID].
     */
    fun isValidViewerOwnerUid(ownerUid: String?): Boolean =
        ownerUid == LOCAL_GUEST_OWNER_UID || isValidAuthenticatedUid(ownerUid)

    /**
     * Returns [authUid] unchanged when it is a valid authenticated Firebase UID,
     * or `null` when null, blank, reserved, or invalid.
     */
    fun resolveAuthenticatedOwnerUidOrNull(authUid: String?): String? =
        authUid?.takeIf { isValidAuthenticatedUid(it) }

    /**
     * Resolves an auth UID to a safe viewer owner UID without altering valid Firebase UIDs.
     * Null, blank, reserved, or invalid inputs safely fall back to [LOCAL_GUEST_OWNER_UID].
     */
    fun resolveOwnerUid(authUid: String?): String =
        resolveAuthenticatedOwnerUidOrNull(authUid) ?: LOCAL_GUEST_OWNER_UID

    /**
     * Computes a deterministic lowercase full SHA-256 hex digest (64 characters)
     * from the exact UTF-8 bytes of [ownerUid].
     *
     * Case-sensitive Firebase UIDs are hashed as-is so distinct casings produce distinct keys.
     */
    fun ownerKeyHashHex(ownerUid: String): String {
        require(ownerUid.isNotBlank()) { "ownerUid must not be blank" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(ownerUid.toByteArray(Charsets.UTF_8))
        val out = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val value = digest[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[value ushr 4]
            out[i * 2 + 1] = HEX_CHARS[value and 0x0F]
        }
        return String(out)
    }

    /**
     * Builds a deterministic owner-scoped DataStore preference key using the full SHA-256 hex
     * digest of [ownerUid]. Supports [LOCAL_GUEST_OWNER_UID], [LEGACY_UNASSIGNED_OWNER_UID],
     * [DEVICE_LOCAL_OWNER_UID], and exact Firebase UIDs.
     */
    fun scopedPreferenceKey(ownerUid: String, baseKey: String): String {
        require(ownerUid.isNotBlank()) { "ownerUid must not be blank" }
        require(baseKey.isNotBlank()) { "baseKey must not be blank" }
        return "owner_${ownerKeyHashHex(ownerUid)}_$baseKey"
    }
}
