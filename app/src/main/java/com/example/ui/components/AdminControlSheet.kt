package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppConfig
import com.example.data.AppRunMode
import com.example.data.DeviceKeyLicense
import com.example.data.DeviceKeyStatus
import com.example.data.UiState
import com.example.ui.theme.FbBlue

private enum class AdminKeyFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    APPROVED("Approved"),
    REVOKED("Revoked")
}

@Composable
fun AdminControlSheet(
    appConfigState: UiState<AppConfig>,
    allKeysState: UiState<List<DeviceKeyLicense>>,
    adminEmail: String,
    onUpdateAppConfig: (AppRunMode, String, String) -> Unit,
    onUpdateKeyStatus: (String, DeviceKeyStatus) -> Unit,
    onDeleteKey: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentConfig = (appConfigState as? UiState.Success)?.data ?: AppConfig()

    var selectedMode by remember(currentConfig.appStatus) {
        mutableStateOf(currentConfig.runMode())
    }
    var statusMessageInput by remember(currentConfig.statusMessage) {
        mutableStateOf(currentConfig.statusMessage)
    }
    var versionInput by remember(currentConfig.latestVersion) {
        mutableStateOf(currentConfig.latestVersion.ifBlank { "1.0" })
    }
    var manualKeyInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminKeyFilter.ALL) }

    LaunchedEffect(selectedMode) {
        if (selectedMode == AppRunMode.UPDATING &&
            (statusMessageInput.isBlank() || statusMessageInput.contains("running normally", ignoreCase = true))
        ) {
            statusMessageInput = "অ্যাপ আপডেটের কাজ চলতেছে, কিছুক্ষণ পর আবার চেষ্টা করুন।"
        } else if (selectedMode == AppRunMode.OFF &&
            (statusMessageInput.isBlank() || statusMessageInput.contains("running normally", ignoreCase = true))
        ) {
            statusMessageInput = "অ্যাডমিন অ্যাপটি বর্তমানে বন্ধ রেখেছেন। বিস্তারিত জানতে লিডারের সাথে যোগাযোগ করুন।"
        } else if (selectedMode == AppRunMode.ACTIVE &&
            (statusMessageInput.isBlank() ||
                statusMessageInput.contains("আপডেটের") ||
                statusMessageInput.contains("বন্ধ রেখেছেন"))
        ) {
            statusMessageInput = "E lite services running normally"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0B1221),
            border = BorderStroke(1.dp, Color(0xFF2B3F66)),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF101C36), Color(0xFF0E172B))
                            )
                        )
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
                                .size(38.dp)
                                .background(Color(0xFFFACC15).copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Control Panel",
                                tint = Color(0xFFFACC15),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Leader Admin Panel",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = adminEmail,
                                color = Color(0xFF34D399),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("admin_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Admin Panel",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1E2D4A))

                val keysList = (allKeysState as? UiState.Success)?.data ?: emptyList()
                val pendingCount = keysList.count { it.keyStatus() == DeviceKeyStatus.PENDING }
                val approvedCount = keysList.count { it.keyStatus() == DeviceKeyStatus.APPROVED }
                val revokedCount = keysList.count { it.keyStatus() == DeviceKeyStatus.REVOKED }

                val filteredKeys = remember(keysList, selectedFilter, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    keysList.filter { item ->
                        val filterMatches = when (selectedFilter) {
                            AdminKeyFilter.ALL -> true
                            AdminKeyFilter.PENDING -> item.keyStatus() == DeviceKeyStatus.PENDING
                            AdminKeyFilter.APPROVED -> item.keyStatus() == DeviceKeyStatus.APPROVED
                            AdminKeyFilter.REVOKED -> item.keyStatus() == DeviceKeyStatus.REVOKED
                        }
                        val queryMatches = q.isEmpty() ||
                            item.deviceKey.lowercase().contains(q) ||
                            item.ownerEmail.lowercase().contains(q) ||
                            item.deviceName.lowercase().contains(q)
                        filterMatches && queryMatches
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. App ON / OFF / Update Control Card
                    item(key = "app_control_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF10192D),
                            border = BorderStroke(1.dp, Color(0xFF26385C)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "App Control (ON / OFF / Update)",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ModeOptionChip(
                                        label = "APP ON",
                                        icon = Icons.Default.PowerSettingsNew,
                                        accent = Color(0xFF10B981),
                                        selected = selectedMode == AppRunMode.ACTIVE,
                                        testTag = "admin_mode_active",
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedMode = AppRunMode.ACTIVE }
                                    )
                                    ModeOptionChip(
                                        label = "APP OFF",
                                        icon = Icons.Default.Block,
                                        accent = Color(0xFFFB7185),
                                        selected = selectedMode == AppRunMode.OFF,
                                        testTag = "admin_mode_off",
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedMode = AppRunMode.OFF }
                                    )
                                    ModeOptionChip(
                                        label = "UPDATE",
                                        icon = Icons.Default.SystemUpdate,
                                        accent = Color(0xFFF59E0B),
                                        selected = selectedMode == AppRunMode.UPDATING,
                                        testTag = "admin_mode_updating",
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedMode = AppRunMode.UPDATING }
                                    )
                                }

                                OutlinedTextField(
                                    value = statusMessageInput,
                                    onValueChange = { statusMessageInput = it.take(300) },
                                    label = { Text("Notice Message for Users", fontSize = 12.sp) },
                                    singleLine = false,
                                    maxLines = 3,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color(0xFFE2E8F0),
                                        focusedBorderColor = Color(0xFF38BDF8),
                                        unfocusedBorderColor = Color(0xFF2D4063),
                                        focusedLabelColor = Color(0xFF38BDF8),
                                        unfocusedLabelColor = Color(0xFF94A3B8)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_status_message_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = versionInput,
                                        onValueChange = { versionInput = it.take(32) },
                                        label = { Text("Version", fontSize = 11.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color(0xFFE2E8F0),
                                            focusedBorderColor = Color(0xFF38BDF8),
                                            unfocusedBorderColor = Color(0xFF2D4063),
                                            focusedLabelColor = Color(0xFF38BDF8),
                                            unfocusedLabelColor = Color(0xFF94A3B8)
                                        ),
                                        modifier = Modifier.weight(0.9f)
                                    )

                                    Button(
                                        onClick = {
                                            onUpdateAppConfig(
                                                selectedMode,
                                                statusMessageInput,
                                                versionInput
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = when (selectedMode) {
                                                AppRunMode.ACTIVE -> Color(0xFF10B981)
                                                AppRunMode.OFF -> Color(0xFFE11D48)
                                                AppRunMode.UPDATING -> Color(0xFFD97706)
                                            },
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .height(52.dp)
                                            .testTag("admin_save_app_config_button")
                                    ) {
                                        Text(
                                            text = "Apply ${selectedMode.name}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Manual Key Approval Input (Paste from Telegram)
                    item(key = "manual_key_approve_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF10192D),
                            border = BorderStroke(1.dp, Color(0xFF26385C)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Approve Key from Telegram",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualKeyInput,
                                        onValueChange = { manualKeyInput = it.trim().take(64) },
                                        placeholder = { Text("ELITE-XXXX-XXXX-XXXX", fontSize = 12.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFFFDE047),
                                            unfocusedTextColor = Color(0xFFFDE047),
                                            focusedBorderColor = Color(0xFF10B981),
                                            unfocusedBorderColor = Color(0xFF2D4063)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_manual_key_input")
                                    )
                                    Button(
                                        onClick = {
                                            val clean = manualKeyInput.trim()
                                            if (clean.length >= 6) {
                                                onUpdateKeyStatus(clean, DeviceKeyStatus.APPROVED)
                                                manualKeyInput = ""
                                            }
                                        },
                                        enabled = manualKeyInput.trim().length >= 6,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF10B981),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("admin_manual_approve_button")
                                    ) {
                                        Text("Approve", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Search & Filter Device Keys Header
                    item(key = "keys_filter_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Device Keys (${keysList.size})",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search key, email, or device...", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search Keys",
                                        tint = Color(0xFF94A3B8)
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = FbBlue,
                                    unfocusedBorderColor = Color(0xFF26385C)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple(AdminKeyFilter.ALL, "All (${keysList.size})", Color(0xFF38BDF8)),
                                    Triple(AdminKeyFilter.PENDING, "Pending ($pendingCount)", Color(0xFFF59E0B)),
                                    Triple(AdminKeyFilter.APPROVED, "OK ($approvedCount)", Color(0xFF10B981)),
                                    Triple(AdminKeyFilter.REVOKED, "Off ($revokedCount)", Color(0xFFFB7185))
                                ).forEach { (filter, label, accent) ->
                                    val selected = selectedFilter == filter
                                    Surface(
                                        onClick = { selectedFilter = filter },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF131D33),
                                        border = BorderStroke(1.dp, if (selected) accent else Color(0xFF26385C)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                color = if (selected) accent else Color(0xFF94A3B8),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Keys List States
                    when (allKeysState) {
                        is UiState.Loading -> {
                            item(key = "keys_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color(0xFF38BDF8))
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "keys_error") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.16f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = allKeysState.message,
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            if (filteredKeys.isEmpty()) {
                                item(key = "keys_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFF10192D),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(18.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VpnKey,
                                                contentDescription = null,
                                                tint = Color(0xFF64748B)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "No keys match this filter yet.",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = filteredKeys,
                                    key = { idx, item -> "${idx}_${item.deviceKey}" }
                                ) { _, item ->
                                    DeviceKeyAdminRow(
                                        item = item,
                                        onCopyKey = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Device Key", item.deviceKey))
                                        },
                                        onApprove = { onUpdateKeyStatus(item.deviceKey, DeviceKeyStatus.APPROVED) },
                                        onRevoke = { onUpdateKeyStatus(item.deviceKey, DeviceKeyStatus.REVOKED) },
                                        onDelete = { onDeleteKey(item.deviceKey) }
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

@Composable
private fun ModeOptionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF141F36),
        border = BorderStroke(1.3.dp, if (selected) accent else Color(0xFF283A5E)),
        modifier = modifier
            .height(52.dp)
            .testTag(testTag)
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = if (selected) Color.White else Color(0xFF94A3B8),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DeviceKeyAdminRow(
    item: DeviceKeyLicense,
    onCopyKey: () -> Unit,
    onApprove: () -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val status = item.keyStatus()
    val badgeColor = when (status) {
        DeviceKeyStatus.APPROVED -> Color(0xFF10B981)
        DeviceKeyStatus.PENDING -> Color(0xFFF59E0B)
        DeviceKeyStatus.REVOKED -> Color(0xFFFB7185)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF111A2E),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.deviceKey,
                        color = Color(0xFFFDE047),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(
                        onClick = onCopyKey,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Key",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = badgeColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = status.name,
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.deviceName.ifBlank { "Android Device" },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.ownerEmail.isNotBlank()) {
                    Text(
                        text = item.ownerEmail,
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (status != DeviceKeyStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Approve Key",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (status != DeviceKeyStatus.REVOKED) {
                    OutlinedButton(
                        onClick = onRevoke,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Revoke Key",
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Revoke", color = Color(0xFFFB7185), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Key",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
