package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ControlMode
import com.example.ui.MainViewModel
import com.example.ui.components.BottomControlDock
import com.example.ui.components.DiagnosticsBottomSheet
import com.example.ui.components.InAppJoystickPanel
import com.example.ui.components.LibraryBottomSheet
import com.example.ui.components.MapCameraUtilityRail
import com.example.ui.components.MapLibre3DCanvas
import com.example.ui.components.OverlayRationaleDialog
import com.example.ui.components.RouteSimulatorPanel
import com.example.ui.components.SaveRouteDialog
import com.example.ui.components.SaveSpotDialog
import com.example.ui.components.TargetPinActionCard
import com.example.ui.components.TopTelemetryHud
import com.example.ui.theme.GeoShiftTheme
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GeoShiftTheme {
                GeoShiftAppScreen()
            }
        }
    }
}

@Composable
fun GeoShiftAppScreen(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val simState by viewModel.simulationState.collectAsStateWithLifecycle()
    val hudState by viewModel.hudState.collectAsStateWithLifecycle()
    val spots by viewModel.spots.collectAsStateWithLifecycle()
    val routes by viewModel.savedRoutes.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasLocationPerm by remember { mutableStateOf(checkLocationPermission(context)) }
    var hasNotifPerm by remember { mutableStateOf(checkNotificationPermission(context)) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPerm = granted || checkLocationPermission(context)
        viewModel.refreshSystemDiagnostics()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted || checkNotificationPermission(context)
    }

    val importGpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(viewModel::importGpxFromUri)
    }

    val exportGpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        uri?.let(viewModel::exportRouteToUri)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = Settings.canDrawOverlays(context)
                hasLocationPerm = checkLocationPermission(context)
                hasNotifPerm = checkNotificationPermission(context)
                viewModel.refreshSystemDiagnostics()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SlateSurface,
                    contentColor = TextPrimary
                )
            }
        }
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp

            MapLibre3DCanvas(
                simulationState = simState,
                mapStyle = prefs.mapStyle,
                is3DEnabled = prefs.is3DEnabled,
                followBeacon = hudState.followBeacon,
                cameraCommands = viewModel.cameraCommands,
                onMapTap = viewModel::onMapTap,
                onMapLongPress = viewModel::onMapLongPress,
                onCameraMoved = viewModel::onCameraMovedByUser,
                modifier = Modifier.fillMaxSize()
            )

            val quickPresets = remember(spots) {
                spots.filter { it.isQuickPreset }.take(8)
            }

            if (isWideScreen) {
                // Adaptive side rail HUD for tablets and unfolded foldables
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .widthIn(max = 390.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    TopTelemetryHud(
                        simulationState = simState,
                        hudState = hudState,
                        quickPresets = quickPresets,
                        onSearchExpandedChange = viewModel::setSearchExpanded,
                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                        onSelectSearchResult = viewModel::onSelectSearchResult,
                        onSelectPreset = viewModel::teleportToSpot,
                        onOpenSaveSpot = { viewModel.setSaveSpotDialogVisible(true) },
                        onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HudControlBody(
                            simState = simState,
                            hudState = hudState,
                            viewModel = viewModel,
                            onImportGpx = {
                                importGpxLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
                            }
                        )
                        BottomControlDock(
                            selectedMode = hudState.controlMode,
                            isFloatingJoystickActive = simState.isFloatingJoystickVisible,
                            onSelectMode = viewModel::setControlMode,
                            onOpenLibrary = { viewModel.setLibrarySheetVisible(true) },
                            onToggleFloatingJoystick = viewModel::toggleFloatingJoystick
                        )
                    }
                }

                MapCameraUtilityRail(
                    is3DEnabled = prefs.is3DEnabled,
                    followBeacon = hudState.followBeacon,
                    mapStyle = prefs.mapStyle,
                    onToggle3D = viewModel::toggle3DMode,
                    onToggleFollow = viewModel::toggleFollowBeacon,
                    onResetNorth = viewModel::resetNorthAndCenter,
                    onCycleStyle = viewModel::cycleMapStyle,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                )
            } else {
                // Handheld vertical layout: full-screen 3D map with top HUD & bottom floating dock
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                ) {
                    TopTelemetryHud(
                        simulationState = simState,
                        hudState = hudState,
                        quickPresets = quickPresets,
                        onSearchExpandedChange = viewModel::setSearchExpanded,
                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                        onSelectSearchResult = viewModel::onSelectSearchResult,
                        onSelectPreset = viewModel::teleportToSpot,
                        onOpenSaveSpot = { viewModel.setSaveSpotDialogVisible(true) },
                        onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        MapCameraUtilityRail(
                            is3DEnabled = prefs.is3DEnabled,
                            followBeacon = hudState.followBeacon,
                            mapStyle = prefs.mapStyle,
                            onToggle3D = viewModel::toggle3DMode,
                            onToggleFollow = viewModel::toggleFollowBeacon,
                            onResetNorth = viewModel::resetNorthAndCenter,
                            onCycleStyle = viewModel::cycleMapStyle,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HudControlBody(
                        simState = simState,
                        hudState = hudState,
                        viewModel = viewModel,
                        onImportGpx = {
                            importGpxLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
                        }
                    )

                    BottomControlDock(
                        selectedMode = hudState.controlMode,
                        isFloatingJoystickActive = simState.isFloatingJoystickVisible,
                        onSelectMode = viewModel::setControlMode,
                        onOpenLibrary = { viewModel.setLibrarySheetVisible(true) },
                        onToggleFloatingJoystick = viewModel::toggleFloatingJoystick
                    )
                }
            }
        }
    }

    if (hudState.showLibrarySheet) {
        LibraryBottomSheet(
            spots = spots,
            routes = routes,
            onDismiss = { viewModel.setLibrarySheetVisible(false) },
            onTeleportToSpot = viewModel::teleportToSpot,
            onTogglePreset = viewModel::toggleSpotQuickPreset,
            onDeleteSpot = viewModel::deleteSpot,
            onOpenSaveSpot = { viewModel.setSaveSpotDialogVisible(true) },
            onLoadRoute = viewModel::loadSavedRoute,
            onExportRouteGpx = { route ->
                viewModel.prepareExportRoute(route)
                val sanitized = route.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                exportGpxLauncher.launch("$sanitized.gpx")
            },
            onDeleteRoute = viewModel::deleteSavedRoute,
            onImportGpx = {
                importGpxLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
            }
        )
    }

    if (hudState.showDiagnosticsSheet) {
        DiagnosticsBottomSheet(
            mockProviderStatus = simState.mockProviderStatus,
            hasOverlayPermission = hasOverlayPerm,
            hasLocationPermission = hasLocationPerm,
            hasNotificationPermission = hasNotifPerm,
            onDismiss = { viewModel.setDiagnosticsSheetVisible(false) },
            onOpenDeveloperOptions = { openDeveloperSettings(context) },
            onOpenOverlaySettings = { openOverlaySettings(context) },
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
    }

    if (hudState.showSaveSpotDialog) {
        SaveSpotDialog(
            onDismiss = { viewModel.setSaveSpotDialogVisible(false) },
            onSave = viewModel::saveCurrentOrPendingSpot
        )
    }

    if (hudState.showSaveRouteDialog) {
        SaveRouteDialog(
            onDismiss = { viewModel.setSaveRouteDialogVisible(false) },
            onSave = viewModel::saveCurrentRoute
        )
    }

    if (hudState.showOverlayRationaleDialog) {
        OverlayRationaleDialog(
            onDismiss = viewModel::dismissOverlayRationale,
            onOpenSettings = {
                viewModel.dismissOverlayRationale()
                openOverlaySettings(context)
            }
        )
    }
}

