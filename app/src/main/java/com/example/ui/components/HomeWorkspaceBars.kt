package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountTabInfo
import com.example.data.NumberValidationStatus
import com.example.data.TrackedNumberItem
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
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftVioletBright

/**
 * Unlimited multi-account tab switcher with "+ New Account" button.
 * Users can open as many isolated Facebook account sessions as they need.
 */
@Composable
fun AccountTabsBar(
    tabs: List<AccountTabInfo>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onAddTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MidnightBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                items(tabs, key = { it.tabId }) { tab ->
                    val isSelected = tab.tabId == activeTabId
                    Surface(
                        onClick = { onSelectTab(tab.tabId) },
                        shape = RoundedCornerShape(11.dp),
                        color = if (isSelected) ElectricBlue.copy(alpha = 0.28f) else SlateCard,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ElectricBlueBright else HairlineBorder
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("account_tab_${tab.indexNumber}")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                start = 12.dp,
                                end = if (tabs.size > 1) 2.dp else 12.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${tab.indexNumber}",
                                color = if (isSelected) ElectricBlueSoft else SoftGray,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (tabs.size > 1) {
                                Spacer(modifier = Modifier.width(2.dp))
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onCloseTab(tab.tabId) }
                                        .testTag("close_tab_${tab.indexNumber}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Account #${tab.indexNumber}",
                                        tint = if (isSelected) PureWhite else SoftGray,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prominent Unlimited "+ Account" button
            Surface(
                onClick = onAddTab,
                shape = RoundedCornerShape(11.dp),
                color = EmeraldSuccess.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, EmeraldSuccess),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_new_account_tab_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Account Tab",
                        tint = EmeraldBright,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Account",
                        color = EmeraldBright,
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Compact browser action row: Dark, Desktop, UID, Cookies, Reload.
 * Settings options (Proxy, Number Add, History, Admin Call) stay inside Settings only.
 */
@Composable
fun HomeQuickActionsStrip(
    darkMode: Boolean,
    desktopMode: Boolean,
    onToggleDark: () -> Unit,
    onToggleDesktop: () -> Unit,
    onCopyUid: () -> Unit,
    onCopyCookies: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianSurface),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            ActionChip(
                label = "Dark",
                icon = Icons.Default.DarkMode,
                active = darkMode,
                accent = SoftVioletBright,
                onClick = onToggleDark,
                testTag = "chip_dark_mode"
            )
        }
        item {
            ActionChip(
                label = "Desktop",
                icon = Icons.Default.DesktopWindows,
                active = desktopMode,
                accent = ElectricBlueSoft,
                onClick = onToggleDesktop,
                testTag = "chip_desktop_mode"
            )
        }
        item {
            ActionChip(
                label = "UID",
                icon = Icons.Default.Person,
                active = false,
                accent = ElectricBlueSoft,
                onClick = onCopyUid,
                testTag = "chip_copy_uid"
            )
        }
        item {
            ActionChip(
                label = "Cookies",
                icon = Icons.Default.Cookie,
                active = false,
                accent = AmberSoft,
                onClick = onCopyCookies,
                testTag = "chip_copy_cookies"
            )
        }
        item {
            ActionChip(
                label = "Reload",
                icon = Icons.Default.Refresh,
                active = false,
                accent = SoftGray,
                onClick = onReload,
                testTag = "chip_reload_page"
            )
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.2f) else SlateCard,
        border = BorderStroke(1.dp, if (active) accent else HairlineBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else SoftGray,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (active) PureWhite else SoftGray,
                fontFamily = BodyFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Live collapsible OTP display strip right above the WebView.
 * Shown only when numbers have been added via Settings, displaying OTP codes STRICTLY beside verified numbers.
 * Invalid / random / unverified numbers NEVER display any OTP code.
 */
@Composable
fun LiveNumbersOtpStrip(
    trackedNumbers: List<TrackedNumberItem>,
    isPolling: Boolean,
    onRefreshOtp: () -> Unit,
    onCopyText: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (trackedNumbers.isEmpty()) return

    var expanded by remember { mutableStateOf(true) }
    val verifiedWithOtpCount = remember(trackedNumbers) {
        trackedNumbers.count { it.canShowOtp }
    }

    Surface(
        color = SlateCard,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { expanded = !expanded }
                        .testTag("otp_strip_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Numbers,
                        contentDescription = "OTP Numbers",
                        tint = ElectricBlueSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Live OTP (${trackedNumbers.size}) • $verifiedWithOtpCount Ready",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = SoftGray,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onRefreshOtp,
                    enabled = !isPolling,
                    modifier = Modifier.testTag("otp_strip_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Check OTP",
                        tint = if (isPolling) AmberSoft else EmeraldBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightBg)
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(trackedNumbers, key = { "strip_${it.numberDigits}" }) { item ->
                        val isInvalid = item.validationStatus == NumberValidationStatus.INVALID
                        val isPending = item.validationStatus == NumberValidationStatus.PENDING
                        val border = when {
                            item.canShowOtp -> EmeraldSuccess
                            isInvalid -> RoseAlert.copy(alpha = 0.7f)
                            isPending -> AmberGold.copy(alpha = 0.55f)
                            else -> HairlineBorder
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, border),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable { onCopyText(item.numberDigits, "Number") }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${item.flagEmoji} ${item.displayNumber}",
                                    color = PureWhite,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                // STRICT: OTP ONLY shown beside VERIFIED numbers
                                when {
                                    item.canShowOtp -> {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldSuccess.copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, EmeraldSuccess),
                                            modifier = Modifier.clickable {
                                                onCopyText(item.otpCode, "OTP Code")
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = item.otpCode,
                                                    color = EmeraldBright,
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = "Copy OTP",
                                                    tint = EmeraldBright,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                        }
                                    }
                                    isInvalid -> {
                                        Text(
                                            text = "Invalid",
                                            color = RoseSoft,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    isPending -> {
                                        Text(
                                            text = "Pending",
                                            color = AmberSoft,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "Waiting",
                                            color = SoftGray,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
