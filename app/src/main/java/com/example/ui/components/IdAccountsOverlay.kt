package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryFlagHelper
import com.example.data.CreatedAccountRecord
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
import com.example.ui.theme.SoftVioletBright
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitleViolet
import kotlinx.coroutines.delay

@Composable
fun IdAccountsOverlay(
    createdAccounts: List<CreatedAccountRecord>,
    watchedNumbers: Set<String>,
    onBackToHome: () -> Unit,
    onClearAllIds: () -> Unit,
    onOpenBlankLogin: () -> Unit,
    onLoginAccount: (CreatedAccountRecord) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Header Top Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                        .height(58.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    IconButton(
                        onClick = onBackToHome,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("id_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Created IDs (${createdAccounts.size})",
                            style = TextStyle(
                                brush = Brush.horizontalGradient(listOf(TextTitleEmerald, TextBrandCyan)),
                                fontFamily = BrandFontFamily,
                                fontSize = 16.sp,
                                letterSpacing = 0.2.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "This device only • Live OTP until expired",
                            color = TextTitleGold,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = onOpenBlankLogin,
                        shape = RoundedCornerShape(11.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.7f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("id_open_fb_login_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF059669))))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = "FB Login",
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "FB Login",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onClearAllIds,
                        shape = RoundedCornerShape(11.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, RoseSoft.copy(alpha = 0.7f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("id_clear_data_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFDC2626))))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear Data",
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Clear Data",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ElectricBlue, EmeraldSuccess, AmberGold)
                            )
                        )
                )
            }
        }

        if (createdAccounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(ElectricBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = ElectricBlueSoft,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "No Created IDs Yet",
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Accounts appear here strictly after full creation completes on this device. Numbers created on other devices are never shown here.",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = createdAccounts,
                    key = { idx, item -> "${item.id}_${item.noPlusNumber}_$idx" }
                ) { idx, rec ->
                    IdAccountCard(
                        index = idx + 1,
                        rec = rec,
                        nowSec = nowSec,
                        isWatched = watchedNumbers.contains(rec.noPlusNumber.filter { it.isDigit() }),
                        onLoginAccount = { onLoginAccount(rec) },
                        onCopyText = onCopyText
                    )
                }
            }
        }
    }
}

@Composable
private fun IdAccountCard(
    index: Int,
    rec: CreatedAccountRecord,
    nowSec: Long,
    isWatched: Boolean,
    onLoginAccount: () -> Unit,
    onCopyText: (label: String, value: String) -> Unit
) {
    val hasExpiry = rec.expiresAtSec > 0L
    val remainingSec = if (hasExpiry) (rec.expiresAtSec - nowSec).coerceAtLeast(0L) else 0L
    val isExpired = rec.isExpired || (hasExpiry && nowSec > rec.expiresAtSec)
    val hasOtp = rec.otp.isNotBlank()

    val hint = rec.dialCode.ifBlank { rec.number }
    val countryName = CountryFlagHelper.countryNameFor(rec.country, hint)
    val isoCode = CountryFlagHelper.isoCodeFor(countryName, hint)
    val flag = rec.flagEmoji.ifBlank { CountryFlagHelper.flagFor(countryName, hint) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            1.2.dp,
            when {
                hasOtp -> EmeraldSuccess.copy(alpha = 0.75f)
                isExpired -> RoseAlert.copy(alpha = 0.55f)
                else -> ElectricBlue.copy(alpha = 0.55f)
            }
        ),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("id_account_card_${rec.noPlusNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SlateCard, ObsidianSurface)
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Top Row: Flag + Country (ISO) + Slot + Active/Expired Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = flag, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$countryName ($isoCode)",
                        color = ElectricBlueSoft,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SlateElevated,
                        border = BorderStroke(0.8.dp, HairlineBorder)
                    ) {
                        Text(
                            text = "#$index",
                            color = SoftVioletBright,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isExpired) RoseAlert.copy(alpha = 0.16f) else EmeraldSuccess.copy(alpha = 0.16f),
                    border = BorderStroke(
                        0.8.dp,
                        if (isExpired) RoseAlert.copy(alpha = 0.6f) else EmeraldSuccess.copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isExpired) Icons.Default.Schedule else Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (isExpired) RoseSoft else EmeraldBright,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                isExpired -> "Expired"
                                hasExpiry -> "Active ${formatRemainingTime(remainingSec)}"
                                else -> "Active"
                            },
                            color = if (isExpired) RoseSoft else EmeraldBright,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Middle Row: Name + Number on Left | Live OTP Box beside the account on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = rec.name.ifBlank { "Facebook Account" },
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("id_name_${rec.noPlusNumber}")
                    )
                    Text(
                        text = rec.number,
                        color = AmberSoft,
                        fontFamily = MonoFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("id_number_${rec.noPlusNumber}")
                    )
                    if (rec.dob.isNotBlank()) {
                        Text(
                            text = "DOB: ${rec.dob}",
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live OTP Badge beside the account number
                Surface(
                    onClick = {
                        if (hasOtp) onCopyText("OTP", rec.otp)
                    },
                    enabled = hasOtp,
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        hasOtp -> Color(0xFF0E3A2B)
                        isExpired -> RoseAlert.copy(alpha = 0.14f)
                        else -> Color(0xFF152238)
                    },
                    border = BorderStroke(
                        1.2.dp,
                        when {
                            hasOtp -> EmeraldBright
                            isExpired -> RoseAlert.copy(alpha = 0.45f)
                            else -> ElectricBlue.copy(alpha = 0.55f)
                        }
                    ),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("id_otp_${rec.noPlusNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            hasOtp -> {
                                Icon(
                                    imageVector = Icons.Default.Sms,
                                    contentDescription = "OTP Received",
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "OTP",
                                        color = EmeraldBright.copy(alpha = 0.85f),
                                        fontFamily = BodyFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = rec.otp,
                                        color = EmeraldBright,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            isExpired -> {
                                Text(
                                    text = "OTP Expired",
                                    color = RoseSoft,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            else -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "OTP",
                                        color = ElectricBlueSoft.copy(alpha = 0.8f),
                                        fontFamily = BodyFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isWatched) "Live..." else "Waiting...",
                                        color = ElectricBlueSoft,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Row: Num Copy, Pass Copy, Login (opens FB Login with UID Copy & Cookies Copy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelegramStyleButton(
                    text = "Num Copy",
                    onClick = { onCopyText("Number", rec.number) },
                    emojiOrIcon = "📱",
                    gradientColors = listOf(ElectricBlue, RoyalIndigo),
                    borderColor = ElectricBlueSoft.copy(alpha = 0.55f),
                    cornerRadius = 11.dp,
                    height = 40.dp,
                    textSize = 11.5.sp,
                    horizontalPadding = 7.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("id_copy_num_${rec.noPlusNumber}")
                )

                TelegramStyleButton(
                    text = "Pass Copy",
                    onClick = { onCopyText("Password", rec.password) },
                    emojiOrIcon = "🔑",
                    gradientColors = listOf(Color(0xFFD97706), AmberGold),
                    borderColor = AmberSoft.copy(alpha = 0.55f),
                    cornerRadius = 11.dp,
                    height = 40.dp,
                    textSize = 11.5.sp,
                    horizontalPadding = 7.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("id_copy_pass_${rec.noPlusNumber}")
                )

                TelegramStyleButton(
                    text = "Login",
                    onClick = onLoginAccount,
                    emojiOrIcon = "🚀",
                    gradientColors = listOf(Color(0xFF059669), EmeraldSuccess),
                    borderColor = EmeraldBright.copy(alpha = 0.6f),
                    cornerRadius = 11.dp,
                    height = 40.dp,
                    textSize = 11.5.sp,
                    horizontalPadding = 7.dp,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("id_login_${rec.noPlusNumber}")
                )
            }
        }
    }
}

private fun formatRemainingTime(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return "%02d:%02d".format(mins, secs)
}
