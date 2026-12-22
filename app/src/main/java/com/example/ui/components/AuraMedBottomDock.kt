package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianVoid

enum class DockTab {
    HOME, SEARCH, PROFILE
}

private val DockSurface = Color(0xFF1E2130)
private val DockBorder = Color(0x40C5BBFF)
private val DockInactive = Color(0xFFD4D4D4)
private val DockRoyalLavender = Color(0xFF8B7CF6)
private val DockLightLavender = Color(0xFFC5BBFF)
private val DockWhite = Color(0xFFFFFFFF)

/**
 * Floating bottom navigation dock with EXACTLY 5 items:
 * Home | Search | AI Camera (elevated center) | Add (+) | Profile
 */
@Composable
fun AuraMedBottomDock(
    selectedTab: DockTab?,
    onHomeClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCameraClick: () -> Unit,
    onAddClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(92.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Floating Dock Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = Color.Black.copy(alpha = 0.65f),
                        spotColor = DockRoyalLavender.copy(alpha = 0.35f)
                    ),
                shape = RoundedCornerShape(30.dp),
                color = DockSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, DockBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // 1. Home
                    DockNavItem(
                        label = "Home",
                        icon = if (selectedTab == DockTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                        selected = selectedTab == DockTab.HOME,
                        onClick = onHomeClick,
                        testTag = "dock_home_button",
                        modifier = Modifier.weight(1f)
                    )

                    // 2. Search
                    DockNavItem(
                        label = "Search",
                        icon = Icons.Outlined.Search,
                        selected = selectedTab == DockTab.SEARCH,
                        onClick = onSearchClick,
                        testTag = "dock_search_button",
                        modifier = Modifier.weight(1f)
                    )

                    // Center spacer reserving exact slot for elevated AI Camera button
                    Spacer(modifier = Modifier.weight(1.15f))

                    // 4. Manual Add (+)
                    DockNavItem(
                        label = "Add",
                        icon = Icons.Outlined.Add,
                        selected = false,
                        onClick = onAddClick,
                        testTag = "dock_add_button",
                        modifier = Modifier.weight(1f)
                    )

                    // 5. Profile
                    DockNavItem(
                        label = "Profile",
                        icon = if (selectedTab == DockTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                        selected = selectedTab == DockTab.PROFILE,
                        onClick = onProfileClick,
                        testTag = "dock_profile_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Elevated Circular Centre AI Camera Button
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft outer halo ring anchored to Charcoal Black background
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(ObsidianVoid.copy(alpha = 0.92f))
                        .border(1.dp, DockBorder.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = CircleShape,
                                ambientColor = DockRoyalLavender.copy(alpha = 0.5f),
                                spotColor = DockLightLavender.copy(alpha = 0.7f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(DockRoyalLavender, ChampagneGold, Color(0xFF7262E5))
                                )
                            )
                            .border(1.5.dp, DockLightLavender.copy(alpha = 0.65f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = DockWhite.copy(alpha = 0.35f)),
                                onClick = onCameraClick
                            )
                            .testTag("dock_camera_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = "AI Medicine Scanner",
                            tint = DockWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) DockRoyalLavender else DockInactive.copy(alpha = 0.72f),
        label = "dock_tint_$label"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_scale_$label"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 16.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_indicator_$label"
    )

    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = DockRoyalLavender.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(23.dp)
                .scale(iconScale)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(width = indicatorWidth, height = 2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(DockRoyalLavender)
        )
    }
}
