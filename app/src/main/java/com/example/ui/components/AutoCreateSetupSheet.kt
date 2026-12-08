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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.data.VirtualIdentity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCreateSetupSheet(
    customPassword: String,
    autoVirtualNameEnabled: Boolean,
    freshCheckEnabled: Boolean,
    autoForgetEnabled: Boolean = true,
    virtualIdentity: VirtualIdentity,
    selectedRange: FacebookRangeItem?,
    onSavePassword: (String) -> Unit,
    onToggleAutoVirtualName: (Boolean) -> Unit,
    onToggleFreshCheck: (Boolean) -> Unit,
    onToggleAutoForget: (Boolean) -> Unit = {},
    onRegenerateVirtualName: () -> Unit,
    onUpdateManualName: (firstName: String, lastName: String) -> Unit,
    onOpenRangePicker: () -> Unit,
    onStartAutoCreate: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var passwordDraft by remember(customPassword) { mutableStateOf(customPassword) }
    var showPassword by remember { mutableStateOf(false) }
    var firstNameDraft by remember(virtualIdentity) { mutableStateOf(virtualIdentity.firstName) }
    var lastNameDraft by remember(virtualIdentity) { mutableStateOf(virtualIdentity.lastName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightBg,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Configure Password, Virtual Identity & Country Range",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp
                    )
                }
            }

            // 1. Custom Password Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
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
                                color = PureWhite,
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
                        placeholder = {
                            Text(
                                "Enter custom password (min 6 chars)",
                                color = MutedSlate,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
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
                        OutlinedButton(
                            onClick = {
                                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#!"
                                val generated = buildString {
                                    append("El")
                                    repeat(7) { append(chars[(chars.indices).random()]) }
                                }
                                passwordDraft = generated
                                onSavePassword(generated)
                            },
                            border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("random_password_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = null,
                                tint = SoftVioletBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Random",
                                color = SoftVioletBright,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { onSavePassword(passwordDraft) },
                            enabled = passwordDraft.trim().length >= 6,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                disabledContainerColor = SlateElevated
                            ),
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("save_custom_password_button")
                        ) {
                            Text(
                                text = "Save Pass",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Auto Virtual Name Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                                    color = PureWhite,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (autoVirtualNameEnabled) "Auto-generates fresh identity every account" else "Using manual virtual name below",
                                    color = SoftGray,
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
                                        color = PureWhite,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${virtualIdentity.gender} • DOB: ${virtualIdentity.birthDay}/${virtualIdentity.birthMonth}/${virtualIdentity.birthYear}",
                                        color = ElectricBlueSoft,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                IconButton(
                                    onClick = onRegenerateVirtualName,
                                    modifier = Modifier
                                        .size(44.dp)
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
                                label = { Text("First Name", fontFamily = BodyFontFamily, fontSize = 11.sp) },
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
                            OutlinedTextField(
                                value = lastNameDraft,
                                onValueChange = {
                                    lastNameDraft = it
                                    onUpdateManualName(firstNameDraft, it)
                                },
                                label = { Text("Last Name", fontFamily = BodyFontFamily, fontSize = 11.sp) },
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                                color = PureWhite,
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
                                color = if (freshCheckEnabled) EmeraldBright else SoftGray,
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

            // 3b. Auto Forget After Create (SMS Only)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(
                    1.dp,
                    if (autoForgetEnabled) AmberGold.copy(alpha = 0.6f) else HairlineBorder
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (autoForgetEnabled) AmberGold.copy(alpha = 0.18f) else SlateElevated
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Auto Forget After Create",
                                tint = if (autoForgetEnabled) AmberSoft else SoftGray,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Auto Forget After Create",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (autoForgetEnabled) {
                                    "Automatically runs SMS-only Forget for created accounts"
                                } else {
                                    "Off — start Forget manually from ID Vault"
                                },
                                color = if (autoForgetEnabled) AmberSoft else SoftGray,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = autoForgetEnabled,
                        onCheckedChange = onToggleAutoForget,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = AmberGold,
                            uncheckedThumbColor = SoftGray,
                            uncheckedTrackColor = SlateElevated
                        ),
                        modifier = Modifier.testTag("setup_auto_forget_switch")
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
                onClick = onOpenRangePicker,
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedRange?.range ?: "Required • Tap to select country range",
                                color = if (selectedRange == null) AmberSoft else EmeraldBright,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateElevated,
                        border = BorderStroke(0.8.dp, HairlineBorder)
                    ) {
                        Text(
                            text = if (selectedRange == null) "Select" else "Change",
                            color = ElectricBlueSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Bottom CTA: Save configuration (creation only starts when user taps Start on Home)
            Surface(
                onClick = {
                    onSavePassword(passwordDraft)
                    if (!autoVirtualNameEnabled) {
                        onUpdateManualName(firstNameDraft, lastNameDraft)
                    }
                    if (selectedRange == null) {
                        onOpenRangePicker()
                    } else {
                        onStartAutoCreate()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (selectedRange == null) AmberGold.copy(alpha = 0.55f) else ElectricBlueSoft.copy(alpha = 0.6f)
                ),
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
                                    listOf(SlateCard, SlateElevated)
                                } else {
                                    listOf(ElectricBlue, RoyalIndigo, SoftViolet)
                                }
                            )
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selectedRange == null) Icons.Default.Public else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (selectedRange == null) AmberSoft else EmeraldBright,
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
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
