package com.boardbuddy.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.ScheduleBlockDraft
import com.boardbuddy.model.ScheduleOverrideDraft
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.io.File
import java.util.Properties
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleRepositoryTest {

    @Test
    fun blockAndOverrideCrudUpdatesSubjectStatsAndCascades() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            var nextId = 1
            var now = 1_000L
            val subjectRepo = SqlDelightSubjectRepository(
                database = database,
                idProvider = { "sub-${nextId++}" },
                clockProvider = { now += 100L; now }
            )
            val scheduleRepo = SqlDelightScheduleRepository(
                database = database,
                idProvider = { "sched-${nextId++}" },
                clockProvider = { now += 100L; now }
            )

            val subject = subjectRepo.createSubject(
                SubjectDraft(
                    code = "CS 101",
                    name = "Data Structures",
                    room = "Lab 302",
                    colorHex = "#1565C0"
                )
            )

            val recurring = scheduleRepo.createBlock(
                ScheduleBlockDraft(
                    subjectId = subject.id,
                    title = "CS 101 Lecture",
                    location = "Lab 302",
                    isRecurring = true,
                    dayOfWeek = 1,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60 + 30,
                    colorHex = subject.colorHex
                )
            )
            assertTrue(recurring.isRecurring)
            assertEquals(1, recurring.dayOfWeek)

            // Verify SubjectWithStats reflects live scheduleCount
            val stats = subjectRepo.observeSubjectsWithStats().first()
            assertEquals(1, stats.first().scheduleCount)

            val updated = scheduleRepo.updateBlock(
                id = recurring.id,
                draft = ScheduleBlockDraft(
                    subjectId = subject.id,
                    title = "CS 101 Lecture Updated",
                    location = "Hall B",
                    isRecurring = true,
                    dayOfWeek = 2,
                    startMinute = 10 * 60,
                    endMinute = 11 * 60 + 30,
                    colorHex = subject.colorHex
                )
            )
            assertNotNull(updated)
            assertEquals("Hall B", updated.location)
            assertEquals(2, updated.dayOfWeek)

            val dec15 = LocalDate(2026, 12, 15)
            val savedOverride = scheduleRepo.saveOccurrenceOverride(
                blockId = recurring.id,
                occurrenceDate = dec15,
                draft = ScheduleOverrideDraft(
                    overrideDate = LocalDate(2026, 12, 16),
                    title = "Makeup Lab",
                    location = "Lab 201",
                    startMinute = 13 * 60,
                    endMinute = 14 * 60 + 30
                )
            )
            assertEquals(LocalDate(2026, 12, 16), savedOverride.overrideDate)
            assertEquals(1, scheduleRepo.observeAllOverrides().first().size)

            // Cancel same occurrence updates existing row via ON CONFLICT
            val canceled = scheduleRepo.cancelOccurrence(recurring.id, dec15)
            assertTrue(canceled.isCanceled)
            assertEquals(1, scheduleRepo.observeAllOverrides().first().size)

            assertTrue(scheduleRepo.restoreOccurrence(recurring.id, dec15))
            assertTrue(scheduleRepo.observeAllOverrides().first().isEmpty())

            // Create override again and verify deleting parent block cascades
            scheduleRepo.cancelOccurrence(recurring.id, dec15)
            assertEquals(1, scheduleRepo.observeAllOverrides().first().size)

            assertTrue(scheduleRepo.deleteBlock(recurring.id))
            assertFalse(scheduleRepo.deleteBlock(recurring.id))
            assertNull(scheduleRepo.getBlockById(recurring.id))
            assertTrue(scheduleRepo.observeAllOverrides().first().isEmpty())
            assertEquals(0, subjectRepo.observeSubjectsWithStats().first().first().scheduleCount)
        } finally {
            driver.close()
        }
    }

    @Test
    fun milestone1DatabaseMigratesCleanlyFromV1ToV2() = runTest {
        val tempDir = createTempDirectory("boardbuddy-v1-migration").toFile()
        val dbFile = File(tempDir, "boardbuddy.db")

        try {
            // 1. Seed a genuine Milestone 1 (version 1) SQLite database without override_date
            val rawProps = Properties().apply { put("foreign_keys", "true") }
            val v1Driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}", rawProps)
            try {
                listOf(
                    """
                    CREATE TABLE IF NOT EXISTS subject (
                        id TEXT NOT NULL PRIMARY KEY,
                        code TEXT NOT NULL,
                        name TEXT NOT NULL,
                        instructor TEXT NOT NULL DEFAULT '',
                        room TEXT NOT NULL DEFAULT '',
                        color_hex TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS schedule_block (
                        id TEXT NOT NULL PRIMARY KEY,
                        subject_id TEXT REFERENCES subject(id) ON DELETE SET NULL,
                        title TEXT NOT NULL,
                        location TEXT NOT NULL DEFAULT '',
                        day_of_week INTEGER,
                        specific_date TEXT,
                        start_minute INTEGER NOT NULL,
                        end_minute INTEGER NOT NULL,
                        is_recurring INTEGER NOT NULL DEFAULT 1,
                        color_hex TEXT NOT NULL,
                        reminder_minutes_before INTEGER,
                        reminder_muted INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS schedule_override (
                        id TEXT NOT NULL PRIMARY KEY,
                        block_id TEXT NOT NULL REFERENCES schedule_block(id) ON DELETE CASCADE,
                        occurrence_date TEXT NOT NULL,
                        is_canceled INTEGER NOT NULL DEFAULT 0,
                        override_title TEXT,
                        override_location TEXT,
                        override_start_minute INTEGER,
                        override_end_minute INTEGER,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        UNIQUE(block_id, occurrence_date)
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS assignment (
                        id TEXT NOT NULL PRIMARY KEY,
                        subject_id TEXT REFERENCES subject(id) ON DELETE SET NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        due_date TEXT NOT NULL,
                        due_minute INTEGER NOT NULL,
                        status TEXT NOT NULL DEFAULT 'TODO',
                        priority TEXT NOT NULL DEFAULT 'MEDIUM',
                        reminder_offsets_csv TEXT,
                        reminder_muted INTEGER NOT NULL DEFAULT 0,
                        completed_at INTEGER,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS note (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        content_markdown TEXT NOT NULL DEFAULT '',
                        subject_id TEXT REFERENCES subject(id) ON DELETE SET NULL,
                        schedule_block_id TEXT REFERENCES schedule_block(id) ON DELETE SET NULL,
                        assignment_id TEXT REFERENCES assignment(id) ON DELETE SET NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS attachment (
                        id TEXT NOT NULL PRIMARY KEY,
                        original_name TEXT NOT NULL,
                        stored_filename TEXT NOT NULL,
                        mime_type TEXT NOT NULL,
                        size_bytes INTEGER NOT NULL,
                        sha256 TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS attachment_link (
                        id TEXT NOT NULL PRIMARY KEY,
                        attachment_id TEXT NOT NULL REFERENCES attachment(id) ON DELETE CASCADE,
                        target_type TEXT NOT NULL,
                        target_id TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        UNIQUE(attachment_id, target_type, target_id)
                    );
                    """.trimIndent(),
                    """
                    CREATE TABLE IF NOT EXISTS app_setting (
                        key TEXT NOT NULL PRIMARY KEY,
                        value TEXT NOT NULL
                    );
                    """.trimIndent(),
                    """
                    INSERT INTO subject (id, code, name, instructor, room, color_hex, description, created_at, updated_at)
                    VALUES ('s-legacy', 'BIO 101', 'Biology', 'Dr. Tan', 'Sci 101', '#2E7D32', '', 100, 100);
                    """.trimIndent(),
                    "PRAGMA user_version = 1;"
                ).forEach { sql ->
                    v1Driver.execute(null, sql, 0)
                }
            } finally {
                v1Driver.close()
            }

            // 2. Open with DatabaseDriverFactory (must run 1.sqm cleanly and preserve v1 subject)
            val v2Driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
            try {
                val db = BoardBuddyDatabase(v2Driver)
                val subjectRepo = SqlDelightSubjectRepository(db)
                val scheduleRepo = SqlDelightScheduleRepository(db)

                val subjects = subjectRepo.observeSubjectsWithStats().first()
                assertEquals(1, subjects.size)
                assertEquals("BIO 101", subjects.first().subject.code)

                val block = scheduleRepo.createBlock(
                    ScheduleBlockDraft(
                        subjectId = "s-legacy",
                        title = "Biology Lab",
                        isRecurring = true,
                        dayOfWeek = 4,
                        startMinute = 13 * 60,
                        endMinute = 15 * 60,
                        colorHex = "#2E7D32"
                    )
                )
                val ov = scheduleRepo.saveOccurrenceOverride(
                    blockId = block.id,
                    occurrenceDate = LocalDate(2026, 12, 17),
                    draft = ScheduleOverrideDraft(
                        overrideDate = LocalDate(2026, 12, 18),
                        title = "Rescheduled Bio Lab",
                        location = "Sci 105",
                        startMinute = 14 * 60,
                        endMinute = 16 * 60
                    )
                )
                assertEquals(LocalDate(2026, 12, 18), ov.overrideDate)
            } finally {
                v2Driver.close()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun updatingRecurringDayOrDisablingRecurringClearsStaleOverrides() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            val scheduleRepo = SqlDelightScheduleRepository(database)

            // 1. Create Monday recurring block + override on Monday 2026-12-14
            val block = scheduleRepo.createBlock(
                ScheduleBlockDraft(
                    title = "Math Seminar",
                    isRecurring = true,
                    dayOfWeek = 1,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    colorHex = "#1565C0"
                )
            )
            scheduleRepo.saveOccurrenceOverride(
                blockId = block.id,
                occurrenceDate = LocalDate(2026, 12, 14),
                draft = ScheduleOverrideDraft(
                    overrideDate = LocalDate(2026, 12, 15),
                    title = "Moved Seminar",
                    location = "Room 2",
                    startMinute = 10 * 60,
                    endMinute = 11 * 60
                )
            )
            assertEquals(1, scheduleRepo.observeAllOverrides().first().size)

            // 2. Changing recurring dayOfWeek (Mon -> Wed) clears stale Monday overrides
            scheduleRepo.updateBlock(
                id = block.id,
                draft = ScheduleBlockDraft(
                    title = "Math Seminar",
                    isRecurring = true,
                    dayOfWeek = 3,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    colorHex = "#1565C0"
                )
            )
            assertTrue(scheduleRepo.observeAllOverrides().first().isEmpty())

            // 3. Create Wednesday override, then convert recurring -> one-off; clears overrides too
            scheduleRepo.cancelOccurrence(block.id, LocalDate(2026, 12, 16))
            assertEquals(1, scheduleRepo.observeAllOverrides().first().size)

            scheduleRepo.updateBlock(
                id = block.id,
                draft = ScheduleBlockDraft(
                    title = "One-off Seminar",
                    isRecurring = false,
                    specificDate = LocalDate(2026, 12, 18),
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    colorHex = "#1565C0"
                )
            )
            assertTrue(scheduleRepo.observeAllOverrides().first().isEmpty())
        } finally {
            driver.close()
        }
    }

    @Test
    fun malformedScheduleDatesAreHandledWithoutCrashing() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            val scheduleRepo = SqlDelightScheduleRepository(database)

            val validBlock = scheduleRepo.createBlock(
                ScheduleBlockDraft(
                    title = "Physics",
                    isRecurring = true,
                    dayOfWeek = 1,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    colorHex = "#1565C0"
                )
            )
            driver.execute(
                identifier = null,
                sql = """
                    INSERT INTO schedule_block (
                        id, subject_id, title, location, day_of_week, specific_date,
                        start_minute, end_minute, is_recurring, color_hex,
                        reminder_minutes_before, reminder_muted, created_at, updated_at
                    ) VALUES (
                        'bad-specific-date', NULL, 'Bad One-Off', '', NULL, '2026-99-99',
                        600, 660, 0, '#1565C0', NULL, 0, 1000, 1000
                    );
                """.trimIndent(),
                parameters = 0
            )
            driver.execute(
                identifier = null,
                sql = """
                    INSERT INTO schedule_override (
                        id, block_id, occurrence_date, is_canceled, override_date,
                        override_title, override_location, override_start_minute,
                        override_end_minute, created_at, updated_at
                    ) VALUES (
                        'bad-occurrence', '${validBlock.id}', 'invalid-date', 0, NULL,
                        NULL, NULL, NULL, NULL, 1000, 1000
                    );
                """.trimIndent(),
                parameters = 0
            )
            driver.execute(
                identifier = null,
                sql = """
                    INSERT INTO schedule_override (
                        id, block_id, occurrence_date, is_canceled, override_date,
                        override_title, override_location, override_start_minute,
                        override_end_minute, created_at, updated_at
                    ) VALUES (
                        'bad-override-date', '${validBlock.id}', '2026-12-14', 0, 'bad-target',
                        'Corrupt Move', NULL, NULL, NULL, 1000, 1000
                    );
                """.trimIndent(),
                parameters = 0
            )

            val loadedBadBlock = scheduleRepo.getBlockById("bad-specific-date")
            assertNotNull(loadedBadBlock)
            assertNull(loadedBadBlock.specificDate)

            val overrides = scheduleRepo.observeAllOverrides().first()
            assertEquals(listOf("bad-override-date"), overrides.map { it.id })
            assertNull(overrides.single().overrideDate)

            val canceled = scheduleRepo.cancelOccurrence(validBlock.id, LocalDate(2026, 12, 14))
            assertTrue(canceled.isCanceled)
            assertNull(canceled.overrideDate)
        } finally {
            driver.close()
        }
    }
}
