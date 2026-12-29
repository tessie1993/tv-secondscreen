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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh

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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Native Wireless Screencast / Smart View / DeX Card
        item(key = "screencast_status", contentType = "screencast_card") {
            ScreencastStatusCard(
                state = state,
                onStartService = onStartService,
                onStopService = onStopService,
                onOpenWirelessCastSettings = onOpenWirelessCastSettings,
                onOpenDeveloperOptions = onOpenDeveloperOptions
            )
        }

        // 2. Samsung 7 Tizen Remote Discovery Header
        item(key = "discovery_header", contentType = "discovery_header") {
            Column {
                Text(
                    text = "Samsung 7 Tizen Remote (Wi-Fi)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.tvStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onScanWifi,
                    enabled = !state.isScanning,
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

                OutlinedButton(onClick = { showManualDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Manual TV IP", modifier = Modifier.size(18.dp))
                }
            }
        }

        // 3. Discovered Samsung TVs for Tizen Remote
        if (state.discoveredTvs.isEmpty()) {
            item(key = "empty_tvs", contentType = "empty_state_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsRemote,
                            contentDescription = null,
                            tint = SkyAccent,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (state.isScanning || state.isSubnetScanning) {
                                "Searching Wi-Fi for Samsung 7 Smart TV..."
                            } else {
                                "No Samsung TV paired for Tizen Remote"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Make sure your phone and Samsung 7 TV are on the same Wi-Fi to pair the Tizen Remote, or tap + to enter your TV IP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            title = { Text("Pair Tizen Remote by IP") },
            text = {
                Column {
                    Text(
                        text = "Find your Samsung 7 TV IP under Settings → General → Network → Network Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = manualIpInput,
                        onValueChange = { manualIpInput = it },
                        label = { Text("TV IP Address") },
                        placeholder = { Text("192.168.1.50") },
                        singleLine = true,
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

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (ds.isWirelessDisplayConnected) {
                                Icons.Default.CastConnected
                            } else {
                                Icons.Default.Cast
                            },
                            contentDescription = null,
                            tint = statusColor
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ds.isWirelessDisplayConnected) {
                            ds.connectedDisplayName ?: "Samsung TV Screencast Linked"
                        } else {
                            "Wireless Screencast Ready"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ds.connectedDisplayInfo
                            ?: "Connect your Samsung 7 TV via Smart View / Wireless Cast",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }

            Spacer(Modifier.height(14.dp))

            Button(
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDeveloperOptions,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Desktop Mode", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (ds.isServiceActive) {
                    OutlinedButton(
                        onClick = onStopService,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pause Service", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) SlateSurfaceHigh else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) ElectricBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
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
                Surface(
                    color = ElectricBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = SkyAccent)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tv.displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (tv.isSeries7) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = EmeraldLive.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Series 7",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildList {
                            if (tv.modelName.isNotBlank()) add(tv.modelName)
                            add(tv.ipAddress)
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected && connectionState != TvConnectionState.DISCONNECTED) {
                        Text(
                            text = when (connectionState) {
                                TvConnectionState.CONNECTING -> "Pairing Tizen Remote..."
                                TvConnectionState.AWAITING_TV_APPROVAL -> "Tap Allow on Samsung TV"
                                TvConnectionState.CONNECTED -> "Tizen Remote Connected"
                                TvConnectionState.ERROR -> "Retry Pairing"
                                TvConnectionState.DISCONNECTED -> ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (connectionState == TvConnectionState.CONNECTED) EmeraldLive else AmberWarn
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onPairRemote,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isSelected && connectionState == TvConnectionState.CONNECTED) "Paired" else "Pair",
                        maxLines = 1
                    )
                }
            }
        }
    }
}