@Composable
private fun HudControlBody(
    simState: com.example.data.model.SimulationState,
    hudState: com.example.ui.MainHudUiState,
    viewModel: MainViewModel,
    onImportGpx: () -> Unit
) {
    AnimatedVisibility(
        visible = simState.pendingTarget != null && hudState.controlMode != ControlMode.ROUTE
    ) {
        simState.pendingTarget?.let { target ->
            TargetPinActionCard(
                currentPoint = simState.currentPoint,
                targetPoint = target,
                onTeleport = viewModel::teleportToTarget,
                onSaveSpot = { viewModel.setSaveSpotDialogVisible(true) },
                onAddWaypoint = viewModel::addPendingTargetAsWaypoint,
                onDismiss = viewModel::clearPendingTarget
            )
        }
    }

    AnimatedVisibility(visible = hudState.controlMode == ControlMode.ROUTE) {
        RouteSimulatorPanel(
            simulationState = simState,
            onTravelModeChange = viewModel::setTravelMode,
            onCustomSpeedChange = viewModel::setCustomSpeedKmh,
            onRealisticToggle = viewModel::setRealisticVariation,
            onLoopModeCycle = viewModel::setLoopMode,
            onUndoWaypoint = viewModel::removeLastWaypoint,
            onClearWaypoints = viewModel::clearWaypoints,
            onImportGpx = onImportGpx,
            onSaveRoute = { viewModel.setSaveRouteDialogVisible(true) },
            onStartRoute = viewModel::startRoute,
            onPauseRoute = viewModel::pauseRoute,
            onResumeRoute = viewModel::resumeRoute,
            onStopSimulation = viewModel::stopSimulation
        )
    }

    AnimatedVisibility(visible = hudState.controlMode == ControlMode.JOYSTICK) {
        InAppJoystickPanel(
            simulationState = simState,
            onJoystickVector = viewModel::updateJoystick,
            onTravelModeChange = viewModel::setTravelMode,
            onToggleFloatingJoystick = viewModel::toggleFloatingJoystick
        )
    }
}

private fun checkLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun openDeveloperSettings(context: Context) {
    val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(devIntent) }.onFailure {
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
