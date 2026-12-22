package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentDraft
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.AssignmentValidationErrors
import com.boardbuddy.model.AssignmentValidator
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.components.SlideOverFormScaffold
import com.boardbuddy.ui.components.SubjectChipSelector
import com.boardbuddy.ui.components.formatReminderOffsetsShort
import com.boardbuddy.ui.schedule.DateStepperSection
import com.boardbuddy.ui.theme.BoardBuddyColors
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Slide-over form for creating or editing an [Assignment] (Layer 1 or Layer 2).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssignmentFormSlideOver(
    existingAssignment: Assignment?,
    subjects: List<Subject>,
    initialSubjectId: String?,
    initialDueDate: LocalDate?,
    defaultAssignmentReminderOffsets: List<Int> = listOf(1440, 60),
    isStackedLayer: Boolean,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    onCancel: () -> Unit,
    onSave: suspend (AssignmentDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var subjectId by remember(existingAssignment?.id, initialSubjectId) {
        mutableStateOf(existingAssignment?.subjectId ?: initialSubjectId)
    }
    var title by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.title.orEmpty())
    }
    var description by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.description.orEmpty())
    }
    var dueDateText by remember(existingAssignment?.id, initialDueDate) {
        mutableStateOf((existingAssignment?.dueDate ?: initialDueDate ?: today.plus(1, DateTimeUnit.DAY)).toString())
    }
    var dueMinute by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.dueMinute ?: (23 * 60 + 59))
    }
    var status by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.status ?: AssignmentStatus.TODO)
    }
    var priority by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.priority ?: AssignmentPriority.MEDIUM)
    }
    var reminderOffsets by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.reminderOffsetsMinutes)
    }
    var reminderMuted by remember(existingAssignment?.id) {
        mutableStateOf(existingAssignment?.reminderMuted ?: false)
    }
    var errors by remember(existingAssignment?.id) { mutableStateOf(AssignmentValidationErrors()) }
    var attemptedSubmit by remember(existingAssignment?.id) { mutableStateOf(false) }
    var isSaving by remember(existingAssignment?.id) { mutableStateOf(false) }

    fun parseDueDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    val parsedDueDate = remember(dueDateText) {
        parseDueDate(dueDateText)
    }

    fun currentDraft(dueDateRaw: String = dueDateText) = AssignmentDraft(
        subjectId = subjectId,
        title = title,
        description = description,
        dueDate = parseDueDate(dueDateRaw),
        dueMinute = dueMinute,
        status = status,
        priority = priority,
        reminderOffsetsMinutes = reminderOffsets,
        reminderMuted = reminderMuted
    )

    fun revalidateIfNeeded(draft: AssignmentDraft = currentDraft()) {
        if (attemptedSubmit) {
            errors = AssignmentValidator.validate(draft)
        }
    }

    val selectedSubject = subjectId?.let { id -> subjects.firstOrNull { it.id == id } }
    val accentColor = selectedSubject?.let { SubjectColorPalette.parseHexColor(it.colorHex) }
        ?: BoardBuddyColors.BrandPrimary

    SlideOverFormScaffold(
        accentColor = accentColor,
        title = if (existingAssignment == null) "New Assignment" else "Edit Assignment",
        subtitle = "Set due date, priority, status, and reminder timing",
        showBackButton = isStackedLayer,
        onClose = onCancel,
        saveLabel = when {
            isSaving -> "Saving..."
            existingAssignment == null -> "Save Assignment"
            else -> "Save Changes"
        },
        saveEnabled = !isSaving,
        onSave = {
            if (isSaving) return@SlideOverFormScaffold
            attemptedSubmit = true
            val draft = currentDraft()
            val validation = AssignmentValidator.validate(draft)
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
        // Subject Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Linked Subject (Optional)", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubjectChipSelector(
                    subjects = subjects,
                    selectedSubjectId = subjectId,
                    onSelectSubject = { subjectId = it.id },
                    nullOptionLabel = "Standalone",
                    onSelectNull = { subjectId = null }
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                revalidateIfNeeded(currentDraft().copy(title = it))
            },
            label = { Text("Assignment Title *") },
            placeholder = { Text("e.g., Lab Report 3 or Midterm Project") },
            singleLine = true,
            isError = errors.titleError != null,
            supportingText = errors.titleError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth()
        )

        // Due Date Stepper + Quick Presets
        DateStepperSection(
            label = "Due Date (YYYY-MM-DD) *",
            dateText = dueDateText,
            parsedDate = parsedDueDate,
            errorText = errors.dueDateError,
            today = today,
            onDateTextChange = {
                dueDateText = it
                revalidateIfNeeded(currentDraft(dueDateRaw = it))
            },
            quickPresets = listOf(
                "Today" to today,
                "Tomorrow" to today.plus(1, DateTimeUnit.DAY),
                "+7 Days" to today.plus(7, DateTimeUnit.DAY)
            )
        )

        // Due Time Controls
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BoardBuddyColors.SurfaceMuted,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Due Time", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = ScheduleEngine.formatMinuteOfDay(dueMinute),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BoardBuddyColors.BrandPrimary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            dueMinute = (dueMinute - 15).coerceIn(0, 1439)
                            revalidateIfNeeded()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) { Text("-15m", fontSize = 12.sp) }

                    OutlinedButton(
                        onClick = {
                            dueMinute = (dueMinute + 15).coerceIn(0, 1439)
                            revalidateIfNeeded()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) { Text("+15m", fontSize = 12.sp) }

                    listOf(
                        "9:00 AM" to 9 * 60,
                        "12:00 PM" to 12 * 60,
                        "5:00 PM" to 17 * 60,
                        "11:59 PM" to 23 * 60 + 59
                    ).forEach { (label, mins) ->
                        FilterChip(
                            selected = dueMinute == mins,
                            onClick = {
                                dueMinute = mins
                                revalidateIfNeeded()
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                selectedLabelColor = BoardBuddyColors.BrandPrimary
                            )
                        )
                    }
                }
            }
        }

        // Priority & Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssignmentPriority.entries.forEach { pri ->
                        FilterChip(
                            selected = priority == pri,
                            onClick = { priority = pri },
                            label = { Text(pri.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                selectedLabelColor = BoardBuddyColors.BrandPrimary
                            )
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssignmentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                selectedLabelColor = BoardBuddyColors.BrandPrimary
                            )
                        )
                    }
                }
            }
        }

        // Reminder Presets
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reminders", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val defaultLabel = "Default (${formatReminderOffsetsShort(defaultAssignmentReminderOffsets)})"
                val presets = listOf<Pair<String, List<Int>?>>(
                    defaultLabel to null,
                    "1h before" to listOf(60),
                    "1d before" to listOf(1440),
                    "3d + 1d" to listOf(4320, 1440),
                    "At due time" to listOf(0)
                )
                presets.forEach { (label, offsets) ->
                    val selected = !reminderMuted && reminderOffsets == offsets
                    FilterChip(
                        selected = selected,
                        onClick = {
                            reminderMuted = false
                            reminderOffsets = offsets
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
                FilterChip(
                    selected = reminderMuted,
                    onClick = { reminderMuted = true },
                    label = { Text("Muted") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BoardBuddyColors.DangerSoft,
                        selectedLabelColor = BoardBuddyColors.Danger
                    )
                )
            }
        }

        OutlinedTextField(
            value = description,
            onValueChange = {
                description = it
                revalidateIfNeeded(currentDraft().copy(description = it))
            },
            label = { Text("Description / Notes") },
            placeholder = { Text("Submission link, textbook pages, grading rubric...") },
            minLines = 3,
            maxLines = 6,
            isError = errors.descriptionError != null,
            supportingText = errors.descriptionError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
