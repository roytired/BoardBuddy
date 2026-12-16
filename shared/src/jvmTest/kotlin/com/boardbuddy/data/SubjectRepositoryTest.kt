package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubjectRepositoryTest {

    @Test
    fun crudOperationsWorkOnInMemorySqlite() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            var nextId = 1
            var now = 1_000L
            val repository = SqlDelightSubjectRepository(
                database = database,
                idProvider = { "sub-${nextId++}" },
                clockProvider = { now += 100L; now }
            )

            assertTrue(repository.observeSubjectsWithStats().first().isEmpty())

            val created = repository.createSubject(
                SubjectDraft(
                    code = "  CS 101 ",
                    name = " Data Structures ",
                    instructor = " Prof. Reyes ",
                    room = " Lab 302 ",
                    colorHex = "#1565c0",
                    description = " Trees and graphs "
                )
            )
            assertEquals("sub-1", created.id)
            assertEquals("CS 101", created.code)
            assertEquals("Data Structures", created.name)
            assertEquals("#1565C0", created.colorHex)

            val listAfterCreate = repository.observeSubjectsWithStats().first()
            assertEquals(1, listAfterCreate.size)
            assertEquals(0, listAfterCreate.first().scheduleCount)
            assertEquals(0, listAfterCreate.first().openAssignmentCount)
            assertEquals(0, listAfterCreate.first().noteCount)

            val fetched = repository.getSubjectById("sub-1")
            assertNotNull(fetched)
            assertEquals("Prof. Reyes", fetched.instructor)

            val updated = repository.updateSubject(
                id = "sub-1",
                draft = SubjectDraft(
                    code = "CS 102",
                    name = "Algorithms",
                    instructor = "Dr. Santos",
                    room = "Room 405",
                    colorHex = "#00796B",
                    description = "Dynamic programming"
                )
            )
            assertNotNull(updated)
            assertEquals("CS 102", updated.code)
            assertEquals("Algorithms", updated.name)
            assertEquals(created.createdAt, updated.createdAt)
            assertTrue(updated.updatedAt > created.createdAt)

            assertTrue(repository.deleteSubject("sub-1"))
            assertFalse(repository.deleteSubject("sub-1"))
            assertNull(repository.getSubjectById("sub-1"))
            assertTrue(repository.observeSubjectsWithStats().first().isEmpty())
        } finally {
            driver.close()
        }
    }

    @Test
    fun fileBackedSqliteReopensCleanlyAndPreservesData() = runTest {
        val tempDir = createTempDirectory("boardbuddy-db-test").toFile()
        val dbFile = File(tempDir, "boardbuddy.db")

        try {
            val driver1 = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
            try {
                val repo1 = SqlDelightSubjectRepository(BoardBuddyDatabase(driver1))
                repo1.createSubject(
                    SubjectDraft(
                        code = "MATH 21",
                        name = "Calculus II",
                        instructor = "Prof. Cruz",
                        room = "MB 204",
                        colorHex = "#6A1B9A"
                    )
                )
            } finally {
                driver1.close()
            }

            // Reopening the same SQLite file must not throw "table already exists"
            val driver2 = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
            try {
                val repo2 = SqlDelightSubjectRepository(BoardBuddyDatabase(driver2))
                val loaded = repo2.observeSubjectsWithStats().first()
                assertEquals(1, loaded.size)
                assertEquals("MATH 21", loaded.first().subject.code)
                assertEquals("Calculus II", loaded.first().subject.name)
            } finally {
                driver2.close()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
