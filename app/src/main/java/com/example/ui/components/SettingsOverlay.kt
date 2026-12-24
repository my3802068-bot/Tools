package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HistorySummary
import com.example.data.NexorPanelNumber
import com.example.data.NumberOutcomeStatus
import com.example.data.ProxyConfigState
import com.example.data.SettingsTab
import com.example.data.TrackedNumberItem
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet

@Composable
fun SettingsOverlay(
    selectedTab: SettingsTab,
    onSelectTab: (SettingsTab) -> Unit,
    onDismiss: () -> Unit,
    proxyConfig: ProxyConfigState,
    onSaveAndApplyProxy: (ProxyConfigState) -> Unit,
    onToggleProxyEnabled: (Boolean) -> Unit,
    onClearProxy: () -> Unit,
    trackedNumbers: List<TrackedNumberItem>,
    historySummary: HistorySummary,
    isApiKeyConfigured: Boolean,
    apiNotice: String?,
    isVerifyingNumbers: Boolean,
    isSyncingNumbers: Boolean,
    isPollingNow: Boolean,
    panelPreviewNumbers: List<NexorPanelNumber>,
    panelPreviewTotal: Int,
    onAddAndVerifyNumbers: (String, String) -> Unit,
    onReverifyNumber: (String) -> Unit,
    onSyncPanelNumbers: (String, String) -> Unit,
    onAddVerifiedPanelNumber: (NexorPanelNumber) -> Unit,
    onPollMessagesNow: () -> Unit,
    onMarkOutcome: (String, NumberOutcomeStatus) -> Unit,
    onRemoveNumber: (String) -> Unit,
    onClearAllNumbers: () -> Unit,
    onCopyText: (String, String) -> Unit,
    adminHandle: String,
    onUpdateAdminHandle: (String) -> Unit,
    onOpenAdminTelegram: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) {
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Header
            Surface(
                color = ObsidianSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Home",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Settings",
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Proxy • Numbers • History • Admin",
                                    color = SoftGray,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Text(
                                text = "${historySummary.codeReceived}/${historySummary.totalUsed} OTP",
                                color = ElectricBlueSoft,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4-tab switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SettingsTabButton(
                            tab = SettingsTab.PROXY,
                            icon = Icons.Default.VpnKey,
                            selected = selectedTab == SettingsTab.PROXY,
                            onClick = { onSelectTab(SettingsTab.PROXY) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsTabButton(
                            tab = SettingsTab.NUMBERS,
                            icon = Icons.Default.Numbers,
                            selected = selectedTab == SettingsTab.NUMBERS,
                            onClick = { onSelectTab(SettingsTab.NUMBERS) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsTabButton(
                            tab = SettingsTab.HISTORY,
                            icon = Icons.Default.History,
                            selected = selectedTab == SettingsTab.HISTORY,
                            onClick = { onSelectTab(SettingsTab.HISTORY) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsTabButton(
                            tab = SettingsTab.ADMIN,
                            icon = Icons.Default.Call,
                            selected = selectedTab == SettingsTab.ADMIN,
                            onClick = { onSelectTab(SettingsTab.ADMIN) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Tab content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (selectedTab) {
                    SettingsTab.PROXY -> ProxySettingsSection(
                        proxyConfig = proxyConfig,
                        onSaveAndApply = onSaveAndApplyProxy,
                        onToggleEnabled = onToggleProxyEnabled,
                        onClearProxy = onClearProxy
                    )

                    SettingsTab.NUMBERS -> NumbersSettingsSection(
                        trackedNumbers = trackedNumbers,
                        isApiKeyConfigured = isApiKeyConfigured,
                        apiNotice = apiNotice,
                        isVerifying = isVerifyingNumbers,
                        isSyncing = isSyncingNumbers,
                        isPolling = isPollingNow,
                        panelPreviewNumbers = panelPreviewNumbers,
                        panelPreviewTotal = panelPreviewTotal,
                        onAddAndVerify = { raw -> onAddAndVerifyNumbers(raw, "Added") },
                        onReverify = onReverifyNumber,
                        onSyncPanel = onSyncPanelNumbers,
                        onAddVerifiedPanelNumber = onAddVerifiedPanelNumber,
                        onRefreshOtp = onPollMessagesNow,
                        onMarkOutcome = onMarkOutcome,
                        onRemove = onRemoveNumber,
                        onCopyText = onCopyText
                    )

                    SettingsTab.HISTORY -> HistorySettingsSection(
                        summary = historySummary,
                        trackedNumbers = trackedNumbers,
                        onMarkOutcome = onMarkOutcome,
                        onRemove = onRemoveNumber,
                        onClearAll = onClearAllNumbers,
                        onCopyText = onCopyText
                    )

                    SettingsTab.ADMIN -> AdminCallSection(
                        adminHandle = adminHandle,
                        isApiKeyConfigured = isApiKeyConfigured,
                        onUpdateHandle = onUpdateAdminHandle,
                        onOpenAdminTelegram = onOpenAdminTelegram,
                        onAddNumbersFromAdmin = { raw ->
                            onAddAndVerifyNumbers(raw, "Admin added")
                            onSelectTab(SettingsTab.NUMBERS)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTabButton(
    tab: SettingsTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ElectricBlue.copy(alpha = 0.22f) else SlateCard,
        border = BorderStroke(
            1.dp,
            if (selected) ElectricBlueBright else HairlineBorder
        ),
        modifier = modifier
            .height(48.dp)
            .testTag("settings_tab_${tab.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = if (selected) ElectricBlueSoft else SoftGray,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.label,
                color = if (selected) PureWhite else SoftGray,
                fontFamily = BodyFontFamily,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
