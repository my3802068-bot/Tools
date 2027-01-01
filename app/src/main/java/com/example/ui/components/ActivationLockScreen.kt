package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.KeyApprovalManager
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DarkInk
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.GradAmberEnd
import com.example.ui.theme.GradAmberStart
import com.example.ui.theme.GradCyanEnd
import com.example.ui.theme.GradCyanStart
import com.example.ui.theme.GradEmeraldEnd
import com.example.ui.theme.GradEmeraldStart
import com.example.ui.theme.GradMagentaEnd
import com.example.ui.theme.GradMagentaStart
import com.example.ui.theme.GradVioletEnd
import com.example.ui.theme.GradVioletStart
import com.example.ui.theme.LightBorder
import com.example.ui.theme.LightCardBg
import com.example.ui.theme.LightScreenBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedInk
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoyalIndigo

@Composable
fun ActivationLockScreen(
    deviceKey: String,
    onCopyDeviceKey: (String) -> Unit,
    onMessageOwnerTelegram: (String) -> Unit,
    onTryPasswordUnlock: (String) -> Boolean,
    onTryApprovalCodeUnlock: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Password Login, 1 = Approval Code
    var passwordInput by remember { mutableStateOf("") }
    var approvalCodeInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedFeedback by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LightScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 430.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Emblem + Header
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                GradVioletStart.copy(alpha = 0.20f),
                                GradCyanStart.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(GradMagentaStart, GradVioletEnd)
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "E",
                            color = AmberSoft,
                            fontFamily = com.example.ui.theme.BrandFontFamily,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Normal
                        )
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = AmberSoft,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "E lite Activation",
                    style = androidx.compose.ui.text.TextStyle(
                        brush = Brush.horizontalGradient(listOf(RoyalIndigo, Color(0xFF9333EA), Color(0xFFEC4899))),
                        fontFamily = com.example.ui.theme.BrandFontFamily,
                        fontSize = 26.sp,
                        letterSpacing = 0.4.sp
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "অ্যাপ চালু করতে পাসওয়ার্ড দিয়ে লগইন করুন অথবা Owner থেকে আপনার ৬-ডিজিট Key Approve করিয়ে নিন",
                    color = Color(0xFF334155),
                    fontFamily = BodyFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            // Card 1: Clean White / Light Elevated 6-Digit Device API Key Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LightCardBg,
                border = BorderStroke(1.2.dp, LightBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = RoyalIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "YOUR 6-DIGIT API KEY",
                            color = RoyalIndigo,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }

                    // Key Display Box + Gradient Copy Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightScreenBg,
                        border = BorderStroke(1.2.dp, LightBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = deviceKey.chunked(3).joinToString("  "),
                                color = DarkInk,
                                fontFamily = MonoFontFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 3.sp,
                                modifier = Modifier.testTag("activation_device_key_text")
                            )

                            Surface(
                                onClick = {
                                    copiedFeedback = true
                                    onCopyDeviceKey(deviceKey)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .testTag("copy_device_key_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = if (copiedFeedback) {
                                                    listOf(GradEmeraldStart, GradEmeraldEnd)
                                                } else {
                                                    listOf(GradMagentaStart, GradMagentaEnd)
                                                }
                                            )
                                        )
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedFeedback) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                                        contentDescription = "Copy API Key",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (copiedFeedback) "Copied" else "Copy",
                                        color = PureWhite,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Key approve করার জন্য Owner কে msg দিন",
                        color = Color(0xFFB45309),
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )

                    // Gradient Telegram Owner Button
                    Surface(
                        onClick = { onMessageOwnerTelegram(deviceKey) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("telegram_owner_approve_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(GradCyanStart, GradCyanEnd)
                                    )
                                )
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Telegram Owner",
                                tint = PureWhite,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Owner Telegram (@shakib_Ahmed_007)",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Card 2: Login Mode (Password OR Approval Code) on Crisp White Surface
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LightCardBg,
                border = BorderStroke(1.2.dp, LightBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Colorful Gradient Tab Switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "Password Login",
                            1 to "Approval Code"
                        ).forEach { (idx, label) ->
                            val isSelected = selectedTab == idx
                            val tabGradient = when {
                                isSelected && idx == 0 -> listOf(GradVioletStart, GradVioletEnd)
                                isSelected && idx == 1 -> listOf(GradAmberStart, GradAmberEnd)
                                else -> listOf(Color.White, Color(0xFFF1F5F9))
                            }
                            Surface(
                                onClick = {
                                    selectedTab = idx
                                    errorMsg = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                border = if (isSelected) null else BorderStroke(1.dp, LightBorder),
                                shadowElevation = if (isSelected) 3.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("lock_tab_$idx")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.horizontalGradient(tabGradient)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) PureWhite else MutedInk,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                errorMsg = null
                            },
                            label = { Text("Enter Access Password", fontFamily = BodyFontFamily) },
                            placeholder = { Text("Password দিন...", fontFamily = BodyFontFamily) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = RoyalIndigo
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = MutedInk
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = DarkInk,
                                unfocusedTextColor = DarkInk,
                                focusedContainerColor = LightScreenBg,
                                unfocusedContainerColor = LightScreenBg,
                                focusedBorderColor = ElectricBlueBright,
                                unfocusedBorderColor = LightBorder,
                                focusedLabelColor = ElectricBlue,
                                unfocusedLabelColor = MutedInk,
                                cursorColor = ElectricBlueBright
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_password_input")
                        )

                        Surface(
                            onClick = {
                                val ok = onTryPasswordUnlock(passwordInput)
                                if (!ok) {
                                    errorMsg = "ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিন অথবা Owner থেকে Key Approve করিয়ে নিন।"
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("lock_password_submit_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(GradEmeraldStart, GradEmeraldEnd)
                                        )
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Password Login & Enter App",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = approvalCodeInput,
                            onValueChange = { raw ->
                                approvalCodeInput = KeyApprovalManager.normalizeSixDigits(raw)
                                errorMsg = null
                            },
                            label = { Text("Owner 6-Digit Approval Code", fontFamily = BodyFontFamily) },
                            placeholder = { Text("e.g. 482915", fontFamily = MonoFontFamily) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = AmberGold
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = DarkInk,
                                unfocusedTextColor = DarkInk,
                                focusedContainerColor = LightScreenBg,
                                unfocusedContainerColor = LightScreenBg,
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = LightBorder,
                                focusedLabelColor = Color(0xFFB45309),
                                unfocusedLabelColor = MutedInk,
                                cursorColor = AmberGold
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_approval_code_input")
                        )

                        val canVerify = approvalCodeInput.length == 6
                        Surface(
                            onClick = {
                                val ok = onTryApprovalCodeUnlock(approvalCodeInput)
                                if (!ok) {
                                    errorMsg = "ভুল Approval Code! Owner-কে আপনার Key ($deviceKey) পাঠিয়ে সঠিক Code নিন।"
                                }
                            },
                            enabled = canVerify,
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = if (canVerify) 4.dp else 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("lock_approval_submit_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = if (canVerify) {
                                                listOf(GradVioletStart, GradVioletEnd)
                                            } else {
                                                listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8))
                                            }
                                        )
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Verify Approved Key",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = errorMsg != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFB91C1C),
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
