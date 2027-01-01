package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CreatedAccountRecord
import com.example.data.FacebookRangeItem
import com.example.ui.AccountSlotState
import com.example.ui.AutoCreateSessionState
import com.example.ui.ConsoleLogEntry
import com.example.ui.ConsoleLogLevel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import androidx.compose.ui.text.TextStyle
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandFontFamily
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
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftVioletBright
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextSubPeach
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitleTeal
import com.example.ui.theme.TextTitleViolet

@Composable
fun HomeConsolesPanel(
    accountSlots: List<AccountSlotState>,
    createdAccounts: List<CreatedAccountRecord>,
    consoleLogs: List<ConsoleLogEntry>,
    autoCreateSession: AutoCreateSessionState,
    selectedRange: FacebookRangeItem?,
    watchedNumbers: Set<String> = emptySet(),
    batchAccountCount: Int,
    activePaneIndex: Int,
    onSelectPane: (Int) -> Unit,
    onOpenFbPane: (Int) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onCopyAndPasteOtp: (slotIndex: Int, otp: String) -> Unit,
    onSwapSlotNumber: (slotIndex: Int) -> Unit,
    onCheckFreshSlot: (slotIndex: Int) -> Unit,
    onClearConsoleLogs: () -> Unit,
    onClearCreateConsole2: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Active slots with an allocated number and no terminal error belong in Console 2 alongside persisted accounts
    val validLiveSlots = accountSlots.filter { it.number != null && it.error == null }
    val liveNumbers = validLiveSlots.mapNotNull { it.number?.noPlusNumber?.filter { c -> c.isDigit() } }.toSet()
    val persistedConsole2Accounts = createdAccounts.filterNot {
        it.noPlusNumber.filter { c -> c.isDigit() } in liveNumbers
    }

    val hasAnyError = accountSlots.any { it.error != null } ||
        !autoCreateSession.error.isNullOrBlank() ||
        consoleLogs.firstOrNull()?.level == ConsoleLogLevel.ERROR

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // ============================================================
        // 1. CONSOLE 1 — Creation Monitor (Active Numbers, Failed & Errors)
        // ============================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            border = BorderStroke(
                1.dp,
                when {
                    hasAnyError -> RoseAlert.copy(alpha = 0.7f)
                    autoCreateSession.isActive || accountSlots.isNotEmpty() -> ElectricBlueBright.copy(alpha = 0.65f)
                    else -> HairlineBorder
                }
            ),
            shadowElevation = 6.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("creation_console_1")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(SlateCard, ObsidianSurface)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "1",
                                color = ElectricBlueSoft,
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Creation Console 1",
                                style = TextStyle(
                                    brush = Brush.horizontalGradient(listOf(TextBrandCyan, TextTitleViolet)),
                                    fontFamily = BrandFontFamily,
                                    fontSize = 14.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedRange?.let {
                                    "Active, Failed & Errors • ${it.flagEmoji} ${it.range}"
                                } ?: "Select Country Range to begin",
                                color = if (selectedRange != null) TextTitleTeal else TextTitleGold,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isRunning = autoCreateSession.isActive
                        val beaconAlpha = if (isRunning) {
                            val inf = rememberInfiniteTransition(label = "console_live_pulse")
                            val a by inf.animateFloat(
                                initialValue = 0.35f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(850),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "beacon_alpha"
                            )
                            a
                        } else {
                            1f
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                hasAnyError -> RoseAlert.copy(alpha = 0.16f)
                                isRunning -> EmeraldSuccess.copy(alpha = 0.16f)
                                else -> SlateElevated
                            },
                            border = BorderStroke(
                                0.8.dp,
                                when {
                                    hasAnyError -> RoseAlert.copy(alpha = 0.45f)
                                    isRunning -> EmeraldSuccess.copy(alpha = 0.5f)
                                    else -> HairlineBorder
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isRunning && !hasAnyError) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .alpha(beaconAlpha)
                                            .clip(CircleShape)
                                            .background(EmeraldBright)
                                    )
                                }
                                Text(
                                    text = when {
                                        hasAnyError -> "Alert"
                                        isRunning -> "${batchAccountCount}x BG Live"
                                        else -> "Idle"
                                    },
                                    color = when {
                                        hasAnyError -> RoseSoft
                                        isRunning -> EmeraldBright
                                        else -> SoftGray
                                    },
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (consoleLogs.isNotEmpty()) {
                            IconButton(
                                onClick = onClearConsoleLogs,
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("clear_console_1_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear Console 1 Logs",
                                    tint = SoftGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = HairlineSoft)

                if (accountSlots.isEmpty() && consoleLogs.isEmpty() && autoCreateSession.error.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(SlateCard),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = ElectricBlueSoft,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Live Creation & Error Monitor",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Shows active numbers, failed checks & errors",
                                color = SoftGray,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Top session-level error alert if any
                        if (!autoCreateSession.error.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF231119),
                                border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = RoseSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = autoCreateSession.error,
                                        color = RoseSoft,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Active Numbers Being Created Right Now (Shows full number + live status + Check/Swap/FB)
                        accountSlots.forEach { slot ->
                            Console1ActiveSlotRow(
                                slot = slot,
                                isSelectedPane = slot.slotIndex == activePaneIndex,
                                onSelect = { onSelectPane(slot.slotIndex) },
                                onOpenFb = { onOpenFbPane(slot.slotIndex) },
                                onCheckFresh = { onCheckFreshSlot(slot.slotIndex) },
                                onSwapNumber = { onSwapSlotNumber(slot.slotIndex) }
                            )
                        }

                        // Event & Failure History Log
                        consoleLogs.forEach { entry ->
                            Console1LogCard(entry = entry)
                        }
                    }
                }
            }
        }

        // ============================================================
        // 2. CONSOLE 2 — Created Accounts Console
        //    Shows Account Name + Num Copy button (no raw number) + Pass button (no raw pass) + OTP
        // ============================================================
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            border = BorderStroke(
                1.dp,
                if (accountSlots.any { it.otpCode.isNotBlank() } || createdAccounts.any { it.otp.isNotBlank() }) {
                    EmeraldSuccess.copy(alpha = 0.65f)
                } else {
                    HairlineBorder
                }
            ),
            shadowElevation = 6.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("created_accounts_console_2")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(SlateCard, ObsidianSurface)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(EmeraldSuccess.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "2",
                                color = EmeraldBright,
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Created Accounts 2",
                                style = TextStyle(
                                    brush = Brush.horizontalGradient(listOf(TextTitleEmerald, TextBrandCyan)),
                                    fontFamily = BrandFontFamily,
                                    fontSize = 14.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Name • Num Copy • Pass • OTP",
                                color = TextSubPeach,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldSuccess.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${validLiveSlots.size + persistedConsole2Accounts.size} Acc",
                                color = EmeraldBright,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        Surface(
                            onClick = { onOpenFbPane(activePaneIndex) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, ElectricBlueSoft.copy(alpha = 0.75f)),
                            shadowElevation = 3.dp,
                            modifier = Modifier.testTag("console2_fb_view_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF06B6D4), ElectricBlue)))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = "Open FB View",
                                    tint = PureWhite,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "FB View",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (createdAccounts.isNotEmpty()) {
                            IconButton(
                                onClick = onClearCreateConsole2,
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("clear_create_console_2_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear Console 2",
                                    tint = SoftGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = HairlineSoft)

                if (validLiveSlots.isEmpty() && persistedConsole2Accounts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(SlateCard),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Created Accounts Appear Here",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Shows Name, Num Copy, Pass copy & live OTP",
                                color = SoftGray,
                                fontFamily = BodyFontFamily,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        validLiveSlots.forEach { slot ->
                            val numVal = slot.number?.fullNumber.orEmpty()
                            CreatedAccountMaskedCard(
                                slotNumber = slot.slotIndex + 1,
                                flagEmoji = slot.flagEmoji,
                                name = slot.identity.fullName,
                                dob = slot.dobFormatted,
                                country = slot.countryName.ifBlank { "Global" },
                                status = slot.statusText,
                                otp = slot.otpCode,
                                isWaitingOtp = slot.isPollingOtp && slot.otpCode.isBlank(),
                                isHighlighted = slot.slotIndex == activePaneIndex,
                                testTagPrefix = "live_${slot.slotIndex}",
                                onCopyName = { onCopyText("Name", slot.identity.fullName) },
                                onCopyNumber = {
                                    if (numVal.isNotBlank()) onCopyText("Number", numVal)
                                },
                                onCopyPassword = {
                                    onCopyText("Password", slot.password)
                                },
                                onTapOtp = {
                                    if (slot.otpCode.isNotBlank()) {
                                        onCopyAndPasteOtp(slot.slotIndex, slot.otpCode)
                                    }
                                },
                                onOpenFb = { onOpenFbPane(slot.slotIndex) }
                            )
                        }

                        persistedConsole2Accounts.forEachIndexed { idx, rec ->
                            val cleanNoPlus = rec.noPlusNumber.filter { c -> c.isDigit() }
                            val isActivelyWatched = rec.otp.isBlank() && (cleanNoPlus in watchedNumbers)
                            CreatedAccountMaskedCard(
                                slotNumber = rec.slotNumber,
                                flagEmoji = rec.flagEmoji,
                                name = rec.name,
                                dob = rec.dob,
                                country = rec.country.ifBlank { "Global" },
                                status = if (isActivelyWatched && !rec.status.contains("OTP", true)) {
                                    "Waiting SMS OTP"
                                } else {
                                    rec.status
                                },
                                otp = rec.otp,
                                isWaitingOtp = isActivelyWatched,
                                isHighlighted = false,
                                testTagPrefix = "saved_$idx",
                                onCopyName = { onCopyText("Name", rec.name) },
                                onCopyNumber = { onCopyText("Number", rec.number) },
                                onCopyPassword = {
                                    if (rec.password.isNotBlank()) {
                                        onCopyText("Password", rec.password)
                                    }
                                },
                                onTapOtp = {
                                    if (rec.otp.isNotBlank()) {
                                        onCopyText("OTP", rec.otp)
                                    }
                                },
                                onOpenFb = if (rec.slotNumber in 1..batchAccountCount) {
                                    { onOpenFbPane(rec.slotNumber - 1) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Console1ActiveSlotRow(
    slot: AccountSlotState,
    isSelectedPane: Boolean,
    onSelect: () -> Unit,
    onOpenFb: () -> Unit,
    onCheckFresh: () -> Unit,
    onSwapNumber: () -> Unit
) {
    val isErr = slot.error != null
    val hasOtp = slot.otpCode.isNotBlank()
    val numText = slot.number?.fullNumber.orEmpty()

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isErr -> Color(0xFF211118)
            isSelectedPane -> SlateElevated
            else -> SlateCard
        },
        border = BorderStroke(
            1.dp,
            when {
                isErr -> RoseAlert.copy(alpha = 0.7f)
                hasOtp -> EmeraldSuccess.copy(alpha = 0.7f)
                isSelectedPane -> ElectricBlueBright.copy(alpha = 0.7f)
                else -> HairlineBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("console1_slot_${slot.slotIndex}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(text = slot.flagEmoji, fontSize = 15.sp)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (numText.isNotBlank()) {
                        "#${slot.slotIndex + 1} $numText"
                    } else {
                        "#${slot.slotIndex + 1} Allocating number..."
                    },
                    color = PureWhite,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = slot.error ?: slot.statusText,
                    color = when {
                        isErr -> RoseSoft
                        hasOtp -> EmeraldBright
                        else -> ElectricBlueSoft
                    },
                    fontFamily = BodyFontFamily,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (slot.isAllocating || slot.isCheckingFresh || slot.isSwapping) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = ElectricBlueSoft,
                    strokeWidth = 2.dp
                )
            }

            Surface(
                onClick = onCheckFresh,
                enabled = slot.number != null && !slot.isCheckingFresh && !slot.isAllocating && !slot.isSwapping,
                shape = RoundedCornerShape(8.dp),
                color = if (slot.isFreshVerified) Color(0xFF0A2A20) else SlateElevated,
                border = BorderStroke(
                    1.dp,
                    if (slot.isFreshVerified) EmeraldSuccess.copy(alpha = 0.7f) else ElectricBlue.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .size(32.dp)
                    .testTag("check_slot_${slot.slotIndex}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (slot.isFreshVerified) Icons.Default.CheckCircle else Icons.Default.Shield,
                        contentDescription = "Check Number",
                        tint = if (slot.isFreshVerified) EmeraldBright else ElectricBlueSoft,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Surface(
                onClick = onSwapNumber,
                enabled = !slot.isAllocating && !slot.isSwapping,
                shape = RoundedCornerShape(8.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .size(32.dp)
                    .testTag("swap_slot_${slot.slotIndex}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = "Swap Number",
                        tint = AmberSoft,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenFb,
                shape = RoundedCornerShape(8.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.55f)),
                modifier = Modifier
                    .size(32.dp)
                    .testTag("console1_fb_slot_${slot.slotIndex}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "View FB",
                        tint = SoftVioletBright,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Console1LogCard(entry: ConsoleLogEntry) {
    val bgColor = when (entry.level) {
        ConsoleLogLevel.ERROR -> Color(0xFF211118)
        ConsoleLogLevel.WARNING -> Color(0xFF1F1910)
        ConsoleLogLevel.SUCCESS -> Color(0xFF0D211B)
        ConsoleLogLevel.INFO -> SlateCard
    }
    val borderColor = when (entry.level) {
        ConsoleLogLevel.ERROR -> RoseAlert.copy(alpha = 0.55f)
        ConsoleLogLevel.WARNING -> AmberGold.copy(alpha = 0.5f)
        ConsoleLogLevel.SUCCESS -> EmeraldSuccess.copy(alpha = 0.5f)
        ConsoleLogLevel.INFO -> HairlineBorder
    }
    val titleColor = when (entry.level) {
        ConsoleLogLevel.ERROR -> RoseSoft
        ConsoleLogLevel.WARNING -> AmberSoft
        ConsoleLogLevel.SUCCESS -> EmeraldBright
        ConsoleLogLevel.INFO -> PureWhite
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(0.9.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = entry.flagEmoji, fontSize = 13.sp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.title,
                        color = titleColor,
                        fontFamily = BodyFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.timeLabel,
                        color = MutedSlate,
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp
                    )
                }
                if (entry.detail.isNotBlank()) {
                    Text(
                        text = entry.detail,
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 9.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatedAccountMaskedCard(
    slotNumber: Int,
    flagEmoji: String,
    name: String,
    dob: String,
    country: String,
    status: String,
    otp: String,
    isWaitingOtp: Boolean,
    isHighlighted: Boolean,
    testTagPrefix: String,
    onCopyName: () -> Unit,
    onCopyNumber: () -> Unit,
    onCopyPassword: () -> Unit,
    onTapOtp: () -> Unit,
    onOpenFb: (() -> Unit)?
) {
    val hasOtp = otp.isNotBlank()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isHighlighted) SlateElevated else SlateCard,
        border = BorderStroke(
            1.dp,
            when {
                hasOtp -> EmeraldSuccess.copy(alpha = 0.7f)
                isHighlighted -> ElectricBlueBright.copy(alpha = 0.65f)
                else -> HairlineBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("console2_card_$testTagPrefix")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Line 1: Flag + Account Name (NO raw phone number!) + Live OTP Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onCopyName)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isHighlighted) ElectricBlue.copy(alpha = 0.22f) else SlateElevated
                    ) {
                        Text(
                            text = "#$slotNumber",
                            color = if (isHighlighted) ElectricBlueSoft else SoftGray,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = flagEmoji, fontSize = 15.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (dob.isNotBlank()) "$name • $dob" else name,
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$country • $status",
                            color = if (hasOtp) EmeraldBright else SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = onTapOtp,
                    enabled = hasOtp,
                    shape = RoundedCornerShape(9.dp),
                    color = if (hasOtp) Color(0xFF0D2E23) else SlateElevated,
                    border = BorderStroke(
                        1.dp,
                        if (hasOtp) EmeraldSuccess else HairlineBorder
                    ),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("console2_otp_${testTagPrefix}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isWaitingOtp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = ElectricBlueSoft,
                                strokeWidth = 1.8.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "OTP...",
                                color = SoftGray,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (hasOtp) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = "OTP Ready",
                                tint = EmeraldBright,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = otp,
                                color = EmeraldBright,
                                fontFamily = MonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "OTP ---",
                                color = MutedSlate,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Line 2: Strictly "Num Copy" (no number text shown) + "Pass" (no password text shown) + optional FB View
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onCopyNumber,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, ElectricBlueSoft.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("console2_num_copy_$testTagPrefix")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF06B6D4), ElectricBlue)))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = "Num Copy",
                            tint = PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Num Copy",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Surface(
                    onClick = onCopyPassword,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, AmberSoft.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("console2_pass_copy_$testTagPrefix")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFBBF24), Color(0xFFEA580C))))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Copy Pass",
                            tint = PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Pass",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                if (onOpenFb != null) {
                    Surface(
                        onClick = onOpenFb,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("console2_open_fb_$testTagPrefix")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.horizontalGradient(listOf(Color(0xFF8B5CF6), Color(0xFF4F46E5)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Open FB View",
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
