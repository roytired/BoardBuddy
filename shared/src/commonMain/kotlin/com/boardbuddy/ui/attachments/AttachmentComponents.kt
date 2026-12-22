package com.boardbuddy.ui.attachments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentConstants
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.fileDropTarget
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Reusable attachment manager supporting native file picking, drag-and-drop import,
 * 50 MB size warning banner, inline image thumbnails, lightbox preview, Open, Reveal, and Unlink.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttachmentSection(
    attachments: List<Attachment>,
    resolvePath: (Attachment) -> String,
    onImportPaths: suspend (List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Files & Images"
) {
    val capabilities = LocalPlatformCapabilities.current
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var isPickingFiles by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // isError to message

    suspend fun handleIncomingPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        try {
            val outcomes = onImportPaths(paths)
            val errors = outcomes.mapNotNull { outcome ->
                when (outcome) {
                    is AttachmentImportOutcome.TooLarge ->
                        "${outcome.fileName} (${AttachmentConstants.formatFileSize(outcome.sizeBytes)}) exceeds the ${AttachmentConstants.MAX_FILE_SIZE_LABEL} per-file limit."
                    is AttachmentImportOutcome.Failure ->
                        "${outcome.fileName}: ${outcome.reason}"
                    is AttachmentImportOutcome.Success -> null
                }
            }
            val successCount = outcomes.count { it is AttachmentImportOutcome.Success }
            statusMessage = when {
                errors.isNotEmpty() -> true to errors.joinToString(" ")
                successCount > 0 -> false to "Safely copied $successCount file(s) into local BoardBuddy storage."
                else -> null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            statusMessage = true to "Import failed: ${t.message ?: "Unexpected error"}"
        }
    }

    val images = remember(attachments) { attachments.filter { it.isImage } }
    val documents = remember(attachments) { attachments.filterNot { it.isImage } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.AttachFile,
                    contentDescription = null,
                    tint = BoardBuddyColors.BrandPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text("$title (${attachments.size})", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedButton(
                enabled = !isPickingFiles,
                onClick = {
                    if (isPickingFiles) return@OutlinedButton
                    isPickingFiles = true
                    coroutineScope.launch {
                        try {
                            val picked = PlatformFiles.pickFilesForImport()
                            handleIncomingPaths(picked)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            statusMessage = true to "Could not open file picker: ${t.message ?: "Unexpected error"}"
                        } finally {
                            isPickingFiles = false
                        }
                    }
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import Files")
            }
        }

        // Drag-and-drop safe import target
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (capabilities.supportsFileDragAndDrop) {
                        Modifier.fileDropTarget(
                            onDraggingChange = { isDragging = it },
                            onFilesDropped = { droppedPaths ->
                                if (!isPickingFiles && droppedPaths.isNotEmpty()) {
                                    isPickingFiles = true
                                    coroutineScope.launch {
                                        try {
                                            handleIncomingPaths(droppedPaths)
                                        } finally {
                                            isPickingFiles = false
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = !isPickingFiles) {
                    if (isPickingFiles) return@clickable
                    isPickingFiles = true
                    coroutineScope.launch {
                        try {
                            val picked = PlatformFiles.pickFilesForImport()
                            handleIncomingPaths(picked)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            statusMessage = true to "Could not open file picker: ${t.message ?: "Unexpected error"}"
                        } finally {
                            isPickingFiles = false
                        }
                    }
                },
            shape = RoundedCornerShape(10.dp),
            color = if (isDragging) BoardBuddyColors.BrandPrimarySoft else BoardBuddyColors.SurfaceMuted,
            border = BorderStroke(
                width = if (isDragging) 2.dp else 1.dp,
                color = if (isDragging) BoardBuddyColors.BrandPrimary else BoardBuddyColors.BorderStrong
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when {
                        isDragging -> "Drop files to copy into BoardBuddy"
                        capabilities.supportsFileDragAndDrop ->
                            "Drag & drop images, PDFs, or study files here (or click to browse)"
                        else ->
                            "Tap to browse and import images, PDFs, or study files"
                    },
                    color = if (isDragging) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Files are copied into offline app storage • Max ${AttachmentConstants.MAX_FILE_SIZE_LABEL} per file",
                    color = BoardBuddyColors.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        statusMessage?.let { (isError, msg) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isError) BoardBuddyColors.DangerSoft else BoardBuddyColors.SuccessSoft,
                border = BorderStroke(
                    1.dp,
                    if (isError) BoardBuddyColors.Danger.copy(alpha = 0.4f) else BoardBuddyColors.Success.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = msg,
                        color = if (isError) BoardBuddyColors.Danger else BoardBuddyColors.Success,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { statusMessage = null }) {
                        Text("Dismiss", fontSize = 11.sp)
                    }
                }
            }
        }

        if (images.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                images.forEach { imageAtt ->
                    ImageThumbnailCard(
                        attachment = imageAtt,
                        path = resolvePath(imageAtt),
                        onClick = { onOpenLightbox(imageAtt) },
                        onRemove = { onRemoveAttachment(imageAtt) }
                    )
                }
            }
        }

        if (documents.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                documents.forEach { doc ->
                    val path = resolvePath(doc)
                    DocumentAttachmentRow(
                        attachment = doc,
                        showReveal = capabilities.supportsRevealInFileManager,
                        onOpen = {
                            if (!PlatformFiles.openInDefaultApp(path)) {
                                statusMessage = true to "Could not open ${doc.originalName}. The file may have been moved or deleted."
                            }
                        },
                        onReveal = {
                            if (!PlatformFiles.revealInExplorer(path)) {
                                statusMessage = true to "Could not reveal ${doc.originalName} in Explorer. The file may have been moved or deleted."
                            }
                        },
                        onRemove = { onRemoveAttachment(doc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageThumbnailCard(
    attachment: Attachment,
    path: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            PlatformFiles.loadImageBitmapSafely(path)
        }
    }

    Surface(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(BoardBuddyColors.SurfaceMuted),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = attachment.originalName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Image,
                            contentDescription = null,
                            tint = BoardBuddyColors.TextMuted,
                            modifier = Modifier.size(26.dp)
                        )
                        Text("Preview", fontSize = 10.sp, color = BoardBuddyColors.TextMuted)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.originalName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = BoardBuddyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AttachmentConstants.formatFileSize(attachment.sizeBytes),
                        fontSize = 10.sp,
                        color = BoardBuddyColors.TextMuted
                    )
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Close,
                        contentDescription = "Remove attachment",
                        tint = BoardBuddyColors.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentAttachmentRow(
    attachment: Attachment,
    showReveal: Boolean,
    onOpen: () -> Unit,
    onReveal: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.AttachFile,
                    contentDescription = null,
                    tint = BoardBuddyColors.BrandPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.originalName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = BoardBuddyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AttachmentConstants.formatFileSize(attachment.sizeBytes),
                        fontSize = 11.sp,
                        color = BoardBuddyColors.TextMuted
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = onOpen) {
                    Icon(
                        imageVector = BoardBuddyIcons.OpenExternal,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Open", fontSize = 12.sp)
                }
                if (showReveal) {
                    TextButton(onClick = onReveal) {
                        Icon(
                            imageVector = BoardBuddyIcons.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reveal", fontSize = 12.sp)
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = BoardBuddyIcons.Delete,
                        contentDescription = "Remove file",
                        tint = BoardBuddyColors.Danger,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private sealed interface LightboxImageState {
    data object Loading : LightboxImageState
    data class Loaded(val bitmap: ImageBitmap) : LightboxImageState
    data object Failed : LightboxImageState
}

/**
 * Full-screen zoomable lightbox for viewing saved image attachments offline.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageLightboxDialog(
    attachment: Attachment,
    path: String,
    onDismiss: () -> Unit
) {
    val capabilities = LocalPlatformCapabilities.current
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    var zoom by remember(attachment.id) { mutableStateOf(1f) }
    var actionError by remember(attachment.id) { mutableStateOf<String?>(null) }
    val imageState by produceState<LightboxImageState>(initialValue = LightboxImageState.Loading, path) {
        val loaded = withContext(Dispatchers.IO) {
            PlatformFiles.loadImageBitmapSafely(path)
        }
        value = loaded?.let(LightboxImageState::Loaded) ?: LightboxImageState.Failed
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isCompact) 8.dp else 28.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF141619)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Controls
                if (isCompact) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1F2124))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.originalName,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${AttachmentConstants.formatFileSize(attachment.sizeBytes)} • ${(zoom * 100).toInt()}%",
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Close,
                                    contentDescription = "Close lightbox",
                                    tint = Color.White
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.5f) }) {
                                Icon(
                                    imageVector = BoardBuddyIcons.ZoomOut,
                                    contentDescription = "Zoom out",
                                    tint = Color.White
                                )
                            }
                            TextButton(onClick = { zoom = 1f }) {
                                Text("100%", color = Color.White)
                            }
                            IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(3.0f) }) {
                                Icon(
                                    imageVector = BoardBuddyIcons.ZoomIn,
                                    contentDescription = "Zoom in",
                                    tint = Color.White
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    actionError = if (PlatformFiles.openInDefaultApp(path)) null
                                    else "Could not open ${attachment.originalName} in your default app. The file may be missing."
                                },
                                border = BorderStroke(1.dp, Color(0xFF4B5563))
                            ) {
                                Text("Open", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1F2124))
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachment.originalName,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${AttachmentConstants.formatFileSize(attachment.sizeBytes)} • ${(zoom * 100).toInt()}%",
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.sp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.5f) }) {
                                Icon(
                                    imageVector = BoardBuddyIcons.ZoomOut,
                                    contentDescription = "Zoom out",
                                    tint = Color.White
                                )
                            }
                            TextButton(onClick = { zoom = 1f }) {
                                Text("100%", color = Color.White)
                            }
                            IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(3.0f) }) {
                                Icon(
                                    imageVector = BoardBuddyIcons.ZoomIn,
                                    contentDescription = "Zoom in",
                                    tint = Color.White
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    actionError = if (PlatformFiles.openInDefaultApp(path)) null
                                    else "Could not open ${attachment.originalName} in your default app. The file may be missing."
                                },
                                border = BorderStroke(1.dp, Color(0xFF4B5563))
                            ) {
                                Text("Open in Default App", color = Color.White, fontSize = 12.sp)
                            }
                            if (capabilities.supportsRevealInFileManager) {
                                OutlinedButton(
                                    onClick = {
                                        actionError = if (PlatformFiles.revealInExplorer(path)) null
                                        else "Could not reveal ${attachment.originalName} in Explorer. The file may be missing."
                                    },
                                    border = BorderStroke(1.dp, Color(0xFF4B5563))
                                ) {
                                    Text("Reveal in Explorer", color = Color.White, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Close,
                                    contentDescription = "Close lightbox",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                actionError?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardBuddyColors.Danger)
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = msg, color = BoardBuddyColors.OnDanger, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { actionError = null }) {
                            Text("Dismiss", color = BoardBuddyColors.OnDanger, fontSize = 12.sp)
                        }
                    }
                }

                // Image Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (val state = imageState) {
                        LightboxImageState.Loading -> {
                            Text(
                                text = "Loading preview...",
                                color = Color(0xFFD1D5DB),
                                fontSize = 14.sp
                            )
                        }
                        is LightboxImageState.Loaded -> {
                            val baseWidth = (maxWidth - 16.dp).coerceAtLeast(240.dp)
                            val baseHeight = (maxHeight - 16.dp).coerceAtLeast(200.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState()),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = state.bitmap,
                                    contentDescription = attachment.originalName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(
                                        width = baseWidth * zoom,
                                        height = baseHeight * zoom
                                    )
                                )
                            }
                        }
                        LightboxImageState.Failed -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Image,
                                    contentDescription = null,
                                    tint = Color(0xFF9CA3AF),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Could not render image preview in-app.",
                                    color = Color.White,
                                    fontSize = 15.sp
                                )
                                Button(
                                    onClick = {
                                        actionError = if (PlatformFiles.openInDefaultApp(path)) null
                                        else "Could not open ${attachment.originalName} in your default app. The file may be missing."
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BoardBuddyColors.BrandPrimary,
                                        contentColor = BoardBuddyColors.OnBrandPrimary
                                    )
                                ) {
                                    Text("Open in Default App")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
