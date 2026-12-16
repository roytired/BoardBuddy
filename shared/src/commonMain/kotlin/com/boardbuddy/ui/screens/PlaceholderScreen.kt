package com.boardbuddy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.NavDestination
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.ui.theme.BoardBuddyColors

/**
 * Clean Blackboard Ultra placeholder workspaces for destinations scheduled in Milestones 2–5.
 */
@Composable
fun MilestonePlaceholderScreen(
    destination: NavDestination,
    onGoToSubjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (milestoneTag, summary) = when (destination) {
        NavDestination.TODAY -> "Milestone 3" to "Your daily Activity Stream—combining today's scheduled classes, urgent deadlines, and quick-add shortcuts—lands here."
        NavDestination.SCHEDULE -> "Milestone 2" to "Your flexible Mon–Sun weekly schedule grid with recurring classes, one-off blocks, ±15m nudges, and per-date overrides lands here."
        NavDestination.DEADLINES -> "Milestone 3" to "Your unified assignment & deadline tracker with status (To Do / In Progress / Done) and priority filters lands here."
        NavDestination.NOTES -> "Milestone 4" to "Your Markdown notes workspace with formatting toolbar, checklist preview, and offline attachment safekeeping lands here."
        NavDestination.WHITEBOARD -> "Milestone 6" to "Your lightweight session Whiteboard sketchpad with freehand pen, eraser, marker colors, and undo/redo history lands here."
        NavDestination.SETTINGS -> "Milestone 5" to "Offline reminder defaults, Windows System Tray & startup preferences, and .boardbuddy ZIP export/import backups land here."
        NavDestination.SUBJECTS -> "Milestone 1" to ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .padding(horizontal = 32.dp, vertical = 26.dp)
    ) {
        Text(
            text = destination.label,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BoardBuddyColors.SurfaceCard,
                border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = BoardBuddyColors.BrandPrimarySoft,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Planned for $milestoneTag",
                            color = BoardBuddyColors.BrandPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = "${destination.label} workspace",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (destination == NavDestination.SETTINGS) {
                        Surface(
                            color = BoardBuddyColors.SurfaceMuted,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Local Data Directory",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = AppPaths.rootDir,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onGoToSubjects,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        )
                    ) {
                        Text("Open Subjects", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
