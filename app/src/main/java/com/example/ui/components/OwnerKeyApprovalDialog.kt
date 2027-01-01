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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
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
import kotlinx.coroutines.delay

/**
 * Masks password characters with bullets without triggering Android OEM
 * Security Keyboard / Autofill password-manager crashes on Compose 1.7.0.
 */
internal class BulletMaskVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(
            AnnotatedString("\u2022".repeat(text.text.length)),
            OffsetMapping.Identity
        )
    }
}

@Composable
fun OwnerKeyApprovalSheet(
    approvedKeys: List<ApprovedKeyEntry>,
    onApproveUserKey: (key6: String, note: String) -> ApprovedKeyEntry?,
    onCopyApprovalCode: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    var ownerVerified by rememberSaveable { mutableStateOf(false) }
    var pendingVerifyUnlock by remember { mutableStateOf(false) }
    var pendingDismiss by remember { mutableStateOf(false) }
    var ownerPassInput by remember { mutableStateOf("") }
    var showOwnerPass by remember { mutableStateOf(false) }
    var passError by remember { mutableStateOf<String?>(null) }

    var targetKeyInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var keySearchQuery by remember { mutableStateOf("") }
    var lastApproved by remember { mutableStateOf<ApprovedKeyEntry?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }

    val maskTransformation = remember { BulletMaskVisualTransformation() }

    val filteredKeys = remember(approvedKeys, keySearchQuery) {
        val q = keySearchQuery.trim()
        if (q.isBlank()) approvedKeys
        else approvedKeys.filter {
            it.deviceKey.contains(q, ignoreCase = true) ||
                it.approvalCode.contains(q, ignoreCase = true) ||
                it.note.contains(q, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = {
            if (!pendingDismiss) {
                pendingDismiss = true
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

        // Wait for IME InputConnection teardown before removing OutlinedTextField from composition
        LaunchedEffect(pendingVerifyUnlock) {
            if (pendingVerifyUnlock) {
                runCatching { focusManager.clearFocus(force = true) }
                runCatching { keyboardController?.hide() }
                withFrameNanos { }
                delay(50L)
                ownerVerified = true
                pendingVerifyUnlock = false
            }
        }

        LaunchedEffect(pendingDismiss) {
            if (pendingDismiss) {
                runCatching { focusManager.clearFocus(force = true) }
                runCatching { keyboardController?.hide() }
                withFrameNanos { }
                delay(40L)
                pendingDismiss = false
                onDismiss()
            }
        }

        val dismissSafely = {
            runCatching { focusManager.clearFocus(force = true) }
            runCatching { keyboardController?.hide() }
            pendingDismiss = true
        }

        val verifyPassword = {
            if (!pendingVerifyUnlock && KeyApprovalManager.isMasterPassword(ownerPassInput)) {
                passError = null
                runCatching { focusManager.clearFocus(force = true) }
                runCatching { keyboardController?.hide() }
                pendingVerifyUnlock = true
            } else if (!pendingVerifyUnlock) {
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
                targetKeyInput = ""
                noteInput = ""
            } else {
                keyError = "সঠিক ৬-ডিজিট Key দিন!"
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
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
                    .heightIn(max = 620.dp)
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
                                        "Approve unlimited 6-digit user keys (${approvedKeys.size} approved)"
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
                        // Static Column for the 3-item gate — never nested inside LazyColumn or verticalScroll
                        OutlinedTextField(
                            value = ownerPassInput,
                            onValueChange = {
                                ownerPassInput = it
                                passError = null
                            },
                            enabled = !pendingVerifyUnlock,
                            label = { Text("Owner Password", fontFamily = BodyFontFamily) },
                            placeholder = { Text("Enter owner password...", fontFamily = BodyFontFamily) },
                            singleLine = true,
                            visualTransformation = if (showOwnerPass) VisualTransformation.None else maskTransformation,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { verifyPassword() }
                            ),
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = AmberSoft)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showOwnerPass = !showOwnerPass },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (showOwnerPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showOwnerPass) "Hide password" else "Show password",
                                        tint = SoftGray
                                    )
                                }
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
                            enabled = !pendingVerifyUnlock,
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
                                    text = if (pendingVerifyUnlock) "Unlocking..." else "Verify & Open Key Approver",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                    } else {
                        // TextFields stay in a fixed Column above LazyColumn so IME open/scroll never crashes Compose 1.7.0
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
                                autoCorrectEnabled = false,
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

                            if (approvedKeys.size > 4) {
                                OutlinedTextField(
                                    value = keySearchQuery,
                                    onValueChange = { keySearchQuery = it },
                                    placeholder = {
                                        Text(
                                            "Search key, code, or note...",
                                            color = SoftGray,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.sp
                                        )
                                    },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = ElectricBlueSoft,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        autoCorrectEnabled = false,
                                        imeAction = ImeAction.Search
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = PureWhite,
                                        unfocusedTextColor = PureWhite,
                                        focusedBorderColor = ElectricBlueBright,
                                        unfocusedBorderColor = HairlineBorder,
                                        focusedContainerColor = SlateCard,
                                        unfocusedContainerColor = SlateCard
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_search_keys_input")
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 6.dp)
                            ) {
                                items(
                                    items = filteredKeys,
                                    key = { item -> item.deviceKey }
                                ) { item ->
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
                }
            }
        }
    }
}
