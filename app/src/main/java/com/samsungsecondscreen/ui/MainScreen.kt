package com.samsungsecondscreen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.ui.screens.ExtendWorkspaceTab
import com.samsungsecondscreen.ui.screens.LinkTvTab
import com.samsungsecondscreen.ui.screens.TrackpadTab
import com.samsungsecondscreen.ui.screens.TvRemoteTab
import com.samsungsecondscreen.ui.theme.CoralError
import com.samsungsecondscreen.ui.theme.ElectricBlue

private val NavItems = listOf(
    "Split Apps" to Icons.Default.ViewColumn,
    "Trackpad" to Icons.Default.TouchApp,
    "Screencast" to Icons.Default.CastConnected,
    "Remote" to Icons.Default.SettingsRemote
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: SecondScreenViewModel,
    onOpenWirelessCastSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Tv secondscreen",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavItems.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val bannerMsg = uiState.displayState.lastError ?: uiState.launchFeedback
            val isError = uiState.displayState.lastError != null
            if (!bannerMsg.isNullOrBlank()) {
                Surface(
                    color = if (isError) CoralError.copy(alpha = 0.22f) else ElectricBlue.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bannerMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::dismissBanner) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White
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
                            onLaunchAllOnTv = viewModel::launchAllSplitAppsOnTv,
                            onLaunchSlotOnTv = viewModel::launchSingleSlotOnTv,
                            onToggleStandbyDock = viewModel::setStandbyDockEnabled,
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
                            onPrimaryClick = viewModel::trackpadPrimaryClick,
                            onSecondaryClickOrBack = viewModel::trackpadSecondaryClickOrBack,
                            onSwipeDirection = viewModel::trackpadSwipeDirection,
                            onScrollVertical = viewModel::trackpadScrollVertical,
                            onSendHome = { viewModel.sendRemoteKey(SamsungRemoteKey.HOME) },
                            onSendKeyboardText = viewModel::sendTvKeyboardText,
                            onSendEnter = { viewModel.sendRemoteKey(SamsungRemoteKey.ENTER) },
                            onReconnectTv = viewModel::reconnectSelectedTv
                        )

                        2 -> LinkTvTab(
                            state = uiState,
                            onStartService = viewModel::startScreencastService,
                            onStopService = viewModel::stopScreencastService,
                            onScanWifi = viewModel::scanForSamsungTvs,
                            onScanSubnet = viewModel::scanSubnetForSamsungTvs,
                            onAddManualIp = viewModel::addManualTvIp,
                            onLinkTizenRemote = viewModel::linkTizenRemote,
                            onWakeTv = viewModel::wakeTv,
                            onOpenWirelessCastSettings = onOpenWirelessCastSettings,
                            onOpenDeveloperOptions = onOpenDeveloperOptions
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
