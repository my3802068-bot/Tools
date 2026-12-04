package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FacebookRangeItem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright

@Composable
fun EliteBottomControls(
    isDarkMode: Boolean,
    isDesktopMode: Boolean,
    isTwoXSpeed: Boolean,
    isRunningSession: Boolean,
    customPasswordPreview: String,
    autoVirtualNameEnabled: Boolean,
    selectedRange: FacebookRangeItem?,
    activePaneNumber: Int,
    totalPanes: Int,
    batchAccountCount: Int,
    onSelectBatchCount: (Int) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onCopyUid: () -> Unit,
    onCopyCookies: () -> Unit,
    onToggleTwoXSpeed: (Boolean) -> Unit,
    onOpenAutoSetup: () -> Unit,
    onOpenRangesSheet: () -> Unit,
    onStartAutoCreate: () -> Unit,
    onStopAutoCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    var toolsExpanded by rememberSaveable { mutableStateOf(false) }

    val startInteraction = remember { MutableInteractionSource() }
    val startPressed by startInteraction.collectIsPressedAsState()
    val startScale by animateFloatAsState(
        targetValue = if (startPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "start_scale"
    )

    val stopInteraction = remember { MutableInteractionSource() }
    val stopPressed by stopInteraction.collectIsPressedAsState()
    val stopScale by animateFloatAsState(
        targetValue = if (stopPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "stop_scale"
    )

    val livePulse = if (isRunningSession) {
        val transition = rememberInfiniteTransition(label = "running_pulse")
        val alpha by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
        alpha
    } else {
        1f
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ObsidianSurface,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ObsidianSurface, MidnightBg)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1 (Home Deck): Dark Mode, 2x Speed, and Tir ("Options" Arrow Dropdown)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onToggleDarkMode(!isDarkMode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkMode) SlateElevated else SlateCard,
                        border = BorderStroke(
                            1.dp,
                            if (isDarkMode) ElectricBlueBright.copy(alpha = 0.55f) else AmberGold.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(48.dp)
                            .testTag("toggle_dark_mode_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = "Dark Mode",
                                tint = if (isDarkMode) ElectricBlueSoft else AmberSoft,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDarkMode) "Dark: ON" else "Dark: OFF",
                                color = if (isDarkMode) PureWhite else AmberSoft,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { onToggleTwoXSpeed(!isTwoXSpeed) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isTwoXSpeed) Color(0xFF231B0E) else SlateCard,
                        border = BorderStroke(
                            1.dp,
                            if (isTwoXSpeed) AmberGold.copy(alpha = 0.7f) else HairlineBorder
                        ),
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                            .testTag("speed_2x_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "2x Speed",
                                tint = if (isTwoXSpeed) AmberSoft else SoftGray,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (isTwoXSpeed) "2× ON" else "2×",
                                color = if (isTwoXSpeed) AmberSoft else SoftGray,
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // Tir ("Options") Arrow Button containing Pass Set, Count 1-5, Range Select & Tools
                    Surface(
                        onClick = { toolsExpanded = !toolsExpanded },
                        shape = RoundedCornerShape(12.dp),
                        color = if (toolsExpanded) Color(0xFF171E38) else SlateCard,
                        border = BorderStroke(
                            1.dp,
                            when {
                                toolsExpanded -> SoftVioletBright.copy(alpha = 0.75f)
                                selectedRange == null -> AmberGold.copy(alpha = 0.6f)
                                else -> RoyalIndigo.copy(alpha = 0.65f)
                            }
                        ),
                        modifier = Modifier
                            .weight(1.22f)
                            .height(48.dp)
                            .testTag("tools_arrow_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (selectedRange == null) {
                                    "Options • Range!"
                                } else {
                                    "Options (${batchAccountCount}x)"
                                },
                                color = when {
                                    toolsExpanded -> PureWhite
                                    selectedRange == null -> AmberSoft
                                    else -> SoftVioletBright
                                },
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = if (toolsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (toolsExpanded) "Hide Options" else "Open Options",
                                tint = if (toolsExpanded) SoftVioletBright else SoftGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Expandable Tir Drawer:
                // 1. Pass Set + 2. Range Select + 3. Account Count (1-5) + Utility Tools (UID, Cookies, Desktop)
                AnimatedVisibility(
                    visible = toolsExpanded,
                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                    exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SlateCard,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            // 1. Pass Set & 2. Range Select
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        toolsExpanded = false
                                        onOpenAutoSetup()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("open_auto_setup_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(
                                                    AmberGold.copy(alpha = 0.14f),
                                                    RoundedCornerShape(8.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Key,
                                                contentDescription = "Set Password",
                                                tint = AmberSoft,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (customPasswordPreview.isNotBlank()) "Pass Saved" else "Pass Set",
                                                color = PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (autoVirtualNameEnabled) "Auto Name: ON" else "Manual Name",
                                                color = ElectricBlueSoft,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 9.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = {
                                        toolsExpanded = false
                                        onOpenRangesSheet()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedRange == null) Color(0xFF21161C) else SlateElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedRange == null) {
                                            AmberGold.copy(alpha = 0.65f)
                                        } else {
                                            EmeraldSuccess.copy(alpha = 0.5f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("tir_select_range_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(
                                                    (if (selectedRange == null) AmberGold else EmeraldSuccess).copy(alpha = 0.16f),
                                                    RoundedCornerShape(8.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocalFireDepartment,
                                                contentDescription = "Range Select",
                                                tint = if (selectedRange == null) AmberSoft else EmeraldBright,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Range Select",
                                                color = PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = selectedRange?.let { "${it.flagEmoji} ${it.country}" } ?: "Required • Pick country",
                                                color = if (selectedRange != null) EmeraldBright else AmberSoft,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. How Many Accounts to Create (1 to 5)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Groups,
                                            contentDescription = "Account Count",
                                            tint = ElectricBlueSoft,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Account Create Count",
                                            color = PureWhite,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Min 1 • Max 5",
                                        color = MutedSlate,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (1..5).forEach { count ->
                                        val isSelected = batchAccountCount == count
                                        Surface(
                                            onClick = { onSelectBatchCount(count) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) ElectricBlue.copy(alpha = 0.25f) else SlateElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) ElectricBlueBright else HairlineBorder
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .testTag("batch_count_$count")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${count}x",
                                                    color = if (isSelected) PureWhite else SoftGray,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Utility Tools Row: UID Copy, Cookies Copy, Desktop Site
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Surface(
                                    onClick = onCopyUid,
                                    shape = RoundedCornerShape(11.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("uid_copy_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = "UID Copy",
                                            tint = ElectricBlueSoft,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (totalPanes > 1) "UID #$activePaneNumber" else "UID Copy",
                                            color = PureWhite,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onCopyCookies,
                                    shape = RoundedCornerShape(11.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("cookies_copy_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cookie,
                                            contentDescription = "Cookies Copy",
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (totalPanes > 1) "Cookies #$activePaneNumber" else "Cookies",
                                            color = PureWhite,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { onToggleDesktopMode(!isDesktopMode) },
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (isDesktopMode) Color(0xFF211842) else SlateElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDesktopMode) SoftVioletBright.copy(alpha = 0.65f) else HairlineBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("toggle_desktop_site_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isDesktopMode) Icons.Default.DesktopWindows else Icons.Default.Smartphone,
                                            contentDescription = "Desktop Site",
                                            tint = if (isDesktopMode) SoftVioletBright else SoftGray,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isDesktopMode) "Desk: ON" else "Desktop",
                                            color = if (isDesktopMode) PureWhite else SoftGray,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Row 2 (Home Deck): Premium Start & Stop Gradient Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onStartAutoCreate,
                        interactionSource = startInteraction,
                        shape = RoundedCornerShape(13.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isRunningSession -> EmeraldBright.copy(alpha = 0.75f)
                                selectedRange == null -> SoftVioletBright.copy(alpha = 0.6f)
                                else -> ElectricBlueSoft.copy(alpha = 0.7f)
                            }
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .scale(startScale)
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = when {
                                        isRunningSession -> listOf(Color(0xFF047857), EmeraldSuccess)
                                        selectedRange == null -> listOf(SlateCard, Color(0xFF1F2A44))
                                        else -> listOf(ElectricBlue, RoyalIndigo, SoftViolet)
                                    }
                                ),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .testTag("start_auto_create_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isRunningSession) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .alpha(livePulse)
                                        .clip(CircleShape)
                                        .background(PureWhite)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Start Account Create",
                                    tint = if (selectedRange == null) AmberSoft else PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = when {
                                    isRunningSession -> "Running (${batchAccountCount}x) • BG"
                                    selectedRange == null -> "Pick Range to Start"
                                    else -> "Start (${batchAccountCount}x)"
                                },
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = onStopAutoCreate,
                        interactionSource = stopInteraction,
                        shape = RoundedCornerShape(13.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (isRunningSession) RoseAlert.copy(alpha = 0.8f) else HairlineBorder
                        ),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(50.dp)
                            .scale(stopScale)
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = if (isRunningSession) {
                                        listOf(Color(0xFF7F1D1D), Color(0xFFBE123C))
                                    } else {
                                        listOf(SlateCard, Color(0xFF1A1522))
                                    }
                                ),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .testTag("stop_auto_create_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop Account Create",
                                tint = if (isRunningSession) PureWhite else RoseSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Stop",
                                color = if (isRunningSession) PureWhite else RoseSoft,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HairlineSoft,
                                ElectricBlue.copy(alpha = 0.4f),
                                SoftViolet.copy(alpha = 0.4f),
                                HairlineSoft
                            )
                        )
                    )
            )
        }
    }
}
