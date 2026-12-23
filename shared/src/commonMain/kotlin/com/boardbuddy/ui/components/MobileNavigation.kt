package com.boardbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.animatePressScaleAsState

private val mobilePrimaryTabs by lazy {
    listOf(
        NavDestination.TODAY to BoardBuddyIcons.Today,
        NavDestination.SUBJECTS to BoardBuddyIcons.Subjects,
        NavDestination.SCHEDULE to BoardBuddyIcons.Schedule,
        NavDestination.DEADLINES to BoardBuddyIcons.Deadlines,
        NavDestination.NOTES to BoardBuddyIcons.Notes
    )
}

/**
 * Compact Blackboard-dark Top App Bar for phone and medium layouts with emblem,
 * ellipsized title, Quick Search, Whiteboard, Settings, and Sun/Moon toggle.
 */
@Composable
fun MobileTopAppBar(
    selectedDestination: NavDestination,
    onSelectDestination: (NavDestination) -> Unit,
    onQuickSearchClick: () -> Unit,
    themeMode: ThemeMode,
    onToggleThemeMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BoardBuddyColors.RailBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BoardBuddyLogo(
                modifier = Modifier.size(30.dp),
                contentDescription = "BoardBuddy logo"
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = selectedDestination.label,
                color = BoardBuddyColors.RailTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            TopBarActionButton(
                icon = BoardBuddyIcons.Search,
                contentDescription = "Quick Search",
                selected = false,
                onClick = onQuickSearchClick
            )
            TopBarActionButton(
                icon = BoardBuddyIcons.Whiteboard,
                contentDescription = NavDestination.WHITEBOARD.label,
                selected = selectedDestination == NavDestination.WHITEBOARD,
                onClick = { onSelectDestination(NavDestination.WHITEBOARD) }
            )
            TopBarActionButton(
                icon = BoardBuddyIcons.Settings,
                contentDescription = NavDestination.SETTINGS.label,
                selected = selectedDestination == NavDestination.SETTINGS,
                onClick = { onSelectDestination(NavDestination.SETTINGS) }
            )
            ThemeModeToggleButton(
                themeMode = themeMode,
                onToggle = onToggleThemeMode
            )
        }
        HorizontalDivider(color = BoardBuddyColors.RailDivider)
    }
}

@Composable
private fun TopBarActionButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animatePressScaleAsState(
        interactionSource = interactionSource,
        pressedScale = BoardBuddyMotion.ICON_PRESSED_SCALE
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> BoardBuddyColors.RailActive
            isHovered -> BoardBuddyColors.RailHover
            else -> Color.Transparent
        },
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "topBarActionBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) BoardBuddyColors.RailAccent else Color.Transparent,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "topBarActionBorder"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected || isHovered) BoardBuddyColors.RailTextPrimary else BoardBuddyColors.RailTextMuted,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "topBarActionIcon"
    )

    Surface(
        modifier = Modifier
            .size(38.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(8.dp))
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = BoardBuddyMotion.railTintOnlyIndication(),
                role = Role.Button,
                onClick = onClick
            ),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.2.dp, borderColor) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 5-tab Bottom Navigation Bar for primary academic destinations (`Today`, `Subjects`,
 * `Schedule`, `Deadlines`, `Notes`). Leaves all tabs unselected when viewing
 * `Whiteboard` or `Settings` from the Top App Bar.
 */
@Composable
fun MobileBottomNavBar(
    selectedDestination: NavDestination,
    onSelectDestination: (NavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
        NavigationBar(
            containerColor = BoardBuddyColors.SurfaceCard,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets
        ) {
            mobilePrimaryTabs.forEach { (destination, icon) ->
                val isSelected = selectedDestination == destination
                val tabInteraction = remember { MutableInteractionSource() }
                val iconScale by animatePressScaleAsState(
                    interactionSource = tabInteraction,
                    pressedScale = 0.93f
                )
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectDestination(destination) },
                    interactionSource = tabInteraction,
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = destination.label,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    },
                    label = {
                        Text(
                            text = destination.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BoardBuddyColors.BrandPrimary,
                        selectedTextColor = BoardBuddyColors.BrandPrimary,
                        indicatorColor = BoardBuddyColors.BrandPrimarySoft,
                        unselectedIconColor = BoardBuddyColors.TextSecondary,
                        unselectedTextColor = BoardBuddyColors.TextSecondary
                    )
                )
            }
        }
    }
}
