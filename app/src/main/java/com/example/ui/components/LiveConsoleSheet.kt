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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryFlagHelper
import com.example.data.LiveConsoleHit
import com.example.ui.ConsoleUiState
import com.example.ui.theme.FbBackgroundDark
import com.example.ui.theme.FbBlue
import com.example.ui.theme.FbSurfaceDark
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanDeep
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonEmeraldBright
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonRose
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonVioletDeep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveConsoleSheet(
    state: ConsoleUiState,
    smsLyticState: ConsoleUiState,
    cloud2009State: ConsoleUiState,
    activePanel: Int, // 0 = Source 1, 1 = Source 2, 2 = Source 3
    onSelectPanel: (Int) -> Unit,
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
        containerColor = FbBackgroundDark,
        contentColor = Color.White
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
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NeonEmerald, NeonCyanDeep)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Podcasts,
                            contentDescription = "Live Console",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "FB Live Console",
                                color = Color.White,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (currentState.isLivePolling) {
                                    NeonEmerald.copy(alpha = 0.25f)
                                } else {
                                    NeonAmber.copy(alpha = 0.2f)
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (currentState.isLivePolling) NeonEmeraldBright else NeonAmber
                                )
                            ) {
                                Text(
                                    text = if (currentState.isLivePolling) "● LIVE" else "PAUSED",
                                    color = if (currentState.isLivePolling) NeonEmeraldBright else NeonAmber,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Facebook-only live panel feed (${currentState.totalHits} hits)",
                            color = NeonCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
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
                    color = NeonCyanDeep.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("console_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Console",
                            tint = NeonCyan,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Source Selector Tabs (Source 1 = Cyan, Source 2 = Violet, Source 3 = Coral)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Source 1", NeonCyanDeep to NeonCyan),
                    Triple(1, "Source 2", NeonVioletDeep to NeonViolet),
                    Triple(2, "Source 3", NeonCoral to NeonOrange)
                )
                tabs.forEach { (idx, label, palette) ->
                    val (deepColor, brightColor) = palette
                    val selected = activePanel == idx
                    Surface(
                        onClick = { onSelectPanel(idx) },
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) deepColor else FbSurfaceDark,
                        border = BorderStroke(
                            1.2.dp,
                            if (selected) brightColor else brightColor.copy(alpha = 0.35f)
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
                                    .background(if (selected) Color.White else brightColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = if (selected) Color.White else brightColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Live Traffic Sparkline Bar Chart (if perMin available)
            if (currentState.perMin.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0B1324),
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            text = "SMS TRAFFIC (LAST 30 MIN)",
                            color = NeonEmeraldBright,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold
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
                                        if (ratio >= 0.65f) NeonAmber else NeonEmeraldBright
                                    } else {
                                        Color(0xFF1E293B)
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
                    CircularProgressIndicator(color = NeonEmeraldBright)
                }
            } else if (!currentState.error.isNullOrBlank() && currentState.hits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF35141C),
                    border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currentState.error ?: "Error",
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (currentState.hits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FbSurfaceDark,
                    border = BorderStroke(1.dp, Color(0xFF23324D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No Facebook SMS hits on Source ${activePanel + 1} right now — auto-refreshing live from panel...",
                        color = Color(0xFF94A3B8),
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
                        val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })

                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = if (hit.hitCount >= 2) Color(0xFF1A1E33) else FbSurfaceDark,
                            border = BorderStroke(
                                1.1.dp,
                                if (hit.hitCount >= 2) NeonCoral.copy(alpha = 0.65f) else Color(0xFF283B5E)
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
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(
                                                            NeonCyanDeep.copy(alpha = 0.25f),
                                                            NeonVioletDeep.copy(alpha = 0.25f)
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = resolvedFlag, fontSize = 19.sp)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = resolvedCountry,
                                                    color = Color.White,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (resolvedDial.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = NeonCyan.copy(alpha = 0.2f),
                                                        border = BorderStroke(0.8.dp, NeonCyan.copy(alpha = 0.5f))
                                                    ) {
                                                        Text(
                                                            text = resolvedDial,
                                                            color = NeonCyan,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontFamily = FontFamily.Monospace,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                if (hit.hitCount >= 2) {
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = NeonCoral.copy(alpha = 0.25f)
                                                    ) {
                                                        Text(
                                                            text = "🔥 ${hit.hitCount}",
                                                            color = NeonAmber,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = hit.range,
                                                    color = NeonViolet,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "• Facebook • ${formatUnixTime(hit.ts)}",
                                                    color = NeonEmeraldBright,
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
                                                        colors = listOf(FbBlue, NeonCyanDeep)
                                                    )
                                                )
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = NeonAmber,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Use", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }

                                if (hit.message.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color(0xFF0A1120),
                                        border = BorderStroke(0.8.dp, Color(0xFF1F2D45)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = hit.message,
                                            color = Color(0xFFE2E8F0),
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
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
