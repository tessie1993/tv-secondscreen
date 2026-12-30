package com.samsungsecondscreen.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.screens.ExtendWorkspaceTab
import com.samsungsecondscreen.ui.screens.LinkTvTab
import com.samsungsecondscreen.ui.screens.TrackpadTab
import com.samsungsecondscreen.ui.screens.TvRemoteTab
import com.samsungsecondscreen.ui.theme.AmberWarn
import com.samsungsecondscreen.ui.theme.CoralError
import com.samsungsecondscreen.ui.theme.ElectricBlue
import com.samsungsecondscreen.ui.theme.EmeraldLive
import com.samsungsecondscreen.ui.theme.HairlineBorder
import com.samsungsecondscreen.ui.theme.MidnightBg
import com.samsungsecondscreen.ui.theme.ObsidianBg
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurface
import com.samsungsecondscreen.ui.theme.SlateSurfaceElevated
import com.samsungsecondscreen.ui.theme.TextPrimary
import com.samsungsecondscreen.ui.theme.TextSecondary

private val NavItems = listOf(
    "Split Apps" to Icons.Default.ViewColumn,
    "Mouse" to Icons.Default.Mouse,
    "Cast" to Icons.Default.CastConnected,
    "Remote" to Icons.Default.SettingsRemote
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: SecondScreenViewModel,
    hostActivity: Activity?,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onRequestBluetoothHidPermission: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()

    val isCastLive = uiState.displayState.isWirelessDisplayConnected
    val isRemoteLive = uiState.tvConnectionState == TvConnectionState.CONNECTED

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            Column(modifier = Modifier.background(ObsidianBg)) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(ElectricBlue, SkyAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tv secondscreen",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "SAMSUNG 7 STUDIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyAccent.copy(alpha = 0.85f)
                                )
                            }
                        }
                    },
                    actions = {
                        Row(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SlateSurface)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniStatusBadge(label = "Cast", active = isCastLive)
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(10.dp)
                                    .background(HairlineBorder)
                            )
                            MiniStatusBadge(label = "TV", active = isRemoteLive)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = TextPrimary
                    )
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(MidnightBg)) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                NavigationBar(
                    containerColor = MidnightBg,
                    tonalElevation = 0.dp
                ) {
                    NavItems.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SkyAccent,
                                selectedTextColor = SkyAccent,
                                indicatorColor = ElectricBlue.copy(alpha = 0.22f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = listOf(ObsidianBg, MidnightBg, ObsidianBg)))
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val bannerMsg = uiState.displayState.lastError ?: uiState.launchFeedback
            val isError = uiState.displayState.lastError != null
            if (!bannerMsg.isNullOrBlank()) {
                val accent = if (isError) CoralError else SkyAccent
                Surface(
                    color = SlateSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = bannerMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::dismissBanner) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                stateHolder.SaveableStateProvider(selectedTab) {
                    when (selectedTab) {
                        0 -> ExtendWorkspaceTab(
                            state = uiState,
                            onSetSplitCount = viewModel::setSplitCount,
                            onAssignSlotApp = viewModel::assignSlotApp,
                            onSwapSlots = viewModel::swapSlots,
                            onLaunchAllOnTv = { viewModel.launchAllSplitAppsOnTv(hostActivity) },
                            onLaunchSlotOnTv = { slot -> viewModel.launchSingleSlotOnTv(slot, hostActivity) },
                            onSelectAudioScreen = { slot -> viewModel.selectAudioScreen(slot, hostActivity) },
                            onSetVolume = viewModel::setMediaVolume,
                            onToggleMute = viewModel::toggleMediaMute,
                            onTogglePlayPause = viewModel::toggleMediaPlayPause,
                            onOpenAudioOutputSwitcher = onOpenAudioOutputSwitcher,
                            onRefreshApps = viewModel::loadLaunchableApps,
                            onOpenWirelessCastSettings = onOpenWirelessCastSettings,
                            onOpenDeveloperOptions = onOpenDeveloperOptions,
                            onOpenBluetoothSettings = onOpenBluetoothSettings
                        )

                        1 -> TrackpadTab(
                            state = uiState,
                            cursorStateFlow = viewModel.cursorState,
                            onSetTrackpadMode = viewModel::setTrackpadMode,
                            onSetSensitivity = viewModel::setTrackpadSensitivity,
                            onMovePointer = viewModel::moveTrackpadPointer,
                            onRecenterPointer = viewModel::recenterTrackpadPointer,
                            onFocusScreenPointer = viewModel::focusScreenPointer,
                            onSelectAudioScreen = { slot -> viewModel.selectAudioScreen(slot, hostActivity) },
                            onPrimaryClick = viewModel::trackpadPrimaryClick,
                            onSecondaryClickOrBack = viewModel::trackpadSecondaryClickOrBack,
                            onSwipeDirection = viewModel::trackpadSwipeDirection,
                            onScrollVertical = viewModel::trackpadScrollVertical,
                            onSendHome = viewModel::trackpadHomeAction,
                            onSendKeyboardText = viewModel::sendTvKeyboardText,
                            onSendEnter = { viewModel.sendRemoteKey(SamsungRemoteKey.ENTER) },
                            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                            onRequestBluetoothHid = onRequestBluetoothHidPermission,
                            onConnectBtHost = viewModel::connectBluetoothHidHost,
                            onDisconnectBtHost = viewModel::disconnectBluetoothHidHost,
                            onReconnectTv = viewModel::reconnectSelectedTv
                        )

                        2 -> LinkTvTab(
                            state = uiState,
                            onStartService = viewModel::startScreencastService,
                            onStopService = viewModel::stopScreencastService,
                            onSetCastMode = viewModel::setCastMode,
                            onSelectCastRoute = viewModel::selectCastRoute,
                            onDisconnectCastRoute = viewModel::disconnectCastRoute,
                            onScanWifi = viewModel::scanForSamsungTvs,
                            onScanSubnet = viewModel::scanSubnetForSamsungTvs,
                            onAddManualIp = viewModel::addManualTvIp,
                            onLinkTizenRemote = viewModel::linkTizenRemote,
                            onWakeTv = viewModel::wakeTv,
                            onOpenWirelessCastSettings = onOpenWirelessCastSettings,
                            onOpenDeveloperOptions = onOpenDeveloperOptions,
                            onOpenAudioOutputSwitcher = onOpenAudioOutputSwitcher
                        )

                        3 -> TvRemoteTab(
                            state = uiState,
                            onSendKey = viewModel::sendRemoteKey,
                            onOpenWirelessCast = onOpenWirelessCastSettings,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onReconnectTv = viewModel::reconnectSelectedTv,
                            onDisconnectTv = viewModel::disconnectTv
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatusBadge(label: String, active: Boolean) {
    val dotColor = if (active) EmeraldLive else AmberWarn.copy(alpha = 0.75f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) TextPrimary else TextSecondary
        )
    }
}
