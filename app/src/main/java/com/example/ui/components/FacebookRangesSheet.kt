package com.example.ui.components

import android.os.Build
import android.view.View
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArzenSmsApi
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.ui.RangesUiState
import kotlinx.coroutines.delay
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AquaBright
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandAccentFontFamily
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldSpark
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MintNeon
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OrchidPink
import com.example.ui.theme.PeachWarm
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SkyIce
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright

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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchQuery by remember { mutableStateOf("") }
    var hotOnly by remember { mutableStateOf(false) }
    var pendingCloseCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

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

    LaunchedEffect(pendingCloseCallback) {
        val cb = pendingCloseCallback ?: return@LaunchedEffect
        runCatching { focusManager.clearFocus(force = true) }
        runCatching { keyboardController?.hide() }
        withFrameNanos { }
        delay(45L)
        pendingCloseCallback = null
        cb()
    }

    val closeSafely: (() -> Unit) -> Unit = { action ->
        if (pendingCloseCallback == null) {
            runCatching { focusManager.clearFocus(force = true) }
            runCatching { keyboardController?.hide() }
            pendingCloseCallback = action
        }
    }

    ModalBottomSheet(
        onDismissRequest = { closeSafely(onDismiss) },
        sheetState = sheetState,
        containerColor = MidnightBg,
        contentColor = PureWhite
    ) {
        val sheetView = LocalView.current
        SideEffect {
            runCatching {
                val target = sheetView.rootView
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    target.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    target.importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    target.isAutoHandwritingEnabled = false
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Facebook Ranges",
                            tint = AmberSoft,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Facebook Number Ranges",
                            color = GoldSpark,
                            fontFamily = BrandAccentFontFamily,
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pick a country range, then tap Start on Home",
                            color = SkyIce,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp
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
                    color = SlateElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("ranges_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Ranges",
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
                                color = if (selected) GoldSpark else brightColor,
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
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
                color = ObsidianSurface,
                border = BorderStroke(
                    1.dp,
                    if (autoCreateEnabled) EmeraldSuccess.copy(alpha = 0.55f) else HairlineBorder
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
                            color = if (autoCreateEnabled) MintNeon else OrchidPink,
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (autoCreateEnabled) {
                                "Auto Name, DOB, Number, Pass + I Agree → stops at OTP"
                            } else {
                                "Get number only & work manually on Facebook"
                            },
                            color = AquaBright,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (autoCreateEnabled) EmeraldSuccess else RoyalIndigo
                    ) {
                        Text(
                            text = if (autoCreateEnabled) "ON" else "OFF",
                            color = PureWhite,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fresh Number Check ON / OFF Toggle Pill
            Surface(
                onClick = { onToggleFreshCheck(!freshCheckEnabled) },
                shape = RoundedCornerShape(13.dp),
                color = ObsidianSurface,
                border = BorderStroke(
                    1.dp,
                    if (freshCheckEnabled) ElectricBlueBright.copy(alpha = 0.55f) else HairlineBorder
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
                            color = if (freshCheckEnabled) CyanGlow else PeachWarm,
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (freshCheckEnabled) {
                                "Checks FB & blocks numbers that already have an ID"
                            } else {
                                "Only blocks existing accounts detected during signup"
                            },
                            color = LavenderMist,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (freshCheckEnabled) ElectricBlue else SlateElevated
                    ) {
                        Text(
                            text = if (freshCheckEnabled) "ON" else "OFF",
                            color = PureWhite,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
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
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = {
                        Text(
                            "Search country or range...",
                            color = MutedSlate,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlueBright,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedContainerColor = SlateCard,
                        unfocusedContainerColor = SlateCard
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { hotOnly = !hotOnly },
                    shape = RoundedCornerShape(12.dp),
                    color = if (hotOnly) Color(0xFF2B1C0E) else SlateCard,
                    border = BorderStroke(
                        1.dp,
                        if (hotOnly) AmberGold else HairlineBorder
                    ),
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔥 Hot",
                            color = if (hotOnly) AmberSoft else SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activePanel == 0 && currentState.isApiKeyMissing) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF261C0D),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Source 1 API key is missing. Please add it in Secrets and rebuild.",
                        color = AmberSoft,
                        fontFamily = BodyFontFamily,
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
                        CircularProgressIndicator(color = ElectricBlueBright)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading active range traffic...",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp
                        )
                    }
                }
            } else if (!currentState.error.isNullOrBlank() && currentState.ranges.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF241118),
                    border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = currentState.error ?: "Error",
                            color = RoseSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = {
                                when (activePanel) {
                                    1 -> onRefreshSmsLytic()
                                    2 -> onRefreshCloud2009()
                                    else -> onRefreshArzen()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, ElectricBlueSoft.copy(alpha = 0.7f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(listOf(ElectricBlue, RoyalIndigo)))
                                    .padding(horizontal = 22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Retry",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            } else {
                val nowSecState = remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
                LaunchedEffect(Unit) {
                    while (true) {
                        nowSecState.longValue = System.currentTimeMillis() / 1000L
                        delay(1000L)
                    }
                }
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
                }.sortedWith(
                    compareByDescending<FacebookRangeItem> { ArzenSmsApi.rangeRecencyTier(it.lastAt, nowSecState.longValue) }
                        .thenByDescending { if (ArzenSmsApi.rangeRecencyTier(it.lastAt, nowSecState.longValue) >= 1) it.lastAt else 0L }
                        .thenByDescending { it.isHot }
                        .thenByDescending { it.count }
                        .thenByDescending { it.lastAt }
                )

                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No ranges matched right now. Tap Refresh to check again.",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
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
                            val recencyTier = ArzenSmsApi.rangeRecencyTier(item.lastAt, nowSecState.longValue)
                            val ageSec = if (item.lastAt > 0L) (nowSecState.longValue - item.lastAt).coerceAtLeast(0L) else 9999L
                            val dialSeed = item.dial.ifBlank { item.prefix }
                            val resolvedCountry = CountryFlagHelper.countryNameFor(item.country, dialSeed)
                            val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, dialSeed)
                            val resolvedIso = CountryFlagHelper.isoCodeFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })
                            val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { dialSeed })

                            Surface(
                                onClick = {
                                    closeSafely {
                                        when (activePanel) {
                                            1 -> onSelectSmsLyticRange(item)
                                            2 -> onSelectCloud2009Range(item)
                                            else -> onSelectArzenRange(item)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(15.dp),
                                color = if (isSelected) SlateElevated else ObsidianSurface,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isSelected -> ElectricBlueBright
                                        item.isHot -> SoftViolet.copy(alpha = 0.55f)
                                        else -> HairlineBorder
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
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(SlateCard),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = resolvedFlag, fontSize = 21.sp)
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "$resolvedCountry ($resolvedIso)",
                                                    color = if (isSelected) GoldSpark else SkyIce,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (resolvedDial.isNotBlank()) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = ElectricBlue.copy(alpha = 0.16f),
                                                        border = BorderStroke(0.8.dp, ElectricBlue.copy(alpha = 0.45f))
                                                    ) {
                                                        Text(
                                                            text = resolvedDial,
                                                            color = CyanGlow,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (recencyTier >= 3) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = EmeraldSuccess.copy(alpha = 0.24f),
                                                        border = BorderStroke(0.7.dp, EmeraldBright.copy(alpha = 0.75f))
                                                    ) {
                                                        Text(
                                                            text = if (ageSec <= 5L) "⚡ LIVE ${ageSec.coerceAtLeast(1L)}s" else "⚡ ${ageSec}s",
                                                            color = MintNeon,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                } else if (item.isHot) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = AmberGold.copy(alpha = 0.16f)
                                                    ) {
                                                        Text(
                                                            text = "🔥 HIGH",
                                                            color = GoldSpark,
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = item.range,
                                                    color = OrchidPink,
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "• ${item.count} hits",
                                                    color = MintNeon,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        onClick = {
                                            closeSafely {
                                                when (activePanel) {
                                                    1 -> onSelectSmsLyticRange(item)
                                                    2 -> onSelectCloud2009Range(item)
                                                    else -> onSelectArzenRange(item)
                                                }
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
                                                            listOf(ElectricBlue, RoyalIndigo)
                                                        } else {
                                                            listOf(RoyalIndigo, SoftViolet)
                                                        }
                                                    )
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = AmberSoft,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isSelected) "Picked" else "Select",
                                                color = PureWhite,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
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
