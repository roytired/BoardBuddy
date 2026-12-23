package com.boardbuddy.ui.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.boardbuddy.ui.components.BoardBuddyIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.Note
import com.boardbuddy.model.QuickSearchEngine
import com.boardbuddy.model.QuickSearchResult
import com.boardbuddy.model.SearchResultKind
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Global `Ctrl+K` quick search modal searching across Subjects, Deadlines, Notes, and saved Attachments.
 */
@Composable
fun QuickSearchDialog(
    subjects: List<Subject>,
    assignments: List<Assignment>,
    notes: List<Note>,
    attachments: List<Attachment>,
    attachmentLinks: List<AttachmentLink>,
    onDismiss: () -> Unit,
    onSelectResult: (QuickSearchResult) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val capabilities = LocalPlatformCapabilities.current
    val scope = rememberCoroutineScope()
    var isVisible by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }

    val dialogAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isVisible) BoardBuddyMotion.DURATION_DIALOG_ENTER else BoardBuddyMotion.DURATION_DIALOG_EXIT,
            easing = if (isVisible) BoardBuddyMotion.EmphasizedDecelerate else BoardBuddyMotion.EmphasizedAccelerate
        ),
        label = "quickSearchAlpha"
    )
    val dialogScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.96f,
        animationSpec = tween(
            durationMillis = if (isVisible) BoardBuddyMotion.DURATION_DIALOG_ENTER else BoardBuddyMotion.DURATION_DIALOG_EXIT,
            easing = if (isVisible) BoardBuddyMotion.EmphasizedDecelerate else BoardBuddyMotion.EmphasizedAccelerate
        ),
        label = "quickSearchScale"
    )

    fun requestDismiss() {
        if (isDismissing) return
        isDismissing = true
        isVisible = false
        scope.launch {
            delay(BoardBuddyMotion.DURATION_DIALOG_EXIT.toLong())
            onDismiss()
        }
    }

    val results = remember(query, subjects, assignments, notes, attachments, attachmentLinks) {
        QuickSearchEngine.search(
            query = query,
            subjects = subjects,
            assignments = assignments,
            notes = notes,
            attachments = attachments,
            attachmentLinks = attachmentLinks
        )
    }

    LaunchedEffect(Unit) {
        isVisible = true
        focusRequester.requestFocus()
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 580.dp)
                .imePadding()
                .graphicsLayer {
                    alpha = dialogAlpha
                    scaleX = dialogScale
                    scaleY = dialogScale
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        (keyEvent.key == Key.Escape || (keyEvent.isCtrlPressed && !keyEvent.isAltPressed && keyEvent.key == Key.K))
                    ) {
                        requestDismiss()
                        true
                    } else {
                        false
                    }
                },
            shape = RoundedCornerShape(14.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search subjects, deadlines, notes, and files...") },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Search,
                                contentDescription = null,
                                tint = BoardBuddyColors.BrandPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BoardBuddyColors.BrandPrimary,
                            unfocusedBorderColor = BoardBuddyColors.BorderSubtle
                        )
                    )

                    BoardBuddyIconButton(onClick = ::requestDismiss) {
                        Icon(
                            imageVector = BoardBuddyIcons.Close,
                            contentDescription = "Close search",
                            tint = BoardBuddyColors.TextSecondary
                        )
                    }
                }

                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                when {
                    query.trim().isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Quick Jump", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (capabilities.supportsKeyboardShortcuts) {
                                    "Type a course code, assignment title, note keyword, or filename. Press Esc to close."
                                } else {
                                    "Type a course code, assignment title, note keyword, or filename."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    results.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matches for \"$query\"",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .padding(vertical = 6.dp)
                        ) {
                            items(
                                items = results,
                                key = { "${it.kind.name}_${it.id}" }
                            ) { result ->
                                QuickSearchResultRow(
                                    result = result,
                                    onClick = { onSelectResult(result) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSearchResultRow(
    result: QuickSearchResult,
    onClick: () -> Unit
) {
    val isDark = BoardBuddyColors.IsDark
    val accent = remember(result.accentHex) { SubjectColorPalette.parseHexColor(result.accentHex) }
    val readableSubjectAccent = remember(accent, isDark) {
        SubjectColorPalette.readableOnSurface(accent, isDark)
    }
    val kindColor = when (result.kind) {
        SearchResultKind.SUBJECT -> readableSubjectAccent
        SearchResultKind.ASSIGNMENT -> BoardBuddyColors.BrandPrimary
        SearchResultKind.NOTE -> BoardBuddyColors.NoteTag
        SearchResultKind.ATTACHMENT -> BoardBuddyColors.AttachmentTag
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (result.subtitle.isNotBlank()) {
                    Text(
                        text = result.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            color = kindColor.copy(alpha = 0.12f),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = result.kind.label,
                color = kindColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
