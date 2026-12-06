package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FavoriteSpotEntity
import com.example.data.model.MapStylePreset
import com.example.data.model.MockProviderStatus
import com.example.data.model.SearchPlaceResult
import com.example.data.model.SimulationState
import com.example.data.model.SimulationStatus
import com.example.simulation.GeoMath
import com.example.ui.MainHudUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.HudGlassSurface
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TopTelemetryHud(
    simulationState: SimulationState,
    hudState: MainHudUiState,
    quickPresets: List<FavoriteSpotEntity>,
    onSearchExpandedChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchResult: (SearchPlaceResult) -> Unit,
    onSelectPreset: (FavoriteSpotEntity) -> Unit,
    onOpenSaveSpot: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = HudGlassSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, HudGlassBorder),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("top_telemetry_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!hudState.isSearchExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isMockReady = simulationState.mockProviderStatus == MockProviderStatus.ACTIVE
                                val badgeColor = if (isMockReady) SignalEmerald else TacticalAmber
                                val badgeBg = if (isMockReady) EmeraldContainer else AmberContainer
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onOpenDiagnostics)
                                        .testTag("mock_status_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(badgeColor)
                                        )
                                        Text(
                                            text = if (isMockReady) {
                                                stringResource(R.string.status_mock_active)
                                            } else {
                                                "Setup Mock GPS"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor
                                        )
                                    }
                                }

                                val statusLabel = when (simulationState.simulationStatus) {
                                    SimulationStatus.PLAYING_ROUTE -> "${simulationState.liveSpeedKmh.toInt()} km/h"
                                    SimulationStatus.PAUSED -> "PAUSED"
                                    SimulationStatus.HOLDING_PIN ->
                                        if (simulationState.isJoystickPushing) "${simulationState.liveSpeedKmh.toInt()} km/h"
                                        else "PINNED"
                                    SimulationStatus.IDLE -> "STANDBY"
                                }
                                Text(
                                    text = "$statusLabel • ±${simulationState.accuracyMeters.toInt()}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = GeoMath.formatLatLng(simulationState.currentPoint),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.testTag("live_coordinates_text")
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenDiagnostics,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SettingsInputAntenna,
                                    contentDescription = "GPS Engine Diagnostics",
                                    tint = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { onSearchExpandedChange(true) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search places or coordinates",
                                    tint = ElectricCyan
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (hudState.searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                            BasicTextField(
                                value = hudState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                cursorBrush = SolidColor(ElectricCyan),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        hudState.searchResults.firstOrNull()?.let(onSelectSearchResult)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_input_field")
                            )
                        }
                        if (hudState.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        IconButton(
                            onClick = { onSearchExpandedChange(false) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close search",
                                tint = TextSecondary
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = hudState.searchResults.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = HudGlassBorder)
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                            ) {
                                items(hudState.searchResults) { result ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectSearchResult(result) }
                                            .padding(vertical = 10.dp, horizontal = 4.dp)
                                            .testTag("search_result_item"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = result.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${result.category} • ${String.format(java.util.Locale.US, "%.4f, %.4f", result.latitude, result.longitude)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick-jump preset chips strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = HudGlassSurface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenSaveSpot)
                    .testTag("quick_save_pin_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = "Save current pin",
                        tint = ElectricCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Pin Spot",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                }
            }

            quickPresets.forEach { spot ->
                Surface(
                    color = HudGlassSurface,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectPreset(spot) }
                        .testTag("preset_chip_${spot.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = spot.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MapCameraUtilityRail(
    is3DEnabled: Boolean,
    followBeacon: Boolean,
    mapStyle: MapStylePreset,
    onToggle3D: () -> Unit,
    onToggleFollow: () -> Unit,
    onResetNorth: () -> Unit,
    onCycleStyle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            color = HudGlassSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (is3DEnabled) ElectricCyan.copy(alpha = 0.7f) else HudGlassBorder
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggle3D)
                .testTag("toggle_3d_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ViewInAr,
                    contentDescription = "Toggle 3D perspective",
                    tint = if (is3DEnabled) ElectricCyan else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (is3DEnabled) "3D" else "2D",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (is3DEnabled) ElectricCyan else TextPrimary
                )
            }
        }

        MapRailIconButton(
            icon = if (followBeacon) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
            contentDescription = "Follow GPS beacon",
            tint = if (followBeacon) ElectricCyan else TextSecondary,
            onClick = onToggleFollow,
            testTag = "follow_beacon_button"
        )

        MapRailIconButton(
            icon = Icons.Default.Explore,
            contentDescription = "Reset north and center",
            tint = TextPrimary,
            onClick = onResetNorth,
            testTag = "reset_north_button"
        )

        Surface(
            color = HudGlassSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HudGlassBorder),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onCycleStyle)
                .testTag("cycle_map_style_button")
        ) {
            Box(
                modifier = Modifier.padding(11.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "Switch map style (${mapStyle.label})",
                    tint = SlateSurfaceElevated.let { TextPrimary },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MapRailIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = HudGlassSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(11.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
