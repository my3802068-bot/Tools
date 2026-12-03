package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.ui.RangesUiState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacebookRangesSheet(
    state: RangesUiState,
    smsLyticState: RangesUiState,
    cloud2009State: RangesUiState,
    activePanel: Int, // 0 = Source 1, 1 = Source 2, 2 = Source 3
    autoCreateEnabled: Boolean,
    freshCheckEnabled: Boolean,
    onToggleAutoCreateEnabled: (Boolean) -> Unit,
    onToggleFreshCheck: (Boolean) -> Unit,
    onSelectPanel: (Int) -> Unit,
    onRefreshArzen: () -> Unit,
    onRefreshSmsLytic: () -> Unit,
    onRefreshCloud2009: () -> Unit,
    onSelectArzenRange: (FacebookRangeItem) -> Unit,
    onSelectSmsLyticRange: (FacebookRangeItem) -> Unit,
    onSelectCloud2009Range: (FacebookRangeItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var hotOnly by remember { mutableStateOf(false) }

    val currentState = when (activePanel) {
        1 -> smsLyticState
        2 -> cloud2009State
        else -> state
    }

    LaunchedEffect(activePanel) {
        when (activePanel) {
            1 -> if ((smsLyticState.ranges.isEmpty() || !smsLyticState.error.isNullOrBlank()) && !smsLyticState.isLoading) onRefreshSmsLytic()
            2 -> if ((cloud2009State.ranges.isEmpty() || !cloud2009State.error.isNullOrBlank()) && !cloud2009State.isLoading) onRefreshCloud2009()
            else -> if ((state.ranges.isEmpty() || !state.error.isNullOrBlank()) && !state.isLoading) onRefreshArzen()
        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NeonCoral, NeonRose)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Facebook Ranges",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Facebook Number Ranges",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Top OTP & High Traffic countries sorted first",
                            color = NeonCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    onClick = {
                        when (activePanel) {
                            1 -> onRefreshSmsLytic()
                            2 -> onRefreshCloud2009()
                            else -> onRefreshArzen()
                        }
                    },
                    shape = CircleShape,
                    color = NeonCyanDeep.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("ranges_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Ranges",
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

            Spacer(modifier = Modifier.height(10.dp))

            // Auto Create ON / OFF Toggle Pill
            Surface(
                onClick = { onToggleAutoCreateEnabled(!autoCreateEnabled) },
                shape = RoundedCornerShape(13.dp),
                color = if (autoCreateEnabled) Color(0xFF0A2B22) else Color(0xFF1A1633),
                border = BorderStroke(
                    1.2.dp,
                    if (autoCreateEnabled) NeonEmeraldBright else NeonViolet.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ranges_auto_create_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (autoCreateEnabled) "⚡ Auto Create: ON" else "✋ Auto Create: OFF (Manual)",
                            color = if (autoCreateEnabled) NeonEmeraldBright else NeonViolet,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (autoCreateEnabled) {
                                "Auto Name, DOB, Number, Pass + I Agree → stops at OTP"
                            } else {
                                "Get number only & work manually on Facebook"
                            },
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (autoCreateEnabled) NeonEmerald else NeonVioletDeep
                    ) {
                        Text(
                            text = if (autoCreateEnabled) "ON" else "OFF",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fresh Number Check ON / OFF Toggle Pill
            Surface(
                onClick = { onToggleFreshCheck(!freshCheckEnabled) },
                shape = RoundedCornerShape(13.dp),
                color = if (freshCheckEnabled) Color(0xFF0A2430) else Color(0xFF1A1E2B),
                border = BorderStroke(
                    1.2.dp,
                    if (freshCheckEnabled) NeonCyan else Color(0xFF334155)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ranges_fresh_check_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (freshCheckEnabled) "🛡️ Fresh Number Check: ON" else "⚠️ Fresh Number Check: OFF",
                            color = if (freshCheckEnabled) NeonCyan else Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (freshCheckEnabled) {
                                "Checks FB & blocks numbers that already have an ID"
                            } else {
                                "Only blocks existing accounts detected during signup"
                            },
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (freshCheckEnabled) NeonCyanDeep else Color(0xFF334155)
                    ) {
                        Text(
                            text = if (freshCheckEnabled) "ON" else "OFF",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search + Hot Traffic filter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = {
                        Text("Search country or range...", color = Color(0xFF64748B), fontSize = 12.sp)
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color(0xFF283A5A),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = FbSurfaceDark,
                        unfocusedContainerColor = FbSurfaceDark
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { hotOnly = !hotOnly },
                    shape = RoundedCornerShape(12.dp),
                    color = if (hotOnly) Color(0xFF431D0B) else FbSurfaceDark,
                    border = BorderStroke(
                        1.2.dp,
                        if (hotOnly) NeonCoral else NeonOrange.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔥 Hot",
                            color = if (hotOnly) NeonAmber else NeonOrange,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activePanel == 0 && currentState.isApiKeyMissing) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2A1C0B),
                    border = BorderStroke(1.dp, NeonAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Source 1 API key is missing. Please add it in Secrets and rebuild.",
                        color = Color(0xFFFDE68A),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (currentState.isLoading && currentState.ranges.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = NeonCyan)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading active range traffic...",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }
            } else if (!currentState.error.isNullOrBlank() && currentState.ranges.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF35141C),
                    border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = currentState.error ?: "Error",
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                when (activePanel) {
                                    1 -> onRefreshSmsLytic()
                                    2 -> onRefreshCloud2009()
                                    else -> onRefreshArzen()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyanDeep)
                        ) {
                            Text("Retry", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val filtered = currentState.ranges.filter { item ->
                    val matchHot = !hotOnly || item.isHot
                    val q = searchQuery.trim().lowercase()
                    val resolvedCountry = CountryFlagHelper.countryNameFor(item.country, item.prefix.ifBlank { item.dial })
                    val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, item.prefix.ifBlank { item.dial })
                    val matchQuery = q.isEmpty() ||
                        resolvedCountry.lowercase().contains(q) ||
                        resolvedDial.lowercase().contains(q) ||
                        item.country.lowercase().contains(q) ||
                        item.dial.lowercase().contains(q) ||
                        item.range.lowercase().contains(q) ||
                        item.prefix.contains(q)
                    matchHot && matchQuery
                }

                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FbSurfaceDark,
                        border = BorderStroke(1.dp, Color(0xFF23324D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No ranges matched right now. Tap Refresh to check again.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filtered, key = { idx, item -> "${activePanel}_${idx}_${item.range}" }) { _, item ->
                            val isSelected = currentState.selectedRange?.range == item.range
                            val dialSeed = item.dial.ifBlank { item.prefix }
                            val resolvedCountry = CountryFlagHelper.countryNameFor(item.country, dialSeed)
                            val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, dialSeed)
                            val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })

                            Surface(
                                onClick = {
                                    when (activePanel) {
                                        1 -> onSelectSmsLyticRange(item)
                                        2 -> onSelectCloud2009Range(item)
                                        else -> onSelectArzenRange(item)
                                    }
                                },
                                shape = RoundedCornerShape(15.dp),
                                color = when {
                                    isSelected -> Color(0xFF132C4A)
                                    item.isHot -> Color(0xFF1A1E33)
                                    else -> FbSurfaceDark
                                },
                                border = BorderStroke(
                                    1.2.dp,
                                    when {
                                        isSelected -> NeonCyan
                                        item.isHot -> NeonCoral.copy(alpha = 0.72f)
                                        else -> Color(0xFF283B5E)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("range_item_${item.range}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = if (item.isHot) {
                                                            listOf(NeonCoral.copy(alpha = 0.25f), NeonVioletDeep.copy(alpha = 0.25f))
                                                        } else {
                                                            listOf(NeonCyanDeep.copy(alpha = 0.25f), NeonEmerald.copy(alpha = 0.2f))
                                                        }
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = resolvedFlag, fontSize = 21.sp)
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = resolvedCountry,
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (resolvedDial.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = NeonCyan.copy(alpha = 0.2f),
                                                        border = BorderStroke(0.8.dp, NeonCyan.copy(alpha = 0.5f))
                                                    ) {
                                                        Text(
                                                            text = resolvedDial,
                                                            color = NeonCyan,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontFamily = FontFamily.Monospace,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (item.isHot) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = NeonCoral.copy(alpha = 0.24f)
                                                    ) {
                                                        Text(
                                                            text = "🔥 HIGH",
                                                            color = NeonAmber,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = item.range,
                                                    color = NeonViolet,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "• ${item.count} hits",
                                                    color = NeonEmeraldBright,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        onClick = {
                                            when (activePanel) {
                                                1 -> onSelectSmsLyticRange(item)
                                                2 -> onSelectCloud2009Range(item)
                                                else -> onSelectArzenRange(item)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = if (autoCreateEnabled) {
                                                            listOf(FbBlue, NeonCyanDeep)
                                                        } else {
                                                            listOf(NeonVioletDeep, NeonCyanDeep)
                                                        }
                                                    )
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = NeonAmber,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (autoCreateEnabled) "Auto" else "Get",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold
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
}
