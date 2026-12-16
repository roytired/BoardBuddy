package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettingKeys
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsRepositoryTest {

    @Test
    fun settingsPersistUpdatesAndCapFiredReminderKeys() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            val repo = SqlDelightSettingsRepository(database)

            assertEquals(AppSettings(), repo.getSettings())

            val updated = repo.updateSettings {
                it.copy(
                    defaultClassReminderMinutes = 30,
                    defaultAssignmentReminderOffsets = listOf(4320, 1440, 60),
                    remindersMuted = true,
                    minimizeToTrayOnClose = false,
                    themeMode = ThemeMode.DARK,
                    themePreset = ThemePreset.FOREST
                )
            }
            assertEquals(30, updated.defaultClassReminderMinutes)
            assertEquals(listOf(4320, 1440, 60), updated.defaultAssignmentReminderOffsets)
            assertTrue(updated.remindersMuted)
            assertEquals(ThemeMode.DARK, updated.themeMode)
            assertEquals(ThemePreset.FOREST, updated.themePreset)
            assertEquals(updated, repo.observeSettings().first())

            // Corrupt/unknown theme keys fall back safely to LIGHT / SLATE
            database.boardBuddyQueries.upsertSetting(AppSettingKeys.THEME_MODE, "unknown_mode")
            database.boardBuddyQueries.upsertSetting(AppSettingKeys.THEME_PRESET, "unknown_preset")
            val fallbackSettings = repo.getSettings()
            assertEquals(ThemeMode.LIGHT, fallbackSettings.themeMode)
            assertEquals(ThemePreset.SLATE, fallbackSettings.themePreset)

            repo.recordBackupTimestamp(99_999L)
            assertEquals(99_999L, repo.getSettings().lastBackupEpochMillis)

            // Verify fired reminder keys cap at MAX_FIRED_KEYS (250)
            val manyKeys = (1..300).map { "key-$it" }.toSet()
            repo.recordFiredReminderKeys(manyKeys)
            val storedKeys = repo.getFiredReminderKeys()
            assertEquals(SqlDelightSettingsRepository.MAX_FIRED_KEYS, storedKeys.size)
            assertTrue("key-300" in storedKeys)
        } finally {
            driver.close()
        }
    }

    @Test
    fun concurrentSameAndCrossRepositoryWritesDoNotDeadlockOnFileBackedSqlite() = runBlocking {
        val tempDir = Files.createTempDirectory("boardbuddy-settings-concurrency").toFile()
        val dbFile = File(tempDir, "boardbuddy.db")
        val driver = DatabaseDriverFactory().createDriver(dbPath = dbFile.absolutePath)
        try {
            val database = BoardBuddyDatabase(driver)
            val sharedMutex = Mutex()
            val settingsRepo = SqlDelightSettingsRepository(database, writeMutex = sharedMutex)
            val subjectRepo = SqlDelightSubjectRepository(database, writeMutex = sharedMutex)

            // Same-repo parallel updates + fired-key writes
            val sameRepoJobs = (1..20).map { idx ->
                async(Dispatchers.IO) {
                    settingsRepo.updateSettings { current ->
                        current.copy(
                            themeMode = if (idx % 2 == 0) ThemeMode.DARK else ThemeMode.LIGHT,
                            themePreset = ThemePreset.entries[idx % ThemePreset.entries.size]
                        )
                    }
                    settingsRepo.recordFiredReminderKeys(setOf("rem-$idx"))
                }
            }
            sameRepoJobs.awaitAll()

            // Cross-repo parallel settings updates + subject create/delete transactions
            val crossRepoJobs = (1..15).map { idx ->
                async(Dispatchers.IO) {
                    settingsRepo.updateSettings { current ->
                        current.copy(defaultClassReminderMinutes = 10 + idx)
                    }
                    val created = subjectRepo.createSubject(
                        SubjectDraft(
                            code = "CS $idx",
                            name = "Course $idx",
                            instructor = "",
                            room = "",
                            colorHex = "#1565C0",
                            description = ""
                        )
                    )
                    assertTrue(subjectRepo.deleteSubject(created.id))
                }
            }
            crossRepoJobs.awaitAll()

            val storedKeys = settingsRepo.getFiredReminderKeys()
            assertEquals(20, storedKeys.size)
            assertTrue(subjectRepo.observeSubjectsWithStats().first().isEmpty())
            val finalSettings = settingsRepo.getSettings()
            assertTrue(finalSettings.defaultClassReminderMinutes in 11..25)
        } finally {
            driver.close()
            tempDir.deleteRecursively()
        }
    }
}
