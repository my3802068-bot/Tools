package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HistoryFilter
import com.example.data.HistorySummary
import com.example.data.NumberOutcomeStatus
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

@Composable
fun HistorySettingsSection(
    summary: HistorySummary,
    trackedNumbers: List<TrackedNumberItem>,
    onMarkOutcome: (String, NumberOutcomeStatus) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onCopyText: (String, String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filtered = remember(trackedNumbers, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> trackedNumbers
            HistoryFilter.CODE -> trackedNumbers.filter { it.hasOtpReceived }
            HistoryFilter.OK -> trackedNumbers.filter {
                it.outcomeStatus == NumberOutcomeStatus.OK &&
                    it.validationStatus != NumberValidationStatus.INVALID
            }
            HistoryFilter.ISSUE -> trackedNumbers.filter {
                it.outcomeStatus == NumberOutcomeStatus.ISSUE ||
                    it.validationStatus == NumberValidationStatus.INVALID
            }
            HistoryFilter.INVALID -> trackedNumbers.filter {
                it.validationStatus == NumberValidationStatus.INVALID
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Grid requested by user: Used, Code Received, Issues, OK/Fixed
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryKpiCard(
                        title = "Used",
                        count = summary.totalUsed,
                        accent = ElectricBlueSoft,
                        icon = Icons.Default.Numbers,
                        modifier = Modifier.weight(1f)
                    )
                    HistoryKpiCard(
                        title = "Code Received",
                        count = summary.codeReceived,
                        accent = EmeraldBright,
                        icon = Icons.Default.Sms,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryKpiCard(
                        title = "Issues",
                        count = summary.issueCount,
                        accent = RoseSoft,
                        icon = Icons.Default.ErrorOutline,
                        modifier = Modifier.weight(1f)
                    )
                    HistoryKpiCard(
                        title = "OK / Fixed",
                        count = summary.okCount,
                        accent = AmberSoft,
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Filter Chips + Clear
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(HistoryFilter.entries) { filter ->
                        val active = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) ElectricBlue.copy(alpha = 0.25f) else SlateCard,
                            border = BorderStroke(
                                1.dp,
                                if (active) ElectricBlueBright else HairlineBorder
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("history_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (active) PureWhite else SoftGray,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                if (trackedNumbers.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onClearAll,
                        border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("history_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear History",
                            tint = RoseSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (trackedNumbers.isEmpty()) {
                            "No history yet. Add numbers to start tracking OTPs, issues, and OK counts."
                        } else {
                            "No numbers match the ${selectedFilter.label} filter."
                        },
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { "hist_${it.numberDigits}" }) { item ->
                TrackedNumberCard(
                    item = item,
                    onCopy = onCopyText,
                    onMarkOk = { onMarkOutcome(item.numberDigits, NumberOutcomeStatus.OK) },
                    onMarkIssue = { onMarkOutcome(item.numberDigits, NumberOutcomeStatus.ISSUE) },
                    onRemove = { onRemove(item.numberDigits) }
                )
            }
        }
    }
}

@Composable
private fun HistoryKpiCard(
    title: String,
    count: Int,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    color = SoftGray,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = count.toString(),
                    color = PureWhite,
                    fontFamily = DisplayFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun AdminCallSection(
    adminHandle: String,
    isApiKeyConfigured: Boolean,
    onUpdateHandle: (String) -> Unit,
    onOpenAdminTelegram: (String) -> Unit,
    onAddNumbersFromAdmin: (String) -> Unit
) {
    var handleDraft by remember(adminHandle) { mutableStateOf(adminHandle) }
    var receivedNumbers by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Admin Inbox",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Call Number",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "@${adminHandle.removePrefix("@")} • Telegram Inbox",
                                color = ElectricBlueSoft,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Text(
                        text = "Tap below to open the Admin Telegram inbox with a number request message. After the admin replies with number(s), paste them right below to auto-add & verify them in Number Add.",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    Button(
                        onClick = { onOpenAdminTelegram(handleDraft.ifBlank { adminHandle }) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_call_telegram_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Admin Inbox & Request Number",
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Paste number received from Admin -> directly feeds into Number Add + verify
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add Received Number from Admin",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = receivedNumbers,
                        onValueChange = { receivedNumbers = it },
                        label = { Text("Paste number(s) given by Admin") },
                        placeholder = { Text("50937000001") },
                        minLines = 2,
                        maxLines = 4,
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_received_number_input")
                    )
                    Button(
                        onClick = {
                            if (receivedNumbers.isNotBlank()) {
                                onAddNumbersFromAdmin(receivedNumbers)
                                receivedNumbers = ""
                            }
                        },
                        enabled = receivedNumbers.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSuccess,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_save_number_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save to Number Add & Verify",
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!isApiKeyConfigured) {
                        Text(
                            text = "Note: Add NEXOR_API_KEY in the Secrets panel in AI Studio so added numbers can be verified and receive live OTP codes.",
                            color = AmberSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        // Editable Admin Telegram Username
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Admin Telegram Username",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = handleDraft,
                        onValueChange = { handleDraft = it },
                        label = { Text("Username (without @)") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_handle_input")
                    )
                    OutlinedButton(
                        onClick = { onUpdateHandle(handleDraft) },
                        border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_handle_save_button")
                    ) {
                        Text(
                            text = "Update Admin Username",
                            color = ElectricBlueSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
