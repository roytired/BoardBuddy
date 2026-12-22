package com.boardbuddy.android

import com.boardbuddy.model.AttachmentTargetType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SafPickerCoordinatorTest {

    @Test
    fun normalDeliveryCompletesCallerDeferredAndDisarmsCoordinator() {
        val coordinator = SafPickerCoordinator()

        val exportDeferred = coordinator.beginBackupExport()
        val exportDispatch = coordinator.onBackupExportResult("content://export.boardbuddy")
        assertTrue(exportDispatch is SafResultDispatch.DeliveredToCaller)
        assertEquals("content://export.boardbuddy", exportDeferred.getCompleted())

        // Duplicate delivery after disarm is ignored
        assertTrue(coordinator.onBackupExportResult("content://dup.boardbuddy") is SafResultDispatch.Ignored)

        val importDeferred = coordinator.beginBackupImport()
        val importDispatch = coordinator.onBackupImportResult("content://restore.boardbuddy")
        assertTrue(importDispatch is SafResultDispatch.DeliveredToCaller)
        assertEquals("content://restore.boardbuddy", importDeferred.getCompleted())

        coordinator.setActiveAttachmentTarget(AttachmentTargetType.NOTE to "note-1")
        val filesDeferred = coordinator.beginImportFiles()
        val filesDispatch = coordinator.onImportFilesResult(listOf("content://a.pdf"))
        assertTrue(filesDispatch is SafResultDispatch.DeliveredToCaller)
        assertEquals(listOf("content://a.pdf"), filesDeferred.getCompleted())
    }

    @Test
    fun rotationKeepsArmedIntentForAllThreePickerKindsAndDeliversOrphanedResults() {
        val coordinator = SafPickerCoordinator()

        // 1. Backup export across rotation
        val exportDeferred = coordinator.beginBackupExport()
        coordinator.onActivityDestroyed(isChangingConfigurations = true)
        assertTrue(exportDeferred.isCompleted)
        assertEquals(null, exportDeferred.getCompleted())

        val orphanedExport = coordinator.onBackupExportResult("content://rotated-export.boardbuddy")
        assertTrue(orphanedExport is SafResultDispatch.Orphaned)
        assertEquals("content://rotated-export.boardbuddy", (orphanedExport as SafResultDispatch.Orphaned).value)

        // 2. Backup import across rotation (caller coroutine cancelled before onDestroy)
        val restoreDeferred = coordinator.beginBackupImport()
        coordinator.clearPendingDeferredOnly(SafPickerKind.BACKUP_IMPORT, restoreDeferred)
        coordinator.onActivityDestroyed(isChangingConfigurations = true)

        val orphanedRestore = coordinator.onBackupImportResult("content://rotated-restore.boardbuddy")
        assertTrue(orphanedRestore is SafResultDispatch.Orphaned)
        assertEquals("content://rotated-restore.boardbuddy", (orphanedRestore as SafResultDispatch.Orphaned).value)

        // 3. Attachment import across rotation preserves captured attachment target
        coordinator.setActiveAttachmentTarget(AttachmentTargetType.ASSIGNMENT to "asg-99")
        val filesDeferred = coordinator.beginImportFiles()
        coordinator.onActivityDestroyed(isChangingConfigurations = true)
        assertTrue(filesDeferred.getCompleted().isEmpty())

        // Even if recreated Activity clears current target, armedAttachmentTarget is preserved
        coordinator.setActiveAttachmentTarget(null)
        val orphanedFiles = coordinator.onImportFilesResult(listOf("content://lab1.pdf", "content://lab2.png"))
        assertTrue(orphanedFiles is SafResultDispatch.Orphaned)
        orphanedFiles as SafResultDispatch.Orphaned
        assertEquals(listOf("content://lab1.pdf", "content://lab2.png"), orphanedFiles.value)
        assertEquals(AttachmentTargetType.ASSIGNMENT to "asg-99", orphanedFiles.attachmentTarget)
    }

    @Test
    fun canceledResultAndNonConfigDestroyClearArmedState() {
        val coordinator = SafPickerCoordinator()

        // Canceled backup export after rotation disarms and returns Ignored
        coordinator.beginBackupExport()
        coordinator.onActivityDestroyed(isChangingConfigurations = true)
        assertTrue(coordinator.onBackupExportResult(null) is SafResultDispatch.Ignored)
        assertTrue(coordinator.onBackupExportResult("content://late.boardbuddy") is SafResultDispatch.Ignored)

        // Real Activity destroy (not rotation) clears armed state immediately
        val deferred = coordinator.beginBackupImport()
        coordinator.onActivityDestroyed(isChangingConfigurations = false)
        assertTrue(deferred.isCompleted)
        assertFalse(deferred.isCancelled)
        assertTrue(coordinator.onBackupImportResult("content://stale.boardbuddy") is SafResultDispatch.Ignored)

        // Launch failure clears both pending and armed state
        val failedDeferred = coordinator.beginImportFiles()
        coordinator.onLaunchFailed(SafPickerKind.IMPORT_FILES, failedDeferred)
        assertTrue(coordinator.onImportFilesResult(listOf("content://should-ignore.pdf")) is SafResultDispatch.Ignored)
    }
}
