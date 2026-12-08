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
    autoForgetEnabled: Boolean = true,
    isForgetRunning: Boolean = false,
    createdIdsCount: Int = 0,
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
    onToggleAutoForget: (Boolean) -> Unit = {},
    onRunForgetNow: () -> Unit = {},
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
                // Row 1 (Home Deck): Dark Mode, 2x Speed, and Tir ("Options") with Colored Backgrounds & Original Text
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelegramStyleButton(
                        text = if (isDarkMode) "Dark: ON" else "Dark: OFF",
                        onClick = { onToggleDarkMode(!isDarkMode) },
                        emojiOrIcon = "",
                        gradientColors = if (isDarkMode) listOf(Color(0xFF1E3A8A), Color(0xFF1E40AF)) else listOf(Color(0xFF374151), Color(0xFF4B5563)),
                        borderColor = ElectricBlueSoft,
                        cornerRadius = 12.dp,
                        height = 48.dp,
                        textSize = 11.5.sp,
                        modifier = Modifier.weight(1.05f)
                    )

                    TelegramStyleButton(
                        text = if (isTwoXSpeed) "2× ON" else "2×",
                        onClick = { onToggleTwoXSpeed(!isTwoXSpeed) },
                        emojiOrIcon = "",
                        gradientColors = if (isTwoXSpeed) listOf(Color(0xFFD97706), Color(0xFFF59E0B)) else listOf(Color(0xFF374151), Color(0xFF4B5563)),
                        borderColor = AmberGold,
                        cornerRadius = 12.dp,
                        height = 48.dp,
                        textSize = 11.5.sp,
                        modifier = Modifier.weight(0.8f)
                    )

                    TelegramStyleButton(
                        text = if (selectedRange == null) "Options • Range!" else "Options (${batchAccountCount}x)",
                        onClick = { toolsExpanded = !toolsExpanded },
                        emojiOrIcon = "",
                        gradientColors = if (toolsExpanded) listOf(Color(0xFF7C3AED), Color(0xFF8B5CF6)) else listOf(Color(0xFF4C1D95), Color(0xFF6D28D9)),
                        borderColor = SoftVioletBright,
                        cornerRadius = 12.dp,
                        height = 48.dp,
                        textSize = 11.5.sp,
                        modifier = Modifier.weight(1.22f)
                    )
                }

                // Expandable Tir Drawer with Colored Backgrounds & Original Text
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
                            // 1. Pass Set & 2. Range Select Colored Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TelegramStyleButton(
                                    text = if (customPasswordPreview.isNotBlank()) "Pass Saved" else "Pass Set",
                                    onClick = {
                                        toolsExpanded = false
                                        onOpenAutoSetup()
                                    },
                                    emojiOrIcon = "",
                                    gradientColors = listOf(Color(0xFF0EA5E9), Color(0xFF0284C7)),
                                    borderColor = ElectricBlueBright,
                                    cornerRadius = 12.dp,
                                    height = 46.dp,
                                    textSize = 11.5.sp,
                                    modifier = Modifier.weight(1f)
                                )

                                TelegramStyleButton(
                                    text = "Range Select",
                                    onClick = {
                                        toolsExpanded = false
                                        onOpenRangesSheet()
                                    },
                                    emojiOrIcon = "",
                                    gradientColors = if (selectedRange == null) listOf(Color(0xFFD97706), Color(0xFFB45309)) else listOf(Color(0xFF059669), Color(0xFF10B981)),
                                    borderColor = if (selectedRange == null) AmberGold else EmeraldBright,
                                    cornerRadius = 12.dp,
                                    height = 46.dp,
                                    textSize = 11.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // 3. How Many Accounts to Create (1 to 5) Colored Buttons
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Account Create Count",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (1..5).forEach { count ->
                                        val isSelected = batchAccountCount == count
                                        TelegramStyleButton(
                                            text = "${count}x",
                                            onClick = { onSelectBatchCount(count) },
                                            emojiOrIcon = "",
                                            gradientColors = if (isSelected) listOf(Color(0xFF7C3AED), Color(0xFFEC4899)) else listOf(Color(0xFF374151), Color(0xFF4B5563)),
                                            borderColor = if (isSelected) PureWhite else HairlineBorder,
                                            cornerRadius = 10.dp,
                                            height = 38.dp,
                                            textSize = 12.5.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            // Utility Tools Row: UID Copy, Cookies Copy, Desktop Site Colored Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                TelegramStyleButton(
                                    text = if (totalPanes > 1) "UID #${activePaneNumber}" else "UID Copy",
                                    onClick = onCopyUid,
                                    emojiOrIcon = "",
                                    gradientColors = listOf(Color(0xFF2563EB), Color(0xFF1D4ED8)),
                                    borderColor = ElectricBlueSoft,
                                    cornerRadius = 11.dp,
                                    height = 40.dp,
                                    textSize = 10.5.sp,
                                    modifier = Modifier.weight(1f)
                                )

                                TelegramStyleButton(
                                    text = if (totalPanes > 1) "Cookies #${activePaneNumber}" else "Cookies",
                                    onClick = onCopyCookies,
                                    emojiOrIcon = "",
                                    gradientColors = listOf(Color(0xFF059669), Color(0xFF047857)),
                                    borderColor = EmeraldSuccess,
                                    cornerRadius = 11.dp,
                                    height = 40.dp,
                                    textSize = 10.5.sp,
                                    modifier = Modifier.weight(1f)
                                )

                                TelegramStyleButton(
                                    text = if (isDesktopMode) "Desk: ON" else "Desktop",
                                    onClick = { onToggleDesktopMode(!isDesktopMode) },
                                    emojiOrIcon = "",
                                    gradientColors = if (isDesktopMode) listOf(Color(0xFF7C3AED), Color(0xFF6D28D9)) else listOf(Color(0xFF374151), Color(0xFF4B5563)),
                                    borderColor = SoftVioletBright,
                                    cornerRadius = 11.dp,
                                    height = 40.dp,
                                    textSize = 10.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Auto Forget Controls Row: Toggle After-Create + Quick Start
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TelegramStyleButton(
                                    text = if (autoForgetEnabled) "Auto Forget: ON" else "Auto Forget: OFF",
                                    onClick = { onToggleAutoForget(!autoForgetEnabled) },
                                    emojiOrIcon = if (autoForgetEnabled) "⚡" else "⏸️",
                                    gradientColors = if (autoForgetEnabled) {
                                        listOf(Color(0xFF9A3412), Color(0xFFD97706))
                                    } else {
                                        listOf(Color(0xFF374151), Color(0xFF4B5563))
                                    },
                                    borderColor = if (autoForgetEnabled) AmberGold else HairlineBorder,
                                    cornerRadius = 11.dp,
                                    height = 42.dp,
                                    textSize = 11.sp,
                                    horizontalPadding = 8.dp,
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("bottom_auto_forget_toggle_button")
                                )

                                TelegramStyleButton(
                                    text = if (isForgetRunning) {
                                        "Forget LIVE"
                                    } else if (createdIdsCount > 0) {
                                        "Forget Now ($createdIdsCount)"
                                    } else {
                                        "Forget Now"
                                    },
                                    onClick = {
                                        toolsExpanded = false
                                        onRunForgetNow()
                                    },
                                    emojiOrIcon = "🔄",
                                    gradientColors = if (isForgetRunning) {
                                        listOf(Color(0xFF065F46), Color(0xFF10B981))
                                    } else {
                                        listOf(Color(0xFF7C3AED), Color(0xFFDB2777))
                                    },
                                    borderColor = if (isForgetRunning) EmeraldBright else SoftVioletBright,
                                    cornerRadius = 11.dp,
                                    height = 42.dp,
                                    textSize = 11.sp,
                                    horizontalPadding = 8.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("bottom_run_forget_now_button")
                                )
                            }
                        }
                    }
                }

                // Row 2 (Home Deck): Start (Green) & Stop (Red) Colored Keyboard Buttons with Original Text
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelegramStyleButton(
                        text = when {
                            isRunningSession -> "Running (${batchAccountCount}x) • BG"
                            selectedRange == null -> "Pick Range to Start"
                            else -> "Start (${batchAccountCount}x)"
                        },
                        onClick = onStartAutoCreate,
                        emojiOrIcon = "",
                        isFullWidth = false,
                        gradientColors = when {
                            isRunningSession -> listOf(Color(0xFF065F46), Color(0xFF059669))
                            selectedRange == null -> listOf(Color(0xFFD97706), Color(0xFFB45309)) // Yellow/Amber
                            else -> listOf(Color(0xFF047857), Color(0xFF10B981)) // Green
                        },
                        borderColor = EmeraldBright,
                        cornerRadius = 14.dp,
                        height = 54.dp,
                        textSize = 13.sp,
                        modifier = Modifier.weight(1.3f)
                    )

                    TelegramStyleButton(
                        text = "Stop",
                        onClick = onStopAutoCreate,
                        emojiOrIcon = "",
                        isFullWidth = false,
                        gradientColors = if (isRunningSession) {
                            listOf(Color(0xFF991B1B), Color(0xFFDC2626)) // Red
                        } else {
                            listOf(Color(0xFF4B5563), Color(0xFF374151))
                        },
                        borderColor = RoseAlert,
                        cornerRadius = 14.dp,
                        height = 54.dp,
                        textSize = 13.sp,
                        modifier = Modifier.weight(0.9f)
                    )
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
