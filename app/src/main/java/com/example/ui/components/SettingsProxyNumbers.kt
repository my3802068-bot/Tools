package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.CountryFlagHelper
import com.example.data.NexorPanelNumber
import com.example.data.NumberOutcomeStatus
import com.example.data.NumberValidationStatus
import com.example.data.ProxyConfigState
import com.example.data.ProxyProtocol
import com.example.data.TrackedNumberItem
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
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray

@Composable
fun ProxySettingsSection(
    proxyConfig: ProxyConfigState,
    onSaveAndApply: (ProxyConfigState) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onClearProxy: () -> Unit
) {
    var protocol by remember { mutableStateOf(proxyConfig.protocol) }
    var host by remember { mutableStateOf(proxyConfig.host) }
    var port by remember { mutableStateOf(proxyConfig.port) }
    var username by remember { mutableStateOf(proxyConfig.username) }
    var password by remember { mutableStateOf(proxyConfig.password) }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(proxyConfig.host, proxyConfig.port, proxyConfig.protocol, proxyConfig.username, proxyConfig.password) {
        protocol = proxyConfig.protocol
        host = proxyConfig.host
        port = proxyConfig.port
        username = proxyConfig.username
        password = proxyConfig.password
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(
                    1.dp,
                    if (proxyConfig.enabled) EmeraldSuccess.copy(alpha = 0.65f) else HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                .background(
                                    color = if (proxyConfig.enabled) EmeraldSuccess.copy(alpha = 0.18f) else SlateElevated,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = "Proxy Status",
                                tint = if (proxyConfig.enabled) EmeraldBright else SoftGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (proxyConfig.enabled) "Proxy Connected" else "Proxy OFF",
                                color = if (proxyConfig.enabled) EmeraldBright else PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = proxyConfig.statusMessage,
                                color = SoftGray,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Switch(
                        checked = proxyConfig.enabled,
                        onCheckedChange = { checked ->
                            if (checked && host.isNotBlank() && port.isNotBlank()) {
                                onSaveAndApply(
                                    ProxyConfigState(
                                        enabled = true,
                                        protocol = protocol,
                                        host = host.trim(),
                                        port = port.trim(),
                                        username = username.trim(),
                                        password = password
                                    )
                                )
                            } else {
                                onToggleEnabled(checked)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = EmeraldSuccess,
                            uncheckedThumbColor = SoftGray,
                            uncheckedTrackColor = SlateElevated
                        ),
                        modifier = Modifier.testTag("proxy_master_switch")
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Proxy Configuration",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProxyProtocol.entries.forEach { proto ->
                            val selected = protocol == proto
                            Surface(
                                onClick = { protocol = proto },
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) ElectricBlue.copy(alpha = 0.25f) else SlateElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ElectricBlueBright else HairlineBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("proxy_proto_${proto.scheme}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = proto.label,
                                        color = if (selected) ElectricBlueSoft else SoftGray,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("Host / IP") },
                            placeholder = { Text("proxy.example.com") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier
                                .weight(1.7f)
                                .testTag("proxy_host_input")
                        )
                        OutlinedTextField(
                            value = port,
                            onValueChange = { value -> port = value.filter { it.isDigit() }.take(5) },
                            label = { Text("Port") },
                            placeholder = { Text("8080") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = darkFieldColors(),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("proxy_port_input")
                        )
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (optional)") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proxy_user_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.testTag("proxy_toggle_password")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                    tint = SoftGray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proxy_pass_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveAndApply(
                                    ProxyConfigState(
                                        enabled = true,
                                        protocol = protocol,
                                        host = host.trim(),
                                        port = port.trim(),
                                        username = username.trim(),
                                        password = password
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("proxy_apply_button")
                        ) {
                            Text(
                                text = "Save & Turn ON",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                host = ""
                                port = ""
                                username = ""
                                password = ""
                                protocol = ProxyProtocol.HTTP
                                onClearProxy()
                            },
                            border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .height(48.dp)
                                .testTag("proxy_clear_button")
                        ) {
                            Text(
                                text = "Clear",
                                color = RoseSoft,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = "Applies directly to all account browser tabs using Android WebView Proxy Override. HTTP proxy auth is handled automatically when username & password are set.",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun NumbersSettingsSection(
    trackedNumbers: List<TrackedNumberItem>,
    isApiKeyConfigured: Boolean,
    apiNotice: String?,
    isVerifying: Boolean,
    isSyncing: Boolean,
    isPolling: Boolean,
    panelPreviewNumbers: List<NexorPanelNumber>,
    panelPreviewTotal: Int,
    onAddAndVerify: (String) -> Unit,
    onReverify: (String) -> Unit,
    onSyncPanel: (String, String) -> Unit,
    onAddVerifiedPanelNumber: (NexorPanelNumber) -> Unit,
    onRefreshOtp: () -> Unit,
    onMarkOutcome: (String, NumberOutcomeStatus) -> Unit,
    onRemove: (String) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    var batchInput by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf("") }
    var cliFilter by remember { mutableStateOf("facebook") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isApiKeyConfigured || !apiNotice.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "API Notice",
                            tint = AmberSoft,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = apiNotice ?: "Add NEXOR_API_KEY in the Secrets panel in AI Studio",
                            color = AmberSoft,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // Manual Number Add Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add Numbers (Exact Panel Check)",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = batchInput,
                        onValueChange = { batchInput = it },
                        label = { Text("Paste 1 or multiple numbers") },
                        placeholder = { Text("50937000001\n50937000002") },
                        minLines = 2,
                        maxLines = 4,
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("number_batch_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (batchInput.isNotBlank()) {
                                    onAddAndVerify(batchInput)
                                    batchInput = ""
                                }
                            },
                            enabled = batchInput.isNotBlank() && !isVerifying,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("number_add_verify_button")
                        ) {
                            if (isVerifying) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = "Add & Verify",
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onRefreshOtp,
                            enabled = !isPolling,
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("numbers_check_otp_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Check OTP",
                                tint = EmeraldBright,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPolling) "Checking" else "Check OTP",
                                color = EmeraldBright,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = "Only exact numbers belonging to your nexor-iprn.com panel receive OTP codes. Random or wrong numbers are marked Invalid and never show codes.",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        // Sync from nexor-iprn Panel
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Browse nexor-iprn.com Numbers",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchFilter,
                            onValueChange = { searchFilter = it },
                            label = { Text("Search digits") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("panel_search_input")
                        )
                        OutlinedTextField(
                            value = cliFilter,
                            onValueChange = { cliFilter = it },
                            label = { Text("CLI (optional)") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("panel_cli_input")
                        )
                    }
                    Button(
                        onClick = { onSyncPanel(searchFilter, cliFilter) },
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlateElevated,
                            contentColor = ElectricBlueSoft
                        ),
                        border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("panel_sync_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = ElectricBlueSoft,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Load Panel Numbers",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSyncing) "Loading..." else "Load Numbers from Panel",
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (panelPreviewNumbers.isNotEmpty()) {
                        Text(
                            text = "Showing ${panelPreviewNumbers.size} of $panelPreviewTotal panel numbers",
                            color = SoftGray,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp
                        )
                        panelPreviewNumbers.take(12).forEach { pn ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${CountryFlagHelper.flagFor("", pn.numberDigits)} +${pn.numberDigits}",
                                            color = PureWhite,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (pn.range.isNotBlank()) {
                                            Text(
                                                text = pn.range,
                                                color = SoftGray,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onAddVerifiedPanelNumber(pn) },
                                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.6f)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(
                                            text = "+ Add",
                                            color = EmeraldBright,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Numbers List Header
        item {
            Text(
                text = "Your Added Numbers (${trackedNumbers.size})",
                color = PureWhite,
                fontFamily = DisplayFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (trackedNumbers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No numbers added yet. Paste a number above, load from your panel, or request one in Admin Call.",
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(trackedNumbers, key = { it.numberDigits }) { item ->
                TrackedNumberCard(
                    item = item,
                    onCopy = onCopyText,
                    onReverify = { onReverify(item.numberDigits) },
                    onMarkOk = { onMarkOutcome(item.numberDigits, NumberOutcomeStatus.OK) },
                    onMarkIssue = { onMarkOutcome(item.numberDigits, NumberOutcomeStatus.ISSUE) },
                    onRemove = { onRemove(item.numberDigits) }
                )
            }
        }
    }
}

@Composable
fun TrackedNumberCard(
    item: TrackedNumberItem,
    onCopy: (String, String) -> Unit,
    onReverify: (() -> Unit)? = null,
    onMarkOk: () -> Unit,
    onMarkIssue: () -> Unit,
    onRemove: () -> Unit
) {
    val borderColor = when (item.validationStatus) {
        NumberValidationStatus.VERIFIED -> if (item.canShowOtp) EmeraldSuccess.copy(alpha = 0.7f) else ElectricBlue.copy(alpha = 0.45f)
        NumberValidationStatus.INVALID -> RoseAlert.copy(alpha = 0.65f)
        NumberValidationStatus.PENDING -> AmberGold.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Text(
                        text = item.flagEmoji,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = item.displayNumber,
                            color = PureWhite,
                            fontFamily = MonoFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.validationNote.ifBlank { item.range.ifBlank { item.country } },
                            color = when (item.validationStatus) {
                                NumberValidationStatus.VERIFIED -> EmeraldBright
                                NumberValidationStatus.INVALID -> RoseSoft
                                NumberValidationStatus.PENDING -> AmberSoft
                            },
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // STRICT RULE: Show OTP code ONLY if verified!
                if (item.canShowOtp) {
                    Surface(
                        onClick = { onCopy(item.otpCode, "OTP Code") },
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldSuccess.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, EmeraldSuccess),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.otpCode,
                                color = EmeraldBright,
                                fontFamily = MonoFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy OTP",
                                tint = EmeraldBright,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else if (item.validationStatus == NumberValidationStatus.INVALID) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RoseAlert.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "NO CODE",
                            color = RoseSoft,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (item.validationStatus == NumberValidationStatus.VERIFIED && item.lastMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        if (item.lastSender.isNotBlank() || item.lastMessageUtc.isNotBlank()) {
                            Text(
                                text = listOf(item.lastSender, item.lastMessageUtc)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • "),
                                color = ElectricBlueSoft,
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                        }
                        Text(
                            text = item.lastMessage,
                            color = SoftGray,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { onCopy(item.numberDigits, "Number") }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Number",
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onReverify != null && item.validationStatus != NumberValidationStatus.VERIFIED) {
                        IconButton(onClick = onReverify) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Re-verify Number",
                                tint = AmberSoft,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onMarkOk) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Mark OK",
                            tint = if (item.outcomeStatus == NumberOutcomeStatus.OK) EmeraldBright else SoftGray,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onMarkIssue) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Mark Issue",
                            tint = if (item.outcomeStatus == NumberOutcomeStatus.ISSUE) RoseSoft else SoftGray,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (item.outcomeStatus) {
                            NumberOutcomeStatus.OK -> EmeraldSuccess.copy(alpha = 0.16f)
                            NumberOutcomeStatus.ISSUE -> RoseAlert.copy(alpha = 0.16f)
                            NumberOutcomeStatus.USED -> SlateElevated
                        }
                    ) {
                        Text(
                            text = item.outcomeStatus.label,
                            color = when (item.outcomeStatus) {
                                NumberOutcomeStatus.OK -> EmeraldBright
                                NumberOutcomeStatus.ISSUE -> RoseSoft
                                NumberOutcomeStatus.USED -> SoftGray
                            },
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Number",
                            tint = RoseSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedBorderColor = ElectricBlueBright,
    unfocusedBorderColor = HairlineBorder,
    focusedLabelColor = ElectricBlueSoft,
    unfocusedLabelColor = SoftGray,
    cursorColor = ElectricBlueSoft,
    focusedContainerColor = ObsidianSurface,
    unfocusedContainerColor = ObsidianSurface,
    focusedPlaceholderColor = SoftGray.copy(alpha = 0.6f),
    unfocusedPlaceholderColor = SoftGray.copy(alpha = 0.6f)
)
