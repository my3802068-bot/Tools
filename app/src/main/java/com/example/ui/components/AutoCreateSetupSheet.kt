package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.data.VirtualIdentity
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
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
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright
import com.example.ui.theme.TextBrandCyan
import com.example.ui.theme.TextSubLavender
import com.example.ui.theme.TextSubMint
import com.example.ui.theme.TextSubPeach
import com.example.ui.theme.TextSubSky
import com.example.ui.theme.TextTitleCoral
import com.example.ui.theme.TextTitleEmerald
import com.example.ui.theme.TextTitleGold
import com.example.ui.theme.TextTitlePink
import com.example.ui.theme.TextTitleTeal
import com.example.ui.theme.TextTitleViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-window Setup Sheet overlay (replaces separate ModalBottomSheet Dialog window)
 * so typing/saving a custom password and closing Setup never detaches an active IME window,
 * crashes, or leaks a back press to MainActivity.moveTaskToBack(true).
 */
@Composable
fun AutoCreateSetupSheet(
    customPassword: String,
    autoVirtualNameEnabled: Boolean,
    freshCheckEnabled: Boolean,
    virtualIdentity: VirtualIdentity,
    selectedRange: FacebookRangeItem?,
    onSavePassword: (String) -> Unit,
    onToggleAutoVirtualName: (Boolean) -> Unit,
    onToggleFreshCheck: (Boolean) -> Unit,
    onRegenerateVirtualName: () -> Unit,
    onUpdateManualName: (firstName: String, lastName: String) -> Unit,
    onOpenRangePicker: () -> Unit,
    onStartAutoCreate: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    // Keep draft decoupled from StateFlow updates so saving/randomizing never jerks focus mid-edit.
    var passwordDraft by remember { mutableStateOf(customPassword) }
    var passwordSavedFlash by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var firstNameDraft by remember(virtualIdentity.firstName) { mutableStateOf(virtualIdentity.firstName) }
    var lastNameDraft by remember(virtualIdentity.lastName) { mutableStateOf(virtualIdentity.lastName) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(passwordSavedFlash) {
        if (passwordSavedFlash) {
            delay(2000L)
            passwordSavedFlash = false
        }
    }

    fun clearInputFocus() {
        runCatching { focusManager.clearFocus(force = true) }
        runCatching { keyboardController?.hide() }
    }

    // Clear focus and hide IME first, then unmount on the next beat to avoid IME detach crashes.
    fun closeSafely(afterClose: () -> Unit = onDismiss) {
        if (isClosing) return
        isClosing = true
        clearInputFocus()
        scope.launch {
            delay(100L)
            isClosing = false
            afterClose()
        }
    }

    // Intercept system back button / swipe-back gesture directly inside the Activity window.
    BackHandler(enabled = true) {
        closeSafely(onDismiss)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(28f)
    ) {
        // Dimmed backdrop scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    closeSafely(onDismiss)
                }
        )

        // Bottom Sheet Card anchored directly inside the main Activity window
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = MidnightBg,
            contentColor = PureWhite,
            border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.35f)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 24.dp)
                .heightIn(max = 700.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* Consume taps on card so scrim doesn't close unintentionally */ }
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Drag handle bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(ElectricBlueSoft.copy(alpha = 0.45f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Header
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
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(ElectricBlueBright, RoyalIndigo, SoftViolet)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = "Auto Create Setup",
                                        tint = AmberSoft,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Auto Create Setup",
                                        style = TextStyle(
                                            brush = Brush.horizontalGradient(
                                                listOf(TextBrandCyan, TextTitleViolet, TextTitlePink)
                                            ),
                                            fontFamily = BrandFontFamily,
                                            fontSize = 19.sp,
                                            letterSpacing = 0.3.sp
                                        )
                                    )
                                    Text(
                                        text = "Configure Password, Virtual Identity & Country Range",
                                        color = TextSubSky,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            IconButton(
                                onClick = { closeSafely(onDismiss) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("setup_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Setup",
                                    tint = TextTitleCoral,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // 1. Custom Password Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(AmberGold.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Key,
                                                contentDescription = null,
                                                tint = AmberSoft,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(9.dp))
                                        Text(
                                            text = "Custom Account Password",
                                            color = TextTitleGold,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (passwordSavedFlash || passwordDraft.trim().length >= 6) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldSuccess.copy(alpha = 0.18f),
                                            border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = EmeraldBright,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (passwordSavedFlash) "Saved!" else "Ready",
                                                    color = TextTitleEmerald,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = passwordDraft,
                                    onValueChange = { passwordDraft = it },
                                    textStyle = TextStyle(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextTitleGold
                                    ),
                                    placeholder = {
                                        Text(
                                            "Enter custom password (min 6 chars)",
                                            color = TextSubPeach.copy(alpha = 0.7f),
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.5.sp
                                        )
                                    },
                                    singleLine = true,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            val clean = passwordDraft.trim()
                                            if (clean.length >= 6) {
                                                passwordDraft = clean
                                                runCatching { onSavePassword(clean) }
                                                passwordSavedFlash = true
                                            }
                                            clearInputFocus()
                                        }
                                    ),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showPassword = !showPassword },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                                tint = TextBrandCyan
                                            )
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AmberSoft,
                                        unfocusedBorderColor = HairlineBorder,
                                        focusedTextColor = TextTitleGold,
                                        unfocusedTextColor = TextTitleGold,
                                        cursorColor = AmberSoft,
                                        focusedContainerColor = SlateCard,
                                        unfocusedContainerColor = SlateCard
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_password_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#!"
                                            val generated = buildString {
                                                append("El")
                                                repeat(7) { append(chars[(chars.indices).random()]) }
                                            }
                                            passwordDraft = generated
                                            onSavePassword(generated)
                                            passwordSavedFlash = true
                                            clearInputFocus()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.7f)),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("random_password_button")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFFEC4899), Color(0xFF9333EA))
                                                    )
                                                )
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Casino,
                                                contentDescription = null,
                                                tint = AmberSoft,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Random",
                                                color = TextTitleGold,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    val canSavePass = passwordDraft.trim().length >= 6
                                    Surface(
                                        onClick = {
                                            val clean = passwordDraft.trim()
                                            passwordDraft = clean
                                            onSavePassword(clean)
                                            passwordSavedFlash = true
                                            clearInputFocus()
                                        },
                                        enabled = canSavePass,
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (canSavePass) ElectricBlueSoft.copy(alpha = 0.75f) else HairlineBorder
                                        ),
                                        shadowElevation = if (canSavePass) 3.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("save_custom_password_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        if (canSavePass) listOf(Color(0xFF06B6D4), ElectricBlue)
                                                        else listOf(SlateElevated, SlateCard)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (passwordSavedFlash) "Saved ✓" else "Save Pass",
                                                color = if (canSavePass) PureWhite else SoftGray,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Auto Virtual Name Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(SoftViolet.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = TextTitleViolet,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(9.dp))
                                        Column {
                                            Text(
                                                text = "Auto Virtual Name",
                                                color = TextTitleViolet,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (autoVirtualNameEnabled) "Auto-generates fresh identity every account" else "Using manual virtual name below",
                                                color = TextSubLavender,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = autoVirtualNameEnabled,
                                        onCheckedChange = onToggleAutoVirtualName,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = PureWhite,
                                            checkedTrackColor = SoftViolet,
                                            uncheckedThumbColor = SoftGray,
                                            uncheckedTrackColor = SlateElevated
                                        ),
                                        modifier = Modifier.testTag("auto_virtual_name_switch")
                                    )
                                }

                                if (autoVirtualNameEnabled) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SlateCard,
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = virtualIdentity.fullName,
                                                    color = TextTitlePink,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${virtualIdentity.gender} • DOB: ${virtualIdentity.birthDay}/${virtualIdentity.birthMonth}/${virtualIdentity.birthYear}",
                                                    color = TextBrandCyan,
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            IconButton(
                                                onClick = onRegenerateVirtualName,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("regenerate_virtual_name_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Casino,
                                                    contentDescription = "New Virtual Name",
                                                    tint = AmberSoft,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = firstNameDraft,
                                            onValueChange = {
                                                firstNameDraft = it
                                                onUpdateManualName(it, lastNameDraft)
                                            },
                                            textStyle = TextStyle(
                                                fontFamily = BodyFontFamily,
                                                fontSize = 13.5.sp,
                                                color = TextTitlePink
                                            ),
                                            label = {
                                                Text(
                                                    "First Name",
                                                    color = TextSubLavender,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 11.sp
                                                )
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = SoftVioletBright,
                                                unfocusedBorderColor = HairlineBorder,
                                                focusedTextColor = TextTitlePink,
                                                unfocusedTextColor = TextTitlePink,
                                                focusedContainerColor = SlateCard,
                                                unfocusedContainerColor = SlateCard
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = lastNameDraft,
                                            onValueChange = {
                                                lastNameDraft = it
                                                onUpdateManualName(firstNameDraft, it)
                                            },
                                            textStyle = TextStyle(
                                                fontFamily = BodyFontFamily,
                                                fontSize = 13.5.sp,
                                                color = TextBrandCyan
                                            ),
                                            label = {
                                                Text(
                                                    "Last Name",
                                                    color = TextSubSky,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 11.sp
                                                )
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ElectricBlueBright,
                                                unfocusedBorderColor = HairlineBorder,
                                                focusedTextColor = TextBrandCyan,
                                                unfocusedTextColor = TextBrandCyan,
                                                focusedContainerColor = SlateCard,
                                                unfocusedContainerColor = SlateCard
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Fresh Number Check Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (freshCheckEnabled) EmeraldSuccess.copy(alpha = 0.5f) else HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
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
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (freshCheckEnabled) EmeraldSuccess.copy(alpha = 0.18f) else SlateElevated
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Fresh Number Check",
                                            tint = if (freshCheckEnabled) EmeraldBright else SoftGray,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Fresh Number Check",
                                            color = if (freshCheckEnabled) TextTitleEmerald else TextSubSky,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (freshCheckEnabled) {
                                                "Verifies number has NO existing FB ID before creating"
                                            } else {
                                                "Off — creates directly without pre-checking number"
                                            },
                                            color = if (freshCheckEnabled) TextSubMint else SoftGray,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Switch(
                                    checked = freshCheckEnabled,
                                    onCheckedChange = onToggleFreshCheck,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureWhite,
                                        checkedTrackColor = EmeraldSuccess,
                                        uncheckedThumbColor = SoftGray,
                                        uncheckedTrackColor = SlateElevated
                                    ),
                                    modifier = Modifier.testTag("setup_fresh_check_switch")
                                )
                            }
                        }

                        // 4. Country Range Selection Preview (Required before Start)
                        val resolvedTitle = selectedRange?.let { item ->
                            val seed = item.dial.ifBlank { item.prefix }
                            val country = CountryFlagHelper.countryNameFor(item.country, seed)
                            val dial = CountryFlagHelper.dialCodeFor(country, seed)
                            val iso = CountryFlagHelper.isoCodeFor(country, dial.ifBlank { seed })
                            val flag = CountryFlagHelper.flagFor(country, dial.ifBlank { seed })
                            if (dial.isNotBlank()) "$flag $country ($iso) ($dial)" else "$flag $country ($iso)"
                        } ?: "No Country Range Selected"

                        Surface(
                            onClick = { closeSafely(onOpenRangePicker) },
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selectedRange == null) AmberGold.copy(alpha = 0.65f) else TextTitleTeal.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_pick_range_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                (if (selectedRange == null) AmberGold else ElectricBlueBright).copy(alpha = 0.16f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Public,
                                            contentDescription = null,
                                            tint = if (selectedRange == null) AmberSoft else TextTitleTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = resolvedTitle,
                                            color = if (selectedRange == null) TextSubPeach else TextTitleTeal,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = selectedRange?.range ?: "Required • Tap to select country range",
                                            color = if (selectedRange == null) AmberSoft else TextTitleEmerald,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = if (selectedRange == null) "Select" else "Change",
                                        color = PureWhite,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .background(
                                                Brush.horizontalGradient(
                                                    if (selectedRange == null) listOf(AmberGold, Color(0xFFEA580C))
                                                    else listOf(ElectricBlue, RoyalIndigo)
                                                )
                                            )
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Bottom CTA: Save configuration & close safely without exiting app
                        Surface(
                            onClick = {
                                val cleanPass = passwordDraft.trim()
                                if (cleanPass.isNotBlank()) {
                                    onSavePassword(cleanPass)
                                }
                                if (!autoVirtualNameEnabled) {
                                    onUpdateManualName(firstNameDraft, lastNameDraft)
                                }
                                if (selectedRange == null) {
                                    closeSafely(onOpenRangePicker)
                                } else {
                                    closeSafely(onStartAutoCreate)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.6f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("setup_start_auto_create_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = if (selectedRange == null) {
                                                listOf(AmberGold, Color(0xFFEA580C))
                                            } else {
                                                listOf(EmeraldSuccess, Color(0xFF059669), ElectricBlue)
                                            }
                                        )
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selectedRange == null) Icons.Default.Public else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = AmberSoft,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (selectedRange == null) {
                                        "Select Country Range"
                                    } else {
                                        "Save & Ready (Tap Start)"
                                    },
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp
                                )
                            }
                        }
                    }
                }
        }
    }
}
