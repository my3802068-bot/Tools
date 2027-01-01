package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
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
import com.example.ui.theme.GradVioletEnd
import com.example.ui.theme.GradVioletStart
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextSubLavender
import com.example.ui.theme.TextSubPeach
import com.example.ui.theme.TextSubSky
import com.example.ui.theme.TextTitleCoral
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitlePink
import com.example.ui.theme.TextTitleTeal
import com.example.ui.theme.TextTitleViolet

@Composable
fun EliteTopBar(
    accountCount: Int,
    idCount: Int,
    isAutoMode: Boolean,
    facebookMode: String,
    activeRangeLabel: String?,
    isMusicActive: Boolean,
    isMusicPlaying: Boolean,
    hasUnreadAiMessage: Boolean,
    onLogoFiveTapped: () -> Unit,
    onOpenAiSheet: () -> Unit,
    onClearAllData: () -> Unit,
    onOpenMusicSheet: () -> Unit,
    onOpenIds: () -> Unit,
    onSelectFacebookMode: (String) -> Unit,
    onOpenRangesSheet: () -> Unit,
    onOpenLiveConsole: () -> Unit,
    onOpenHistory: () -> Unit,
    onReloadAll: () -> Unit,
    isFloatingLogoEnabled: Boolean = false,
    onToggleFloatingLogo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var fbModeMenuExpanded by remember { mutableStateOf(false) }
    var settingsMenuExpanded by remember { mutableStateOf(false) }
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }

    val aiUnreadPulse = if (hasUnreadAiMessage) {
        val inf = rememberInfiniteTransition(label = "ai_unread_pulse")
        val a by inf.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ai_alpha"
        )
        a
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
                        colors = listOf(SlateCard, ObsidianSurface)
                    )
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ElectricBlue.copy(alpha = 0.16f),
                                SoftViolet.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.4f),
                            radius = size.height * 2.2f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.4f),
                        radius = size.height * 2.2f
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Identity: E lite (5 taps on logo opens key approval dialog)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(GradCyanStart, GradVioletEnd)
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = PureWhite.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable {
                                val now = System.currentTimeMillis()
                                val nextCount = if (now - lastLogoTapMs <= 2800L) logoTapCount + 1 else 1
                                lastLogoTapMs = now
                                if (nextCount >= 5) {
                                    logoTapCount = 0
                                    onLogoFiveTapped()
                                } else {
                                    logoTapCount = nextCount
                                }
                            }
                            .testTag("elite_logo_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "E",
                                color = TextTitleGold,
                                fontFamily = BrandFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "E lite Logo",
                                tint = AmberSoft,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column {
                        Text(
                            text = "E lite",
                            style = TextStyle(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(TextBrandCyan, TextTitleViolet, TextTitlePink)
                                ),
                                fontFamily = BrandFontFamily,
                                fontSize = 16.5.sp,
                                lineHeight = 18.sp,
                                letterSpacing = 0.4.sp
                            ),
                            maxLines = 1
                        )

                        val isBasicMode = facebookMode.equals("Facebook Basic", ignoreCase = true) ||
                            facebookMode.equals("Facebook beta", ignoreCase = true)
                        val isRegMode = facebookMode.equals("Facebook Registration", ignoreCase = true)
                        val isDesktopSel = facebookMode.equals("Facebook Desktop", ignoreCase = true)
                        val statusText = buildString {
                            append("${accountCount}x")
                            if (accountCount > 1 && isAutoMode) {
                                append(" Sync")
                            }
                            if (!activeRangeLabel.isNullOrBlank()) {
                                append(" • $activeRangeLabel")
                            }
                        }

                        Text(
                            text = statusText,
                            color = when {
                                !activeRangeLabel.isNullOrBlank() -> EmeraldBright
                                isDesktopSel -> SoftVioletBright
                                isRegMode -> AmberSoft
                                isBasicMode -> ElectricBlueSoft
                                else -> AmberSoft
                            },
                            fontFamily = BodyFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 12.sp
                        )
                    }
                }

                // Top Bar Actions: AI, Clear, Music, ID, FB Mode, Settings (Settings holds Range, Live Console, History, Reload)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
                ) {
                    // Dedicated E lite AI Button: RED when unread AI message is waiting
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.2.dp,
                                color = if (hasUnreadAiMessage) RoseSoft else PureWhite.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(
                                Brush.horizontalGradient(
                                    colors = if (hasUnreadAiMessage) {
                                        listOf(GradRoseStart, GradRoseEnd)
                                    } else {
                                        listOf(GradMagentaStart, GradMagentaEnd)
                                    }
                                )
                            )
                            .alpha(aiUnreadPulse)
                            .clickable(onClick = onOpenAiSheet)
                            .padding(horizontal = 8.dp)
                            .testTag("top_ai_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = if (hasUnreadAiMessage) "Unread E lite AI Message" else "E lite AI",
                                tint = if (hasUnreadAiMessage) PureWhite else AmberSoft,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "AI",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasUnreadAiMessage) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(PureWhite)
                                )
                            }
                        }
                    }

                    // Clear Data Button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, RoseSoft.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFF43F5E), Color(0xFFBE123C))
                                )
                            )
                            .clickable(onClick = onClearAllData)
                            .testTag("top_clear_data_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear Data",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Music Button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, PureWhite.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = when {
                                        isMusicPlaying -> listOf(GradEmeraldStart, GradEmeraldEnd)
                                        isMusicActive -> listOf(GradMagentaStart, GradVioletEnd)
                                        else -> listOf(GradVioletStart, GradVioletEnd)
                                    }
                                )
                            )
                            .clickable(onClick = onOpenMusicSheet)
                            .testTag("top_music_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = "Music",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Created ID Vault Button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, EmeraldBright.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(GradEmeraldStart, GradTealEnd)
                                )
                            )
                            .clickable(onClick = onOpenIds)
                            .padding(horizontal = 7.dp)
                            .testTag("top_id_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "Created IDs",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (idCount > 0) "ID($idCount)" else "ID",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // FB Mode Selector Pill
                    Box {
                        val isReg = facebookMode.equals("Facebook Registration", ignoreCase = true)
                        val isBasic = facebookMode.equals("Facebook Basic", ignoreCase = true) ||
                            facebookMode.equals("Facebook beta", ignoreCase = true)
                        val isDesktop = facebookMode.equals("Facebook Desktop", ignoreCase = true)
                        val pillGradient = when {
                            isDesktop -> listOf(GradVioletStart, GradVioletEnd)
                            isBasic -> listOf(GradTealStart, GradTealEnd)
                            isReg -> listOf(GradAmberStart, GradAmberEnd)
                            else -> listOf(GradCyanStart, GradCyanEnd)
                        }
                        val pillLabel = when {
                            isDesktop -> "Desk"
                            isBasic -> "Basic"
                            isReg -> "Reg"
                            else -> "Main"
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, PureWhite.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .background(Brush.horizontalGradient(pillGradient))
                                .clickable { fbModeMenuExpanded = true }
                                .padding(horizontal = 7.dp)
                                .testTag("facebook_mode_dropdown"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pillLabel,
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select Facebook mode",
                                    tint = PureWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = fbModeMenuExpanded,
                            onDismissRequest = { fbModeMenuExpanded = false },
                            containerColor = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            listOf(
                                Triple("Facebook Main", "https://m.facebook.com", "fb_mode_main_item"),
                                Triple("Facebook Registration", "https://limited.facebook.com/reg/", "fb_mode_reg_item"),
                                Triple("Facebook Basic", "https://mbasic.facebook.com", "fb_mode_basic_item"),
                                Triple("Facebook Desktop", "https://www.facebook.com", "fb_mode_desktop_item")
                            ).forEach { (option, urlLabel, tag) ->
                                val selected = facebookMode.equals(option, ignoreCase = true) ||
                                    (option == "Facebook Main" && facebookMode.equals("Facebook base", ignoreCase = true)) ||
                                    (option == "Facebook Basic" && facebookMode.equals("Facebook beta", ignoreCase = true))
                                DropdownMenuItem(
                                    text = {
                                        val itemColor = when (option) {
                                            "Facebook Main" -> TextBrandCyan
                                            "Facebook Registration" -> TextTitleGold
                                            "Facebook Basic" -> TextTitleTeal
                                            else -> TextTitleViolet
                                        }
                                        Column {
                                            Text(
                                                text = option,
                                                color = if (selected) TextTitleEmerald else itemColor,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = urlLabel,
                                                color = TextSubSky.copy(alpha = 0.8f),
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp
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
                                        fbModeMenuExpanded = false
                                        onSelectFacebookMode(option)
                                    },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }

                    // Settings Button + Dropdown (strictly 4 items: 1. Range, 2. Live Console, 3. History, 4. Reload)
                    Box {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, PureWhite.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(GradIndigoStart, GradCyanEnd)
                                    )
                                )
                                .clickable { settingsMenuExpanded = true }
                                .testTag("top_settings_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = PureWhite,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = settingsMenuExpanded,
                            onDismissRequest = { settingsMenuExpanded = false },
                            containerColor = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Range",
                                        color = TextTitleGold,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = "Range",
                                        tint = AmberSoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    settingsMenuExpanded = false
                                    onOpenRangesSheet()
                                },
                                modifier = Modifier.testTag("settings_range_item")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Live Console",
                                        color = TextTitleEmerald,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Podcasts,
                                        contentDescription = "Live Console",
                                        tint = EmeraldBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    settingsMenuExpanded = false
                                    onOpenLiveConsole()
                                },
                                modifier = Modifier.testTag("settings_live_console_item")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "History",
                                        color = TextBrandCyan,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "History",
                                        tint = ElectricBlueSoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    settingsMenuExpanded = false
                                    onOpenHistory()
                                },
                                modifier = Modifier.testTag("settings_history_item")
                            )

                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Floating E Logo",
                                            color = TextTitlePink,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isFloatingLogoEnabled) EmeraldSuccess.copy(alpha = 0.25f) else SlateCard,
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (isFloatingLogoEnabled) EmeraldBright else HairlineBorder
                                            )
                                        ) {
                                            Text(
                                                text = if (isFloatingLogoEnabled) "ON" else "OFF",
                                                color = if (isFloatingLogoEnabled) TextTitleEmerald else TextTitleCoral,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(GradCyanStart, GradVioletEnd)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "E",
                                            color = TextTitleGold,
                                            fontFamily = BrandFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                },
                                onClick = {
                                    settingsMenuExpanded = false
                                    onToggleFloatingLogo()
                                },
                                modifier = Modifier.testTag("settings_floating_logo_item")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Reload",
                                        color = TextTitleViolet,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Reload",
                                        tint = SoftVioletBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    settingsMenuExpanded = false
                                    onReloadAll()
                                },
                                modifier = Modifier.testTag("settings_reload_item")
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
                                ElectricBlue.copy(alpha = 0.5f),
                                SoftViolet.copy(alpha = 0.5f),
                                HairlineSoft
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun LoginModeTopBar(
    onBackToHome: () -> Unit,
    onCopyUid: () -> Unit,
    onCopyCookies: () -> Unit,
    onClearLogin: () -> Unit,
    onReloadLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                        colors = listOf(SlateCard, ObsidianSurface)
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = "FB Login",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(listOf(TextBrandCyan, TextTitleEmerald)),
                        fontFamily = BrandFontFamily,
                        fontSize = 16.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = onCopyUid,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .testTag("login_uid_copy_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(GradMagentaStart, GradMagentaEnd)))
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = "UID Copy",
                            tint = PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "UID Copy",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = onCopyCookies,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .testTag("login_cookies_copy_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(GradEmeraldStart, GradEmeraldEnd)))
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cookie,
                            contentDescription = "Cookies Copy",
                            tint = PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Cookies Copy",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, RoseSoft.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(GradRoseStart, GradRoseEnd)))
                        .clickable(onClick = onClearLogin)
                        .testTag("login_clear_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear Login Session",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, PureWhite.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(GradIndigoStart, GradIndigoEnd)))
                        .clickable(onClick = onReloadLogin)
                        .testTag("login_reload_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reload Login Page",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ElectricBlue, RoyalIndigo, EmeraldSuccess)
                        )
                    )
            )
        }
    }
}
