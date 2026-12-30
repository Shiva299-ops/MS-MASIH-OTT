package com.example.domain.model

/**
 * Centralized single-profile validation rules.
 */
object ProfilePolicy {
    const val MAX_NAME_LENGTH = 24

    fun sanitizeName(raw: String): String =
        raw.trim().take(MAX_NAME_LENGTH).ifBlank { "Viewer" }
}

sealed interface ProfileOperationResult {
    data object Success : ProfileOperationResult
    data class Error(val message: String) : ProfileOperationResult
}
