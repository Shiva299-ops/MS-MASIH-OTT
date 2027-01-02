package com.example

import com.example.data.repository.UserDataRepository
import com.example.domain.model.ActiveOwnerProvider
import com.example.domain.model.ContentCategory
import com.example.domain.model.DataOwnerPolicy
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataOwnershipFoundationTest {

    @Test
    fun constants_matchSingleProfileAndReservedOwnerContract() {
        assertEquals("default_main_profile", DataOwnerPolicy.DEFAULT_PROFILE_ID)
        assertEquals(UserDataRepository.DEFAULT_PROFILE_ID, DataOwnerPolicy.DEFAULT_PROFILE_ID)
        assertEquals("local_guest", DataOwnerPolicy.LOCAL_GUEST_OWNER_UID)
        assertEquals("legacy_unassigned", DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID)
        assertEquals("device_local", DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID)
        assertEquals(
            setOf("local_guest", "legacy_unassigned", "device_local"),
            DataOwnerPolicy.RESERVED_OWNER_UIDS,
        )
        val download = DownloadItem(
            contentId = "c1",
            title = "Grace",
            category = ContentCategory.CHRISTIAN_MOVIES,
            posterUrl = "",
            streamUrl = "",
            bytesDownloaded = 0L,
            totalBytes = 100L,
            status = DownloadStatus.QUEUED,
            isRightsCleared = true,
            updatedAt = 0L,
        )
        assertEquals(DataOwnerPolicy.DEFAULT_PROFILE_ID, download.profileId)
    }

    @Test
    fun resolveOwnerUid_preservesExactFirebaseUidCaseAndCharacters() {
        val mixedCaseUid = "AbCdEf1234567890_XyZ-99.auth"
        assertTrue(DataOwnerPolicy.isValidAuthenticatedUid(mixedCaseUid))
        assertTrue(DataOwnerPolicy.isValidViewerOwnerUid(mixedCaseUid))
        assertEquals(mixedCaseUid, DataOwnerPolicy.resolveAuthenticatedOwnerUidOrNull(mixedCaseUid))
        assertEquals(mixedCaseUid, DataOwnerPolicy.resolveOwnerUid(mixedCaseUid))
        assertNotEquals(mixedCaseUid.lowercase(), DataOwnerPolicy.resolveOwnerUid(mixedCaseUid))
    }

    @Test
    fun validation_rejectsBlankWhitespaceControlReservedAndInvalidUids() {
        val invalidUids = listOf(
            null,
            "",
            "   ",
            "\t\n",
            " uid_leading",
            "uid_trailing ",
            "uid with space",
            "uid\nnewline",
            "uid\u0000null",
            "uid\u200Bzwsp",
            "uid/slash",
            "uid\\backslash",
            ".",
            "..",
            "__reserved__",
            "a".repeat(DataOwnerPolicy.MAX_OWNER_UID_LENGTH + 1),
            DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
            "LOCAL_GUEST",
            DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID,
            "LEGACY_UNASSIGNED",
            DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID,
            "Device_Local",
        )
        invalidUids.forEach { candidate ->
            assertFalse("Expected invalid auth UID: <$candidate>", DataOwnerPolicy.isValidAuthenticatedUid(candidate))
            assertNull(
                "Expected null resolution for invalid auth UID: <$candidate>",
                DataOwnerPolicy.resolveAuthenticatedOwnerUidOrNull(candidate),
            )
            assertEquals(
                "Expected safe fallback to local_guest for <$candidate>",
                DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
                DataOwnerPolicy.resolveOwnerUid(candidate),
            )
        }

        val maxLengthUid = "A".repeat(DataOwnerPolicy.MAX_OWNER_UID_LENGTH)
        assertTrue(DataOwnerPolicy.isValidAuthenticatedUid(maxLengthUid))
        assertEquals(maxLengthUid, DataOwnerPolicy.resolveOwnerUid(maxLengthUid))
    }

    @Test
    fun ownerRoleHelpers_identifyLegacyGuestDeviceLocalAndReservedExactly() {
        assertTrue(DataOwnerPolicy.isLegacyOwner("legacy_unassigned"))
        assertFalse(DataOwnerPolicy.isLegacyOwner("LEGACY_UNASSIGNED"))
        assertFalse(DataOwnerPolicy.isLegacyOwner("local_guest"))
        assertFalse(DataOwnerPolicy.isLegacyOwner("device_local"))
        assertFalse(DataOwnerPolicy.isLegacyOwner("AbC123"))

        assertTrue(DataOwnerPolicy.isGuestOwner("local_guest"))
        assertFalse(DataOwnerPolicy.isGuestOwner("LOCAL_GUEST"))

        assertTrue(DataOwnerPolicy.isDeviceLocalOwner("device_local"))
        assertFalse(DataOwnerPolicy.isDeviceLocalOwner("DEVICE_LOCAL"))

        assertTrue(DataOwnerPolicy.isReservedOwnerUid("local_guest"))
        assertTrue(DataOwnerPolicy.isReservedOwnerUid("LEGACY_UNASSIGNED"))
        assertTrue(DataOwnerPolicy.isReservedOwnerUid("device_local"))
        assertFalse(DataOwnerPolicy.isReservedOwnerUid("FirebaseUidCase123"))
    }

    @Test
    fun viewerOwnerValidation_rejectsLegacyAndDeviceLocalButAcceptsGuestAndValidUid() {
        assertTrue(DataOwnerPolicy.isValidViewerOwnerUid(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID))
        assertTrue(DataOwnerPolicy.isValidViewerOwnerUid("FirebaseUid_A1"))

        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid(DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid("LEGACY_UNASSIGNED"))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid(DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid("DEVICE_LOCAL"))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid("LOCAL_GUEST"))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid(""))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid("   "))
        assertFalse(DataOwnerPolicy.isValidViewerOwnerUid(null))
    }

    @Test
    fun sha256KeyHelper_isDeterministicFullHexAndCaseSensitive() {
        // Known SHA-256 vector for "local_guest"
        val guestHash1 = DataOwnerPolicy.ownerKeyHashHex("local_guest")
        val guestHash2 = DataOwnerPolicy.ownerKeyHashHex("local_guest")
        assertEquals(64, guestHash1.length)
        assertTrue(guestHash1.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(guestHash1, guestHash2)
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            DataOwnerPolicy.ownerKeyHashHex("abc"),
        )

        val upperHash = DataOwnerPolicy.ownerKeyHashHex("FirebaseUserA")
        val lowerHash = DataOwnerPolicy.ownerKeyHashHex("firebaseusera")
        assertEquals(64, upperHash.length)
        assertEquals(64, lowerHash.length)
        assertNotEquals(upperHash, lowerHash)

        val keyA = DataOwnerPolicy.scopedPreferenceKey("FirebaseUserA", "preferred_genres")
        val keyB = DataOwnerPolicy.scopedPreferenceKey("firebaseusera", "preferred_genres")
        val legacyKey = DataOwnerPolicy.scopedPreferenceKey(
            DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID,
            "preferred_genres",
        )
        assertEquals("owner_${upperHash}_preferred_genres", keyA)
        assertNotEquals(keyA, keyB)
        assertTrue(legacyKey.startsWith("owner_"))
        assertTrue(legacyKey.endsWith("_preferred_genres"))
        assertNotEquals(keyA, legacyKey)
    }

    @Test(expected = IllegalArgumentException::class)
    fun sha256KeyHelper_rejectsEmptyOwnerUid() {
        DataOwnerPolicy.ownerKeyHashHex("")
    }

    @Test
    fun hashAndScopedKey_rejectBlankAndWhitespaceOnlyOwnerUids() {
        val blankOwners = listOf("", " ", "   ", "\t\n")
        blankOwners.forEach { blank ->
            var hashRejected = false
            try {
                DataOwnerPolicy.ownerKeyHashHex(blank)
            } catch (_: IllegalArgumentException) {
                hashRejected = true
            }
            assertTrue("Expected ownerKeyHashHex to reject <$blank>", hashRejected)

            var keyRejected = false
            try {
                DataOwnerPolicy.scopedPreferenceKey(blank, "preferred_genres")
            } catch (_: IllegalArgumentException) {
                keyRejected = true
            }
            assertTrue("Expected scopedPreferenceKey to reject <$blank>", keyRejected)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun scopedPreferenceKey_rejectsBlankBaseKey() {
        DataOwnerPolicy.scopedPreferenceKey(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID, "   ")
    }

    @Test
    fun activeOwnerProvider_defaultsToGuestAndSwitchesSynchronously() {
        val provider = ActiveOwnerProvider()
        assertEquals(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID, provider.currentOwnerUid)
        assertEquals(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID, provider.ownerUid.value)

        // Guest -> Account A
        assertTrue(provider.switchOwner("AccountUid_A"))
        assertEquals("AccountUid_A", provider.ownerUid.value)

        // Reject reserved / invalid owners without altering current owner
        assertFalse(provider.switchOwner(DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner(DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner("LEGACY_UNASSIGNED"))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner("DEVICE_LOCAL"))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner("   "))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner("invalid/uid"))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner(" AccountUid_B"))
        assertEquals("AccountUid_A", provider.ownerUid.value)
        assertFalse(provider.switchOwner("AccountUid_B "))
        assertEquals("AccountUid_A", provider.ownerUid.value)

        // Account A -> Account B (case-sensitive distinct owner)
        assertTrue(provider.switchToAuthOwner("accountuid_a"))
        assertEquals("accountuid_a", provider.ownerUid.value)

        // Reject invalid/reserved/whitespace-padded auth UIDs
        assertFalse(provider.switchToAuthOwner(" accountuid_b"))
        assertEquals("accountuid_a", provider.ownerUid.value)
        assertFalse(provider.switchToAuthOwner("accountuid_b "))
        assertEquals("accountuid_a", provider.ownerUid.value)
        assertFalse(provider.switchToAuthOwner(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID))
        assertEquals("accountuid_a", provider.ownerUid.value)
        assertFalse(provider.switchToAuthOwner(DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID))
        assertEquals("accountuid_a", provider.ownerUid.value)
        assertFalse(provider.switchToAuthOwner(DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID))
        assertEquals("accountuid_a", provider.ownerUid.value)
        assertFalse(provider.switchToAuthOwner(""))
        assertEquals("accountuid_a", provider.ownerUid.value)

        // Null auth UID -> Guest Mode
        assertTrue(provider.switchToAuthOwner(null))
        assertEquals(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID, provider.ownerUid.value)

        // Switch to account and reset via switchToGuest
        assertTrue(provider.switchOwner("AccountUid_B"))
        assertEquals("AccountUid_B", provider.ownerUid.value)
        provider.switchToGuest()
        assertEquals(DataOwnerPolicy.LOCAL_GUEST_OWNER_UID, provider.ownerUid.value)
    }

    @Test
    fun activeOwnerProvider_sanitizesInvalidInitialOwnersToGuest() {
        assertEquals(
            DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
            ActiveOwnerProvider(DataOwnerPolicy.LEGACY_UNASSIGNED_OWNER_UID).ownerUid.value,
        )
        assertEquals(
            DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
            ActiveOwnerProvider(DataOwnerPolicy.DEVICE_LOCAL_OWNER_UID).ownerUid.value,
        )
        assertEquals(
            DataOwnerPolicy.LOCAL_GUEST_OWNER_UID,
            ActiveOwnerProvider("  ").ownerUid.value,
        )
        assertEquals(
            "ValidInitialUid_1",
            ActiveOwnerProvider("ValidInitialUid_1").ownerUid.value,
        )
    }
}
