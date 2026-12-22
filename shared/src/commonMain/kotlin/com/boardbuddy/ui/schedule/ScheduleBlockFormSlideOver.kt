package com.boardbuddy.ui.schedule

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleBlockDraft
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.ScheduleValidationErrors
import com.boardbuddy.model.ScheduleValidator
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * Slide-over form for creating or editing a weekly recurring or one-off [ScheduleBlock].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleBlockFormSlideOver(
    existingBlock: ScheduleBlock?,
    subjects: List<Subject>,
    allBlocks: List<ScheduleBlock>,
    allOverrides: List<ScheduleOverride>,
    initialSubjectId: String?,
    initialDayOfWeek: Int?,
    initialDate: LocalDate?,
    initialStartMinute: Int?,
    initialEndMinute: Int?,
    defaultClassReminderMinutes: Int = 15,
    isStackedLayer: Boolean,
    onCancel: () -> Unit,
    onSave: suspend (ScheduleBlockDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { PlatformUtil.todayLocalDate() }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val defaultSubject = remember(existingBlock?.id, initialSubjectId, subjects) {
        val targetId = existingBlock?.subjectId ?: initialSubjectId
        targetId?.let { id -> subjects.firstOrNull { it.id == id } }
    }

    var isRecurring by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.isRecurring ?: true)
    }
    var subjectId by remember(existingBlock?.id, initialSubjectId) {
        mutableStateOf(existingBlock?.subjectId ?: initialSubjectId)
    }
    var title by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.title ?: defaultSubject?.let { "${it.code} Class" }.orEmpty())
    }
    var location by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.location ?: defaultSubject?.room.orEmpty())
    }
    var dayOfWeek by remember(existingBlock?.id, initialDayOfWeek) {
        mutableStateOf(
            existingBlock?.dayOfWeek
                ?: initialDayOfWeek
                ?: initialDate?.let { ScheduleEngine.isoDayOfWeek(it) }
                ?: ScheduleEngine.isoDayOfWeek(today)
        )
    }
    var dateText by remember(existingBlock?.id, initialDate) {
        mutableStateOf(
            (existingBlock?.specificDate ?: initialDate ?: today).toString()
        )
    }
    var startMinute by remember(existingBlock?.id, initialStartMinute) {
        mutableStateOf(existingBlock?.startMinute ?: initialStartMinute ?: (9 * 60))
    }
    var endMinute by remember(existingBlock?.id, initialEndMinute) {
        mutableStateOf(existingBlock?.endMinute ?: initialEndMinute ?: ((initialStartMinute ?: 9 * 60) + 60))
    }
    var colorHex by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.colorHex ?: defaultSubject?.colorHex ?: SubjectColorPalette.defaultHex)
    }
    var reminderMinutesBefore by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.reminderMinutesBefore)
    }
    var reminderMuted by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.reminderMuted ?: false)
    }
    var errors by remember(existingBlock?.id) { mutableStateOf(ScheduleValidationErrors()) }
    var attemptedSubmit by remember(existingBlock?.id) { mutableStateOf(false) }
    var isSaving by remember(existingBlock?.id) { mutableStateOf(false) }

    fun parseDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    val parsedDate = remember(dateText) {
        parseDate(dateText)
    }

    fun currentDraft(specificDateRaw: String = dateText) = ScheduleBlockDraft(
        subjectId = subjectId,
        title = title,
        location = location,
        isRecurring = isRecurring,
        dayOfWeek = if (isRecurring) dayOfWeek else null,
        specificDate = if (isRecurring) null else parseDate(specificDateRaw),
        startMinute = startMinute,
        endMinute = endMinute,
        colorHex = colorHex,
        reminderMinutesBefore = if (reminderMuted) null else reminderMinutesBefore,
        reminderMuted = reminderMuted
    )

    fun revalidateIfNeeded(draft: ScheduleBlockDraft = currentDraft()) {
        if (attemptedSubmit) {
            errors = ScheduleValidator.validateBlock(draft)
        }
    }

    val overlapWarningText = remember(
        isRecurring,
        dayOfWeek,
        parsedDate,
        startMinute,
        endMinute,
        allBlocks,
        allOverrides,
        subjectsById,
        existingBlock?.id
    ) {
        if (endMinute <= startMinute) return@remember null
        if (isRecurring) {
            val conflicts = ScheduleEngine.findRecurringOverlaps(
                dayOfWeek = dayOfWeek,
                startMinute = startMinute,
                endMinute = endMinute,
                blocks = allBlocks,
                ignoreBlockId = existingBlock?.id
            )
            if (conflicts.isEmpty()) null
            else "Weekly overlap with: " + conflicts.joinToString(", ") {
                "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
            }
        } else {
            val targetDate = parsedDate ?: return@remember null
            val dayInstances = ScheduleEngine.expandRange(
                blocks = allBlocks,
                overrides = allOverrides,
                subjectsById = subjectsById,
                startDate = targetDate,
                endDate = targetDate
            )
            val conflicts = ScheduleEngine.findOverlaps(
                candidateDate = targetDate,
                startMinute = startMinute,
                endMinute = endMinute,
                existingInstances = dayInstances,
                ignoreBlockId = existingBlock?.id
            )
            if (conflicts.isEmpty()) null
            else "Overlaps on ${ScheduleEngine.formatShortDate(targetDate)} with: " + conflicts.joinToString(", ") {
                "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
            }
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
                            contentDescription = "Back"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (existingBlock == null) "New Schedule Block" else "Edit Schedule Block",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isRecurring) "Repeats every week on the selected day" else "Single dated event or study session",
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
            // Block Type Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Schedule Type", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isRecurring,
                        onClick = {
                            isRecurring = true
                            revalidateIfNeeded(currentDraft().copy(isRecurring = true, dayOfWeek = dayOfWeek))
                        },
                        label = { Text("Weekly Recurring") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    FilterChip(
                        selected = !isRecurring,
                        onClick = {
                            isRecurring = false
                            revalidateIfNeeded(currentDraft().copy(isRecurring = false))
                        },
                        label = { Text("One-Off Block") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
            }

            // Linked Subject Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Linked Subject (Optional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = subjectId == null,
                        onClick = { subjectId = null },
                        label = { Text("None (Custom)") },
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
                            onClick = {
                                subjectId = subj.id
                                colorHex = subj.colorHex
                                if (title.isBlank()) title = "${subj.code} Lecture"
                                if (location.isBlank() && subj.room.isNotBlank()) location = subj.room
                            },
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
                label = { Text("Session Title *") },
                placeholder = { Text("e.g., CS 101 Lecture or Midterm Review") },
                singleLine = true,
                isError = errors.titleError != null,
                supportingText = errors.titleError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    revalidateIfNeeded(currentDraft().copy(location = it))
                },
                label = { Text("Room / Location") },
                placeholder = { Text("e.g., Room 302 or Library") },
                singleLine = true,
                isError = errors.locationError != null,
                supportingText = errors.locationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            if (isRecurring) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Day of Week *", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { day ->
                            FilterChip(
                                selected = dayOfWeek == day,
                                onClick = {
                                    dayOfWeek = day
                                    revalidateIfNeeded(currentDraft().copy(dayOfWeek = day))
                                },
                                label = { Text(ScheduleEngine.dayOfWeekShortLabel(day)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }
                    }
                }
            } else {
                DateStepperSection(
                    label = "Date (YYYY-MM-DD) *",
                    dateText = dateText,
                    parsedDate = parsedDate,
                    errorText = errors.dayOrDateError,
                    today = today,
                    onDateTextChange = {
                        dateText = it
                        revalidateIfNeeded(currentDraft(specificDateRaw = it))
                    }
                )
            }

            TimeRangeNudgeEditor(
                startMinute = startMinute,
                endMinute = endMinute,
                errorText = errors.timeError,
                onRangeChange = { newStart, newEnd ->
                    startMinute = newStart
                    endMinute = newEnd
                    revalidateIfNeeded(currentDraft().copy(startMinute = newStart, endMinute = newEnd))
                }
            )

            if (overlapWarningText != null) {
                OverlapWarningBanner(summary = overlapWarningText)
            }

            // Accent Color Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Block Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubjectColorPalette.swatches.forEach { swatch ->
                        val swatchColor = SubjectColorPalette.parseHexColor(swatch.hex)
                        val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Reminder Offset Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reminder", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val defaultShort = if (defaultClassReminderMinutes == 60) "1h" else "${defaultClassReminderMinutes}m"
                    val options = listOf<Pair<String, Int?>>(
                        "Default ($defaultShort)" to null,
                        "5m before" to 5,
                        "10m before" to 10,
                        "30m before" to 30,
                        "1h before" to 60
                    )
                    options.forEach { (label, mins) ->
                        val selected = !reminderMuted && reminderMinutesBefore == mins
                        FilterChip(
                            selected = selected,
                            onClick = {
                                reminderMuted = false
                                reminderMinutesBefore = mins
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
                    val validation = ScheduleValidator.validateBlock(draft)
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
                        existingBlock == null -> "Save Block"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
