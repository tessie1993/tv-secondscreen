package com.samsungsecondscreen.ui.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SpeakerGroup
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.apps.OpenAppPicker
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.theme.AmberWarn
import com.samsungsecondscreen.ui.theme.ElectricBlue
import com.samsungsecondscreen.ui.theme.EmeraldLive
import com.samsungsecondscreen.ui.theme.HairlineBorder
import com.samsungsecondscreen.ui.theme.LuminousStatusDot
import com.samsungsecondscreen.ui.theme.ObsidianBg
import com.samsungsecondscreen.ui.theme.PremiumGlassCard
import com.samsungsecondscreen.ui.theme.PremiumGradientButton
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurface
import com.samsungsecondscreen.ui.theme.SlateSurfaceElevated
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh
import com.samsungsecondscreen.ui.theme.TextPrimary
import com.samsungsecondscreen.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtendWorkspaceTab(
    state: MainUiState,
    onSetSplitCount: (Int) -> Unit,
    onAssignSlotApp: (Int, LaunchableApp?) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onLaunchAllOnTv: () -> Unit,
    onLaunchSlotOnTv: (Int) -> Unit,
    onSelectAudioScreen: (Int) -> Unit,
    onSetVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onRefreshApps: () -> Unit,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    val context = LocalContext.current
    val ds = state.displayState
    val audio = state.audioState
    var pickingForSlot by rememberSaveable { mutableIntStateOf(-1) }

    val splitBounds = remember(ds.connectedDisplayWidth, ds.connectedDisplayHeight, ds.splitCount) {
        OpenAppPicker.computeSideBySideBounds(
            displayWidth = ds.connectedDisplayWidth,
            displayHeight = ds.connectedDisplayHeight,
            splitCount = ds.splitCount
        )
    }
    val activeAssignedCount = ds.slotApps.take(ds.splitCount).count { it != null }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live TV Display Telemetry Pill
        item(key = "tv_connection_status", contentType = "status_card") {
            val statusColor = if (ds.isWirelessDisplayConnected) EmeraldLive else AmberWarn
            PremiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentBorderColor = statusColor,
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
                        LuminousStatusDot(color = statusColor, size = 9.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (ds.isWirelessDisplayConnected) {
                                    ds.connectedDisplayName ?: "Samsung TV Connected"
                                } else {
                                    "Connect TV Cast / HDMI"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ds.connectedDisplayInfo
                                    ?: "Mode: ${ds.castMode.label} • Tap Cast to link your TV",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!ds.isWirelessDisplayConnected) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenWirelessCastSettings,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cast", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Multi-App Side-by-Side Workspace Inside a Miniature Samsung 7 TV Frame
        item(key = "split_selector", contentType = "split_selector_card") {
            PremiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentBorderColor = ElectricBlue,
                contentPadding = 16.dp
            ) {
                Text(
                    text = "MULTI-APP TV WORKSPACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyAccent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Side-by-Side Apps on TV",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (ds.splitCount) {
                        1 -> "1 App Fullscreen (${splitBounds[0].resolutionLabel()})"
                        2 -> "2 Apps Side-by-Side (${splitBounds[0].resolutionLabel()} each)"
                        else -> "3 Apps Side-by-Side (${splitBounds[0].resolutionLabel()} each)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SkyAccent
                )
                Spacer(Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SPLIT_COUNT_OPTIONS.forEach { (count, label) ->
                        FilterChip(
                            selected = ds.splitCount == count,
                            onClick = { onSetSplitCount(count) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                                selectedLabelColor = TextPrimary,
                                containerColor = SlateSurface,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = ds.splitCount == count,
                                borderColor = HairlineBorder,
                                selectedBorderColor = SkyAccent.copy(alpha = 0.7f)
                            ),
                            label = { Text(label, fontWeight = FontWeight.Medium) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Sleek Brushed-Dark Samsung 7 TV Bezel Preview Frame
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF0A1020), ObsidianBg)))
                            .border(
                                width = 2.dp,
                                brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (slotIdx in 0 until ds.splitCount) {
                                val app = ds.slotApps.getOrNull(slotIdx)
                                val bounds = splitBounds[slotIdx]
                                val isSoundOwner = !audio.isMuted && audio.activeSoundSlotIndex == slotIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (app != null) {
                                                Brush.verticalGradient(listOf(Color(0xFF1A2C50), Color(0xFF101B33)))
                                            } else {
                                                Brush.verticalGradient(listOf(SlateSurface, Color(0xFF0B1222)))
                                            }
                                        )
                                        .border(
                                            width = if (isSoundOwner) 1.5.dp else 1.dp,
                                            color = when {
                                                isSoundOwner -> EmeraldLive.copy(alpha = 0.85f)
                                                app != null -> SkyAccent.copy(alpha = 0.5f)
                                                else -> HairlineBorder
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            if (state.installedApps.isEmpty()) onRefreshApps()
                                            pickingForSlot = slotIdx
                                        }
                                        .padding(vertical = 10.dp, horizontal = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "Screen ${slotIdx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSoundOwner) EmeraldLive else SkyAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isSoundOwner) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "Sound Active",
                                                    tint = EmeraldLive,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if (app != null) {
                                            AppIconBox(
                                                context = context,
                                                packageName = app.packageName,
                                                modifier = Modifier.size(38.dp)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Surface(
                                                color = SlateSurfaceHigh,
                                                shape = CircleShape,
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Default.Add, contentDescription = "Pick App", tint = SkyAccent)
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "Pick App",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = bounds.resolutionLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Minimalist Samsung TV Stand Neck & Base Bar
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .background(Color(0xFF334155))
                    )
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF64748B), Color.Transparent))
                            )
                    )
                }

                Spacer(Modifier.height(16.dp))

                PremiumGradientButton(
                    onClick = onLaunchAllOnTv,
                    enabled = activeAssignedCount > 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (ds.isWirelessDisplayConnected) {
                            "Launch $activeAssignedCount App${if (activeAssignedCount == 1) "" else "s"} Side-by-Side on TV"
                        } else {
                            "Launch $activeAssignedCount App${if (activeAssignedCount == 1) "" else "s"} Split Screen"
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Per-Screen Sound Source & Audio Output Mixer Card
        item(key = "screen_audio_selector", contentType = "audio_card") {
            PremiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentBorderColor = if (!audio.isMuted) EmeraldLive else null,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PER-SCREEN SOUND CONTROL",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldLive
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Choose Active Audio Screen",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Output: ${audio.activeOutputName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAudioOutputSwitcher,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.SpeakerGroup, contentDescription = "Audio Output", tint = SkyAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Output", maxLines = 1)
                    }
                }

                Spacer(Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (slotIdx in 0 until ds.splitCount) {
                        val slotApp = ds.slotApps.getOrNull(slotIdx)
                        val selected = !audio.isMuted && audio.activeSoundSlotIndex == slotIdx
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAudioScreen(slotIdx) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldLive.copy(alpha = 0.22f),
                                selectedLabelColor = EmeraldLive,
                                selectedLeadingIconColor = EmeraldLive,
                                containerColor = SlateSurface,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = HairlineBorder,
                                selectedBorderColor = EmeraldLive.copy(alpha = 0.65f)
                            ),
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = slotApp?.let { "S${slotIdx + 1}: ${it.label}" } ?: "Sound S${slotIdx + 1}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = audio.isMuted,
                        onClick = { onSelectAudioScreen(-1) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberWarn.copy(alpha = 0.22f),
                            selectedLabelColor = AmberWarn,
                            selectedLeadingIconColor = AmberWarn,
                            containerColor = SlateSurface,
                            labelColor = TextSecondary
                        ),
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Mute All", maxLines = 1) }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onToggleMute, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (audio.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Toggle Mute",
                            tint = if (audio.isMuted) AmberWarn else EmeraldLive
                        )
                    }
                    Slider(
                        value = audio.volumePercent,
                        onValueChange = onSetVolume,
                        colors = SliderDefaults.colors(
                            thumbColor = EmeraldLive,
                            activeTrackColor = EmeraldLive,
                            inactiveTrackColor = SlateSurfaceHigh
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onTogglePlayPause,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Play/Pause", maxLines = 1)
                    }
                }
            }
        }

        // 4. Per-Slot Management Deck
        item(key = "configure_slots", contentType = "slot_config_card") {
            PremiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 16.dp
            ) {
                Text(
                    text = "SLOT CONTROLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyAccent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Configure Split Slots",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (slotIdx in 0 until ds.splitCount) {
                        val app = ds.slotApps.getOrNull(slotIdx)
                        val isSoundOwner = !audio.isMuted && audio.activeSoundSlotIndex == slotIdx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SlateSurfaceElevated)
                                .border(
                                    1.dp,
                                    if (isSoundOwner) EmeraldLive.copy(alpha = 0.55f) else HairlineBorder.copy(alpha = 0.7f),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (app != null) {
                                AppIconBox(
                                    context = context,
                                    packageName = app.packageName,
                                    modifier = Modifier.size(34.dp)
                                )
                            } else {
                                Surface(
                                    color = SlateSurface,
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Apps, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Screen ${slotIdx + 1}: ${app?.label ?: "Empty"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = splitBounds[slotIdx].resolutionLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (app != null) {
                                IconButton(
                                    onClick = { onSelectAudioScreen(slotIdx) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Sound from Screen ${slotIdx + 1}",
                                        tint = if (isSoundOwner) EmeraldLive else TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onLaunchSlotOnTv(slotIdx) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Tv, contentDescription = "Open Slot on TV", tint = SkyAccent, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (slotIdx < ds.splitCount - 1) {
                                IconButton(
                                    onClick = { onSwapSlots(slotIdx, slotIdx + 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Swap", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (state.installedApps.isEmpty()) onRefreshApps()
                                    pickingForSlot = slotIdx
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(if (app != null) "Change" else "Pick", color = SkyAccent)
                            }
                            if (app != null) {
                                IconButton(
                                    onClick = { onAssignSlotApp(slotIdx, null) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Multi-Window & Peripheral Shortcuts
        item(key = "multi_window_helper", contentType = "helper_card") {
            PremiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 16.dp
            ) {
                Text(
                    text = "MULTI-WINDOW SETUP",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyAccent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Run 2–3 Apps Side-by-Side on TV",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.isFreeformFlagEnabled) {
                        "Desktop / Freeform multi-window is active! Use the Mouse tab to glide the cursor, click, and scroll across all 1, 2, or 3 apps."
                    } else {
                        "For 2–3 apps side-by-side on OPPO/OnePlus/Android Wireless Cast, enable 'Enable freeform windows on secondary display' in Developer Options — or switch Cast mode to Mirror Split."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenDeveloperOptions,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Multi-Window", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenBluetoothSettings,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Bluetooth", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (pickingForSlot in 0..2) {
        AppPickerDialog(
            context = context,
            slotNumber = pickingForSlot + 1,
            recentApps = state.recentApps,
            allApps = state.installedApps,
            isLoading = state.isLoadingApps,
            onDismiss = { pickingForSlot = -1 },
            onRefresh = onRefreshApps,
            onPick = { app ->
                onAssignSlotApp(pickingForSlot, app)
                pickingForSlot = -1
            }
        )
    }
}

private val SPLIT_COUNT_OPTIONS = listOf(
    1 to "1 App",
    2 to "2 Split Apps",
    3 to "3 Split Apps"
)

@Composable
private fun AppIconBox(
    context: Context,
    packageName: String,
    modifier: Modifier = Modifier
) {
    val cached = remember(packageName) { OpenAppPicker.getCachedAppIcon(packageName, 96) }
    val iconBitmap = cached ?: produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            OpenAppPicker.loadAppIconImageBitmap(context, packageName, 96)
        }
    }.value

    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(10.dp))
        )
    } else {
        Surface(
            color = SlateSurfaceHigh,
            shape = RoundedCornerShape(10.dp),
            modifier = modifier
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Apps, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun AppPickerDialog(
    context: Context,
    slotNumber: Int,
    recentApps: List<LaunchableApp>,
    allApps: List<LaunchableApp>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onPick: (LaunchableApp) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(allApps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pick App for Screen $slotNumber", fontWeight = FontWeight.Bold)
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Apps", tint = SkyAccent)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search your apps...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching apps found",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (query.isBlank() && recentApps.isNotEmpty()) {
                            item(key = "recent_header", contentType = "section_header") {
                                Text(
                                    text = "Recently Picked / Open Apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkyAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            items(
                                items = recentApps,
                                key = { "recent_${it.packageName}" },
                                contentType = { "app_row" }
                            ) { app ->
                                AppPickerItemRow(context = context, app = app, onClick = { onPick(app) })
                            }
                            item(key = "all_apps_header", contentType = "section_header") {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "All Installed Apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        items(
                            items = filtered,
                            key = { it.packageName },
                            contentType = { "app_row" }
                        ) { app ->
                            AppPickerItemRow(context = context, app = app, onClick = { onPick(app) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AppPickerItemRow(
    context: Context,
    app: LaunchableApp,
    onClick: () -> Unit
) {
    Surface(
        color = SlateSurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HairlineBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconBox(context = context, packageName = app.packageName, modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
