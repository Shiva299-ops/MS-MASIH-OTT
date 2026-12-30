package com.example.data.repository

import com.example.data.local.SupportMessageDao
import com.example.data.local.SupportMessageEntity
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.LocalOnlySupportGateway
import com.example.domain.model.SupportBackendGateway
import com.example.domain.model.SupportMessage
import com.example.domain.model.SupportSubmissionStatus
import com.example.domain.model.SupportValidationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Local-first Room repository for Contact Support submissions.
 * Ready for future backend integration via [SupportBackendGateway] without
 * connecting Firebase or claiming messages were delivered to customer support.
 */
class SupportRepository(
    private val dao: SupportMessageDao,
    private val backendGateway: SupportBackendGateway = LocalOnlySupportGateway(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val messages: Flow<List<SupportMessage>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val messageCount: Flow<Int> = dao.observeCount()

    val isBackendConfigured: Boolean
        get() = backendGateway.isBackendConfigured

    suspend fun submitMessage(
        subject: String,
        message: String,
    ): Result<SupportMessage> {
        val validation = HelpSupportContent.validateSupportMessage(
            subject = subject,
            message = message,
        )
        if (validation is SupportValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }
        val valid = validation as SupportValidationResult.Valid
        val now = clock()
        val messageId = "SUP-${UUID.randomUUID().toString().take(8).uppercase()}"
        val entry = SupportMessage(
            messageId = messageId,
            subject = valid.sanitizedSubject,
            message = valid.sanitizedMessage,
            timestampMillis = now,
            status = SupportSubmissionStatus.SAVED_LOCALLY,
            isLocalOnly = !backendGateway.isBackendConfigured,
        )
        dao.insert(entry.toEntity())
        return Result.success(entry)
    }

    suspend fun deleteMessage(messageId: String) {
        if (messageId.isNotBlank()) {
            dao.deleteById(messageId)
        }
    }

    suspend fun deleteAllMessages() {
        dao.deleteAll()
    }

    private fun SupportMessageEntity.toDomain(): SupportMessage = SupportMessage(
        messageId = messageId,
        subject = subject,
        message = message,
        timestampMillis = timestampMillis,
        status = SupportSubmissionStatus.fromId(statusId),
        isLocalOnly = isLocalOnly,
    )

    private fun SupportMessage.toEntity(): SupportMessageEntity = SupportMessageEntity(
        messageId = messageId,
        subject = subject,
        message = message,
        timestampMillis = timestampMillis,
        statusId = status.id,
        isLocalOnly = isLocalOnly,
    )
}
