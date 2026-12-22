package com.boardbuddy.ui.subjects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.model.SubjectValidationErrors
import com.boardbuddy.model.SubjectValidator
import com.boardbuddy.ui.components.SlideOverFormScaffold
import com.boardbuddy.ui.components.SubjectColorSwatchPicker
import kotlinx.coroutines.launch

/**
 * Slide-over form used both for creating a subject (Layer 1) and editing an existing one (Layer 2).
 */
@Composable
fun SubjectFormSlideOver(
    existingSubject: Subject?,
    isStackedLayer: Boolean,
    onCancel: () -> Unit,
    onSave: suspend (SubjectDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val initialDraft = remember(existingSubject?.id) {
        if (existingSubject != null) {
            SubjectDraft(
                code = existingSubject.code,
                name = existingSubject.name,
                instructor = existingSubject.instructor,
                room = existingSubject.room,
                colorHex = existingSubject.colorHex,
                description = existingSubject.description
            )
        } else {
            SubjectDraft()
        }
    }

    var code by remember(existingSubject?.id) { mutableStateOf(initialDraft.code) }
    var name by remember(existingSubject?.id) { mutableStateOf(initialDraft.name) }
    var instructor by remember(existingSubject?.id) { mutableStateOf(initialDraft.instructor) }
    var room by remember(existingSubject?.id) { mutableStateOf(initialDraft.room) }
    var colorHex by remember(existingSubject?.id) { mutableStateOf(initialDraft.colorHex) }
    var description by remember(existingSubject?.id) { mutableStateOf(initialDraft.description) }
    var errors by remember(existingSubject?.id) { mutableStateOf(SubjectValidationErrors()) }
    var attemptedSubmit by remember(existingSubject?.id) { mutableStateOf(false) }
    var isSaving by remember(existingSubject?.id) { mutableStateOf(false) }

    fun currentDraft() = SubjectDraft(
        code = code,
        name = name,
        instructor = instructor,
        room = room,
        colorHex = colorHex,
        description = description
    )

    fun revalidateIfNeeded(draft: SubjectDraft) {
        if (attemptedSubmit) {
            errors = SubjectValidator.validate(draft)
        }
    }

    val headerAccent = SubjectColorPalette.parseHexColor(colorHex)

    SlideOverFormScaffold(
        accentColor = headerAccent,
        title = if (existingSubject == null) "New Subject" else "Edit Subject",
        subtitle = if (existingSubject == null) "Add a course to your offline planner" else "Update course details",
        showBackButton = isStackedLayer,
        backContentDescription = "Back to subject details",
        closeContentDescription = "Close form",
        onClose = onCancel,
        saveLabel = when {
            isSaving -> "Saving..."
            existingSubject == null -> "Save Subject"
            else -> "Save Changes"
        },
        saveEnabled = !isSaving,
        onSave = {
            if (isSaving) return@SlideOverFormScaffold
            attemptedSubmit = true
            val draft = currentDraft()
            val validation = SubjectValidator.validate(draft)
            errors = validation
            if (validation.isValid) {
                isSaving = true
                coroutineScope.launch {
                    try {
                        onSave(draft.normalized())
                    } finally {
                        isSaving = false
                    }
                }
            }
        }
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it
                revalidateIfNeeded(currentDraft().copy(code = it))
            },
            label = { Text("Course Code *") },
            placeholder = { Text("e.g., CS 101") },
            singleLine = true,
            isError = errors.codeError != null,
            supportingText = errors.codeError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                revalidateIfNeeded(currentDraft().copy(name = it))
            },
            label = { Text("Subject Name *") },
            placeholder = { Text("e.g., Data Structures & Algorithms") },
            singleLine = true,
            isError = errors.nameError != null,
            supportingText = errors.nameError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = instructor,
                onValueChange = {
                    instructor = it
                    revalidateIfNeeded(currentDraft().copy(instructor = it))
                },
                label = { Text("Instructor") },
                placeholder = { Text("e.g., Prof. Reyes") },
                singleLine = true,
                isError = errors.instructorError != null,
                supportingText = errors.instructorError?.let { msg -> { Text(msg) } },
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = room,
                onValueChange = {
                    room = it
                    revalidateIfNeeded(currentDraft().copy(room = it))
                },
                label = { Text("Room / Building") },
                placeholder = { Text("e.g., Lab 302") },
                singleLine = true,
                isError = errors.roomError != null,
                supportingText = errors.roomError?.let { msg -> { Text(msg) } },
                modifier = Modifier.weight(1f)
            )
        }

        SubjectColorSwatchPicker(
            label = "Course Accent Color",
            selectedHex = colorHex,
            onSelectHex = { colorHex = it },
            swatchSize = 34.dp,
            checkIconSize = 16.dp
        )

        OutlinedTextField(
            value = description,
            onValueChange = {
                description = it
                revalidateIfNeeded(currentDraft().copy(description = it))
            },
            label = { Text("Description / Syllabus Notes") },
            placeholder = { Text("Optional details, grading breakdown, or textbook info...") },
            minLines = 3,
            maxLines = 6,
            isError = errors.descriptionError != null,
            supportingText = errors.descriptionError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
