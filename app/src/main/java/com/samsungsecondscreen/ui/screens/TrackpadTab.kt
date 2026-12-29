package com.samsungsecondscreen.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.theme.AmberWarn
import com.samsungsecondscreen.ui.theme.CyanGlow
import com.samsungsecondscreen.ui.theme.ElectricBlue
import com.samsungsecondscreen.ui.theme.EmeraldLive
import com.samsungsecondscreen.ui.theme.HairlineBorder
import com.samsungsecondscreen.ui.theme.LuminousStatusDot
import com.samsungsecondscreen.ui.theme.PremiumGradientButton
import com.samsungsecondscreen.ui.theme.SkyAccent
import com.samsungsecondscreen.ui.theme.SlateSurface
import com.samsungsecondscreen.ui.theme.SlateSurfaceElevated
import com.samsungsecondscreen.ui.theme.SlateSurfaceHigh
import com.samsungsecondscreen.ui.theme.TextPrimary
import com.samsungsecondscreen.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun TrackpadTab(
    state: MainUiState,
    cursorStateFlow: StateFlow<CursorState>,
    onSetTrackpadMode: (TrackpadMode) -> Unit,
    onSetSensitivity: (Float) -> Unit,
    onMovePointer: (Float, Float) -> Unit,
    onRecenterPointer: () -> Unit,
    onPrimaryClick: () -> Unit,
    onSecondaryClickOrBack: () -> Unit,
    onSwipeDirection: (SamsungRemoteKey) -> Unit,
    onScrollVertical: (Float) -> Unit,
    onSendHome: () -> Unit,
    onSendKeyboardText: (String) -> Unit,
    onSendEnter: () -> Unit,
    onReconnectTv: () -> Unit
) {
    var keyboardText by rememberSaveable { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    val ds = state.displayState

    val currentMode by rememberUpdatedState(state.trackpadMode)
    val currentMove by rememberUpdatedState(onMovePointer)
    val currentClick by rememberUpdatedState(onPrimaryClick)
    val currentBack by rememberUpdatedState(onSecondaryClickOrBack)
    val currentSwipe by rememberUpdatedState(onSwipeDirection)
    val currentScroll by rememberUpdatedState(onScrollVertical)

    val isTvConnected = state.tvConnectionState == TvConnectionState.CONNECTED
    val statusColor = if (isTvConnected) EmeraldLive else AmberWarn
    val statusText = when {
        isTvConnected -> "${state.selectedTv?.displayTitle ?: "Samsung TV"} • ${state.trackpadMode.label} Active"
        state.selectedTv != null -> "Tizen Remote disconnected — tap Retry"
        else -> "Pair your Samsung 7 TV in Screencast tab"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Glass Header & Telemetry Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Samsung TV Trackpad",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(0.75.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LuminousStatusDot(color = statusColor, size = 6.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            if (!isTvConnected && state.selectedTv != null) {
                FilledTonalButton(
                    onClick = onReconnectTv,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Retry", maxLines = 1)
                }
            } else if (state.trackpadMode == TrackpadMode.TV_POINTER) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRecenterPointer()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.CenterFocusWeak, contentDescription = "Center", tint = SkyAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Center", maxLines = 1)
                }
            }
        }

        // Mode Toggle + Precision Sensitivity Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrackpadMode.entries.forEach { mode ->
                val selected = state.trackpadMode == mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetTrackpadMode(mode)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary,
                        selectedLeadingIconColor = SkyAccent,
                        containerColor = SlateSurface,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = HairlineBorder,
                        selectedBorderColor = SkyAccent.copy(alpha = 0.65f)
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = if (mode == TrackpadMode.TV_POINTER) Icons.Default.Mouse else Icons.Default.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(mode.label, maxLines = 1) }
                )
            }
            if (state.trackpadMode == TrackpadMode.TV_POINTER) {
                Spacer(Modifier.width(4.dp))
                Slider(
                    value = state.trackpadSensitivity,
                    onValueChange = onSetSensitivity,
                    valueRange = 0.5f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = SkyAccent,
                        activeTrackColor = ElectricBlue,
                        inactiveTrackColor = SlateSurfaceHigh
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Precision Glass Trackpad Deck + Sculpted Right-Edge Scroll Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 140.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF172544), Color(0xFF0D162B), Color(0xFF090F1E))
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            if (isTvConnected) {
                                listOf(SkyAccent.copy(alpha = 0.65f), ElectricBlue.copy(alpha = 0.25f), Color.White.copy(alpha = 0.06f))
                            } else {
                                listOf(HairlineBorder, HairlineBorder.copy(alpha = 0.35f))
                            }
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .pointerInput(Unit) {
                        val tapTravelLimitPx = 14.dp.toPx()
                        val swipeStepPx = 56.dp.toPx()
                        val scrollStepPx = 38.dp.toPx()
                        val wobblePx = 3f
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downTimeMs = firstDown.uptimeMillis
                            var totalTravel = 0f
                            var moved = false
                            var maxPointers = 1
                            var multiTouchActive = false
                            var swipeAccumX = 0f
                            var swipeAccumY = 0f
                            var scrollAccumY = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size > maxPointers) maxPointers = pressed.size
                                if (pressed.size >= 2) multiTouchActive = true

                                if (pressed.isEmpty()) {
                                    val elapsed = (event.changes.firstOrNull()?.uptimeMillis ?: downTimeMs) - downTimeMs
                                    if (totalTravel < tapTravelLimitPx && elapsed < 280L) {
                                        if (maxPointers >= 2) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentBack()
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentClick()
                                        }
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    var avgDy = 0f
                                    for (i in pressed.indices) {
                                        val change = pressed[i]
                                        val delta = change.positionChange()
                                        avgDy += delta.y
                                        totalTravel += hypot(delta.x, delta.y)
                                        change.consume()
                                    }
                                    avgDy /= pressed.size
                                    scrollAccumY += avgDy
                                    if (abs(scrollAccumY) >= scrollStepPx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentScroll(scrollAccumY)
                                        scrollAccumY = 0f
                                    }
                                } else if (!multiTouchActive) {
                                    val change = pressed[0]
                                    val delta = change.positionChange()
                                    val dist = hypot(delta.x, delta.y)
                                    totalTravel += dist
                                    if (moved || totalTravel > wobblePx) {
                                        moved = true
                                        change.consume()
                                        if (currentMode == TrackpadMode.TV_POINTER) {
                                            if (size.width > 0 && size.height > 0) {
                                                currentMove(delta.x / size.width, delta.y / size.height)
                                            }
                                        } else {
                                            swipeAccumX += delta.x
                                            swipeAccumY += delta.y
                                            if (abs(swipeAccumX) >= swipeStepPx || abs(swipeAccumY) >= swipeStepPx) {
                                                val key = if (abs(swipeAccumX) > abs(swipeAccumY)) {
                                                    if (swipeAccumX > 0f) SamsungRemoteKey.RIGHT else SamsungRemoteKey.LEFT
                                                } else {
                                                    if (swipeAccumY > 0f) SamsungRemoteKey.DOWN else SamsungRemoteKey.UP
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentSwipe(key)
                                                swipeAccumX = 0f
                                                swipeAccumY = 0f
                                            }
                                        }
                                    }
                                } else {
                                    pressed[0].consume()
                                }
                            }
                        }
                    }
            ) {
                TrackpadCanvasLeaf(
                    cursorStateFlow = cursorStateFlow,
                    trackpadMode = state.trackpadMode,
                    splitCount = ds.splitCount
                )
            }

            // Sculpted Right-Edge Vertical Scroll Rail
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(listOf(SlateSurfaceElevated, SlateSurface))
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), HairlineBorder.copy(alpha = 0.5f))),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .pointerInput(Unit) {
                        val scrollStepPx = 32.dp.toPx()
                        var accumY = 0f
                        detectDragGestures(
                            onDragStart = { accumY = 0f },
                            onDragEnd = { accumY = 0f },
                            onDragCancel = { accumY = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            accumY += dragAmount.y
                            if (abs(accumY) >= scrollStepPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentScroll(accumY)
                                accumY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.verticalGradient(listOf(SkyAccent.copy(alpha = 0.15f), SkyAccent, SkyAccent.copy(alpha = 0.15f)))
                            )
                    )
                    Text(
                        text = "Scroll",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // 3. Physical-Feel Mouse / Navigation Deck
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PremiumGradientButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPrimaryClick()
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(
                    text = if (state.trackpadMode == TrackpadMode.TV_POINTER) "Left Click" else "OK / Select",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSecondaryClickOrBack()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SlateSurfaceHigh,
                    contentColor = TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.trackpadMode == TrackpadMode.TV_POINTER) "Right" else "Back",
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendHome()
                },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Default.Home, contentDescription = "Home", tint = SkyAccent, modifier = Modifier.size(18.dp))
            }
        }

        // 4. Direct Samsung TV Keyboard Command Bar (Tizen SendInputString)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = keyboardText,
                onValueChange = { keyboardText = it },
                label = { Text("Type text to Samsung TV") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (keyboardText.isNotBlank()) {
                            onSendKeyboardText(keyboardText)
                            keyboardText = ""
                        }
                    }
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (keyboardText.isNotBlank()) {
                        onSendKeyboardText(keyboardText)
                        keyboardText = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to TV", tint = SkyAccent)
            }
            IconButton(onClick = onSendEnter) {
                Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = "Enter", tint = TextSecondary)
            }
        }
    }
}

