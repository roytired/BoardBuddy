package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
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
    onCancel: () -> Unit,
    onSave: suspend (AssignmentDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { PlatformUtil.todayLocalDate() }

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

    val isCompactForm = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val formHPad = if (isCompactForm) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(accentColor)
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
                            contentDescription = "Back"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (existingAssignment == null) "New Assignment" else "Edit Assignment",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Set due date, priority, status, and reminder timing",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close"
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
            // Subject Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Linked Subject (Optional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = subjectId == null,
                        onClick = { subjectId = null },
                        label = { Text("Standalone") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    subjects.forEach { subj ->
                        val selected = subjectId == subj.id
                        val swatch = SubjectColorPalette.parseHexColor(subj.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = { subjectId = subj.id },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            },
                            label = { Text(subj.code) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = swatch.copy(alpha = 0.14f),
                                selectedLabelColor = BoardBuddyColors.TextPrimary
                            )
                        )
                    }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Due Date (YYYY-MM-DD) *", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val base = parsedDueDate ?: today
                            val next = base.minus(1, DateTimeUnit.DAY).toString()
                            dueDateText = next
                            revalidateIfNeeded(currentDraft(dueDateRaw = next))
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("-1d")
                    }
                    OutlinedTextField(
                        value = dueDateText,
                        onValueChange = {
                            dueDateText = it
                            revalidateIfNeeded(currentDraft(dueDateRaw = it))
                        },
                        singleLine = true,
                        isError = errors.dueDateError != null,
                        placeholder = { Text("YYYY-MM-DD") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val base = parsedDueDate ?: today
                            val next = base.plus(1, DateTimeUnit.DAY).toString()
                            dueDateText = next
                            revalidateIfNeeded(currentDraft(dueDateRaw = next))
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+1d")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val next = today.toString()
                        dueDateText = next
                        revalidateIfNeeded(currentDraft(dueDateRaw = next))
                    }) { Text("Today") }
                    TextButton(onClick = {
                        val next = today.plus(1, DateTimeUnit.DAY).toString()
                        dueDateText = next
                        revalidateIfNeeded(currentDraft(dueDateRaw = next))
                    }) { Text("Tomorrow") }
                    TextButton(onClick = {
                        val next = today.plus(7, DateTimeUnit.DAY).toString()
                        dueDateText = next
                        revalidateIfNeeded(currentDraft(dueDateRaw = next))
                    }) { Text("+7 Days") }
                }
                if (errors.dueDateError != null) {
                    Text(
                        text = errors.dueDateError ?: "",
                        color = BoardBuddyColors.Danger,
                        fontSize = 12.sp
                    )
                } else if (parsedDueDate != null) {
                    val dayName = ScheduleEngine.dayOfWeekFullLabel(ScheduleEngine.isoDayOfWeek(parsedDueDate))
                    Text(
                        text = "$dayName, ${ScheduleEngine.formatShortDate(parsedDueDate)}, ${parsedDueDate.year}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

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
                    val defaultLabel = "Default (${formatOffsetsShort(defaultAssignmentReminderOffsets)})"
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
                        existingAssignment == null -> "Save Assignment"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun formatOffsetsShort(offsets: List<Int>): String {
    if (offsets.isEmpty()) return "none"
    return offsets.joinToString(" + ") { mins ->
        when {
            mins == 0 -> "due"
            mins % 1440 == 0 -> "${mins / 1440}d"
            mins % 60 == 0 -> "${mins / 60}h"
            else -> "${mins}m"
        }
    }
}
