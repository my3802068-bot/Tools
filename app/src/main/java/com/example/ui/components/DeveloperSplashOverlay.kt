package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandFontFamily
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
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextSubLavender
import com.example.ui.theme.TextSubPeach
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitlePink
import com.example.ui.theme.TextTitleTeal
import com.example.ui.theme.TextTitleViolet
import kotlinx.coroutines.delay

@Composable
fun DeveloperSplashOverlay(
    onOpenTelegramProfile: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val startTimeMs = remember { System.currentTimeMillis() }
    var secondsLeft by remember { mutableIntStateOf(5) }
    var finishedOnce by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finishedOnce) {
            finishedOnce = true
            currentOnFinished()
        }
    }

    val progress by animateFloatAsState(
        targetValue = ((5 - secondsLeft) / 5f).coerceIn(0.06f, 1f),
        animationSpec = tween(durationMillis = 320),
        label = "splash_progress"
    )

    BackHandler(enabled = true) {
        finishOnce()
    }

    LaunchedEffect(startTimeMs) {
        while (true) {
            val elapsed = System.currentTimeMillis() - startTimeMs
            if (elapsed >= 5000L) {
                secondsLeft = 0
                break
            }
            secondsLeft = ((5000L - elapsed + 999L) / 1000L).toInt().coerceIn(1, 5)
            delay(200L)
        }
        finishOnce()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightBg, ObsidianSurface, MidnightBg)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle radial ambient glow behind the obsidian card
        Box(
            modifier = Modifier
                .size(320.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ElectricBlue.copy(alpha = 0.16f),
                            SoftViolet.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = SlateCard,
            border = BorderStroke(1.dp, HairlineBorder),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Luxury Emblem Halo + Badge
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    ElectricBlue.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "E",
                                color = TextTitleGold,
                                fontFamily = BrandFontFamily,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = AmberSoft,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "E lite",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(
                            colors = listOf(TextBrandCyan, TextTitleViolet, TextTitlePink)
                        ),
                        fontFamily = BrandFontFamily,
                        fontSize = 32.sp,
                        letterSpacing = 0.8.sp
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "MULTI-CLOUD AUTOMATION SUITE",
                    color = TextTitleTeal,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Telegram Handle & Clickable "Developed by Shakib" Card
                Surface(
                    onClick = onOpenTelegramProfile,
                    shape = RoundedCornerShape(18.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("developer_telegram_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(ElectricBlueBright, RoyalIndigo)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Telegram",
                                    tint = PureWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "@shakib_Ahmed_007",
                                color = TextTitleGold,
                                fontFamily = MonoFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Developed by Shakib",
                                color = TextTitleEmerald,
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Profile",
                                tint = TextTitleEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap to open Telegram profile",
                            color = TextSubLavender,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Sleek Gradient Progress Track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SlateElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.06f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Opening in ${secondsLeft}s…",
                        color = TextSubPeach,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )

                    TextButton(
                        onClick = { finishOnce() },
                        modifier = Modifier.testTag("splash_skip_button")
                    ) {
                        Text(
                            text = "Enter Now",
                            color = TextBrandCyan,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
