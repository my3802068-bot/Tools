package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ALLOWED_ACCOUNT_COUNTS
import com.example.data.FacebookRangeItem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GradAmberEnd
import com.example.ui.theme.GradAmberStart
import com.example.ui.theme.GradCyanEnd
import com.example.ui.theme.GradCyanStart
import com.example.ui.theme.GradEmeraldEnd
import com.example.ui.theme.GradEmeraldStart
import com.example.ui.theme.GradIndigoEnd
import com.example.ui.theme.GradIndigoStart
import com.example.ui.theme.GradMagentaEnd
import com.example.ui.theme.GradMagentaStart
import com.example.ui.theme.GradRoseEnd
import com.example.ui.theme.GradRoseStart
import com.example.ui.theme.GradTealEnd
import com.example.ui.theme.GradTealStart
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextCreamWhite
import com.example.ui.theme.TextIceWhite
import com.example.ui.theme.TextRoseWhite
import com.example.ui.theme.TextSubLavender
import com.example.ui.theme.TextSubMint
import com.example.ui.theme.TextSubPeach
import com.example.ui.theme.TextSubSky
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitlePink
import com.example.ui.theme.TextTitleTeal
import com.example.ui.theme.TextTitleViolet

@Composable
fun EliteBottomControls(
    isDarkMode: Boolean,
    isRunningSession: Boolean,
    selectedRange: FacebookRangeItem?,
    batchAccountCount: Int,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenRangesSheet: () -> Unit,
    onStartAutoCreate: () -> Unit,
    onStopAutoCreate: () -> Unit,
    onSelectAccountCount: (Int) -> Unit,
    onOpenAutoSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var countMenuExpanded by remember { mutableStateOf(false) }

    val livePulse = if (isRunningSession) {
        val transition = rememberInfiniteTransition(label = "running_pulse")
        val alpha by transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800),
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
            // ONLY 6 Home Controls in 1 clean horizontal line:
            // 1. Start  2. Stop  3. Range  4. Setup  5. Dark Mode  6. Count Set
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Start
                HomeLineButton(
                    label = when {
                        isRunningSession -> "Run ${batchAccountCount}x"
                        batchAccountCount > 1 -> "Start ${batchAccountCount}x"
                        else -> "Start"
                    },
                    icon = Icons.Default.PlayArrow,
                    gradientColors = if (selectedRange == null) {
                        listOf(GradAmberStart, GradAmberEnd)
                    } else {
                        listOf(GradEmeraldStart, GradEmeraldEnd)
                    },
                    borderColor = if (selectedRange == null) AmberSoft else EmeraldBright,
                    textColor = if (selectedRange == null) TextCreamWhite else Color(0xFFECFDF5),
                    onClick = onStartAutoCreate,
                    testTag = "home_start_button",
                    modifier = Modifier.alpha(livePulse)
                )

                // 2. Stop
                HomeLineButton(
                    label = "Stop",
                    icon = Icons.Default.Stop,
                    gradientColors = if (isRunningSession) {
                        listOf(GradRoseStart, GradRoseEnd)
                    } else {
                        listOf(Color(0xFFBE123C), Color(0xFF881337))
                    },
                    borderColor = RoseSoft.copy(alpha = 0.7f),
                    textColor = TextRoseWhite,
                    onClick = onStopAutoCreate,
                    testTag = "home_stop_button"
                )

                // 3. Range
                HomeLineButton(
                    label = selectedRange?.let { "Range ${it.dial.ifBlank { "ON" }}" } ?: "Range",
                    icon = Icons.Default.LocalFireDepartment,
                    gradientColors = listOf(GradAmberStart, GradAmberEnd),
                    borderColor = AmberSoft,
                    textColor = Color(0xFFFEF9C3),
                    onClick = onOpenRangesSheet,
                    testTag = "home_range_button"
                )

                // 4. Setup
                HomeLineButton(
                    label = "Setup",
                    icon = Icons.Default.Key,
                    gradientColors = listOf(GradTealStart, GradTealEnd),
                    borderColor = AmberGold.copy(alpha = 0.75f),
                    textColor = Color(0xFFCCFBF1),
                    onClick = onOpenAutoSetup,
                    testTag = "home_setup_button"
                )

                // 5. Dark Mode
                HomeLineButton(
                    label = if (isDarkMode) "Dark" else "Light",
                    icon = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                    gradientColors = if (isDarkMode) {
                        listOf(GradIndigoStart, GradIndigoEnd)
                    } else {
                        listOf(GradCyanStart, GradCyanEnd)
                    },
                    borderColor = ElectricBlueSoft.copy(alpha = 0.75f),
                    textColor = if (isDarkMode) TextSubLavender else TextIceWhite,
                    onClick = { onToggleDarkMode(!isDarkMode) },
                    testTag = "home_dark_button"
                )

                // 6. Count Set (1x, 2x, 4x, 6x dropdown)
                Box {
                    Surface(
                        onClick = { countMenuExpanded = true },
                        shape = RoundedCornerShape(13.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.8f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_count_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(Brush.horizontalGradient(listOf(GradMagentaStart, GradMagentaEnd)))
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PureWhite.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = "Count Set",
                                    tint = PureWhite,
                                    modifier = Modifier.size(13.5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Count ${batchAccountCount}x",
                                color = Color(0xFFFDF2F8),
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Select Account Count",
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = countMenuExpanded,
                        onDismissRequest = { countMenuExpanded = false },
                        containerColor = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        ALLOWED_ACCOUNT_COUNTS.forEach { optionCount ->
                            val selected = batchAccountCount == optionCount
                            DropdownMenuItem(
                                text = {
                                    val itemAccent = when (optionCount) {
                                        1 -> TextBrandCyan
                                        2 -> TextTitleGold
                                        4 -> TextTitleViolet
                                        else -> TextTitlePink
                                    }
                                    Column {
                                        Text(
                                            text = if (optionCount == 1) "1x • 1 Account" else "${optionCount}x • $optionCount Accounts",
                                            color = if (selected) TextTitleEmerald else itemAccent,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (optionCount == 1) "Single full-screen creation" else "$optionCount parallel screens & accounts",
                                            color = TextSubSky.copy(alpha = 0.8f),
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    countMenuExpanded = false
                                    onSelectAccountCount(optionCount)
                                },
                                modifier = Modifier.testTag("cloud_count_$optionCount")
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
                                ElectricBlue.copy(alpha = 0.45f),
                                SoftViolet.copy(alpha = 0.45f),
                                HairlineSoft
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun HomeLineButton(
    label: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    borderColor: Color,
    textColor: Color = PureWhite,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.85f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .background(Brush.horizontalGradient(gradientColors))
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(PureWhite.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = textColor,
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
