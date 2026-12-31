package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * Pure metadata returned by a future live backend after validating an 8-character TV pairing code.
 * Never contains account secrets, raw code hashes, or hardware identifiers.
 */
@Immutable
data class TvPairingPreview(
    val normalizedCode: String,
    val displayCode: String,
    val platform: DevicePlatform,
    val deviceModel: String,
    val expiresAtEpochMs: Long,
)

/**
 * Mobile-side state for entering and approving a TV activation code displayed on a living-room TV.
 * Never simulates lookup or approval success when no live backend is connected.
 */
sealed interface TvPairingInputState {
    data object Idle : TvPairingInputState
    data object Validating : TvPairingInputState
    data class AwaitingConfirmation(val preview: TvPairingPreview) : TvPairingInputState
    data object Approving : TvPairingInputState
    data class Approved(val deviceLabel: String) : TvPairingInputState
    data class Unavailable(val reason: String) : TvPairingInputState
    data class Error(val message: String) : TvPairingInputState
}

/**
 * Security-focused pure policy for MS MASIH PLAY's 8-character TV activation code protocol.
 *
 * Uses an unambiguous 31-character alphabet (excluding 0, O, 1, I, L) formatted as `XXXX-XXXX`
 * for living-room readability and high brute-force resistance (31^8 ≈ 852 billion combinations).
 * Authoritative validation, hashing, expiry, single-use redemption, and rate limiting always
 * belong on the future backend (Cloud Functions + Firestore Admin SDK).
 */
object TvActivationCodePolicy {
    const val SAFE_ALPHABET: String = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val CODE_LENGTH: Int = 8
    const val GROUP_SIZE: Int = 4
    const val CODE_TTL_MS: Long = 10L * 60L * 1000L // 10 minutes
    const val DEFAULT_POLL_INTERVAL_MS: Long = 5_000L
    const val MAX_POLL_BACKOFF_MS: Long = 30_000L
    const val MAX_FAILED_ATTEMPTS: Int = 5
    const val LOCKOUT_DURATION_MS: Long = 60_000L

    private val allowedCharSet: Set<Char> = SAFE_ALPHABET.toSet()

    /**
     * Uppercases input, removes separators and disallowed/ambiguous characters, and clamps to 8 chars.
     */
    fun normalizeInput(raw: String): String =
        buildString(CODE_LENGTH) {
            for (ch in raw.uppercase()) {
                if (ch in allowedCharSet) {
                    append(ch)
                    if (length >= CODE_LENGTH) break
                }
            }
        }

    /**
     * Returns true when [raw] contains any character other than allowed alphabet chars, whitespace, or hyphens.
     */
    fun hasDisallowedCharacters(raw: String): Boolean =
        raw.uppercase().any { ch -> ch !in allowedCharSet && !ch.isWhitespace() && ch != '-' }

    /**
     * Formats normalized input as `XXXX-XXXX` while preserving partial user input gracefully.
     */
    fun formatForDisplay(raw: String): String {
        val clean = normalizeInput(raw)
        return if (clean.length <= GROUP_SIZE) {
            clean
        } else {
            "${clean.substring(0, GROUP_SIZE)}-${clean.substring(GROUP_SIZE)}"
        }
    }

    /**
     * Returns true only when [raw] normalizes cleanly to 8 safe characters with no disallowed symbols.
     */
    fun isValidCode(raw: String): Boolean =
        !hasDisallowedCharacters(raw) && normalizeInput(raw).length == CODE_LENGTH

    /**
     * Allows only credential-free HTTPS verification URLs for future QR code deep links.
     */
    fun isSafeVerificationUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        if (!UrlValidator.isSafeMediaUrl(trimmed)) return false
        return !CastEligibilityPolicy.containsEmbeddedCredentials(trimmed)
    }

    fun computeRemainingSeconds(expiresAtEpochMs: Long, nowEpochMs: Long): Long {
        val remainingMs = (expiresAtEpochMs - nowEpochMs).coerceAtLeast(0L)
        return (remainingMs + 999L) / 1_000L
    }

    fun formatRemainingTime(remainingSeconds: Long): String {
        val safe = remainingSeconds.coerceAtLeast(0L)
        val minutes = safe / 60L
        val seconds = safe % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    fun resolvePollIntervalMs(
        baseIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
        attempt: Int,
        maxBackoffMs: Long = MAX_POLL_BACKOFF_MS,
    ): Long {
        val safeBase = baseIntervalMs.coerceAtLeast(1_000L)
        val safeMax = maxBackoffMs.coerceAtLeast(safeBase)
        val exponent = attempt.coerceIn(0, 6)
        val multiplier = 1L shl exponent
        val candidate = if (safeBase > safeMax / multiplier) safeMax else safeBase * multiplier
        return candidate.coerceAtMost(safeMax)
    }

    /**
     * Client-side UX cooldown hint after repeated invalid submissions.
     * Real rate-limiting is always enforced server-side.
     */
    fun remainingLockoutSeconds(
        failedAttempts: Int,
        lastFailureEpochMs: Long,
        nowEpochMs: Long,
    ): Long {
        if (failedAttempts < MAX_FAILED_ATTEMPTS || lastFailureEpochMs <= 0L) return 0L
        val unlockAt = lastFailureEpochMs + LOCKOUT_DURATION_MS
        if (nowEpochMs >= unlockAt) return 0L
        return computeRemainingSeconds(unlockAt, nowEpochMs)
    }
}
