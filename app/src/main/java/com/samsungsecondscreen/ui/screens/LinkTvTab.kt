package com.samsungsecondscreen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.theme.AmberWarn
import com.samsungsecondscreen.ui.theme.CoralError
import com.samsungsecondscreen.ui.theme.ElectricBlue
import com.samsungsecondscreen.ui.theme.EmeraldLive
import com.samsungsecondscreen.ui.theme.HairlineBorder
import com.samsungsecondscreen.ui.theme.LuminousStatusDot
import com.samsungsecondscreen.ui.theme.PremiumGlassCard
import com.samsungsecondscreen.ui.theme.PremiumGradientButton
import com.samsungsecondscreen.ui.theme.PremiumIconWell
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurface
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh
import com.samsungsecondscreen.ui.theme.TextPrimary
import com.samsungsecondscreen.ui.theme.TextSecondary

@Composable
fun LinkTvTab(
    state: MainUiState,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onScanWifi: () -> Unit,
    onScanSubnet: () -> Unit,
    onAddManualIp: (String) -> Unit,
    onLinkTizenRemote: (SamsungTvDevice) -> Unit,
    onWakeTv: (SamsungTvDevice) -> Unit,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit
) {
    var showManualDialog by rememberSaveable { mutableStateOf(false) }
    var manualIpInput by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Native Wireless Screencast / Smart View / DeX Hero Glass Card
        item(key = "screencast_status", contentType = "screencast_card") {
            ScreencastStatusCard(
                state = state,
                onStartService = onStartService,
                onStopService = onStopService,
                onOpenWirelessCastSettings = onOpenWirelessCastSettings,
                onOpenDeveloperOptions = onOpenDeveloperOptions
            )
        }

        // 2. Samsung 7 Tizen Remote Discovery Header + Actions
        item(key = "discovery_header", contentType = "discovery_header") {
            Column {
                Text(
                    text = "WI-FI TIZEN PAIRING",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyAccent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Samsung 7 Tizen Remote (Wi-Fi)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.tvStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onScanWifi,
                    enabled = !state.isScanning,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SlateSurfaceHigh,
                        contentColor = SkyAccent
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Wi-Fi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onScanSubnet,
                    enabled = !state.isSubnetScanning && state.localIp != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isSubnetScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Router, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Deep Scan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showManualDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Manual TV IP", modifier = Modifier.size(18.dp))
                }
            }
        }

        // 3. Discovered Samsung TVs for Tizen Remote
        if (state.discoveredTvs.isEmpty()) {
            item(key = "empty_tvs", contentType = "empty_state_card") {
                PremiumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 22.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PremiumIconWell(tint = SkyAccent, size = 54.dp, cornerRadius = 16.dp) {
                            Icon(
                                imageVector = Icons.Default.SettingsRemote,
                                contentDescription = null,
                                tint = SkyAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (state.isScanning || state.isSubnetScanning) {
                                "Searching Wi-Fi for Samsung 7 Smart TV..."
                            } else {
                                "No Samsung TV paired for Tizen Remote"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Make sure your phone and Samsung 7 TV are on the same Wi-Fi to pair the Tizen Remote, or tap + to enter your TV IP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(
                items = state.discoveredTvs,
                key = { it.ipAddress },
                contentType = { "tv_card" }
            ) { tv ->
                SamsungTvCard(
                    tv = tv,
                    isSelected = state.selectedTv?.ipAddress == tv.ipAddress,
                    connectionState = if (state.selectedTv?.ipAddress == tv.ipAddress) {
                        state.tvConnectionState
                    } else {
                        TvConnectionState.DISCONNECTED
                    },
                    onPairRemote = { onLinkTizenRemote(tv) },
                    onWake = { onWakeTv(tv) }
                )
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = SlateSurface,
            title = { Text("Pair Tizen Remote by IP", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Find your Samsung 7 TV IP under Settings → General → Network → Network Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = manualIpInput,
                        onValueChange = { manualIpInput = it },
                        label = { Text("TV IP Address") },
                        placeholder = { Text("192.168.1.50") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (manualIpInput.isNotBlank()) {
                                    onAddManualIp(manualIpInput)
                                    showManualDialog = false
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualIp(manualIpInput)
                        showManualDialog = false
                    },
                    enabled = manualIpInput.isNotBlank()
                ) {
                    Text("Pair Remote")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ScreencastStatusCard(
    state: MainUiState,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit
) {
    val ds = state.displayState
    val statusColor = when {
        ds.isWirelessDisplayConnected -> EmeraldLive
        ds.isServiceActive -> SkyAccent
        else -> AmberWarn
    }

    PremiumGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentBorderColor = statusColor,
        contentPadding = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PremiumIconWell(tint = statusColor, size = 48.dp, cornerRadius = 15.dp) {
                Icon(
                    imageVector = if (ds.isWirelessDisplayConnected) {
                        Icons.Default.CastConnected
                    } else {
                        Icons.Default.Cast
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ds.isWirelessDisplayConnected) "LIVE WIRELESS DISPLAY" else "SMART VIEW / DEX BRIDGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (ds.isWirelessDisplayConnected) {
                        ds.connectedDisplayName ?: "Samsung TV Screencast Linked"
                    } else {
                        "Wireless Screencast Ready"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ds.connectedDisplayInfo
                        ?: "Connect your Samsung 7 TV via Smart View / Wireless Cast",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(6.dp))
            LuminousStatusDot(color = statusColor)
        }

        Spacer(Modifier.height(16.dp))

        PremiumGradientButton(
            onClick = {
                onStartService()
                onOpenWirelessCastSettings()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (ds.isWirelessDisplayConnected) {
                    "Change Wireless Screencast TV"
                } else {
                    "Connect Samsung TV Screencast (Smart View)"
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenDeveloperOptions,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Desktop Mode", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (ds.isServiceActive) {
                OutlinedButton(
                    onClick = onStopService,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pause Service", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SamsungTvCard(
    tv: SamsungTvDevice,
    isSelected: Boolean,
    connectionState: TvConnectionState,
    onPairRemote: () -> Unit,
    onWake: () -> Unit
) {
    val isConnected = isSelected && connectionState == TvConnectionState.CONNECTED
    PremiumGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentBorderColor = if (isConnected) EmeraldLive else if (isSelected) ElectricBlue else null,
        contentPadding = 14.dp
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
                PremiumIconWell(
                    tint = if (isConnected) EmeraldLive else SkyAccent,
                    size = 44.dp,
                    cornerRadius = 13.dp
                ) {
                    Icon(
                        Icons.Default.Tv,
                        contentDescription = null,
                        tint = if (isConnected) EmeraldLive else SkyAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tv.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (tv.isSeries7) {
                            Surface(
                                color = EmeraldLive.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(
                                    0.5.dp,
                                    EmeraldLive.copy(alpha = 0.4f),
                                    RoundedCornerShape(6.dp)
                                )
                            ) {
                                Text(
                                    text = "Series 7",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = tv.ipAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (tv.modelName.isNotBlank() || (isSelected && connectionState != TvConnectionState.DISCONNECTED)) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isSelected && connectionState != TvConnectionState.DISCONNECTED) {
                                when (connectionState) {
                                    TvConnectionState.CONNECTING -> "Pairing Tizen Remote..."
                                    TvConnectionState.AWAITING_TV_APPROVAL -> "Tap Allow on Samsung TV"
                                    TvConnectionState.CONNECTED -> "Tizen Remote Connected"
                                    TvConnectionState.ERROR -> "Retry Pairing"
                                    TvConnectionState.DISCONNECTED -> tv.modelName
                                }
                            } else {
                                tv.modelName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isConnected) EmeraldLive else if (isSelected) AmberWarn else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!tv.wifiMac.isNullOrBlank()) {
                    IconButton(
                        onClick = onWake,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.PowerSettingsNew,
                            contentDescription = "Wake TV",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onPairRemote,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected) EmeraldLive.copy(alpha = 0.22f) else ElectricBlue,
                        contentColor = if (isConnected) EmeraldLive else TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = if (isConnected) {
                        Modifier.border(1.dp, EmeraldLive.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    }
                ) {
                    Text(
                        text = if (isConnected) "Paired" else "Pair",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
