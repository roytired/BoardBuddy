package com.boardbuddy.ui.subjects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.model.SubjectValidationErrors
import com.boardbuddy.model.SubjectValidator
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch

/**
 * Slide-over form used both for creating a subject (Layer 1) and editing an existing one (Layer 2).
 */
@OptIn(ExperimentalLayoutApi::class)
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

    val isCompactForm = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val formHPad = if (isCompactForm) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(headerAccent)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = formHPad, vertical = if (isCompactForm) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isStackedLayer) {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = BoardBuddyIcons.ArrowBack,
                            contentDescription = "Back to subject details"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (existingSubject == null) "New Subject" else "Edit Subject",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (existingSubject == null) "Add a course to your offline planner" else "Update course details",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close form"
                )
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(formHPad),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Course Accent Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubjectColorPalette.swatches.forEach { swatch ->
                        val swatchColor = SubjectColorPalette.parseHexColor(swatch.hex)
                        val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, BoardBuddyColors.TextPrimary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorHex = swatch.hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Check,
                                    contentDescription = swatch.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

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

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@Button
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
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.BrandPrimary,
                    contentColor = BoardBuddyColors.OnBrandPrimary
                )
            ) {
                Text(
                    text = when {
                        isSaving -> "Saving..."
                        existingSubject == null -> "Save Subject"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
