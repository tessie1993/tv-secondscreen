package com.samsungsecondscreen.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh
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
    onToggleStandbyDock: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    val context = LocalContext.current
    val ds = state.displayState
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. TV Display Connection Status Pill + Quick Cast CTA
        item(key = "tv_connection_status", contentType = "status_card") {
            val statusColor = if (ds.isWirelessDisplayConnected) EmeraldLive else AmberWarn
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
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
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (ds.isWirelessDisplayConnected) {
                                    ds.connectedDisplayName ?: "Samsung TV Connected"
                                } else {
                                    "Connect TV Screencast / DeX"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ds.connectedDisplayInfo
                                    ?: "Connect via Smart View / Wireless Cast to place real apps on TV",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!ds.isWirelessDisplayConnected) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenWirelessCastSettings,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cast")
                        }
                    }
                }
            }
        }

        // 2. Multi-App Side-by-Side Split Selector (1 / 2 / 3 Apps)
        item(key = "split_selector", contentType = "split_selector_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Side-by-Side Apps on TV",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when (ds.splitCount) {
                            1 -> "1 App Fullscreen (${splitBounds[0].resolutionLabel()})"
                            2 -> "2 Apps Split Screen (${splitBounds[0].resolutionLabel()} each)"
                            else -> "3 Apps Side-by-Side Portrait (${splitBounds[0].resolutionLabel()} each)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SkyAccent
                    )
                    Spacer(Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SPLIT_COUNT_OPTIONS.forEach { (count, label) ->
                            FilterChip(
                                selected = ds.splitCount == count,
                                onClick = { onSetSplitCount(count) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Visual Side-by-Side Preview Bar of Assigned Apps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (slotIdx in 0 until ds.splitCount) {
                            val app = ds.slotApps.getOrNull(slotIdx)
                            val bounds = splitBounds[slotIdx]
                            Surface(
                                color = SlateSurfaceHigh,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = 1.dp,
                                        color = if (app != null) ElectricBlue.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (state.installedApps.isEmpty()) onRefreshApps()
                                        pickingForSlot = slotIdx
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Screen ${slotIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    if (app != null) {
                                        AppIconBox(
                                            context = context,
                                            packageName = app.packageName,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = CircleShape,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Add, contentDescription = "Pick App", tint = SkyAccent)
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Pick App",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = bounds.resolutionLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Primary Action: Launch All Picked Apps Side-by-Side on TV!
                    Button(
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Per-Slot Management Rows (Change, Focus/Open on TV, Swap, Clear)
        item(key = "configure_slots", contentType = "slot_config_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Configure Split Slots",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    for (slotIdx in 0 until ds.splitCount) {
                        val app = ds.slotApps.getOrNull(slotIdx)
                        Surface(
                            color = SlateSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp),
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
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = splitBounds[slotIdx].resolutionLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (app != null) {
                                    IconButton(onClick = { onLaunchSlotOnTv(slotIdx) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Default.Tv, contentDescription = "Open Slot on TV", tint = EmeraldLive, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (slotIdx < ds.splitCount - 1) {
                                    IconButton(
                                        onClick = { onSwapSlots(slotIdx, slotIdx + 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap", modifier = Modifier.size(18.dp))
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        if (state.installedApps.isEmpty()) onRefreshApps()
                                        pickingForSlot = slotIdx
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(if (app != null) "Change" else "Pick")
                                }
                                if (app != null) {
                                    IconButton(
                                        onClick = { onAssignSlotApp(slotIdx, null) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TV Standby Slot Preview",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Auto-hides when apps launch so real apps are unobstructed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = ds.showStandbyDockOnTv,
                            onCheckedChange = onToggleStandbyDock
                        )
                    }
                }
            }
        }

        // 4. Full TV Control & Multi-Window Readiness Helper
        item(key = "multi_window_helper", contentType = "helper_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Use Your Apps Fully on Samsung TV",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.isFreeformFlagEnabled) {
                            "Freeform / Desktop multi-window is enabled. Pair a Bluetooth mouse/keyboard or use your Samsung DeX / Smart View Touchpad + Tizen Remote to control every open app on TV."
                        } else {
                            "For 2–3 real apps side-by-side on TV, connect via Samsung Wireless DeX OR enable 'Enable freeform windows on secondary display' in Developer Options. Use a Bluetooth mouse/keyboard or DeX Touchpad to interact fully inside every app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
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
                            Text("Multi-Window", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenBluetoothSettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mouse / KB", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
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
    context: android.content.Context,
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
    context: android.content.Context,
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
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pick App for Screen $slotNumber")
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Apps")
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    context: android.content.Context,
    app: LaunchableApp,
    onClick: () -> Unit
) {
    Surface(
        color = SlateSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
