package com.samsungsecondscreen.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.theme.CoralError
import com.samsungsecondscreen.ui.theme.EmeraldLive

@Composable
fun TvRemoteTab(
    state: MainUiState,
    onSendKey: (SamsungRemoteKey) -> Unit,
    onOpenWirelessCast: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onReconnectTv: () -> Unit,
    onDisconnectTv: () -> Unit
) {
    val isConnected = state.tvConnectionState == TvConnectionState.CONNECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = state.selectedTv?.displayTitle ?: "Samsung 7 Tizen Remote",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.tvStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isConnected) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenWirelessCast,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cast TV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onOpenBluetoothSettings,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Mouse/KB", maxLines = 1)
                    }
                    if (isConnected) {
                        OutlinedButton(
                            onClick = onDisconnectTv,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Unlink", maxLines = 1)
                        }
                    } else if (state.selectedTv != null) {
                        FilledTonalButton(
                            onClick = onReconnectTv,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Retry", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Top Control Row: Power, Source, Home
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.POWER) },
                enabled = isConnected,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = CoralError.copy(alpha = 0.22f))
            ) {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = "Power", tint = CoralError)
            }
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.SOURCE) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.Input, contentDescription = "Source")
                Spacer(Modifier.width(4.dp))
                Text("Source")
            }
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.HOME) },
                enabled = isConnected
            ) {
                Icon(Icons.Default.Home, contentDescription = "Home")
                Spacer(Modifier.width(4.dp))
                Text("Home")
            }
        }

        // D-Pad Cluster
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onSendKey(SamsungRemoteKey.UP) },
                    enabled = isConnected,
                    modifier = Modifier.size(58.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up", modifier = Modifier.size(32.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { onSendKey(SamsungRemoteKey.LEFT) },
                        enabled = isConnected,
                        modifier = Modifier.size(58.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(32.dp))
                    }
                    Button(
                        onClick = { onSendKey(SamsungRemoteKey.ENTER) },
                        enabled = isConnected,
                        shape = CircleShape,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Text("OK", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalIconButton(
                        onClick = { onSendKey(SamsungRemoteKey.RIGHT) },
                        enabled = isConnected,
                        modifier = Modifier.size(58.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(32.dp))
                    }
                }
                FilledTonalIconButton(
                    onClick = { onSendKey(SamsungRemoteKey.DOWN) },
                    enabled = isConnected,
                    modifier = Modifier.size(58.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(32.dp))
                }
            }
        }

        // Back + Volume Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.RETURN) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(Modifier.width(4.dp))
                Text("Back")
            }
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.VOL_DOWN) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume Down")
            }
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.MUTE) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute")
            }
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.VOL_UP) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume Up")
            }
        }

        // Playback controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            OutlinedButton(
                onClick = { onSendKey(SamsungRemoteKey.PLAY) },
                enabled = isConnected
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play")
            }
            OutlinedButton(
                onClick = { onSendKey(SamsungRemoteKey.PAUSE) },
                enabled = isConnected
            ) {
                Icon(Icons.Default.Pause, contentDescription = "Pause")
            }
            OutlinedButton(
                onClick = { onSendKey(SamsungRemoteKey.STOP) },
                enabled = isConnected
            ) {
                Icon(Icons.Default.Stop, contentDescription = "Stop")
            }
        }
    }
}
