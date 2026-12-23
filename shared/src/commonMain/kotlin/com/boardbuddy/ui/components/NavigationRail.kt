package com.boardbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import com.boardbuddy.ui.theme.animatePressScaleAsState

private val railPrimaryDestinations by lazy {
    listOf(
        NavDestination.TODAY to BoardBuddyIcons.Today,
        NavDestination.SUBJECTS to BoardBuddyIcons.Subjects,
        NavDestination.SCHEDULE to BoardBuddyIcons.Schedule,
        NavDestination.DEADLINES to BoardBuddyIcons.Deadlines,
        NavDestination.NOTES to BoardBuddyIcons.Notes,
        NavDestination.WHITEBOARD to BoardBuddyIcons.Whiteboard
    )
}

/**
 * Left navigation rail with primary workspaces, quick-search hint,
 * bottom-pinned Settings, and animated Sun/Moon dark-mode toggle.
 */
@Composable
fun BlackboardNavigationRail(
    selectedDestination: NavDestination,
    onSelectDestination: (NavDestination) -> Unit,
    onQuickSearchClick: () -> Unit,
    themeMode: ThemeMode,
    onToggleThemeMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(228.dp)
            .fillMaxHeight()
            .background(BoardBuddyColors.RailBg)
            .padding(vertical = 18.dp, horizontal = 12.dp)
    ) {
        // Brand Header
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BoardBuddyLogo(
                    modifier = Modifier.size(36.dp),
                    contentDescription = "BoardBuddy logo"
                )
                Column {
                    Text(
                        text = "BoardBuddy",
                        color = BoardBuddyColors.RailTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34D399))
                        )
                        Text(
                            text = "Offline Workspace",
                            color = BoardBuddyColors.RailTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Search Hint Pill
        val searchInteraction = remember { MutableInteractionSource() }
        val searchScale by animatePressScaleAsState(
            interactionSource = searchInteraction,
            pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .pointerHoverIcon(PointerIcon.Hand)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = searchInteraction,
                    indication = BoardBuddyMotion.railTintOnlyIndication(),
                    onClick = onQuickSearchClick
                ),
            color = BoardBuddyColors.RailHover,
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Search,
                        contentDescription = "Quick Search",
                        tint = BoardBuddyColors.RailTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Quick Search",
                        color = BoardBuddyColors.RailTextMuted,
                        fontSize = 13.sp
                    )
                }
                if (LocalPlatformCapabilities.current.supportsKeyboardShortcuts) {
                    Surface(
                        color = BoardBuddyColors.RailBg,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Ctrl+K",
                            color = BoardBuddyColors.RailTextMuted,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(color = BoardBuddyColors.RailDivider)
        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            railPrimaryDestinations.forEach { (destination, icon) ->
                RailNavItem(
                    label = destination.label,
                    icon = icon,
                    selected = selectedDestination == destination,
                    onClick = { onSelectDestination(destination) }
                )
            }
        }

        HorizontalDivider(color = BoardBuddyColors.RailDivider)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RailNavItem(
                label = NavDestination.SETTINGS.label,
                icon = BoardBuddyIcons.Settings,
                selected = selectedDestination == NavDestination.SETTINGS,
                onClick = { onSelectDestination(NavDestination.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
            ThemeModeToggleButton(
                themeMode = themeMode,
                onToggle = onToggleThemeMode
            )
        }
    }
}

@Composable
private fun RailNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animatePressScaleAsState(
        interactionSource = interactionSource,
        pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> BoardBuddyColors.RailActive
            isHovered -> BoardBuddyColors.RailHover
            else -> Color.Transparent
        },
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "railNavBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected || isHovered) BoardBuddyColors.RailTextPrimary else BoardBuddyColors.RailTextMuted,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "railNavContent"
    )
    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 18.dp else 0.dp,
        animationSpec = BoardBuddyMotion.panelSlideEnterSpec(),
        label = "railNavIndicatorHeight"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) BoardBuddyColors.RailAccent else Color.Transparent,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "railNavIndicatorColor"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = BoardBuddyMotion.railTintOnlyIndication(),
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(indicatorHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(indicatorColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(11.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
