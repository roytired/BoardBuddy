package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.Attachment as DbAttachment
import com.boardbuddy.db.Attachment_link as DbAttachmentLink
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentConstants
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Persistence and local file-safekeeping contract enforcing the 50 MB guardrail,
 * SHA-256 deduplication, and safe orphan file cleanup.
 */
interface AttachmentRepository {
    fun observeAllAttachments(): Flow<List<Attachment>>
    fun observeAllLinks(): Flow<List<AttachmentLink>>
    suspend fun importAndLinkFile(
        sourcePath: String,
        targetType: AttachmentTargetType,
        targetId: String
    ): AttachmentImportOutcome
    suspend fun unlinkAttachment(
        attachmentId: String,
        targetType: AttachmentTargetType,
        targetId: String
    ): Boolean
    suspend fun cleanupLinksForDeletedTarget(
        targetType: AttachmentTargetType,
        targetId: String
    ): Int
    fun resolveAttachmentPath(attachment: Attachment): String
}

class SqlDelightAttachmentRepository(
    private val database: BoardBuddyDatabase,
    private val attachmentsDir: String,
    private val maxFileSizeBytes: Long = AttachmentConstants.MAX_FILE_SIZE_BYTES,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = PlatformUtil::generateUuid,
    private val clockProvider: () -> Long = PlatformUtil::currentTimeMillis,
    private val writeMutex: Mutex = Mutex()
) : AttachmentRepository {

    private val queries = database.boardBuddyQueries

    override fun observeAllAttachments(): Flow<List<Attachment>> {
        return queries.selectAllAttachments()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapAttachment) }
    }

    override fun observeAllLinks(): Flow<List<AttachmentLink>> {
        return queries.selectAllAttachmentLinks()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.mapNotNull(::mapLink) }
    }

    override suspend fun importAndLinkFile(
        sourcePath: String,
        targetType: AttachmentTargetType,
        targetId: String
    ): AttachmentImportOutcome = withContext(ioDispatcher) {
        val probe = PlatformFiles.probeSourceFile(sourcePath)
            ?: return@withContext AttachmentImportOutcome.Failure(
                fileName = sourcePath,
                reason = "File does not exist or cannot be read."
            )

        if (probe.sizeBytes > maxFileSizeBytes) {
            return@withContext AttachmentImportOutcome.TooLarge(
                fileName = probe.name,
                sizeBytes = probe.sizeBytes,
                maxBytes = maxFileSizeBytes
            )
        }

        val sha256 = runCatching { PlatformFiles.computeSha256(sourcePath) }
            .getOrElse { err ->
                return@withContext AttachmentImportOutcome.Failure(
                    fileName = probe.name,
                    reason = err.message ?: "Unable to read file contents."
                )
            }

        val now = clockProvider()
        // Fast-path deduplication checked and linked atomically under writeMutex so a concurrent
        // unlinkAttachment cannot delete the attachment row between lookup and insertAttachmentLink.
        val fastDedup = writeMutex.withLock {
            database.transactionWithResult<Attachment?> {
                val existing = queries.selectAttachmentBySha256(sha256).executeAsOneOrNull()?.let(::mapAttachment)
                if (existing != null && PlatformFiles.storedFileExists(attachmentsDir, existing.storedFilename)) {
                    queries.insertAttachmentLink(
                        id = idProvider(),
                        attachment_id = existing.id,
                        target_type = targetType.dbValue,
                        target_id = targetId,
                        created_at = now
                    )
                    existing
                } else {
                    null
                }
            }
        }
        if (fastDedup != null) {
            return@withContext AttachmentImportOutcome.Success(
                attachment = fastDedup,
                deduplicated = true
            )
        }

        // Copy outside writeMutex to a unique filename so slow SAF/disk I/O never blocks DB writes
        // or collides with concurrent imports.
        val attachmentId = idProvider()
        val sanitizedExt = AttachmentConstants.sanitizeExtension(probe.extension)
        val storedFilename = if (sanitizedExt.isNotEmpty()) "$attachmentId.$sanitizedExt" else attachmentId

        val copied = PlatformFiles.copyIntoAttachments(
            sourcePath = sourcePath,
            attachmentsDir = attachmentsDir,
            storedFilename = storedFilename
        )
        if (!copied) {
            return@withContext AttachmentImportOutcome.Failure(
                fileName = probe.name,
                reason = "Failed to copy file into BoardBuddy local storage."
            )
        }

        val attachment = Attachment(
            id = attachmentId,
            originalName = probe.name,
            storedFilename = storedFilename,
            mimeType = AttachmentConstants.inferMimeType(probe.name),
            sizeBytes = probe.sizeBytes,
            sha256 = sha256,
            createdAt = now
        )

        var redundantFileToDelete: String? = null
        val outcome: AttachmentImportOutcome = try {
            writeMutex.withLock {
                database.transactionWithResult<AttachmentImportOutcome> {
                    val racedExisting = queries.selectAttachmentBySha256(sha256).executeAsOneOrNull()?.let(::mapAttachment)
                    if (racedExisting != null && PlatformFiles.storedFileExists(attachmentsDir, racedExisting.storedFilename)) {
                        queries.insertAttachmentLink(
                            id = idProvider(),
                            attachment_id = racedExisting.id,
                            target_type = targetType.dbValue,
                            target_id = targetId,
                            created_at = now
                        )
                        redundantFileToDelete = storedFilename
                        AttachmentImportOutcome.Success(attachment = racedExisting, deduplicated = true)
                    } else if (racedExisting != null) {
                        // Physical file vanished externally while existing targets still link to this row;
                        // restore it from our staged copy without cascading links off other targets.
                        val stagedPath = PlatformFiles.resolveStoredPath(attachmentsDir, storedFilename)
                        val restored = PlatformFiles.copyIntoAttachments(
                            sourcePath = stagedPath,
                            attachmentsDir = attachmentsDir,
                            storedFilename = racedExisting.storedFilename
                        )
                        redundantFileToDelete = storedFilename
                        if (!restored) {
                            AttachmentImportOutcome.Failure(
                                fileName = probe.name,
                                reason = "Failed to restore file into BoardBuddy local storage."
                            )
                        } else {
                            queries.insertAttachmentLink(
                                id = idProvider(),
                                attachment_id = racedExisting.id,
                                target_type = targetType.dbValue,
                                target_id = targetId,
                                created_at = now
                            )
                            AttachmentImportOutcome.Success(attachment = racedExisting, deduplicated = true)
                        }
                    } else {
                        queries.insertAttachment(
                            id = attachment.id,
                            original_name = attachment.originalName,
                            stored_filename = attachment.storedFilename,
                            mime_type = attachment.mimeType,
                            size_bytes = attachment.sizeBytes,
                            sha256 = attachment.sha256,
                            created_at = attachment.createdAt
                        )
                        queries.insertAttachmentLink(
                            id = idProvider(),
                            attachment_id = attachment.id,
                            target_type = targetType.dbValue,
                            target_id = targetId,
                            created_at = now
                        )
                        AttachmentImportOutcome.Success(attachment = attachment, deduplicated = false)
                    }
                }
            }
        } catch (t: Throwable) {
            PlatformFiles.deleteStoredAttachment(attachmentsDir, storedFilename)
            throw t
        }
        if (redundantFileToDelete != null) {
            PlatformFiles.deleteStoredAttachment(attachmentsDir, redundantFileToDelete!!)
        }

        outcome
    }

    override suspend fun unlinkAttachment(
        attachmentId: String,
        targetType: AttachmentTargetType,
        targetId: String
    ): Boolean = withContext(ioDispatcher) {
        val orphanedFileToDelete = writeMutex.withLock {
            database.transactionWithResult {
                queries.deleteAttachmentLink(attachmentId, targetType.dbValue, targetId)
                val remainingLinks = queries.countLinksForAttachment(attachmentId).executeAsOne()
                if (remainingLinks == 0L) {
                    val attachment = queries.selectAttachmentById(attachmentId).executeAsOneOrNull()
                    queries.deleteAttachmentById(attachmentId)
                    attachment?.stored_filename
                } else {
                    null
                }
            }
        }
        if (orphanedFileToDelete != null) {
            PlatformFiles.deleteStoredAttachment(attachmentsDir, orphanedFileToDelete)
        }
        true
    }

    override suspend fun cleanupLinksForDeletedTarget(
        targetType: AttachmentTargetType,
        targetId: String
    ): Int = withContext(ioDispatcher) {
        val orphanedFiles = writeMutex.withLock {
            database.transactionWithResult {
                val links = queries.selectLinksForTarget(targetType.dbValue, targetId).executeAsList()
                if (links.isEmpty()) return@transactionWithResult emptyList<String>()

                val candidateAttachmentIds = links.map { it.attachment_id }.distinct()
                queries.deleteAttachmentLinksForTarget(targetType.dbValue, targetId)

                candidateAttachmentIds.mapNotNull { attId ->
                    val remaining = queries.countLinksForAttachment(attId).executeAsOne()
                    if (remaining == 0L) {
                        val att = queries.selectAttachmentById(attId).executeAsOneOrNull()
                        queries.deleteAttachmentById(attId)
                        att?.stored_filename
                    } else {
                        null
                    }
                }
            }
        }

        orphanedFiles.forEach { filename ->
            PlatformFiles.deleteStoredAttachment(attachmentsDir, filename)
        }
        orphanedFiles.size
    }

    override fun resolveAttachmentPath(attachment: Attachment): String =
        PlatformFiles.resolveStoredPath(attachmentsDir, attachment.storedFilename)

    private fun mapAttachment(row: DbAttachment): Attachment = Attachment(
        id = row.id,
        originalName = row.original_name,
        storedFilename = row.stored_filename,
        mimeType = row.mime_type,
        sizeBytes = row.size_bytes,
        sha256 = row.sha256,
        createdAt = row.created_at
    )

    private fun mapLink(row: DbAttachmentLink): AttachmentLink? {
        val targetType = AttachmentTargetType.fromDb(row.target_type) ?: return null
        return AttachmentLink(
            id = row.id,
            attachmentId = row.attachment_id,
            targetType = targetType,
            targetId = row.target_id,
            createdAt = row.created_at
        )
    }
}
