package com.example.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun EliteTopBar(
    accountCount: Int,
    idCount: Int,
    isAutoMode: Boolean,
    isTwoXSpeed: Boolean,
    facebookMode: String,
    activeRangeLabel: String?,
    isMusicActive: Boolean,
    isMusicPlaying: Boolean,
    onClearAllData: () -> Unit,
    onOpenMusicSheet: () -> Unit,
    onOpenIds: () -> Unit,
    onSelectFacebookMode: (String) -> Unit,
    onOpenAutoSetup: () -> Unit,
    onOpenRangesSheet: () -> Unit,
    onOpenLiveConsole: () -> Unit,
    onOpenHistory: () -> Unit,
    onSelectAccountCount: (Int) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onReloadAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var fbModeMenuExpanded by remember { mutableStateOf(false) }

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
                    .height(58.dp)
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Identity: E lite
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = PureWhite.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "E",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = AmberSoft,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "E lite",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp
                            )
                            if (isTwoXSpeed) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AmberGold.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "2×",
                                        color = AmberSoft,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        val isBasicMode = facebookMode.equals("Facebook Basic", ignoreCase = true) ||
                            facebookMode.equals("Facebook beta", ignoreCase = true)
                        val isRegMode = facebookMode.equals("Facebook Registration", ignoreCase = true)
                        val isDesktopSel = facebookMode.equals("Facebook Desktop", ignoreCase = true)
                        val statusText = buildString {
                            append(if (accountCount == 1) "1 Cloud" else "$accountCount Cloud")
                            if (accountCount > 1) {
                                append(if (isAutoMode) " • Sync ON" else " • Manual")
                            }
                            if (!activeRangeLabel.isNullOrBlank()) {
                                append(" • $activeRangeLabel")
                            } else {
                                append(" • Pick Range")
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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 13.sp
                        )
                    }
                }

                // Top Bar Action Icons: Clear Data, Music, Login, FB Mode Selector, and 3-Dot Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onClearAllData,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("top_clear_data_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(33.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RoseAlert.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear Data",
                                tint = RoseSoft,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Music option right beside Clear Data (plays 2 embedded songs in background until turned OFF)
                    Surface(
                        onClick = onOpenMusicSheet,
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isMusicPlaying -> Color(0xFF0B2921)
                            isMusicActive -> Color(0xFF1D1A2B)
                            else -> SlateElevated
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isMusicPlaying -> EmeraldSuccess.copy(alpha = 0.75f)
                                isMusicActive -> SoftVioletBright.copy(alpha = 0.6f)
                                else -> HairlineBorder
                            }
                        ),
                        modifier = Modifier
                            .size(35.dp)
                            .testTag("top_music_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = "Music",
                                tint = when {
                                    isMusicPlaying -> EmeraldBright
                                    isMusicActive -> SoftVioletBright
                                    else -> ElectricBlueSoft
                                },
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // ID Vault button (replaces old Login button; stores only device-created accounts)
                    Surface(
                        onClick = onOpenIds,
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(
                            1.dp,
                            if (idCount > 0) EmeraldBright.copy(alpha = 0.75f) else EmeraldSuccess.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .height(35.dp)
                            .testTag("top_id_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "Created IDs",
                                tint = EmeraldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (idCount > 0) "ID ($idCount)" else "ID",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Arrow dropdown button: Facebook Main / Registration / Basic / Desktop
                    Box {
                        val isReg = facebookMode.equals("Facebook Registration", ignoreCase = true)
                        val isBasic = facebookMode.equals("Facebook Basic", ignoreCase = true) ||
                            facebookMode.equals("Facebook beta", ignoreCase = true)
                        val isDesktop = facebookMode.equals("Facebook Desktop", ignoreCase = true)
                        val pillColor = when {
                            isDesktop -> SoftVioletBright
                            isBasic -> EmeraldBright
                            isReg -> AmberSoft
                            else -> ElectricBlueSoft
                        }
                        val pillLabel = when {
                            isDesktop -> "Desktop"
                            isBasic -> "Basic"
                            isReg -> "Reg"
                            else -> "Main"
                        }
                        Surface(
                            onClick = { fbModeMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(35.dp)
                                .testTag("facebook_mode_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pillLabel,
                                    color = pillColor,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(1.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select Facebook mode",
                                    tint = pillColor,
                                    modifier = Modifier.size(16.dp)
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
                                        Column {
                                            Text(
                                                text = option,
                                                color = if (selected) EmeraldBright else PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = urlLabel,
                                                color = SoftGray,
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

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("three_dot_menu_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SoftViolet.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More Options",
                                    tint = SoftVioletBright,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = SlateCard,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.widthIn(min = 272.dp, max = 308.dp)
                        ) {
                            // 1 · 5 Multi Cloud (Accounts)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "1 · 5 Multi Cloud (Accounts)",
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Choose 1 to 5 isolated Facebook slots",
                                    color = SoftGray,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        1 to ElectricBlueSoft,
                                        2 to ElectricBlueBright,
                                        3 to SoftVioletBright,
                                        4 to EmeraldBright,
                                        5 to AmberSoft
                                    ).forEach { (count, accent) ->
                                        val selected = accountCount == count
                                        Surface(
                                            onClick = {
                                                onSelectAccountCount(count)
                                                menuExpanded = false
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) accent.copy(alpha = 0.22f) else SlateElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) accent else HairlineBorder
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .testTag("cloud_count_$count")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$count",
                                                    color = if (selected) PureWhite else SoftGray,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = HairlineSoft)

                            // Multi-Pane Auto Sync Mode (OFF / ON)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Multi-Pane Sync Mode",
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        accountCount == 1 -> "Select 2 or more slots to sync panes"
                                        isAutoMode -> "ON: All panes act together automatically"
                                        else -> "OFF: Manual tap per pane"
                                    },
                                    color = SoftGray,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val isOff = !isAutoMode
                                    Surface(
                                        onClick = {
                                            onSetAutoMode(false)
                                            menuExpanded = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isOff) AmberGold.copy(alpha = 0.18f) else SlateElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isOff) AmberGold.copy(alpha = 0.7f) else HairlineBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("menu_auto_off")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "OFF",
                                                color = if (isOff) AmberSoft else SoftGray,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    val isOn = isAutoMode && accountCount > 1
                                    Surface(
                                        onClick = {
                                            if (accountCount == 1) {
                                                onSelectAccountCount(2)
                                            }
                                            onSetAutoMode(true)
                                            menuExpanded = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isOn) EmeraldSuccess.copy(alpha = 0.18f) else SlateElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isOn) EmeraldBright.copy(alpha = 0.7f) else HairlineBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("menu_auto_on")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "ON",
                                                color = if (isOn) EmeraldBright else SoftGray,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = HairlineSoft)

                            MenuActionRow(
                                icon = Icons.Default.Key,
                                iconTint = AmberSoft,
                                title = "Auto Pass & Virtual Name",
                                badgeText = "SETUP",
                                badgeColor = ElectricBlueSoft,
                                testTag = "menu_auto_setup_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenAutoSetup()
                                }
                            )

                            MenuActionRow(
                                icon = Icons.Default.LocalFireDepartment,
                                iconTint = AmberGold,
                                title = "FB Ranges (Auto Create)",
                                badgeText = "HOT",
                                badgeColor = AmberSoft,
                                testTag = "menu_fb_ranges_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenRangesSheet()
                                }
                            )

                            MenuActionRow(
                                icon = Icons.Default.Podcasts,
                                iconTint = EmeraldBright,
                                title = "Live Console (FB SMS)",
                                badgeText = "LIVE",
                                badgeColor = EmeraldBright,
                                testTag = "menu_live_console_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenLiveConsole()
                                }
                            )

                            MenuActionRow(
                                icon = Icons.Default.History,
                                iconTint = ElectricBlueSoft,
                                title = "Number & OTP History",
                                badgeText = "NO PASS",
                                badgeColor = ElectricBlueSoft,
                                testTag = "menu_otp_history_button",
                                onClick = {
                                    menuExpanded = false
                                    onOpenHistory()
                                }
                            )

                            HorizontalDivider(color = HairlineSoft)

                            MenuActionRow(
                                icon = Icons.Default.Refresh,
                                iconTint = SoftVioletBright,
                                title = "Reload Facebook",
                                badgeText = "SYNC",
                                badgeColor = SoftVioletBright,
                                testTag = "menu_reload_button",
                                onClick = {
                                    menuExpanded = false
                                    onReloadAll()
                                }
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
private fun MenuActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badgeText: String? = null,
    badgeColor: Color = ElectricBlueSoft,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = PureWhite,
                fontFamily = BodyFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = badgeColor.copy(alpha = 0.15f),
                border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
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
                    .height(56.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier
                        .size(40.dp)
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
                    color = PureWhite,
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = onCopyUid,
                    shape = RoundedCornerShape(10.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("login_uid_copy_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = "UID Copy",
                            tint = ElectricBlueSoft,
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
                    color = SlateElevated,
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("login_cookies_copy_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cookie,
                            contentDescription = "Cookies Copy",
                            tint = EmeraldBright,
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

                IconButton(
                    onClick = onClearLogin,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("login_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear Login Session",
                        tint = RoseSoft,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onReloadLogin,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("login_reload_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reload Login Page",
                        tint = SoftGray,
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
