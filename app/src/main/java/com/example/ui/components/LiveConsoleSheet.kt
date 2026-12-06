package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryFlagHelper
import com.example.data.LiveConsoleHit
import com.example.data.TelegramGroupForwarder
import com.example.ui.ConsoleUiState
import com.example.ui.TelegramForwardUiState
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveConsoleSheet(
    state: ConsoleUiState,
    smsLyticState: ConsoleUiState,
    cloud2009State: ConsoleUiState,
    telegramForwardState: TelegramForwardUiState,
    activePanel: Int, // 0 = Source 1, 1 = Source 2, 2 = Source 3
    onSelectPanel: (Int) -> Unit,
    onToggleTelegramForward: (Boolean) -> Unit,
    onStartArzenPolling: () -> Unit,
    onStopArzenPolling: () -> Unit,
    onRefreshArzenNow: () -> Unit,
    onStartSmsLyticPolling: () -> Unit,
    onStopSmsLyticPolling: () -> Unit,
    onRefreshSmsLyticNow: () -> Unit,
    onStartCloud2009Polling: () -> Unit,
    onStopCloud2009Polling: () -> Unit,
    onRefreshCloud2009Now: () -> Unit,
    onUseRangeFromHit: (LiveConsoleHit) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    DisposableEffect(activePanel) {
        when (activePanel) {
            1 -> {
                onStartSmsLyticPolling()
                onStopArzenPolling()
                onStopCloud2009Polling()
                onDispose { onStopSmsLyticPolling() }
            }
            2 -> {
                onStartCloud2009Polling()
                onStopArzenPolling()
                onStopSmsLyticPolling()
                onDispose { onStopCloud2009Polling() }
            }
            else -> {
                onStartArzenPolling()
                onStopSmsLyticPolling()
                onStopCloud2009Polling()
                onDispose { onStopArzenPolling() }
            }
        }
    }

    val currentState = when (activePanel) {
        1 -> smsLyticState
        2 -> cloud2009State
        else -> state
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightBg,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(EmeraldSuccess, ElectricBlue)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Podcasts,
                            contentDescription = "Live Console",
                            tint = PureWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "FB Live Console",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (currentState.isLivePolling) {
                                    EmeraldSuccess.copy(alpha = 0.2f)
                                } else {
                                    AmberGold.copy(alpha = 0.16f)
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (currentState.isLivePolling) EmeraldBright else AmberGold
                                )
                            ) {
                                Text(
                                    text = if (currentState.isLivePolling) "● LIVE" else "PAUSED",
                                    color = if (currentState.isLivePolling) EmeraldBright else AmberSoft,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Facebook-only live panel feed (${currentState.totalHits} hits)",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Surface(
                    onClick = {
                        when (activePanel) {
                            1 -> onRefreshSmsLyticNow()
                            2 -> onRefreshCloud2009Now()
                            else -> onRefreshArzenNow()
                        }
                    },
                    shape = CircleShape,
                    color = SlateElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("console_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Console",
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Source Selector Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Source 1", ElectricBlue to ElectricBlueSoft),
                    Triple(1, "Source 2", RoyalIndigo to SoftVioletBright),
                    Triple(2, "Source 3", AmberGold to AmberSoft)
                )
                tabs.forEach { (idx, label, palette) ->
                    val (deepColor, brightColor) = palette
                    val selected = activePanel == idx
                    Surface(
                        onClick = { onSelectPanel(idx) },
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) deepColor.copy(alpha = 0.25f) else SlateCard,
                        border = BorderStroke(
                            1.dp,
                            if (selected) brightColor else HairlineBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) PureWhite else brightColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = if (selected) PureWhite else SoftGray,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Source 2 & Source 3 Live Telegram Group Sync Card
            if (activePanel == 1 || activePanel == 2) {
                Spacer(modifier = Modifier.height(10.dp))
                val tgReady = telegramForwardState.isEnabled && telegramForwardState.isTokenConfigured
                val hasTgError = !telegramForwardState.lastError.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            hasTgError -> RoseAlert.copy(alpha = 0.65f)
                            tgReady -> EmeraldSuccess.copy(alpha = 0.65f)
                            else -> HairlineBorder
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Telegram Group Sync",
                                tint = when {
                                    hasTgError -> RoseSoft
                                    tgReady -> EmeraldBright
                                    else -> SoftGray
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TG Live • ${TelegramGroupForwarder.TARGET_TELEGRAM_GROUP_ID}",
                                    color = PureWhite,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        !telegramForwardState.isEnabled -> "Telegram sync paused"
                                        hasTgError -> telegramForwardState.lastError.orEmpty()
                                        telegramForwardState.forwardedCount > 0 -> "Panel 2 & 3 live (${telegramForwardState.forwardedCount} sent)"
                                        else -> "Streaming Panel 2 & 3 FB codes live"
                                    },
                                    color = when {
                                        hasTgError -> RoseSoft
                                        tgReady -> EmeraldBright
                                        else -> SoftGray
                                    },
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = { onToggleTelegramForward(!telegramForwardState.isEnabled) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (telegramForwardState.isEnabled) {
                                EmeraldSuccess.copy(alpha = 0.2f)
                            } else {
                                SlateCard
                            },
                            border = BorderStroke(
                                1.dp,
                                if (telegramForwardState.isEnabled) EmeraldBright else HairlineBorder
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .testTag("tg_live_forward_toggle")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (telegramForwardState.isEnabled) "LIVE ON" else "OFF",
                                    color = if (telegramForwardState.isEnabled) EmeraldBright else SoftGray,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Live Traffic Sparkline Bar Chart
            if (currentState.perMin.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            text = "SMS TRAFFIC (LAST 30 MIN)",
                            color = EmeraldBright,
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val bars = currentState.perMin.takeLast(30)
                        val maxVal = (bars.maxOrNull() ?: 1).coerceAtLeast(1)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            val barCount = bars.size.coerceAtLeast(1)
                            val spacing = 3.dp.toPx()
                            val barWidth = ((size.width - spacing * (barCount - 1)) / barCount).coerceAtLeast(2f)
                            bars.forEachIndexed { idx, value ->
                                val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
                                val barH = size.height * ratio
                                val x = idx * (barWidth + spacing)
                                val y = size.height - barH
                                drawRoundRect(
                                    color = if (value > 0) {
                                        if (ratio >= 0.65f) ElectricBlueSoft else EmeraldBright
                                    } else {
                                        SlateElevated
                                    },
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (currentState.isLoading && currentState.hits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricBlueBright)
                }
            } else if (!currentState.error.isNullOrBlank() && currentState.hits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF241118),
                    border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currentState.error ?: "Error",
                        color = RoseSoft,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (currentState.hits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No Facebook SMS hits on Source ${activePanel + 1} right now — auto-refreshing live from panel...",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(currentState.hits, key = { idx, hit -> "${activePanel}_${idx}_${hit.id}_${hit.ts}_${hit.range}" }) { _, hit ->
                        val dialSeed = hit.dialCode.ifBlank { hit.range }
                        val resolvedCountry = CountryFlagHelper.countryNameFor(hit.country, dialSeed)
                        val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, dialSeed)
                        val resolvedIso = CountryFlagHelper.isoCodeFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })
                        val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })

                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (hit.hitCount >= 2) SoftViolet.copy(alpha = 0.6f) else HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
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
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(SlateCard),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = resolvedFlag, fontSize = 19.sp)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "$resolvedCountry ($resolvedIso)",
                                                    color = PureWhite,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (resolvedDial.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = ElectricBlue.copy(alpha = 0.16f),
                                                        border = BorderStroke(0.8.dp, ElectricBlue.copy(alpha = 0.45f))
                                                    ) {
                                                        Text(
                                                            text = resolvedDial,
                                                            color = ElectricBlueSoft,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                if (hit.hitCount >= 2) {
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = AmberGold.copy(alpha = 0.18f)
                                                    ) {
                                                        Text(
                                                            text = "🔥 ${hit.hitCount}",
                                                            color = AmberSoft,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = hit.range,
                                                    color = SoftVioletBright,
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "• Facebook • ${formatUnixTime(hit.ts)}",
                                                    color = EmeraldBright,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Surface(
                                        onClick = { onUseRangeFromHit(hit) },
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = listOf(ElectricBlue, RoyalIndigo)
                                                    )
                                                )
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = AmberSoft,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                "Use",
                                                color = PureWhite,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                if (hit.message.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = SlateCard,
                                        border = BorderStroke(0.8.dp, HairlineSoft),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = hit.message,
                                            color = PureWhite,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

private fun formatUnixTime(tsSeconds: Long): String {
    if (tsSeconds <= 0L) return "just now"
    return try {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        sdf.format(Date(tsSeconds * 1000L))
    } catch (_: Throwable) {
        ""
    }
}
