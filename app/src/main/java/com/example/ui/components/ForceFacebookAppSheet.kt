package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FbBackgroundDark
import com.example.ui.theme.FbBlue
import com.example.ui.theme.FbSurfaceDark
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanDeep
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonEmeraldBright
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonVioletDeep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForceFacebookAppSheet(
    installedApps: List<InstalledFacebookApp>,
    selectedPackage: String?,
    currentPageUrl: String?,
    accountCount: Int,
    onSelectAccountCount: (Int) -> Unit,
    onRefreshApps: () -> Unit,
    onSelectApp: (InstalledFacebookApp?) -> Unit,
    onRunInsideElite: (app: InstalledFacebookApp?, targetUrl: String?) -> Unit,
    onOpenExternalApp: (app: InstalledFacebookApp, targetUrl: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var joinLinkInput by remember(currentPageUrl) {
        mutableStateOf(
            currentPageUrl?.takeIf { it.contains("facebook.com", ignoreCase = true) } ?: ""
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FbBackgroundDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(FbBlue, NeonCyanDeep)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Force FB App",
                            tint = NeonAmber,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Facebook Official & Force Join",
                            color = Color.White,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Run Official Facebook & Force Join inside E lite Cloud panes",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    onClick = onRefreshApps,
                    shape = CircleShape,
                    color = NeonCyanDeep.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("force_refresh_apps")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Scan Facebook Apps",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1 / 2 / 3 Cloud selector inside Force Join sheet
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    1 to "1 Cloud",
                    2 to "2 Cloud",
                    3 to "3 Cloud"
                ).forEach { (count, title) ->
                    val selected = accountCount == count
                    Surface(
                        onClick = { onSelectAccountCount(count) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) FbBlue.copy(alpha = 0.26f) else FbSurfaceDark,
                        border = BorderStroke(
                            1.1.dp,
                            if (selected) NeonCyan else Color(0xFF283B5E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .testTag("force_sheet_cloud_$count")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = title,
                                color = if (selected) Color.White else Color(0xFF94A3B8),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = joinLinkInput,
                onValueChange = { joinLinkInput = it },
                placeholder = {
                    Text(
                        text = "Paste Facebook / Force Join link (fb:// or https://)",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = NeonViolet.copy(alpha = 0.4f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = FbSurfaceDark,
                    unfocusedContainerColor = FbSurfaceDark
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("force_join_link_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Built-in Facebook Official (Cloud) Engine
                item {
                    val isOfficialSelected = selectedPackage == null || selectedPackage == "com.facebook.katana"
                    Surface(
                        onClick = {
                            onSelectApp(null)
                            onRunInsideElite(null, joinLinkInput)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOfficialSelected) Color(0xFF132C4A) else FbSurfaceDark,
                        border = BorderStroke(
                            1.2.dp,
                            if (isOfficialSelected) NeonCyan else Color(0xFF283B5E)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("force_app_builtin")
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
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(FbBlue, Color(0xFF2563EB))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "f",
                                        color = Color.White,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Facebook Official (Cloud)",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = NeonEmerald.copy(alpha = 0.2f),
                                            border = BorderStroke(0.8.dp, NeonEmeraldBright.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = "OFFICIAL",
                                                color = NeonEmeraldBright,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Full Official Facebook & Force Join in E lite Cloud",
                                        color = NeonCyan,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (isOfficialSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = NeonEmeraldBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Built-in Facebook Lite (Fast Cloud) Engine
                item {
                    val fastLiteApp = remember {
                        InstalledFacebookApp(
                            packageName = "elite_fast_lite",
                            label = "Lite (Cloud)",
                            icon = null,
                            isClone = false,
                            isLite = true,
                            isOfficial = false
                        )
                    }
                    val isLiteSelected = selectedPackage == "elite_fast_lite"
                    Surface(
                        onClick = {
                            onSelectApp(fastLiteApp)
                            onRunInsideElite(fastLiteApp, joinLinkInput)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isLiteSelected) Color(0xFF132C4A) else FbSurfaceDark,
                        border = BorderStroke(
                            1.2.dp,
                            if (isLiteSelected) NeonCyan else Color(0xFF283B5E)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("force_app_fast_lite")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(NeonCyanDeep, NeonVioletDeep)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Facebook Lite (Fast Cloud)",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Ultra-light mbasic mode for slow networks",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (isLiteSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = NeonEmeraldBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                if (installedApps.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FbSurfaceDark,
                            border = BorderStroke(1.dp, Color(0xFF23324D)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No external Facebook apps found on this device. E lite Built-in mode is active.",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(installedApps, key = { it.packageName }) { app ->
                        val isSelected = selectedPackage == app.packageName
                        Surface(
                            onClick = {
                                onSelectApp(app)
                                onRunInsideElite(app, joinLinkInput)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) Color(0xFF132C4A) else FbSurfaceDark,
                            border = BorderStroke(
                                1.2.dp,
                                if (isSelected) NeonEmeraldBright else Color(0xFF283B5E)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("force_app_${app.packageName}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(FbBlue, NeonCyanDeep)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "f",
                                                color = Color.White,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = app.label,
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (app.isOfficial) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = NeonEmerald.copy(alpha = 0.22f),
                                                    border = BorderStroke(0.8.dp, NeonEmeraldBright.copy(alpha = 0.6f))
                                                ) {
                                                    Text(
                                                        text = "Official",
                                                        color = NeonEmeraldBright,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (app.isLite) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = NeonCyan.copy(alpha = 0.22f),
                                                    border = BorderStroke(0.8.dp, NeonCyan.copy(alpha = 0.5f))
                                                ) {
                                                    Text(
                                                        text = "Lite",
                                                        color = NeonCyan,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (app.isClone) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = NeonAmber.copy(alpha = 0.22f),
                                                    border = BorderStroke(0.8.dp, NeonAmber.copy(alpha = 0.5f))
                                                ) {
                                                    Text(
                                                        text = "Clone",
                                                        color = NeonAmber,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = app.packageName,
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onSelectApp(app)
                                            onRunInsideElite(app, joinLinkInput)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (isSelected) NeonEmeraldBright else NeonCyan
                                        ),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text(
                                            text = if (isSelected) "Active" else "In E lite",
                                            color = if (isSelected) NeonEmeraldBright else NeonCyan,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }

                                    IconButton(
                                        onClick = { onOpenExternalApp(app, joinLinkInput) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("launch_external_${app.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open ${app.label}",
                                            tint = NeonViolet,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            val selectedApp = installedApps.find { it.packageName == selectedPackage }
            Surface(
                onClick = { onRunInsideElite(selectedApp, joinLinkInput) },
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("face_join_run_inside_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(FbBlue, NeonCyanDeep, NeonVioletDeep)
                            )
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = NeonAmber,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedApp != null) {
                            "Force Join (${selectedApp.label}) • ${accountCount}C"
                        } else {
                            "Force Join (Facebook Official) • ${accountCount}C"
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
