package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ControlMode
import com.example.data.model.GeoPoint
import com.example.data.model.LoopMode
import com.example.data.model.SimulationState
import com.example.data.model.SimulationStatus
import com.example.data.model.TravelMode
import com.example.simulation.GeoMath
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.HudGlassSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot

@Composable
fun TargetPinActionCard(
    currentPoint: GeoPoint,
    targetPoint: GeoPoint,
    onTeleport: () -> Unit,
    onSaveSpot: () -> Unit,
    onAddWaypoint: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val distance = GeoMath.distanceMeters(currentPoint, targetPoint)
    Surface(
        color = HudGlassSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("target_pin_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Target Pin • ${GeoMath.formatDistance(distance)} away",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                    Text(
                        text = GeoMath.formatLatLng(targetPoint),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_target_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear target pin",
                        tint = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTeleport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = OnCyan
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .minimumInteractiveComponentSize()
                        .testTag("teleport_here_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_teleport),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onSaveSpot,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("save_target_spot_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = stringResource(R.string.action_save_spot),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onAddWaypoint,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_target_waypoint_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddLocationAlt,
                        contentDescription = stringResource(R.string.action_add_waypoint),
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RouteSimulatorPanel(
    simulationState: SimulationState,
    onTravelModeChange: (TravelMode) -> Unit,
    onCustomSpeedChange: (Double) -> Unit,
    onRealisticToggle: (Boolean) -> Unit,
    onLoopModeCycle: (LoopMode) -> Unit,
    onUndoWaypoint: () -> Unit,
    onClearWaypoints: () -> Unit,
    onImportGpx: () -> Unit,
    onSaveRoute: () -> Unit,
    onStartRoute: () -> Unit,
    onPauseRoute: () -> Unit,
    onResumeRoute: () -> Unit,
    onStopSimulation: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudGlassSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("route_simulator_panel")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = simulationState.activeRouteName
                            ?: if (simulationState.waypoints.isEmpty()) "Tap 3D map to place waypoints"
                            else "${simulationState.waypoints.size} Waypoints • ${GeoMath.formatDistance(simulationState.totalDistanceMeters)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = if (simulationState.simulationStatus == SimulationStatus.PLAYING_ROUTE ||
                        simulationState.simulationStatus == SimulationStatus.PAUSED
                    ) {
                        "Remaining ${GeoMath.formatDistance(simulationState.remainingDistanceMeters)} • ETA ${GeoMath.formatEta(simulationState.etaSeconds)}"
                    } else {
                        "Speed ${simulationState.customSpeedKmh.toInt()} km/h • ETA ${GeoMath.formatEta(simulationState.etaSeconds)}"
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onImportGpx,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_gpx_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileOpen,
                            contentDescription = stringResource(R.string.action_import_gpx),
                            tint = ElectricCyan
                        )
                    }
                    if (simulationState.waypoints.isNotEmpty()) {
                        IconButton(
                            onClick = onUndoWaypoint,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("undo_waypoint_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo waypoint",
                                tint = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onClearWaypoints,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_waypoints_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear route",
                                tint = CrimsonAlert
                            )
                        }
                    }
                }
            }

            if (simulationState.simulationStatus == SimulationStatus.PLAYING_ROUTE ||
                simulationState.simulationStatus == SimulationStatus.PAUSED
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { simulationState.routeProgress },
                    color = SignalEmerald,
                    trackColor = SlateSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Travel mode chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TravelMode.entries.forEach { mode ->
                    val selected = simulationState.travelMode == mode
                    Surface(
                        color = if (selected) ElectricCyan.copy(alpha = 0.2f) else SlateSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) ElectricCyan else HudGlassBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTravelModeChange(mode) }
                            .testTag("travel_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = travelModeIcon(mode),
                                contentDescription = mode.label,
                                tint = if (selected) ElectricCyan else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ElectricCyan else TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    value = simulationState.customSpeedKmh.toFloat().coerceIn(
                        simulationState.travelMode.minSpeedKmh.toFloat(),
                        simulationState.travelMode.maxSpeedKmh.toFloat()
                    ),
                    onValueChange = { onCustomSpeedChange(it.toDouble()) },
                    valueRange = simulationState.travelMode.minSpeedKmh.toFloat()..simulationState.travelMode.maxSpeedKmh.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = SlateSurfaceElevated
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("speed_slider")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${simulationState.customSpeedKmh.toInt()} km/h",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = simulationState.realisticVariation,
                        onCheckedChange = onRealisticToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnCyan,
                            checkedTrackColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("realistic_pace_switch")
                    )
                    Text(
                        text = "Realistic pace",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                val nextLoop = LoopMode.entries[
                    (LoopMode.entries.indexOf(simulationState.loopMode) + 1) % LoopMode.entries.size
                ]
                Surface(
                    color = SlateSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onLoopModeCycle(nextLoop) }
                        .testTag("loop_mode_button")
                ) {
                    Text(
                        text = simulationState.loopMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSaveRoute,
                    enabled = simulationState.waypoints.size >= 2,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("save_route_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "Save route",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                when (simulationState.simulationStatus) {
                    SimulationStatus.PLAYING_ROUTE -> {
                        Button(
                            onClick = onPauseRoute,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TacticalAmber,
                                contentColor = OnCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("pause_route_button")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pause), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onStopSimulation,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stop_route_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop", tint = CrimsonAlert)
                        }
                    }

                    SimulationStatus.PAUSED -> {
                        Button(
                            onClick = onResumeRoute,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalEmerald,
                                contentColor = OnCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("resume_route_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onStopSimulation,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stop_route_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop", tint = CrimsonAlert)
                        }
                    }

                    else -> {
                        Button(
                            onClick = onStartRoute,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = OnCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("start_route_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_start_route), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InAppJoystickPanel(
    simulationState: SimulationState,
    onJoystickVector: (Float, Float) -> Unit,
    onTravelModeChange: (TravelMode) -> Unit,
    onToggleFloatingJoystick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudGlassSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inapp_joystick_panel")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnalogThumbstickPad(
                onVectorChanged = onJoystickVector,
                modifier = Modifier
                    .size(134.dp)
                    .testTag("inapp_joystick_pad")
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Bearing ${simulationState.bearingDegrees.toInt()}° • ${simulationState.liveSpeedKmh.toInt()} km/h",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TravelMode.entries.forEach { mode ->
                        val selected = simulationState.travelMode == mode
                        Surface(
                            color = if (selected) ElectricCyan.copy(alpha = 0.2f) else SlateSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) ElectricCyan else HudGlassBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onTravelModeChange(mode) }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) ElectricCyan else TextPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onToggleFloatingJoystick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (simulationState.isFloatingJoystickVisible) SignalEmerald else ElectricCyan,
                        contentColor = OnCyan
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_floating_overlay_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (simulationState.isFloatingJoystickVisible) "Overlay Active" else "Float Over Apps",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalogThumbstickPad(
    onVectorChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.85f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val maxRadius = (size.width / 2f) - 24f
                        val nextX = knobX + dragAmount.x
                        val nextY = knobY + dragAmount.y
                        val dist = hypot(nextX.toDouble(), nextY.toDouble()).toFloat()
                        if (dist > maxRadius && dist > 0f) {
                            knobX = (nextX / dist) * maxRadius
                            knobY = (nextY / dist) * maxRadius
                        } else {
                            knobX = nextX
                            knobY = nextY
                        }
                        val normX = (knobX / maxRadius).coerceIn(-1f, 1f)
                        val normY = (-knobY / maxRadius).coerceIn(-1f, 1f)
                        onVectorChanged(normX, normY)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 4f
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.35f),
                radius = outerR,
                center = center,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.16f),
                radius = outerR * 0.48f,
                center = center,
                style = Stroke(width = 2f)
            )
            val knobPos = Offset(center.x + knobX, center.y + knobY)
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.25f),
                radius = 30f,
                center = knobPos
            )
            drawCircle(
                color = ElectricCyan,
                radius = 20f,
                center = knobPos
            )
        }
    }
}

