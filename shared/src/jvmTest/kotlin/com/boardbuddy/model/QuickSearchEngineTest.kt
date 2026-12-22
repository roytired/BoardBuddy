package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuickSearchEngineTest {

    @Test
    fun searchesAcrossSubjectsDeadlinesNotesAndAttachmentsWithTitleRanking() {
        val subject = Subject(
            id = "sub-1",
            code = "CS 201",
            name = "Algorithms",
            instructor = "Prof. Reyes",
            room = "Room 304",
            colorHex = "#1565C0",
            description = "Graph theory",
            createdAt = 1L,
            updatedAt = 1L
        )
        val assignment = Assignment(
            id = "asg-1",
            subjectId = subject.id,
            title = "Graph Traversal Lab",
            description = "Implement BFS and DFS",
            dueDate = LocalDate(2026, 12, 20),
            dueMinute = 23 * 60 + 59,
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.HIGH,
            reminderOffsetsMinutes = null,
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val note = Note(
            id = "note-1",
            title = "BFS Study Sheet",
            contentMarkdown = "Remember graph adjacency lists.",
            subjectId = subject.id,
            scheduleBlockId = null,
            assignmentId = assignment.id,
            createdAt = 1L,
            updatedAt = 1L
        )
        val attachment = Attachment(
            id = "att-1",
            originalName = "graph_notes.pdf",
            storedFilename = "att-1.pdf",
            mimeType = "application/pdf",
            sizeBytes = 2048L,
            sha256 = "abc123",
            createdAt = 1L
        )
        val link = AttachmentLink(
            id = "lnk-1",
            attachmentId = attachment.id,
            targetType = AttachmentTargetType.NOTE,
            targetId = note.id,
            createdAt = 1L
        )

        val matches = QuickSearchEngine.search(
            query = "graph",
            subjects = listOf(subject),
            assignments = listOf(assignment),
            notes = listOf(note),
            attachments = listOf(attachment),
            attachmentLinks = listOf(link)
        )

        assertEquals(4, matches.size)
        // Prefix title matches ("Graph Traversal Lab", "graph_notes.pdf") rank ahead of description/body hits
        assertTrue(matches[0].title.startsWith("Graph", ignoreCase = true))
        val attMatch = matches.first { it.kind == SearchResultKind.ATTACHMENT }
        assertEquals(AttachmentTargetType.NOTE, attMatch.linkedTargetType)
        assertEquals(note.id, attMatch.linkedTargetId)
    }

    @Test
    fun matchesAssignmentsAndNotesBySubjectNameAndRanksCodeAheadOfName() {
        val algorithmsSubject = Subject(
            id = "sub-algo",
            code = "CS 201",
            name = "Algorithms",
            instructor = "Prof. Reyes",
            room = "Room 304",
            colorHex = "#1565C0",
            description = "Complexity and trees",
            createdAt = 1L,
            updatedAt = 1L
        )
        val algoAssignment = Assignment(
            id = "asg-algo",
            subjectId = algorithmsSubject.id,
            title = "Problem Set 1",
            description = "Solve recurrence relations",
            dueDate = LocalDate(2026, 12, 20),
            dueMinute = 23 * 60 + 59,
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.MEDIUM,
            reminderOffsetsMinutes = null,
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val algoNote = Note(
            id = "note-algo",
            title = "Lecture 1 Summary",
            contentMarkdown = "Master theorem notes",
            subjectId = algorithmsSubject.id,
            scheduleBlockId = null,
            assignmentId = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val byName = QuickSearchEngine.search(
            query = "algorithms",
            subjects = listOf(algorithmsSubject),
            assignments = listOf(algoAssignment),
            notes = listOf(algoNote),
            attachments = emptyList(),
            attachmentLinks = emptyList()
        )
        assertEquals(
            listOf(SearchResultKind.SUBJECT, SearchResultKind.ASSIGNMENT, SearchResultKind.NOTE),
            byName.map { it.kind }
        )

        val codeMatchSubject = Subject(
            id = "sub-code",
            code = "DATA",
            name = "Information Systems",
            instructor = "",
            room = "",
            colorHex = "#2E7D32",
            description = "",
            createdAt = 1L,
            updatedAt = 1L
        )
        val nameMatchSubject = Subject(
            id = "sub-name",
            code = "CS 310",
            name = "Data Structures",
            instructor = "",
            room = "",
            colorHex = "#6A1B9A",
            description = "",
            createdAt = 1L,
            updatedAt = 1L
        )
        val codeAssignment = algoAssignment.copy(
            id = "asg-code",
            subjectId = codeMatchSubject.id,
            title = "Homework A"
        )
        val nameAssignment = algoAssignment.copy(
            id = "asg-name",
            subjectId = nameMatchSubject.id,
            title = "Homework B"
        )
        val assignmentMatches = QuickSearchEngine.search(
            query = "data",
            subjects = listOf(codeMatchSubject, nameMatchSubject),
            assignments = listOf(nameAssignment, codeAssignment),
            notes = emptyList(),
            attachments = emptyList(),
            attachmentLinks = emptyList()
        ).filter { it.kind == SearchResultKind.ASSIGNMENT }

        assertEquals(listOf("asg-code", "asg-name"), assignmentMatches.map { it.id })
    }
}
