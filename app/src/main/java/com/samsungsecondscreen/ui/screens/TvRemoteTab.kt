package com.samsungsecondscreen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samsungsecondscreen.tv.SamsungRemoteKey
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
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurface
import com.samsungsecondscreen.ui.theme.SlateSurfaceElevated
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh
import com.samsungsecondscreen.ui.theme.TextPrimary
import com.samsungsecondscreen.ui.theme.TextSecondary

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
    val statusColor = if (isConnected) EmeraldLive else AmberWarn

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Glass Telemetry Header Card
        PremiumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = if (isConnected) EmeraldLive else null
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SAMSUNG ONE REMOTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyAccent
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.selectedTv?.displayTitle ?: "Samsung 7 Tizen Remote",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.tvStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isConnected) EmeraldLive else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                LuminousStatusDot(color = statusColor)
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PremiumGradientButton(
                    onClick = onOpenWirelessCast,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Tv, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cast TV", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = onOpenBluetoothSettings,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SlateSurfaceHigh,
                        contentColor = TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("Mouse/KB", maxLines = 1)
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnectTv,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text("Unlink", maxLines = 1)
                    }
                } else if (state.selectedTv != null) {
                    FilledTonalButton(
                        onClick = onReconnectTv,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text("Retry", maxLines = 1)
                    }
                }
            }
        }

        // 2. Sculpted Top Control Pill Row: Power, Source, Home
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.POWER) },
                enabled = isConnected,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = CoralError.copy(alpha = 0.20f),
                    contentColor = CoralError,
                    disabledContainerColor = SlateSurface,
                    disabledContentColor = TextSecondary.copy(alpha = 0.4f)
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.weight(0.8f)
            ) {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = "Power")
            }
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.SOURCE) },
                enabled = isConnected,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SlateSurfaceElevated,
                    contentColor = TextPrimary
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.weight(1.1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.Input, contentDescription = "Source", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Source", maxLines = 1)
            }
            FilledTonalButton(
                onClick = { onSendKey(SamsungRemoteKey.HOME) },
                enabled = isConnected,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SlateSurfaceElevated,
                    contentColor = TextPrimary
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.weight(1.1f)
            ) {
                Icon(Icons.Default.Home, contentDescription = "Home", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Home", maxLines = 1)
            }
        }

        // 3. Hardware-Inspired Circular Metallic D-Pad Ring
        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1D2C4D), Color(0xFF0E1629), Color(0xFF090F1E))
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.22f), ElectricBlue.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))
                    ),
                    shape = CircleShape
                )
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            // Inner subtle ring bezel
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape)
            )

            // Up
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.UP) },
                enabled = isConnected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(62.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up", modifier = Modifier.size(34.dp))
            }

            // Down
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.DOWN) },
                enabled = isConnected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(62.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(34.dp))
            }

            // Left
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.LEFT) },
                enabled = isConnected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(62.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(34.dp))
            }

            // Right
            FilledTonalIconButton(
                onClick = { onSendKey(SamsungRemoteKey.RIGHT) },
                enabled = isConnected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(62.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(34.dp))
            }

            // Center Luminous OK Disc
            Button(
                onClick = { onSendKey(SamsungRemoteKey.ENTER) },
                enabled = isConnected,
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = SlateSurface,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(
                        if (isConnected) {
                            Brush.radialGradient(listOf(SkyAccent, ElectricBlue, Color(0xFF1D4ED8)))
                        } else {
                            Brush.radialGradient(listOf(SlateSurfaceHigh, SlateSurface))
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isConnected) Color.White.copy(alpha = 0.35f) else HairlineBorder,
                        shape = CircleShape
                    )
            ) {
                Text("OK", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        // 4. Tactile Back + Unified Volume Rocker Deck
        PremiumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            contentPadding = 12.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { onSendKey(SamsungRemoteKey.RETURN) },
                    enabled = isConnected,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SlateSurfaceHigh,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back")
                }

                // Sculpted Volume Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SlateSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { onSendKey(SamsungRemoteKey.VOL_DOWN) },
                        enabled = isConnected,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume Down")
                    }
                    FilledTonalIconButton(
                        onClick = { onSendKey(SamsungRemoteKey.MUTE) },
                        enabled = isConnected,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = SlateSurfaceHigh,
                            contentColor = SkyAccent
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(
                        onClick = { onSendKey(SamsungRemoteKey.VOL_UP) },
                        enabled = isConnected,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume Up")
                    }
                }
            }
        }

        // 5. Sleek Media Transport Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple(SamsungRemoteKey.PLAY, Icons.Default.PlayArrow, "Play"),
                Triple(SamsungRemoteKey.PAUSE, Icons.Default.Pause, "Pause"),
                Triple(SamsungRemoteKey.STOP, Icons.Default.Stop, "Stop")
            ).forEach { (key, icon, label) ->
                OutlinedButton(
                    onClick = { onSendKey(key) },
                    enabled = isConnected,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(icon, contentDescription = label, tint = if (isConnected) SkyAccent else TextSecondary)
                }
            }
        }
    }
}
