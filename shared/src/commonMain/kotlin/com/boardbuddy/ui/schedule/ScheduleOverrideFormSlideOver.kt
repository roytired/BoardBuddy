package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.ScheduleOverrideDraft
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
 * Layer 2 slide-over for adjusting or moving a single occurrence of a recurring class
 * without modifying the rest of the weekly series.
 */
@Composable
fun ScheduleOverrideFormSlideOver(
    instance: ScheduleInstance,
    allBlocks: List<ScheduleBlock>,
    allOverrides: List<ScheduleOverride>,
    subjects: List<Subject>,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    onCancel: () -> Unit,
    onRevertToSeries: suspend () -> Unit,
    onSave: suspend (ScheduleOverrideDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var dateText by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.effectiveDate.toString())
    }
    var title by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.title)
    }
    var location by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.location)
    }
    var startMinute by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.startMinute)
    }
    var endMinute by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.endMinute)
    }
    var errors by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(ScheduleValidationErrors())
    }
    var attemptedSubmit by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(false)
    }
    var isSaving by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(false)
    }
    var isReverting by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(false)
    }
    val isBusy = isSaving || isReverting

    val parsedDate = remember(dateText) {
        runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
    }

    val overlapWarningText = remember(parsedDate, startMinute, endMinute, allBlocks, allOverrides, subjectsById) {
        val targetDate = parsedDate ?: return@remember null
        if (endMinute <= startMinute) return@remember null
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
            ignoreBlockId = instance.blockId,
            ignoreOriginalDate = instance.originalOccurrenceDate
        )
        if (conflicts.isEmpty()) null
        else "Overlaps on ${ScheduleEngine.formatShortDate(targetDate)} with: " + conflicts.joinToString(", ") {
            "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
        }
    }

    val accentColor = SubjectColorPalette.parseHexColor(instance.colorHex)

    val isCompactOverride = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val ovHPad = if (isCompactOverride) 16.dp else 24.dp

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
                .padding(horizontal = ovHPad, vertical = if (isCompactOverride) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = BoardBuddyIcons.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column {
                    Text(
                        text = "Edit This Occurrence",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Original date: ${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)} (${instance.originalOccurrenceDate})",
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
                .padding(ovHPad),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BoardBuddyColors.BrandPrimarySoft,
                border = BorderStroke(1.dp, BoardBuddyColors.BrandPrimary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Only changing the session on ${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)}. Other weeks remain unchanged.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardBuddyColors.BrandPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }

            DateStepperSection(
                label = "Move or Keep Date (YYYY-MM-DD) *",
                dateText = dateText,
                parsedDate = parsedDate,
                errorText = if (attemptedSubmit && parsedDate == null) "Enter a valid date (YYYY-MM-DD)." else null,
                today = today,
                onDateTextChange = { dateText = it }
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = it,
                                location = location,
                                startMinute = startMinute,
                                endMinute = endMinute
                            )
                        )
                    }
                },
                label = { Text("Session Title *") },
                singleLine = true,
                isError = errors.titleError != null,
                supportingText = errors.titleError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = title,
                                location = it,
                                startMinute = startMinute,
                                endMinute = endMinute
                            )
                        )
                    }
                },
                label = { Text("Room / Location") },
                singleLine = true,
                isError = errors.locationError != null,
                supportingText = errors.locationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            TimeRangeNudgeEditor(
                startMinute = startMinute,
                endMinute = endMinute,
                errorText = errors.timeError,
                onRangeChange = { newStart, newEnd ->
                    startMinute = newStart
                    endMinute = newEnd
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = title,
                                location = location,
                                startMinute = newStart,
                                endMinute = newEnd
                            )
                        )
                    }
                }
            )

            if (overlapWarningText != null) {
                OverlapWarningBanner(summary = overlapWarningText)
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (instance.isOverridden) {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        if (isBusy) return@TextButton
                        isReverting = true
                        coroutineScope.launch {
                            try {
                                onRevertToSeries()
                            } finally {
                                isReverting = false
                            }
                        }
                    }
                ) {
                    Text(if (isReverting) "Reverting..." else "Revert to Series")
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    enabled = !isBusy,
                    onClick = {
                        if (isBusy) return@Button
                        attemptedSubmit = true
                        val targetDate = parsedDate
                        val draft = ScheduleOverrideDraft(
                            overrideDate = targetDate ?: instance.effectiveDate,
                            title = title,
                            location = location,
                            startMinute = startMinute,
                            endMinute = endMinute
                        )
                        val validation = ScheduleValidator.validateOverride(draft)
                        errors = validation
                        if (targetDate != null && validation.isValid) {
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
                    Text(if (isSaving) "Saving..." else "Save Occurrence", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
