package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FavoriteSpotEntity
import com.example.data.local.SavedRoute
import com.example.simulation.GeoMath
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.OnCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryBottomSheet(
    spots: List<FavoriteSpotEntity>,
    routes: List<SavedRoute>,
    onDismiss: () -> Unit,
    onTeleportToSpot: (FavoriteSpotEntity) -> Unit,
    onTogglePreset: (FavoriteSpotEntity) -> Unit,
    onDeleteSpot: (FavoriteSpotEntity) -> Unit,
    onOpenSaveSpot: () -> Unit,
    onLoadRoute: (SavedRoute) -> Unit,
    onExportRouteGpx: (SavedRoute) -> Unit,
    onDeleteRoute: (SavedRoute) -> Unit,
    onImportGpx: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )

                if (selectedTab == 0) {
                    OutlinedButton(
                        onClick = onOpenSaveSpot,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_add_spot_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Pin", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    }
                } else {
                    OutlinedButton(
                        onClick = onImportGpx,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_import_gpx_button")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import GPX", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SlateSurface,
                contentColor = ElectricCyan,
                indicator = { tabPositions ->
                    SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ElectricCyan
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Spots (${spots.size})", style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("library_tab_spots")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("GPX Routes (${routes.size})", style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("library_tab_routes")
                )
            }

            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                if (spots.isEmpty()) {
                    EmptyLibraryCard(
                        title = "No saved spots yet",
                        subtitle = "Tap anywhere on the 3D map and press Save Spot to build instant teleport presets."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(spots, key = { it.id }) { spot ->
                            SpotItemCard(
                                spot = spot,
                                onTeleport = { onTeleportToSpot(spot) },
                                onTogglePreset = { onTogglePreset(spot) },
                                onDelete = { onDeleteSpot(spot) }
                            )
                        }
                    }
                }
            } else {
                if (routes.isEmpty()) {
                    EmptyLibraryCard(
                        title = "No saved routes yet",
                        subtitle = "Tap Route mode on the map to place waypoints or import any .gpx track file."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(routes, key = { it.id }) { route ->
                            RouteItemCard(
                                route = route,
                                onLoad = { onLoadRoute(route) },
                                onExportGpx = { onExportRouteGpx(route) },
                                onDelete = { onDeleteRoute(route) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotItemCard(
    spot: FavoriteSpotEntity,
    onTeleport: () -> Unit,
    onTogglePreset: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onTeleport)
            .testTag("spot_card_${spot.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTogglePreset,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (spot.isQuickPreset) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Pin to quick presets",
                    tint = if (spot.isQuickPreset) TacticalAmber else TextSecondary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spot.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = spot.tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = String.format(Locale.US, "%.5f, %.5f", spot.latitude, spot.longitude),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onTeleport,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Teleport to ${spot.name}",
                    tint = SignalEmerald
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete ${spot.name}",
                    tint = CrimsonAlert
                )
            }
        }
    }
}

@Composable
private fun RouteItemCard(
    route: SavedRoute,
    onLoad: () -> Unit,
    onExportGpx: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onLoad)
            .testTag("route_card_${route.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = null,
                    tint = ElectricCyan
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${route.travelMode.label} • ${GeoMath.formatDistance(route.totalDistanceMeters)} • ${route.waypoints.size} pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onExportGpx,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = stringResource(R.string.action_export_gpx),
                    tint = ElectricCyan
                )
            }
            IconButton(
                onClick = onLoad,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Load route ${route.name}",
                    tint = SignalEmerald
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete route ${route.name}",
                    tint = CrimsonAlert
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(title: String, subtitle: String) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Image(
                painter = painterResource(id = R.drawable.img_radar_empty_1796591710782),
                contentDescription = "3D GPS tactical skyline illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
fun SaveSpotDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, tag: String, isQuickPreset: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("Favorite") }
    var quickPreset by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text("Save Favorite Spot", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Spot Name") },
                    placeholder = { Text("e.g. Downtown Office") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_spot_name_input")
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { quickPreset = !quickPreset }
                ) {
                    Checkbox(
                        checked = quickPreset,
                        onCheckedChange = { quickPreset = it },
                        colors = CheckboxDefaults.colors(checkedColor = ElectricCyan, checkmarkColor = OnCyan)
                    )
                    Text("Pin to top quick-teleport bar", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.ifBlank { "Saved Pin" }, tag.ifBlank { "Custom" }, quickPreset) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = OnCyan),
                modifier = Modifier.testTag("confirm_save_spot_button")
            ) {
                Text("Save Spot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun SaveRouteDialog(
    onDismiss: () -> Unit,
    onSave: (name: String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text("Save GPX Route", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Route Name") },
                placeholder = { Text("e.g. Morning Run Loop") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_route_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.ifBlank { "Custom Route" }) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = OnCyan),
                modifier = Modifier.testTag("confirm_save_route_button")
            ) {
                Text("Save Route")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
