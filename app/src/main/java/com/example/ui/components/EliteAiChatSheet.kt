package com.example.ui.components

import android.os.Build
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.delay
import com.example.service.TopRangeInsight
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GradCyanEnd
import com.example.ui.theme.GradCyanStart
import com.example.ui.theme.GradMagentaEnd
import com.example.ui.theme.GradMagentaStart
import com.example.ui.theme.GradVioletEnd
import com.example.ui.theme.GradVioletStart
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

data class EliteAiMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isAutoBriefing: Boolean = false,
    val isError: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EliteAiChatSheet(
    messages: List<EliteAiMessage>,
    topThreeRanges: List<TopRangeInsight>,
    isThinking: Boolean,
    onSendMessage: (String) -> Unit,
    onUseTopRange: (TopRangeInsight) -> Unit,
    onRefreshTopRanges: () -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var inputText by remember { mutableStateOf("") }
    var pendingCloseCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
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
        dragHandle = null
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
                .fillMaxHeight(0.9f)
                .background(ObsidianSurface)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(SlateCard, Color(0xFF141B36), ObsidianSurface)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "E lite AI",
                            tint = PureWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "E lite AI Assistant",
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isThinking) "Thinking..." else "Tools Guide & Live Hot Ranges",
                            color = if (isThinking) AmberSoft else EmeraldBright,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshTopRanges,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_refresh_ranges_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Top 3 Ranges",
                            tint = ElectricBlueSoft
                        )
                    }
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear AI Chat",
                            tint = RoseSoft
                        )
                    }
                    IconButton(
                        onClick = { closeSafely(onDismiss) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close AI Chat",
                            tint = SoftGray
                        )
                    }
                }
            }

            HorizontalDivider(color = HairlineSoft)

            // Top 3 Live Hot Ranges Strip (tap any card to select range right away)
            if (topThreeRanges.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A1020))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Top Range for Source 1, Source 2, Source 3",
                            color = AmberSoft,
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        topThreeRanges.forEach { insight ->
                            Surface(
                                onClick = { closeSafely { onUseTopRange(insight) } },
                                shape = RoundedCornerShape(12.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${insight.panelLabel} • ${insight.flagEmoji} ${insight.country} (${insight.dialCode})",
                                        color = PureWhite,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${insight.range} • ${insight.codeDigitLabel}",
                                        color = EmeraldBright,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = HairlineSoft)
            }

            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages.filter { !it.text.contains("App Check token is invalid", ignoreCase = true) }, key = { it.id }) { msg ->
                    AiMessageBubble(msg = msg)
                }
            }

            // Quick Prompt Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf(
                    "E lite সব টুলস বুঝিয়ে দাও",
                    "Top 3 রেঞ্জ ও কোড ডিজিট দেখাও",
                    "২/৪/৬ একাউন্ট একসাথে কিভাবে বানাবো?",
                    "Live Console কিভাবে কাজ করে?"
                ).forEachIndexed { chipIdx, quickPrompt ->
                    val chipGrad = when (chipIdx % 3) {
                        0 -> listOf(GradCyanStart, GradCyanEnd)
                        1 -> listOf(GradMagentaStart, GradMagentaEnd)
                        else -> listOf(GradVioletStart, GradVioletEnd)
                    }
                    Surface(
                        onClick = { if (!isThinking) onSendMessage(quickPrompt) },
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.35f)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .background(Brush.horizontalGradient(chipGrad))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = quickPrompt,
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateCard)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "E lite সম্পর্কে যেকোনো প্রশ্ন করুন...",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp
                        )
                    },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedBorderColor = ElectricBlueBright,
                        unfocusedBorderColor = HairlineBorder,
                        cursorColor = ElectricBlueBright
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )

                val sendActive = inputText.isNotBlank() && !isThinking
                Surface(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isThinking) {
                            inputText = ""
                            onSendMessage(trimmed)
                        }
                    },
                    enabled = sendActive,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                if (sendActive) listOf(GradMagentaStart, GradMagentaEnd)
                                else listOf(SlateElevated, SlateCard)
                            )
                        )
                        .testTag("ai_chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = PureWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send AI Message",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(msg: EliteAiMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isUser) 16.dp else 4.dp,
                bottomEnd = if (msg.isUser) 4.dp else 16.dp
            ),
            color = when {
                msg.isUser -> ElectricBlue.copy(alpha = 0.30f)
                msg.isError -> RoseAlert.copy(alpha = 0.16f)
                msg.isAutoBriefing -> Color(0xFF10242A)
                else -> SlateCard
            },
            border = BorderStroke(
                1.dp,
                when {
                    msg.isUser -> ElectricBlueBright.copy(alpha = 0.65f)
                    msg.isError -> RoseAlert.copy(alpha = 0.65f)
                    msg.isAutoBriefing -> EmeraldSuccess.copy(alpha = 0.65f)
                    else -> HairlineBorder
                }
            ),
            modifier = Modifier.fillMaxWidth(0.90f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            msg.isUser -> "You"
                            msg.isAutoBriefing -> "E lite AI • Startup Hot Ranges"
                            msg.isError -> "E lite AI • Notice"
                            else -> "E lite AI"
                        },
                        color = when {
                            msg.isUser -> ElectricBlueSoft
                            msg.isError -> RoseSoft
                            msg.isAutoBriefing -> EmeraldBright
                            else -> SoftVioletBright
                        },
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (msg.isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(10.dp),
                            color = AmberSoft,
                            strokeWidth = 1.6.dp
                        )
                    }
                }
                Text(
                    text = msg.text.ifBlank { "..." },
                    color = PureWhite,
                    fontFamily = BodyFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}
