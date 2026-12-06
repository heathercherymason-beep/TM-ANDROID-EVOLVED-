package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RuntimeSettings
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ConcreteSurface
import com.example.ui.theme.ConcreteSurfaceHigh
import com.example.ui.theme.MaterialCopper
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.SpectralTeal
import kotlin.math.hypot

@Composable
fun TouchControlsOverlayScreen(
    settings: RuntimeSettings,
    onActionLogged: (String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camPitch by remember { mutableFloatStateOf(0f) }
    var isRunning by remember { mutableStateOf(false) }
    var isFocusActive by remember { mutableStateOf(false) }
    var isSpiritActive by remember { mutableStateOf(false) }
    var lastActionText by remember { mutableStateOf("Touch controls ready (calibration testbed)") }
    var showPauseMenu by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }

    fun triggerHaptic() {
        if (settings.hapticFeedback) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BackHandler {
        when {
            showInventory -> showInventory = false
            showPauseMenu -> showPauseMenu = false
            else -> showPauseMenu = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Dual-Reality Calibration Backdrop (Left: Material Copper, Right: Spectral Teal)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF21160C), Color(0xFF0E0B08))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(MaterialCopper, SpectralTeal)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0B2220), Color(0xFF070F10))
                        )
                    )
            )
        }

        // Crosshair / Dual-Viewport Reference Grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Material viewport reticle (left half center)
            val matCenter = Offset(w * 0.25f + camYaw * 0.25f, h * 0.5f + camPitch * 0.25f)
            drawCircle(
                color = MaterialCopper.copy(alpha = 0.4f),
                radius = 28f,
                center = matCenter,
                style = Stroke(width = 2f)
            )
            // Spirit viewport reticle (right half center)
            val spiCenter = Offset(w * 0.75f + camYaw * 0.25f, h * 0.5f + camPitch * 0.25f)
            drawCircle(
                color = SpectralTeal.copy(alpha = if (isSpiritActive) 0.9f else 0.45f),
                radius = if (isSpiritActive) 44f else 28f,
                center = spiCenter,
                style = Stroke(width = 2.5f)
            )
        }

        // Right-Half Camera Touch Area (multi-touch independent of left joystick)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.55f)
                .align(Alignment.CenterEnd)
                .testTag("camera_touch_area")
                .pointerInput(settings.cameraSensitivity, settings.invertCameraY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val yDir = if (settings.invertCameraY) -1f else 1f
                        camYaw = (camYaw + dragAmount.x * settings.cameraSensitivity).coerceIn(-180f, 180f)
                        camPitch = (camPitch + dragAmount.y * settings.cameraSensitivity * yDir).coerceIn(-90f, 90f)
                    }
                }
        )

        // Safe-Area HUD Layer
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp)
        ) {
            val hudAlpha = settings.controlOpacity

            // Top HUD Bar: Telemetry + Pause + Inventory
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            triggerHaptic()
                            showPauseMenu = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = ConcreteSurface.copy(alpha = hudAlpha),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.controls_pause), tint = ParchmentText)
                        }
                    }

                    Surface(
                        onClick = {
                            triggerHaptic()
                            showInventory = !showInventory
                            lastActionText = "Inventory toggled"
                            onActionLogged("HUD: Inventory button")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = ConcreteSurface.copy(alpha = hudAlpha),
                        border = BorderStroke(1.dp, MaterialCopper.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_inventory")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Backpack, contentDescription = null, tint = MaterialCopper, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.controls_inventory),
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentText
                            )
                        }
                    }
                }

                // Live Input Calibration Banner (honestly states no game binary attached)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ConcreteSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, SpectralTeal.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "TOUCH CALIBRATION • NO GAME BINARY ATTACHED",
                            style = MaterialTheme.typography.labelSmall,
                            color = SpectralTeal
                        )
                        Text(
                            text = "Move(${String.format("%.2f, %.2f", joyX, joyY)}) Cam(${String.format("%.0f, %.0f", camYaw, camPitch)}) • $lastActionText",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentText
                        )
                    }
                }
            }

            // Bottom-Left: Virtual Analog Joystick
            VirtualJoystick(
                scale = settings.joystickScale,
                opacity = hudAlpha,
                onVectorChanged = { x, y ->
                    joyX = x
                    joyY = y
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 8.dp, start = 4.dp)
                    .testTag("virtual_joystick")
            )

            // Bottom-Right: Action Cluster (Interact, Spirit, Run, Focus)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .alpha(hudAlpha)
                    .padding(bottom = 8.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HudActionButton(
                        label = stringResource(R.string.controls_focus),
                        icon = Icons.Filled.Visibility,
                        accent = SpectralTeal,
                        active = isFocusActive,
                        testTagName = "btn_focus",
                        onClick = {
                            triggerHaptic()
                            isFocusActive = !isFocusActive
                            lastActionText = if (isFocusActive) "Focus / Insight ON" else "Focus / Insight OFF"
                            onActionLogged("HUD: $lastActionText")
                        }
                    )
                    HudActionButton(
                        label = stringResource(R.string.controls_run),
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        accent = MaterialCopper,
                        active = isRunning,
                        testTagName = "btn_run",
                        onClick = {
                            triggerHaptic()
                            isRunning = !isRunning
                            lastActionText = if (isRunning) "Sprint ON" else "Walk mode"
                            onActionLogged("HUD: $lastActionText")
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HudActionButton(
                        label = stringResource(R.string.controls_spirit),
                        icon = if (isSpiritActive) Icons.Filled.AutoAwesome else Icons.Filled.Bolt,
                        accent = SpectralTeal,
                        active = isSpiritActive,
                        sizeDp = 68,
                        testTagName = "btn_spirit",
                        onClick = {
                            triggerHaptic()
                            isSpiritActive = !isSpiritActive
                            lastActionText = if (isSpiritActive) "Spirit Ability Active" else "Spirit Ability Idle"
                            onActionLogged("HUD: $lastActionText")
                        }
                    )
                    HudActionButton(
                        label = stringResource(R.string.controls_interact),
                        icon = Icons.Filled.TouchApp,
                        accent = MaterialCopper,
                        active = false,
                        sizeDp = 68,
                        testTagName = "btn_interact",
                        onClick = {
                            triggerHaptic()
                            lastActionText = "Interact Triggered"
                            onActionLogged("HUD: Interact pressed")
                        }
                    )
                }
            }
        }

        // Inventory Overlay
        if (showInventory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.72f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = ConcreteSurface,
                    border = BorderStroke(1.dp, MaterialCopper),
                    modifier = Modifier.fillMaxWidth(0.85f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "INVENTORY HUD SHELL",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialCopper
                        )
                        Text(
                            text = "No PC game runtime is attached in Phase 1. In Phase 7, this drawer maps touch taps to UE4 Inventory / Item Inspection bindings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlateText
                        )
                        Button(
                            onClick = { showInventory = false },
                            modifier = Modifier.align(Alignment.End),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialCopper, contentColor = ObsidianBg)
                        ) {
                            Text("Close Inventory")
                        }
                    }
                }
            }
        }

        // Pause Menu Overlay
        if (showPauseMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.8f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = ConcreteSurface,
                    border = BorderStroke(1.dp, SpectralTeal.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(0.82f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "PAUSED • CONTROLS TESTBED",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SpectralTeal
                        )
                        Text(
                            text = "Active Profile: ${settings.dualRealityMode.label} @ ${settings.renderScalePercent}% (${settings.fpsCap} FPS)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateText
                        )
                        Button(
                            onClick = { showPauseMenu = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SpectralTeal, contentColor = ObsidianBg)
                        ) {
                            Text("Resume Calibration")
                        }
                        OutlinedButton(
                            onClick = {
                                showPauseMenu = false
                                onExit()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("exit_controls_button")
                        ) {
                            Text(stringResource(R.string.controls_exit), color = ParchmentText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    scale: Float,
    opacity: Float,
    onVectorChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerDp = (132f * scale).dp
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { (outerDp / 2f - 22.dp).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(outerDp)
            .alpha(opacity)
            .pointerInput(maxRadiusPx) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onVectorChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onVectorChanged(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val candidate = knobOffset + dragAmount
                    val dist = hypot(candidate.x, candidate.y)
                    val clamped = if (dist > maxRadiusPx && dist > 0f) {
                        candidate * (maxRadiusPx / dist)
                    } else {
                        candidate
                    }
                    knobOffset = clamped
                    onVectorChanged(
                        (clamped.x / maxRadiusPx).coerceIn(-1f, 1f),
                        (-clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
                    )
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = ConcreteSurface.copy(alpha = 0.65f),
                radius = size.minDimension / 2f,
                center = center
            )
            drawCircle(
                color = MaterialCopper.copy(alpha = 0.55f),
                radius = size.minDimension / 2f - 2f,
                center = center,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = SpectralTeal.copy(alpha = 0.85f),
                radius = 26.dp.toPx(),
                center = center + knobOffset
            )
        }
    }
}

@Composable
private fun HudActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    testTagName: String,
    sizeDp: Int = 58,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.28f) else ConcreteSurfaceHigh.copy(alpha = 0.85f),
        border = BorderStroke(1.5.dp, if (active) accent else accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else ParchmentText, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) accent else ParchmentText
            )
        }
    }
}
