package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AutoRunPhase
import com.example.data.AutoRunState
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray

@Composable
fun AutoRunControlBar(
    targetCount: Int,
    defaultPassword: String,
    runState: AutoRunState,
    onSetTargetCount: (Int) -> Unit,
    onSetPassword: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSkipCurrent: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCountDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    val hasPassword = defaultPassword.length >= 6

    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Account Count Set button
                Surface(
                    onClick = { if (!runState.isRunning) showCountDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("set_account_count_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Numbers,
                            contentDescription = "Set Account Count",
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$targetCount Acc",
                            color = PureWhite,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Password Set button
                Surface(
                    onClick = { if (!runState.isRunning) showPasswordDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasPassword) EmeraldSuccess.copy(alpha = 0.14f) else AmberGold.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (hasPassword) EmeraldSuccess.copy(alpha = 0.7f) else AmberGold.copy(alpha = 0.75f)
                    ),
                    modifier = Modifier
                        .weight(1.05f)
                        .height(48.dp)
                        .testTag("set_password_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Set Password",
                            tint = if (hasPassword) EmeraldBright else AmberSoft,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hasPassword) "Pass OK" else "Set Pass",
                            color = if (hasPassword) EmeraldBright else AmberSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Start / Stop button
                if (runState.isRunning) {
                    Surface(
                        onClick = onStop,
                        shape = RoundedCornerShape(12.dp),
                        color = RoseAlert,
                        border = BorderStroke(1.dp, RoseSoft.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("auto_run_stop_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop Auto Create",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Stop",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onStart,
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldSuccess,
                        border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("auto_run_start_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Start Auto Create",
                                tint = PureWhite,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Start ($targetCount)",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Live Auto-Run Status Strip (shown while running or right after a run finishes)
            AnimatedVisibility(visible = runState.isRunning || runState.phase != AutoRunPhase.IDLE) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = MidnightBg,
                    border = BorderStroke(
                        1.dp,
                        when {
                            runState.phase == AutoRunPhase.OTP_RECEIVED || runState.phase == AutoRunPhase.COMPLETED ->
                                EmeraldSuccess.copy(alpha = 0.7f)
                            runState.phase == AutoRunPhase.ERROR || runState.phase == AutoRunPhase.STOPPED ->
                                RoseAlert.copy(alpha = 0.6f)
                            else -> ElectricBlueBright.copy(alpha = 0.55f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        if (runState.targetCount > 0) {
                                            append("[${runState.currentIndex}/${runState.targetCount}] ")
                                        }
                                        append(runState.statusText)
                                    },
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (runState.activeNumberDigits.isNotBlank()) {
                                    Text(
                                        text = "+${runState.activeNumberDigits} • Resend ${runState.resendAttempt}/${runState.maxResends}",
                                        color = ElectricBlueSoft,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (runState.isRunning) {
                                IconButton(
                                    onClick = onSkipCurrent,
                                    modifier = Modifier.testTag("auto_run_skip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipNext,
                                        contentDescription = "Skip to next account",
                                        tint = AmberSoft,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        if (runState.isRunning && runState.targetCount > 0) {
                            val progress = (runState.completedAccounts.toFloat() / runState.targetCount.toFloat())
                                .coerceIn(0.05f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                color = EmeraldBright,
                                trackColor = SlateElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCountDialog) {
        AccountCountDialog(
            initialCount = targetCount,
            onDismiss = { showCountDialog = false },
            onSave = { next ->
                onSetTargetCount(next)
                showCountDialog = false
            }
        )
    }

    if (showPasswordDialog) {
        PasswordSetupDialog(
            initialPassword = defaultPassword,
            onDismiss = { showPasswordDialog = false },
            onSave = { pass ->
                onSetPassword(pass)
                showPasswordDialog = false
            }
        )
    }
}

@Composable
private fun AccountCountDialog(
    initialCount: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var draftText by remember { mutableStateOf(initialCount.toString()) }
    val presets = listOf(1, 5, 10, 20, 50)
    val parsed = draftText.toIntOrNull()?.coerceIn(1, 500) ?: 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        titleContentColor = PureWhite,
        textContentColor = SoftGray,
        title = {
            Text(
                text = "Set Account Count",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose how many accounts SN Tools should create from your added verified numbers (with 5× auto SMS resend each).",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { draftText = (parsed - 1).coerceAtLeast(1).toString() },
                        modifier = Modifier
                            .background(SlateElevated, RoundedCornerShape(10.dp))
                            .testTag("count_decrement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease count",
                            tint = PureWhite
                        )
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { v -> draftText = v.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        label = { Text("Accounts") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("count_input_field")
                    )
                    IconButton(
                        onClick = { draftText = (parsed + 1).coerceAtMost(500).toString() },
                        modifier = Modifier
                            .background(SlateElevated, RoundedCornerShape(10.dp))
                            .testTag("count_increment_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase count",
                            tint = PureWhite
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { p ->
                        val active = parsed == p
                        OutlinedButton(
                            onClick = { draftText = p.toString() },
                            border = BorderStroke(
                                1.dp,
                                if (active) ElectricBlueBright else HairlineBorder
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = p.toString(),
                                color = if (active) ElectricBlueSoft else SoftGray,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = PureWhite),
                modifier = Modifier.height(48.dp).testTag("count_save_button")
            ) {
                Text("Save", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = SoftGray)
            }
        }
    )
}

@Composable
private fun PasswordSetupDialog(
    initialPassword: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember { mutableStateOf(initialPassword) }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        titleContentColor = PureWhite,
        textContentColor = SoftGray,
        title = {
            Text(
                text = "Set Account Password",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This password will be filled automatically for each created account (minimum 6 characters).",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                                tint = SoftGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = darkFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input_field")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                enabled = draft.trim().length >= 6,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = PureWhite),
                modifier = Modifier.height(48.dp).testTag("password_save_button")
            ) {
                Text("Save", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = SoftGray)
            }
        }
    )
}