/**
 * Isolated 60–120Hz Draw-phase leaf composable (`drawWithCache` + `onDrawBehind`).
 * Renders subtle precision micro-dot grid, corner reticles, split-screen guides,
 * and luminous pointer + ripple with ZERO per-frame heap allocations or recompositions.
 */
@Composable
private fun TrackpadCanvasLeaf(
    cursorStateFlow: StateFlow<CursorState>,
    trackpadMode: TrackpadMode,
    splitCount: Int
) {
    val cursorState: State<CursorState> = cursorStateFlow.collectAsState()
    val rippleProgress = remember { Animatable(1f) }

    LaunchedEffect(cursorStateFlow) {
        snapshotFlow { cursorState.value.clickPulse }
            .distinctUntilChanged()
            .drop(1)
            .collect { pulse ->
                if (pulse > 0) {
                    rippleProgress.snapTo(0f)
                    rippleProgress.animateTo(1f, animationSpec = tween(durationMillis = 260))
                }
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val dividerColor = SkyAccent.copy(alpha = 0.16f)
                val dotColor = Color.White.copy(alpha = 0.06f)
                val bracketColor = SkyAccent.copy(alpha = 0.28f)
                val outerGlowColor = CyanGlow.copy(alpha = 0.14f)
                val haloColor = SkyAccent.copy(alpha = 0.28f)
                val rippleStroke = Stroke(width = 3.5f)
                val pointerRingStroke = Stroke(width = 2.5f)
                val stepPx = 28.dp.toPx()
                val bracketInset = 14.dp.toPx()
                val bracketLen = 14.dp.toPx()

                onDrawBehind {
                    // Precision micro-dot grid
                    var gx = stepPx
                    while (gx < size.width) {
                        var gy = stepPx
                        while (gy < size.height) {
                            drawCircle(color = dotColor, radius = 1.5f, center = Offset(gx, gy))
                            gy += stepPx
                        }
                        gx += stepPx
                    }

                    // Minimalist corner hardware reticles
                    drawLine(bracketColor, Offset(bracketInset, bracketInset), Offset(bracketInset + bracketLen, bracketInset), 2f)
                    drawLine(bracketColor, Offset(bracketInset, bracketInset), Offset(bracketInset, bracketInset + bracketLen), 2f)
                    drawLine(bracketColor, Offset(size.width - bracketInset, bracketInset), Offset(size.width - bracketInset - bracketLen, bracketInset), 2f)
                    drawLine(bracketColor, Offset(size.width - bracketInset, bracketInset), Offset(size.width - bracketInset, bracketInset + bracketLen), 2f)
                    drawLine(bracketColor, Offset(bracketInset, size.height - bracketInset), Offset(bracketInset + bracketLen, size.height - bracketInset), 2f)
                    drawLine(bracketColor, Offset(bracketInset, size.height - bracketInset), Offset(bracketInset, size.height - bracketInset - bracketLen), 2f)
                    drawLine(bracketColor, Offset(size.width - bracketInset, size.height - bracketInset), Offset(size.width - bracketInset - bracketLen, size.height - bracketInset), 2f)
                    drawLine(bracketColor, Offset(size.width - bracketInset, size.height - bracketInset), Offset(size.width - bracketInset, size.height - bracketInset - bracketLen), 2f)

                    // Split-screen zone dividers
                    if (splitCount >= 2) {
                        for (i in 1 until splitCount) {
                            val x = size.width * (i.toFloat() / splitCount)
                            drawLine(
                                color = dividerColor,
                                start = Offset(x, 22f),
                                end = Offset(x, size.height - 22f),
                                strokeWidth = 2f
                            )
                        }
                    }

                    if (trackpadMode == TrackpadMode.TV_POINTER) {
                        val cur = cursorState.value
                        val cx = cur.x.coerceIn(0f, 1f) * size.width
                        val cy = cur.y.coerceIn(0f, 1f) * size.height
                        val center = Offset(cx, cy)

                        val p = rippleProgress.value
                        if (p < 1f) {
                            drawCircle(
                                color = EmeraldLive.copy(alpha = (1f - p) * 0.65f),
                                radius = 16f + p * 46f,
                                center = center,
                                style = rippleStroke
                            )
                        }

                        drawCircle(color = outerGlowColor, radius = 34f, center = center)
                        drawCircle(color = haloColor, radius = 21f, center = center)
                        drawCircle(color = Color.White, radius = 7f, center = center)
                        drawCircle(
                            color = SkyAccent,
                            radius = 13f,
                            center = center,
                            style = pointerRingStroke
                        )
                    }
                }
            }
    ) {
        // Top split-zone pill headers
        if (splitCount >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (i in 1..splitCount) {
                    Surface(
                        color = SlateSurface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(0.5.dp, SkyAccent.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = "Screen $i",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyAccent.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (trackpadMode == TrackpadMode.TV_POINTER) Icons.Default.Mouse else Icons.Default.TouchApp,
                contentDescription = null,
                tint = SkyAccent.copy(alpha = 0.30f),
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(6.dp))
            TrackpadStatusReadout(
                cursorStateProvider = { cursorState.value },
                trackpadMode = trackpadMode
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = trackpadMode.hint,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
private fun TrackpadStatusReadout(
    cursorStateProvider: () -> CursorState,
    trackpadMode: TrackpadMode
) {
    val cursor = cursorStateProvider()
    Text(
        text = cursor.lastDirectionLabel
            ?: if (trackpadMode == TrackpadMode.TV_POINTER) {
                "Pointer: ${(cursor.x * 100).toInt()}%, ${(cursor.y * 100).toInt()}%"
            } else {
                "Swipe to Navigate TV"
            },
        style = MaterialTheme.typography.labelMedium,
        color = TextPrimary.copy(alpha = 0.85f)
    )
}
