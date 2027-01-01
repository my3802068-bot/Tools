package com.example.ui.components

import android.os.Build
import android.view.View
import android.view.WindowManager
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.data.VirtualIdentity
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
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.MintNeon
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OrchidPink
import com.example.ui.theme.PeachWarm
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SkyIce
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SoftVioletBright
import kotlinx.coroutines.delay

private enum class PendingSetupAction {
    Dismiss,
    OpenRangePicker,
    SaveAndReady
}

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
    var passwordDraft by remember(customPassword) { mutableStateOf(customPassword) }
    var showPassword by remember { mutableStateOf(false) }
    var firstNameDraft by remember(virtualIdentity) { mutableStateOf(virtualIdentity.firstName) }
    var lastNameDraft by remember(virtualIdentity) { mutableStateOf(virtualIdentity.lastName) }
    var pendingAction by remember { mutableStateOf<PendingSetupAction?>(null) }
    val maskTransformation = remember { BulletMaskVisualTransformation() }

    Dialog(
        onDismissRequest = {
            if (pendingAction == null) {
                pendingAction = PendingSetupAction.Dismiss
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val dialogView = LocalView.current
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current

        SideEffect {
            runCatching {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                @Suppress("DEPRECATION")
                window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                val targetView = window?.decorView ?: dialogView
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    targetView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    targetView.importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    targetView.isAutoHandwritingEnabled = false
                }
            }
        }

        // Wait for IME InputConnection teardown before removing TextFields / closing Setup dialog
        LaunchedEffect(pendingAction) {
            val action = pendingAction ?: return@LaunchedEffect
            runCatching { focusManager.clearFocus(force = true) }
            runCatching { keyboardController?.hide() }
            withFrameNanos { }
            delay(50L)
            pendingAction = null
            when (action) {
                PendingSetupAction.Dismiss -> onDismiss()
                PendingSetupAction.OpenRangePicker -> onOpenRangePicker()
                PendingSetupAction.SaveAndReady -> onStartAutoCreate()
            }
        }

        val triggerSafeAction: (PendingSetupAction) -> Unit = { action ->
            if (pendingAction == null) {
                runCatching { focusManager.clearFocus(force = true) }
                runCatching { keyboardController?.hide() }
                pendingAction = action
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { triggerSafeAction(PendingSetupAction.Dismiss) }
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Auto Create Setup",
                                    tint = AmberSoft,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Auto Create Setup",
                                    color = CyanGlow,
                                    fontFamily = BrandAccentFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Configure Password, Virtual Identity & Country Range",
                                    color = LavenderMist,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        IconButton(
                            onClick = { triggerSafeAction(PendingSetupAction.Dismiss) },
                            enabled = pendingAction == null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("setup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Setup",
                                tint = SoftGray
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineSoft)

                    // Regular scrollable Column (never LazyColumn) so TextFields stay attached safely during IME hide
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Custom Password Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateCard.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, HairlineBorder),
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
                                            color = GoldSpark,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (passwordDraft.trim().length >= 6) {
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
                                                    text = "Ready",
                                                    color = EmeraldBright,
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
                                    enabled = pendingAction == null,
                                    placeholder = {
                                        Text(
                                            "Enter custom password (min 6 chars)",
                                            color = MutedSlate,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 13.sp
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        autoCorrectEnabled = false,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (passwordDraft.trim().length >= 6) {
                                                onSavePassword(passwordDraft)
                                            }
                                            runCatching { focusManager.clearFocus(force = true) }
                                            runCatching { keyboardController?.hide() }
                                        }
                                    ),
                                    visualTransformation = if (showPassword) VisualTransformation.None else maskTransformation,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showPassword = !showPassword },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                                tint = ElectricBlueSoft
                                            )
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ElectricBlueBright,
                                        unfocusedBorderColor = HairlineBorder,
                                        focusedTextColor = PureWhite,
                                        unfocusedTextColor = PureWhite,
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
                                            runCatching { focusManager.clearFocus(force = true) }
                                            runCatching { keyboardController?.hide() }
                                        },
                                        enabled = pendingAction == null,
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
                                                tint = PureWhite,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Random",
                                                color = PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    val canSavePass = passwordDraft.trim().length >= 6 && pendingAction == null
                                    Surface(
                                        onClick = {
                                            onSavePassword(passwordDraft)
                                            runCatching { focusManager.clearFocus(force = true) }
                                            runCatching { keyboardController?.hide() }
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
                                                text = "Save Pass",
                                                color = if (canSavePass) PureWhite else SoftGray,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.5.sp,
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
                            color = SlateCard.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, HairlineBorder),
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
                                                .background(ElectricBlue.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = ElectricBlueSoft,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(9.dp))
                                        Column {
                                            Text(
                                                text = "Auto Virtual Name",
                                                color = SkyIce,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (autoVirtualNameEnabled) {
                                                    "Auto-generates fresh identity every account"
                                                } else {
                                                    "Using manual virtual name below"
                                                },
                                                color = LavenderMist,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = autoVirtualNameEnabled,
                                        onCheckedChange = { enabled ->
                                            runCatching { focusManager.clearFocus(force = true) }
                                            runCatching { keyboardController?.hide() }
                                            onToggleAutoVirtualName(enabled)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = PureWhite,
                                            checkedTrackColor = ElectricBlue,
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
                                                    color = OrchidPink,
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${virtualIdentity.gender} • DOB: ${virtualIdentity.birthDay}/${virtualIdentity.birthMonth}/${virtualIdentity.birthYear}",
                                                    color = AquaBright,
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
                                                    tint = AmberSoft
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
                                            enabled = pendingAction == null,
                                            label = { Text("First Name", fontFamily = BodyFontFamily, fontSize = 11.sp) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Ascii,
                                                autoCorrectEnabled = false,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = {
                                                    runCatching { focusManager.clearFocus(force = true) }
                                                    runCatching { keyboardController?.hide() }
                                                }
                                            ),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ElectricBlueBright,
                                                unfocusedBorderColor = HairlineBorder,
                                                focusedTextColor = PureWhite,
                                                unfocusedTextColor = PureWhite,
                                                focusedContainerColor = SlateCard,
                                                unfocusedContainerColor = SlateCard
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("manual_first_name_input")
                                        )
                                        OutlinedTextField(
                                            value = lastNameDraft,
                                            onValueChange = {
                                                lastNameDraft = it
                                                onUpdateManualName(firstNameDraft, it)
                                            },
                                            enabled = pendingAction == null,
                                            label = { Text("Last Name", fontFamily = BodyFontFamily, fontSize = 11.sp) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Ascii,
                                                autoCorrectEnabled = false,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = {
                                                    runCatching { focusManager.clearFocus(force = true) }
                                                    runCatching { keyboardController?.hide() }
                                                }
                                            ),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ElectricBlueBright,
                                                unfocusedBorderColor = HairlineBorder,
                                                focusedTextColor = PureWhite,
                                                unfocusedTextColor = PureWhite,
                                                focusedContainerColor = SlateCard,
                                                unfocusedContainerColor = SlateCard
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("manual_last_name_input")
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Fresh Number Check Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateCard.copy(alpha = 0.6f),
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
                                            color = MintNeon,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (freshCheckEnabled) {
                                                "Verifies number has NO existing FB ID before creating"
                                            } else {
                                                "Off — creates directly without pre-checking number"
                                            },
                                            color = if (freshCheckEnabled) AquaBright else PeachWarm,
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
                            onClick = {
                                if (passwordDraft.trim().length >= 6) {
                                    onSavePassword(passwordDraft)
                                }
                                if (!autoVirtualNameEnabled) {
                                    onUpdateManualName(firstNameDraft, lastNameDraft)
                                }
                                triggerSafeAction(PendingSetupAction.OpenRangePicker)
                            },
                            enabled = pendingAction == null,
                            shape = RoundedCornerShape(16.dp),
                            color = SlateCard.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (selectedRange == null) AmberGold.copy(alpha = 0.65f) else ElectricBlueBright.copy(alpha = 0.55f)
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
                                            tint = if (selectedRange == null) AmberSoft else ElectricBlueSoft,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = resolvedTitle,
                                            color = if (selectedRange == null) PeachWarm else CyanGlow,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = selectedRange?.range ?: "Required • Tap to select country range",
                                            color = if (selectedRange == null) GoldSpark else MintNeon,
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
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.5.sp,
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
                    }

                    // Sticky Bottom CTA: Save configuration safely after IME teardown
                    Surface(
                        onClick = {
                            if (pendingAction == null) {
                                onSavePassword(passwordDraft)
                                if (!autoVirtualNameEnabled) {
                                    onUpdateManualName(firstNameDraft, lastNameDraft)
                                }
                                triggerSafeAction(
                                    if (selectedRange == null) {
                                        PendingSetupAction.OpenRangePicker
                                    } else {
                                        PendingSetupAction.SaveAndReady
                                    }
                                )
                            }
                        },
                        enabled = pendingAction == null,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            PureWhite.copy(alpha = 0.6f)
                        ),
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
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (pendingAction != null) {
                                    "Saving Setup..."
                                } else if (selectedRange == null) {
                                    "Select Country Range"
                                } else {
                                    "Save & Ready (Tap Start)"
                                },
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
