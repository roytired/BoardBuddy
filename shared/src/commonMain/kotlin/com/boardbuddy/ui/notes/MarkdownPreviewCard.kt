package com.boardbuddy.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.MarkdownBlock
import com.boardbuddy.model.MarkdownEngine
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors

@Composable
internal fun MarkdownPreviewCard(
    markdown: String,
    onToggleCheckbox: (lineIndex: Int) -> Unit
) {
    val blocks = remember(markdown) { MarkdownEngine.parseBlocks(markdown) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (blocks.isEmpty()) {
                Text(
                    text = "Nothing to preview yet. Switch to Edit to write Markdown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardBuddyColors.TextMuted
                )
            } else {
                blocks.forEach { block ->
                    when (block) {
                        is MarkdownBlock.BlankLine -> Spacer(modifier = Modifier.height(4.dp))
                        is MarkdownBlock.Heading -> {
                            val fontSize = when (block.level) {
                                1 -> 20.sp
                                2 -> 17.sp
                                else -> 15.sp
                            }
                            Text(
                                text = buildInlineBoldText(block.text),
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                color = BoardBuddyColors.TextPrimary
                            )
                        }
                        is MarkdownBlock.BulletItem -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text("•", fontWeight = FontWeight.Bold, color = BoardBuddyColors.BrandPrimary)
                                Text(
                                    text = buildInlineBoldText(block.text),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        is MarkdownBlock.ChecklistItem -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onToggleCheckbox(block.lineIndex) }
                                    .padding(vertical = 3.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (block.checked) BoardBuddyColors.Success else Color.Transparent)
                                        .border(
                                            width = 1.6.dp,
                                            color = if (block.checked) BoardBuddyColors.Success else BoardBuddyColors.BorderStrong,
                                            shape = RoundedCornerShape(5.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (block.checked) {
                                        Icon(
                                            imageVector = BoardBuddyIcons.Check,
                                            contentDescription = "Checked",
                                            tint = BoardBuddyColors.OnSuccess,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildInlineBoldText(block.text),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (block.checked) BoardBuddyColors.TextMuted else BoardBuddyColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        is MarkdownBlock.Paragraph -> {
                            Text(
                                text = buildInlineBoldText(block.text),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildInlineBoldText(input: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < input.length) {
        val open = input.indexOf("**", startIndex = index)
        if (open < 0) {
            append(input.substring(index))
            break
        }
        val close = input.indexOf("**", startIndex = open + 2)
        if (close < 0) {
            append(input.substring(index))
            break
        }
        if (open > index) {
            append(input.substring(index, open))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(input.substring(open + 2, close))
        }
        index = close + 2
    }
}
