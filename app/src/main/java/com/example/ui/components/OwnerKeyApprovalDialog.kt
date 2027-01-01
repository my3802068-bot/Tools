package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.ApprovedKeyEntry
import com.example.data.KeyApprovalManager
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import com.example.ui.theme.SoftVioletBright

@Composable
fun OwnerKeyApprovalSheet(
    approvedKeys: List<ApprovedKeyEntry>,
    onApproveUserKey: (key6: String, note: String) -> ApprovedKeyEntry?,
    onCopyApprovalCode: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var ownerVerified by remember { mutableStateOf(false) }
    var ownerPassInput by remember { mutableStateOf("") }
    var passError by remember { mutableStateOf<String?>(null) }

    var targetKeyInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var lastApproved by remember { mutableStateOf<ApprovedKeyEntry?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }

    val dismissSafely = {
        runCatching { focusManager.clearFocus(force = true) }
        runCatching { keyboardController?.hide() }
        onDismiss()
    }

    val verifyPassword = {
        if (KeyApprovalManager.isMasterPassword(ownerPassInput)) {
            // Clear IME focus BEFORE swapping OutlinedTextField subtrees to prevent Compose text/IME crash
            runCatching { focusManager.clearFocus(force = true) }
            runCatching { keyboardController?.hide() }
            ownerVerified = true
            passError = null
        } else {
            passError = "ভুল পাসওয়ার্ড! সঠিক Owner Password দিন।"
        }
    }

    val submitApproveKey = {
        runCatching { focusManager.clearFocus(force = true) }
        runCatching { keyboardController?.hide() }
        val entry = onApproveUserKey(targetKeyInput, noteInput)
        if (entry != null) {
            lastApproved = entry
            keyError = null
        } else {
            keyError = "সঠিক ৬-ডিজিট Key দিন!"
        }
    }

    BackHandler(onBack = dismissSafely)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissSafely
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
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalIndigo.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.55f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = SoftVioletBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = if (ownerVerified) "Owner Key Approval" else "Owner Password Gate",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (ownerVerified) {
                                    "Approve any user's 6-digit API Key (No Firebase)"
                                } else {
                                    "5-Tap E Logo Gate • Enter Owner Password"
                                },
                                color = SoftGray,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = dismissSafely,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("owner_approval_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = SoftGray
                        )
                    }
                }

                HorizontalDivider(color = HairlineSoft)

                if (!ownerVerified) {
                    OutlinedTextField(
                        value = ownerPassInput,
                        onValueChange = {
                            ownerPassInput = it
                            passError = null
                        },
                        label = { Text("Owner Password", fontFamily = BodyFontFamily) },
                        placeholder = { Text("Enter owner password...", fontFamily = BodyFontFamily) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { verifyPassword() }
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AmberSoft)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = ElectricBlueBright,
                            unfocusedBorderColor = HairlineBorder,
                            focusedLabelColor = ElectricBlueSoft,
                            unfocusedLabelColor = SoftGray
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_gate_password_input")
                    )

                    if (passError != null) {
                        Text(
                            text = passError.orEmpty(),
                            color = RoseSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        onClick = verifyPassword,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.5f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("owner_gate_verify_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(ElectricBlueBright, RoyalIndigo))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Verify & Open Key Approver",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = targetKeyInput,
                        onValueChange = { raw ->
                            targetKeyInput = KeyApprovalManager.normalizeSixDigits(raw)
                            keyError = null
                        },
                        label = { Text("User's 6-Digit API Key", fontFamily = BodyFontFamily) },
                        placeholder = { Text("e.g. 739204", fontFamily = MonoFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (targetKeyInput.length == 6) {
                                    submitApproveKey()
                                }
                            }
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.Key, contentDescription = null, tint = ElectricBlueSoft)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = EmeraldBright,
                            unfocusedBorderColor = HairlineBorder,
                            focusedLabelColor = EmeraldBright,
                            unfocusedLabelColor = SoftGray
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_target_key_input")
                    )

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("User Name / Note (Optional)", fontFamily = BodyFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                runCatching { focusManager.clearFocus(force = true) }
                                runCatching { keyboardController?.hide() }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedBorderColor = ElectricBlueBright,
                            unfocusedBorderColor = HairlineBorder,
                            focusedLabelColor = ElectricBlueSoft,
                            unfocusedLabelColor = SoftGray
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (keyError != null) {
                        Text(
                            text = keyError.orEmpty(),
                            color = RoseSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp
                        )
                    }

                    val canApprove = targetKeyInput.length == 6
                    Surface(
                        onClick = submitApproveKey,
                        enabled = canApprove,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = if (canApprove) 0.55f else 0.2f)),
                        shadowElevation = if (canApprove) 4.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("owner_approve_key_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        if (canApprove) listOf(EmeraldSuccess, Color(0xFF059669))
                                        else listOf(SlateElevated, SlateCard)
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
                                text = "Approve Key & Generate Code",
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    lastApproved?.let { entry ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateCard,
                            border = BorderStroke(1.2.dp, EmeraldBright.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(EmeraldSuccess.copy(alpha = 0.16f), SlateCard)
                                        )
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Key ${entry.deviceKey} Approved!",
                                    color = EmeraldBright,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ইউজারকে এই ৬-ডিজিট Approval Code টি পাঠিয়ে দিন (তার অ্যাপে Approval Code-এ বসালেই আনলক হবে):",
                                    color = SoftGray,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.approvalCode.chunked(3).joinToString(" "),
                                        color = PureWhite,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 2.sp,
                                        modifier = Modifier.testTag("owner_generated_approval_code")
                                    )

                                    Surface(
                                        onClick = {
                                            onCopyApprovalCode("Approval Code", entry.approvalCode)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = EmeraldSuccess.copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, EmeraldBright),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp)
                                            .testTag("copy_generated_approval_code")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy Code",
                                                tint = EmeraldBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Copy Code",
                                                color = PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (approvedKeys.isNotEmpty()) {
                        Text(
                            text = "Approved Keys (${approvedKeys.size})",
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            approvedKeys.take(20).forEach { item ->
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
                                                text = "Key: ${item.deviceKey}${if (item.note.isNotBlank()) " • ${item.note}" else ""}",
                                                color = PureWhite,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Code: ${item.approvalCode}",
                                                color = EmeraldBright,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 12.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = { onCopyApprovalCode("Approval Code", item.approvalCode) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy code",
                                                tint = AmberSoft,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
