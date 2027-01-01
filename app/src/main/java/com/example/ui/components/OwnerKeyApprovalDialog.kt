package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.ApprovedKeyEntry
import com.example.data.KeyApprovalManager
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
import com.example.ui.theme.HairlineSoft
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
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
 * In-window Owner Key Approval overlay (replaces separate ModalBottomSheet Dialog window).
 * Safely clears focus and hides the soft keyboard BEFORE transitioning from the password gate
 * to the key approver or closing, preventing IME/InputConnection crashes and stray back exits.
 * Supports unlimited approved API keys with deduplication and fast live filtering.
 */
@Composable
fun OwnerKeyApprovalSheet(
    approvedKeys: List<ApprovedKeyEntry>,
    onApproveUserKey: (key6: String, note: String) -> ApprovedKeyEntry?,
    onCopyApprovalCode: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var ownerVerified by remember { mutableStateOf(false) }
    var ownerPassInput by remember { mutableStateOf("") }
    var showOwnerPassword by remember { mutableStateOf(false) }
    var passError by remember { mutableStateOf<String?>(null) }

    var targetKeyInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var lastApproved by remember { mutableStateOf<ApprovedKeyEntry?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var isTransitioning by remember { mutableStateOf(false) }

    val uniqueApproved = remember(approvedKeys) {
        approvedKeys
            .distinctBy { it.deviceKey }
            .sortedByDescending { it.approvedAtMs }
    }

    val filteredApproved = remember(uniqueApproved, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) uniqueApproved
        else uniqueApproved.filter {
            it.deviceKey.contains(q) ||
                it.approvalCode.contains(q) ||
                it.note.lowercase().contains(q)
        }
    }

    fun hideKeyboardNow() {
        runCatching { focusManager.clearFocus(force = true) }
        runCatching { keyboardController?.hide() }
    }

    fun runAfterKeyboardHide(action: () -> Unit) {
        if (isTransitioning) return
        isTransitioning = true
        hideKeyboardNow()
        scope.launch {
            delay(100L)
            isTransitioning = false
            action()
        }
    }

    fun verifyOwnerPassword() {
        if (isTransitioning) return
        if (KeyApprovalManager.isMasterPassword(ownerPassInput)) {
            passError = null
            runAfterKeyboardHide {
                ownerVerified = true
            }
        } else {
            passError = "ভুল পাসওয়ার্ড! সঠিক Owner Password দিন।"
        }
    }

    fun approveCurrentKey() {
        if (isTransitioning) return
        val clean = KeyApprovalManager.normalizeSixDigits(targetKeyInput)
        if (clean.length != 6) {
            keyError = "সঠিক ৬-ডিজিট Key দিন!"
            return
        }
        val entry = runCatching { onApproveUserKey(clean, noteInput) }.getOrNull()
        if (entry != null) {
            lastApproved = entry
            keyError = null
            targetKeyInput = ""
            noteInput = ""
            hideKeyboardNow()
        } else {
            keyError = "সঠিক ৬-ডিজিট Key দিন!"
        }
    }

    fun closeSafely() {
        runAfterKeyboardHide { onDismiss() }
    }

    BackHandler(enabled = true) {
        closeSafely()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(29f)
    ) {
        // Dimmed scrim inside Activity window
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { closeSafely() }
        )

        // Sheet card anchored inside main Activity window
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = MidnightBg,
            contentColor = PureWhite,
            border = BorderStroke(1.dp, SoftVioletBright.copy(alpha = 0.4f)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 24.dp)
                .then(
                    if (ownerVerified) Modifier.fillMaxHeight(0.92f)
                    else Modifier
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* Consume taps on card */ }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(SoftVioletBright.copy(alpha = 0.45f))
                    )
                }

                // Header (fixed)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ownerVerified) "Owner Key Approval" else "Owner Password Gate",
                                style = TextStyle(
                                    brush = Brush.horizontalGradient(
                                        listOf(TextTitleViolet, TextTitlePink, TextBrandCyan)
                                    ),
                                    fontFamily = BrandFontFamily,
                                    fontSize = 18.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (ownerVerified) {
                                    "Approve unlimited 6-digit API Keys offline"
                                } else {
                                    "5-Tap E Logo Gate • Enter Owner Password"
                                },
                                color = TextTitleGold,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { closeSafely() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("owner_approval_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextTitleCoral,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                HorizontalDivider(color = HairlineSoft)

                if (!ownerVerified) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = ownerPassInput,
                            onValueChange = {
                                ownerPassInput = it
                                passError = null
                            },
                            textStyle = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontSize = 14.sp,
                                color = TextTitleGold
                            ),
                            label = {
                                Text(
                                    "Owner Password",
                                    color = TextSubLavender,
                                    fontFamily = BodyFontFamily
                                )
                            },
                            placeholder = {
                                Text(
                                    "Enter owner password...",
                                    color = TextSubPeach.copy(alpha = 0.65f),
                                    fontFamily = BodyFontFamily
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showOwnerPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showOwnerPassword = !showOwnerPassword },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (showOwnerPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showOwnerPassword) "Hide password" else "Show password",
                                        tint = TextBrandCyan
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { verifyOwnerPassword() }
                            ),
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = AmberSoft)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextTitleGold,
                                unfocusedTextColor = TextTitleGold,
                                focusedBorderColor = ElectricBlueBright,
                                unfocusedBorderColor = HairlineBorder,
                                focusedLabelColor = ElectricBlueSoft,
                                unfocusedLabelColor = SoftGray,
                                cursorColor = AmberSoft,
                                focusedContainerColor = SlateCard,
                                unfocusedContainerColor = SlateCard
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
                            onClick = { verifyOwnerPassword() },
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
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                } else {
                    // Direct LazyColumn layout for smooth performance with unlimited approved keys
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "approver_form_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = targetKeyInput,
                                        onValueChange = { raw ->
                                            targetKeyInput = KeyApprovalManager.normalizeSixDigits(raw)
                                            keyError = null
                                        },
                                        textStyle = TextStyle(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextBrandCyan
                                        ),
                                        label = {
                                            Text(
                                                "User's 6-Digit API Key",
                                                color = TextSubSky,
                                                fontFamily = BodyFontFamily
                                            )
                                        },
                                        placeholder = {
                                            Text(
                                                "e.g. 739204",
                                                color = SoftGray.copy(alpha = 0.7f),
                                                fontFamily = MonoFontFamily
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { approveCurrentKey() }
                                        ),
                                        leadingIcon = {
                                            Icon(Icons.Default.Key, contentDescription = null, tint = ElectricBlueSoft)
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = TextBrandCyan,
                                            unfocusedTextColor = TextBrandCyan,
                                            focusedBorderColor = EmeraldBright,
                                            unfocusedBorderColor = HairlineBorder,
                                            focusedLabelColor = EmeraldBright,
                                            unfocusedLabelColor = SoftGray,
                                            cursorColor = EmeraldBright,
                                            focusedContainerColor = ObsidianSurface,
                                            unfocusedContainerColor = ObsidianSurface
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("owner_target_key_input")
                                    )

                                    OutlinedTextField(
                                        value = noteInput,
                                        onValueChange = { noteInput = it },
                                        textStyle = TextStyle(
                                            fontFamily = BodyFontFamily,
                                            fontSize = 13.5.sp,
                                            color = TextTitlePink
                                        ),
                                        label = {
                                            Text(
                                                "User Name / Note (Optional)",
                                                color = TextSubLavender,
                                                fontFamily = BodyFontFamily
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = { approveCurrentKey() }
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = TextTitlePink,
                                            unfocusedTextColor = TextTitlePink,
                                            focusedBorderColor = ElectricBlueBright,
                                            unfocusedBorderColor = HairlineBorder,
                                            focusedLabelColor = ElectricBlueSoft,
                                            unfocusedLabelColor = SoftGray,
                                            cursorColor = TextTitlePink,
                                            focusedContainerColor = ObsidianSurface,
                                            unfocusedContainerColor = ObsidianSurface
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
                                        onClick = { approveCurrentKey() },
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
                                                        if (canApprove) listOf(EmeraldSuccess, Color(0xFF059669), ElectricBlue)
                                                        else listOf(SlateElevated, ObsidianSurface)
                                                    )
                                                ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (canApprove) AmberSoft else SoftGray,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Approve Key & Generate Code",
                                                color = if (canApprove) PureWhite else SoftGray,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        lastApproved?.let { entry ->
                            item(key = "last_approved_banner_${entry.deviceKey}") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SlateCard,
                                    border = BorderStroke(1.2.dp, EmeraldBright.copy(alpha = 0.75f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(EmeraldSuccess.copy(alpha = 0.18f), SlateCard)
                                                )
                                            )
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Key ${entry.deviceKey} Approved!",
                                            color = TextTitleEmerald,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "ইউজারকে এই ৬-ডিজিট Approval Code টি পাঠিয়ে দিন (তার অ্যাপে Approval Code-এ বসালেই আনলক হবে):",
                                            color = TextSubMint,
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
                                                color = TextTitleGold,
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

                        if (uniqueApproved.isNotEmpty()) {
                            item(key = "approved_list_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Approved Keys (${uniqueApproved.size})",
                                            color = TextTitleTeal,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("owner_approved_count_text")
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldSuccess.copy(alpha = 0.16f),
                                            border = BorderStroke(0.8.dp, EmeraldBright.copy(alpha = 0.5f))
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AllInclusive,
                                                    contentDescription = null,
                                                    tint = EmeraldBright,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Unlimited",
                                                    color = TextTitleEmerald,
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    if (uniqueApproved.size > 5 || searchQuery.isNotEmpty()) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            textStyle = TextStyle(
                                                fontFamily = BodyFontFamily,
                                                fontSize = 13.sp,
                                                color = PureWhite
                                            ),
                                            placeholder = {
                                                Text(
                                                    "Search by 6-digit key, code or note...",
                                                    color = SoftGray.copy(alpha = 0.7f),
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Search,
                                                    contentDescription = null,
                                                    tint = TextBrandCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(
                                                        onClick = { searchQuery = "" },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Clear search",
                                                            tint = SoftGray,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = TextBrandCyan,
                                                unfocusedBorderColor = HairlineBorder,
                                                focusedContainerColor = SlateCard,
                                                unfocusedContainerColor = SlateCard,
                                                cursorColor = TextBrandCyan
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("owner_approved_search_input")
                                        )
                                    }
                                }
                            }

                            itemsIndexed(
                                items = filteredApproved,
                                key = { idx, item -> "${item.deviceKey}_${item.approvedAtMs}_$idx" }
                            ) { _, item ->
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
                                                color = TextBrandCyan,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Code: ${item.approvalCode}",
                                                color = TextTitleEmerald,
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

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}
