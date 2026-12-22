package com.boardbuddy.platform

import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.SubjectDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import java.sql.DriverManager
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopAppPathsMigrationTest {

    @Test
    fun resolveDesktopDataRootPrefersAppDataThenBoardBuddyDataThenUserHome() {
        val home = "/home/student"
        val appData = "/roaming/appdata"
        val localAppData = "/local/appdata"

        assertEquals(
            File(appData, "BoardBuddy"),
            resolveDesktopDataRoot(appData = appData, localAppData = localAppData, userHome = home)
        )
        assertEquals(
            File(appData, "BoardBuddy"),
            resolveDesktopDataRoot(appData = "  $appData  ", localAppData = localAppData, userHome = home)
        )
        assertEquals(
            File(localAppData, "BoardBuddyData"),
            resolveDesktopDataRoot(appData = "   ", localAppData = localAppData, userHome = home)
        )
        assertEquals(
            File(localAppData, "BoardBuddyData"),
            resolveDesktopDataRoot(appData = null, localAppData = localAppData, userHome = home)
        )
        assertEquals(
            File(File(home, ".local/share"), "BoardBuddy"),
            resolveDesktopDataRoot(appData = null, localAppData = null, userHome = home)
        )
        assertEquals(
            File(localAppData, "BoardBuddy"),
            resolveLegacyDesktopDataRoot("  $localAppData  ")
        )
        assertNull(resolveLegacyDesktopDataRoot("   "))
        assertNull(resolveLegacyDesktopDataRoot(null))
    }

    @Test
    fun migratesDatabaseAttachmentsAndBackupsWhileIgnoringBinariesAndShm() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-paths-migrate").toFile()
        try {
            val legacyRoot = File(tempRoot, "legacy")
            val targetRoot = File(tempRoot, "target")
            val legacyDataDir = File(legacyRoot, "data").apply { mkdirs() }
            val legacyAttachmentsDir = File(legacyRoot, "attachments").apply { mkdirs() }
            val legacyBackupsDir = File(legacyRoot, "backups").apply { mkdirs() }
            val legacyDb = File(legacyDataDir, "boardbuddy.db")

            val legacyDriver = DatabaseDriverFactory().createDriver(legacyDb.absolutePath)
            try {
                val repo = SqlDelightSubjectRepository(BoardBuddyDatabase(legacyDriver))
                repo.createSubject(
                    SubjectDraft(
                        code = "CS 201",
                        name = "Data Structures",
                        instructor = "Prof. Lee",
                        room = "Hall B",
                        colorHex = "#1565C0"
                    )
                )
            } finally {
                legacyDriver.close()
            }

            // Create fake stale -shm and installer files/directories that must not be copied
            File(legacyDataDir, "boardbuddy.db-shm").writeBytes(byteArrayOf(1, 2, 3, 4))
            val attachmentBytes = byteArrayOf(10, 20, 30, 40, 50)
            val backupBytes = byteArrayOf(99, 98, 97, 96)
            File(legacyAttachmentsDir, "notes.pdf").writeBytes(attachmentBytes)
            File(legacyBackupsDir, "safety.boardbuddy").writeBytes(backupBytes)

            File(legacyRoot, "BoardBuddy.exe").writeText("binary")
            File(legacyRoot, "app").apply { mkdirs() }.let { File(it, "app.cfg").writeText("cfg") }
            File(legacyRoot, "runtime/bin").apply { mkdirs() }.let { File(it, "java.dll").writeText("dll") }

            val migrated = migrateLegacyDesktopDataIfNeeded(legacyRoot, targetRoot)
            assertTrue(migrated)

            val targetDb = File(File(targetRoot, "data"), "boardbuddy.db")
            assertTrue(targetDb.exists())
            assertFalse(File(File(targetRoot, "data"), "boardbuddy.db-shm").exists())
            assertFalse(File(File(targetRoot, "data"), "boardbuddy.db.migrating.tmp").exists())
            assertContentEquals(attachmentBytes, File(File(targetRoot, "attachments"), "notes.pdf").readBytes())
            assertContentEquals(backupBytes, File(File(targetRoot, "backups"), "safety.boardbuddy").readBytes())

            // Installer files/folders must never be copied into the data directory
            assertFalse(File(targetRoot, "BoardBuddy.exe").exists())
            assertFalse(File(targetRoot, "app").exists())
            assertFalse(File(targetRoot, "runtime").exists())

            // Migration must be non-destructive (legacy files remain intact)
            assertTrue(legacyDb.exists())
            assertTrue(File(legacyAttachmentsDir, "notes.pdf").exists())
            assertTrue(File(legacyBackupsDir, "safety.boardbuddy").exists())

            // Verify migrated DB opens cleanly and preserves seeded data
            val targetDriver = DatabaseDriverFactory().createDriver(targetDb.absolutePath)
            try {
                val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(targetDriver))
                    .observeSubjectsWithStats()
                    .first()
                assertEquals(1, subjects.size)
                assertEquals("CS 201", subjects.first().subject.code)
                assertEquals("Data Structures", subjects.first().subject.name)
            } finally {
                targetDriver.close()
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun migratesNonEmptyWalSidecarAndPreservesUncheckpointedWrites() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-paths-wal").toFile()
        try {
            val legacyRoot = File(tempRoot, "legacy")
            val targetRoot = File(tempRoot, "target")
            val legacyDataDir = File(legacyRoot, "data").apply { mkdirs() }
            val legacyDb = File(legacyDataDir, "boardbuddy.db")

            val initDriver = DatabaseDriverFactory().createDriver(legacyDb.absolutePath)
            try {
                val repo = SqlDelightSubjectRepository(BoardBuddyDatabase(initDriver))
                repo.createSubject(SubjectDraft(code = "MATH 101", name = "Calculus", colorHex = "#2E7D32"))
            } finally {
                initDriver.close()
            }

            // Keep a WAL-mode connection open with autocheckpoint disabled so the second row lives in -wal
            val walConn = DriverManager.getConnection("jdbc:sqlite:${legacyDb.absolutePath}")
            val migrated = try {
                walConn.createStatement().use { stmt ->
                    stmt.execute("PRAGMA journal_mode = WAL")
                    stmt.execute("PRAGMA wal_autocheckpoint = 0")
                    stmt.execute(
                        """
                        INSERT INTO subject (id, code, name, instructor, room, color_hex, description, created_at, updated_at)
                        VALUES ('s-wal', 'PHYS 102', 'Physics', '', '', '#C62828', '', 200, 200)
                        """.trimIndent()
                    )
                }
                val legacyWal = File(legacyDb.absolutePath + "-wal")
                assertTrue(legacyWal.exists() && legacyWal.length() > 0L, "Expected non-empty WAL file")
                migrateLegacyDesktopDataIfNeeded(legacyRoot, targetRoot)
            } finally {
                walConn.close()
            }

            assertTrue(migrated)
            val targetDataDir = File(targetRoot, "data")
            val targetDb = File(targetDataDir, "boardbuddy.db")
            val targetWal = File(targetDb.absolutePath + "-wal")
            assertTrue(targetWal.exists() && targetWal.length() > 0L)
            assertFalse(File(targetDb.absolutePath + "-shm").exists())

            val targetDriver = DatabaseDriverFactory().createDriver(targetDb.absolutePath)
            try {
                val codes = SqlDelightSubjectRepository(BoardBuddyDatabase(targetDriver))
                    .observeSubjectsWithStats()
                    .first()
                    .map { it.subject.code }
                assertEquals(listOf("MATH 101", "PHYS 102"), codes)
            } finally {
                targetDriver.close()
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun skipsMigrationWhenTargetDatabaseAlreadyExists() {
        val tempRoot = createTempDirectory("boardbuddy-paths-existing").toFile()
        try {
            val legacyRoot = File(tempRoot, "legacy")
            val targetRoot = File(tempRoot, "target")
            val legacyDb = File(File(legacyRoot, "data").apply { mkdirs() }, "boardbuddy.db")
            val targetDb = File(File(targetRoot, "data").apply { mkdirs() }, "boardbuddy.db")

            legacyDb.writeText("LEGACY_CONTENT")
            targetDb.writeText("EXISTING_TARGET_CONTENT")
            File(legacyRoot, "attachments").apply { mkdirs() }.let {
                File(it, "old.txt").writeText("OLD")
            }

            assertFalse(migrateLegacyDesktopDataIfNeeded(legacyRoot, targetRoot))
            assertEquals("EXISTING_TARGET_CONTENT", targetDb.readText())
            assertFalse(File(File(targetRoot, "attachments"), "old.txt").exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun skipsMigrationWhenLegacyDbMissingOrRootsMatch() {
        val tempRoot = createTempDirectory("boardbuddy-paths-noop").toFile()
        try {
            val legacyBinariesOnly = File(tempRoot, "legacy-bin").apply { mkdirs() }
            val targetRoot = File(tempRoot, "target")
            File(legacyBinariesOnly, "BoardBuddy.exe").writeText("binary")
            File(legacyBinariesOnly, "attachments").apply { mkdirs() }.let {
                File(it, "orphan.txt").writeText("orphan")
            }

            assertFalse(migrateLegacyDesktopDataIfNeeded(null, targetRoot))
            assertFalse(migrateLegacyDesktopDataIfNeeded(File(tempRoot, "does-not-exist"), targetRoot))
            assertFalse(migrateLegacyDesktopDataIfNeeded(legacyBinariesOnly, targetRoot))
            assertFalse(targetRoot.exists())

            val sameRoot = File(tempRoot, "same")
            File(sameRoot, "data").apply { mkdirs() }.let {
                File(it, "boardbuddy.db").writeText("DATA")
            }
            assertFalse(migrateLegacyDesktopDataIfNeeded(sameRoot, sameRoot))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