@Composable
fun BottomControlDock(
    selectedMode: ControlMode,
    isFloatingJoystickActive: Boolean,
    onSelectMode: (ControlMode) -> Unit,
    onOpenLibrary: () -> Unit,
    onToggleFloatingJoystick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudGlassSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bottom_control_dock")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ControlMode.entries.forEach { mode ->
                val selected = selectedMode == mode
                val icon = when (mode) {
                    ControlMode.TELEPORT -> Icons.Default.MyLocation
                    ControlMode.ROUTE -> Icons.Default.Route
                    ControlMode.JOYSTICK -> Icons.Default.Gamepad
                }
                Surface(
                    color = if (selected) ElectricCyan.copy(alpha = 0.18f) else Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("mode_tab_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (selected) ElectricCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ElectricCyan else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFloatingJoystick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dock_floating_joystick_button")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = stringResource(R.string.action_floating_joystick),
                    tint = if (isFloatingJoystickActive) SignalEmerald else TextSecondary
                )
            }

            IconButton(
                onClick = onOpenLibrary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_library_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmarks,
                    contentDescription = stringResource(R.string.library_title),
                    tint = ElectricCyan
                )
            }
        }
    }
}

private fun travelModeIcon(mode: TravelMode): ImageVector {
    return when (mode) {
        TravelMode.WALK -> Icons.Default.DirectionsWalk
        TravelMode.CYCLE -> Icons.Default.DirectionsBike
        TravelMode.DRIVE -> Icons.Default.DirectionsCar
        TravelMode.FLIGHT -> Icons.Default.Flight
    }
}
