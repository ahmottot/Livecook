package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.gpx.GpxCodec
import com.example.data.local.FavoriteSpotEntity
import com.example.data.local.GeoShiftRepository
import com.example.data.local.SavedRoute
import com.example.data.local.UserMapPreferences
import com.example.data.model.ControlMode
import com.example.data.model.GeoPoint
import com.example.data.model.LoopMode
import com.example.data.model.MapStylePreset
import com.example.data.model.SearchPlaceResult
import com.example.data.model.SimulationState
import com.example.data.model.TravelMode
import com.example.data.network.PlaceSearchClient
import com.example.simulation.GeoMath
import com.example.simulation.SimulationController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraCommand(
    val id: Long = System.nanoTime(),
    val target: GeoPoint,
    val zoom: Double? = null,
    val pitch: Double? = null,
    val bearing: Double? = null,
    val animate: Boolean = true
)

data class MainHudUiState(
    val controlMode: ControlMode = ControlMode.TELEPORT,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val isSearching: Boolean = false,
    val searchResults: List<SearchPlaceResult> = emptyList(),
    val followBeacon: Boolean = true,
    val showLibrarySheet: Boolean = false,
    val showDiagnosticsSheet: Boolean = false,
    val showSaveSpotDialog: Boolean = false,
    val showSaveRouteDialog: Boolean = false,
    val showOverlayRationaleDialog: Boolean = false,
    val currentCameraPitch: Double = 52.0,
    val currentCameraBearing: Double = 0.0,
    val currentCameraZoom: Double = 15.6,
    val pendingExportRoute: SavedRoute? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GeoShiftRepository(application)
    private val searchClient = PlaceSearchClient()

    val simulationState: StateFlow<SimulationState> = SimulationController.state

    val spots: StateFlow<List<FavoriteSpotEntity>> = repository.spotsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedRoutes: StateFlow<List<SavedRoute>> = repository.routesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserMapPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserMapPreferences())

    private val _hudState = MutableStateFlow(MainHudUiState())
    val hudState: StateFlow<MainHudUiState> = _hudState.asStateFlow()

    private val _cameraCommands = MutableSharedFlow<CameraCommand>(replay = 1, extraBufferCapacity = 8)
    val cameraCommands: SharedFlow<CameraCommand> = _cameraCommands.asSharedFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var searchJob: Job? = null

    init {
        SimulationController.init(application)
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            val startPoint = GeoPoint(prefs.lastLatitude, prefs.lastLongitude, 34.0)
            SimulationController.setInitialCoordinate(startPoint)
            SimulationController.setRealisticVariation(prefs.realisticVariation)
            _hudState.update {
                it.copy(currentCameraPitch = if (prefs.is3DEnabled) 52.0 else 0.0)
            }
            _cameraCommands.tryEmit(
                CameraCommand(
                    target = startPoint,
                    zoom = 15.8,
                    pitch = if (prefs.is3DEnabled) 52.0 else 0.0,
                    bearing = 18.0,
                    animate = false
                )
            )
        }
    }

    fun refreshSystemDiagnostics() {
        SimulationController.refreshMockStatus()
    }

    fun setControlMode(mode: ControlMode) {
        _hudState.update { it.copy(controlMode = mode) }
    }

    fun setSearchExpanded(expanded: Boolean) {
        _hudState.update {
            it.copy(
                isSearchExpanded = expanded,
                searchQuery = if (!expanded) "" else it.searchQuery,
                searchResults = if (!expanded) emptyList() else it.searchResults
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _hudState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _hudState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        val parsedCoord = GeoMath.parseCoordinateInput(trimmed)
        if (parsedCoord != null) {
            _hudState.update {
                it.copy(
                    isSearching = false,
                    searchResults = listOf(
                        SearchPlaceResult(
                            displayName = "Jump to ${GeoMath.formatLatLng(parsedCoord)}",
                            latitude = parsedCoord.latitude,
                            longitude = parsedCoord.longitude,
                            category = "Coordinates"
                        )
                    )
                )
            }
            return
        }

        if (trimmed.length < 2) return
        searchJob = viewModelScope.launch {
            delay(420L)
            _hudState.update { it.copy(isSearching = true) }
            val result = withContext(Dispatchers.IO) { searchClient.search(trimmed) }
            result.onSuccess { list ->
                _hudState.update { it.copy(searchResults = list, isSearching = false) }
            }.onFailure {
                _hudState.update { it.copy(isSearching = false, searchResults = emptyList()) }
                _toastMessages.tryEmit("Search unavailable offline. Enter coordinates like 35.6595, 139.7004")
            }
        }
    }

    fun onSelectSearchResult(result: SearchPlaceResult) {
        val point = GeoPoint(result.latitude, result.longitude, 32.0)
        _hudState.update {
            it.copy(
                isSearchExpanded = false,
                searchQuery = "",
                searchResults = emptyList(),
                followBeacon = false
            )
        }
        SimulationController.setPendingTarget(point)
        _cameraCommands.tryEmit(
            CameraCommand(
                target = point,
                zoom = 16.0,
                pitch = if (preferences.value.is3DEnabled) 52.0 else 0.0,
                animate = true
            )
        )
    }

    fun onMapTap(point: GeoPoint) {
        if (_hudState.value.controlMode == ControlMode.ROUTE) {
            SimulationController.addWaypoint(point)
        } else {
            SimulationController.setPendingTarget(point)
        }
    }

    fun onMapLongPress(point: GeoPoint) {
        SimulationController.setPendingTarget(point)
    }

    fun clearPendingTarget() {
        SimulationController.setPendingTarget(null)
    }

    fun teleportToTarget() {
        val target = simulationState.value.pendingTarget ?: return
        teleportToPoint(target, _hudState.value.currentCameraPitch, _hudState.value.currentCameraBearing)
    }

    fun teleportToSpot(spot: FavoriteSpotEntity) {
        val point = GeoPoint(spot.latitude, spot.longitude, spot.altitude)
        _hudState.update { it.copy(showLibrarySheet = false, followBeacon = true) }
        teleportToPoint(point, spot.cameraPitch, spot.cameraBearing)
        _toastMessages.tryEmit("Teleported to ${spot.name}")
    }

    private fun teleportToPoint(point: GeoPoint, pitch: Double, bearing: Double) {
        SimulationController.teleportTo(point, bearing.toFloat())
        _hudState.update { it.copy(followBeacon = true) }
        _cameraCommands.tryEmit(
            CameraCommand(
                target = point,
                zoom = 16.2,
                pitch = if (preferences.value.is3DEnabled) pitch else 0.0,
                bearing = bearing,
                animate = true
            )
        )
        viewModelScope.launch {
            repository.saveLastCoordinate(point.latitude, point.longitude)
        }
    }

    fun addPendingTargetAsWaypoint() {
        val target = simulationState.value.pendingTarget ?: return
        SimulationController.addWaypoint(target)
        _hudState.update { it.copy(controlMode = ControlMode.ROUTE) }
    }

    fun removeLastWaypoint() = SimulationController.removeLastWaypoint()

    fun clearWaypoints() = SimulationController.clearWaypoints()

    fun startRoute() {
        if (simulationState.value.waypoints.size < 2) {
            _toastMessages.tryEmit("Tap at least 2 points on the 3D map to build a route")
            return
        }
        _hudState.update { it.copy(followBeacon = true) }
        SimulationController.startRoute()
    }

    fun pauseRoute() = SimulationController.pauseRoute()

    fun resumeRoute() = SimulationController.resumeRoute()

    fun stopSimulation() = SimulationController.stopSimulation()

    fun setTravelMode(mode: TravelMode) = SimulationController.setTravelMode(mode)

    fun setCustomSpeedKmh(speed: Double) = SimulationController.setCustomSpeedKmh(speed)

    fun setRealisticVariation(enabled: Boolean) {
        SimulationController.setRealisticVariation(enabled)
        viewModelScope.launch { repository.setRealisticVariationPref(enabled) }
    }

    fun setLoopMode(loopMode: LoopMode) = SimulationController.setLoopMode(loopMode)

    fun updateJoystick(dx: Float, dy: Float) {
        SimulationController.updateJoystickVector(dx, dy)
    }

    fun toggleFloatingJoystick() {
        val currentlyVisible = simulationState.value.isFloatingJoystickVisible
        if (currentlyVisible) {
            SimulationController.setFloatingJoystickVisible(false)
            return
        }
        val context = getApplication<Application>()
        if (Settings.canDrawOverlays(context)) {
            SimulationController.setFloatingJoystickVisible(true)
            _toastMessages.tryEmit("Floating joystick active over all apps")
        } else {
            _hudState.update { it.copy(showOverlayRationaleDialog = true) }
        }
    }

    fun dismissOverlayRationale() {
        _hudState.update { it.copy(showOverlayRationaleDialog = false) }
    }

    fun toggle3DMode() {
        val next = !preferences.value.is3DEnabled
        val nextPitch = if (next) 54.0 else 0.0
        viewModelScope.launch { repository.set3DEnabled(next) }
        _hudState.update { it.copy(currentCameraPitch = nextPitch) }
        _cameraCommands.tryEmit(
            CameraCommand(
                target = simulationState.value.currentPoint,
                pitch = nextPitch,
                animate = true
            )
        )
    }

    fun cycleMapStyle() {
        val styles = MapStylePreset.entries
        val next = styles[(styles.indexOf(preferences.value.mapStyle) + 1) % styles.size]
        viewModelScope.launch { repository.setMapStyle(next) }
        _toastMessages.tryEmit("Map Style: ${next.label}")
    }

    fun resetNorthAndCenter() {
        _hudState.update { it.copy(followBeacon = true) }
        _cameraCommands.tryEmit(
            CameraCommand(
                target = simulationState.value.currentPoint,
                pitch = if (preferences.value.is3DEnabled) 52.0 else 0.0,
                bearing = 0.0,
                zoom = 16.0,
                animate = true
            )
        )
    }

    fun toggleFollowBeacon() {
        val next = !_hudState.value.followBeacon
        _hudState.update { it.copy(followBeacon = next) }
        if (next) {
            _cameraCommands.tryEmit(
                CameraCommand(
                    target = simulationState.value.currentPoint,
                    pitch = if (preferences.value.is3DEnabled) _hudState.value.currentCameraPitch else 0.0,
                    animate = true
                )
            )
        }
    }

    fun onCameraMovedByUser(pitch: Double, bearing: Double, zoom: Double, byGesture: Boolean) {
        _hudState.update {
            it.copy(
                currentCameraPitch = pitch,
                currentCameraBearing = bearing,
                currentCameraZoom = zoom,
                followBeacon = if (byGesture) false else it.followBeacon
            )
        }
    }

    fun setLibrarySheetVisible(visible: Boolean) {
        _hudState.update { it.copy(showLibrarySheet = visible) }
    }

    fun setDiagnosticsSheetVisible(visible: Boolean) {
        if (visible) refreshSystemDiagnostics()
        _hudState.update { it.copy(showDiagnosticsSheet = visible) }
    }

    fun setSaveSpotDialogVisible(visible: Boolean) {
        _hudState.update { it.copy(showSaveSpotDialog = visible) }
    }

    fun setSaveRouteDialogVisible(visible: Boolean) {
        _hudState.update { it.copy(showSaveRouteDialog = visible) }
    }

    fun saveCurrentOrPendingSpot(name: String, tag: String, isQuickPreset: Boolean) {
        val target = simulationState.value.pendingTarget ?: simulationState.value.currentPoint
        val hud = _hudState.value
        viewModelScope.launch {
            repository.saveSpot(
                name = name,
                tag = tag,
                point = target,
                pitch = hud.currentCameraPitch,
                bearing = hud.currentCameraBearing,
                isQuickPreset = isQuickPreset
            )
            _hudState.update { it.copy(showSaveSpotDialog = false) }
            _toastMessages.tryEmit("Saved spot: $name")
        }
    }

    fun toggleSpotQuickPreset(spot: FavoriteSpotEntity) {
        viewModelScope.launch {
            repository.toggleSpotPreset(spot.id, !spot.isQuickPreset)
        }
    }

    fun deleteSpot(spot: FavoriteSpotEntity) {
        viewModelScope.launch {
            repository.deleteSpot(spot.id)
            _toastMessages.tryEmit("Removed ${spot.name}")
        }
    }

    fun saveCurrentRoute(name: String) {
        val sim = simulationState.value
        if (sim.waypoints.size < 2) {
            _toastMessages.tryEmit("Add at least 2 waypoints before saving")
            return
        }
        viewModelScope.launch {
            repository.saveRoute(
                name = name,
                travelMode = sim.travelMode,
                baseSpeedKmh = sim.customSpeedKmh,
                realisticVariation = sim.realisticVariation,
                loopMode = sim.loopMode,
                totalDistanceMeters = sim.totalDistanceMeters,
                waypoints = sim.waypoints
            )
            _hudState.update { it.copy(showSaveRouteDialog = false) }
            _toastMessages.tryEmit("Saved route: $name")
        }
    }

    fun loadSavedRoute(route: SavedRoute) {
        SimulationController.loadRoute(
            name = route.name,
            waypoints = route.waypoints,
            travelMode = route.travelMode,
            speedKmh = route.baseSpeedKmh,
            realisticVariation = route.realisticVariation,
            loopMode = route.loopMode
        )
        _hudState.update {
            it.copy(
                showLibrarySheet = false,
                controlMode = ControlMode.ROUTE,
                followBeacon = true
            )
        }
        route.waypoints.firstOrNull()?.let { first ->
            _cameraCommands.tryEmit(
                CameraCommand(
                    target = first,
                    zoom = 15.2,
                    pitch = if (preferences.value.is3DEnabled) 52.0 else 0.0,
                    animate = true
                )
            )
        }
        _toastMessages.tryEmit("Loaded route: ${route.name}")
    }

    fun deleteSavedRoute(route: SavedRoute) {
        viewModelScope.launch {
            repository.deleteRoute(route.id)
            _toastMessages.tryEmit("Deleted ${route.name}")
        }
    }

    fun importGpxFromUri(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(uri)?.use { stream ->
                        GpxCodec.parse(stream)
                    }
                }.getOrNull()
            }
            if (parsed == null || parsed.points.size < 2) {
                _toastMessages.tryEmit("Could not find at least 2 waypoints in GPX file")
                return@launch
            }
            val totalDist = GeoMath.totalRouteDistanceMeters(parsed.points)
            SimulationController.loadRoute(
                name = parsed.name,
                waypoints = parsed.points
            )
            repository.saveRoute(
                name = parsed.name,
                travelMode = simulationState.value.travelMode,
                baseSpeedKmh = simulationState.value.customSpeedKmh,
                realisticVariation = simulationState.value.realisticVariation,
                loopMode = simulationState.value.loopMode,
                totalDistanceMeters = totalDist,
                waypoints = parsed.points
            )
            _hudState.update {
                it.copy(
                    controlMode = ControlMode.ROUTE,
                    showLibrarySheet = false,
                    followBeacon = true
                )
            }
            _cameraCommands.tryEmit(
                CameraCommand(
                    target = parsed.points.first(),
                    zoom = 15.0,
                    pitch = if (preferences.value.is3DEnabled) 52.0 else 0.0,
                    animate = true
                )
            )
            _toastMessages.tryEmit("Imported GPX: ${parsed.name} (${parsed.points.size} pts)")
        }
    }

    fun prepareExportRoute(route: SavedRoute) {
        _hudState.update { it.copy(pendingExportRoute = route) }
    }

    fun exportRouteToUri(uri: Uri) {
        val route = _hudState.value.pendingExportRoute ?: return
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    val xml = GpxCodec.exportToGpx(route.name, route.waypoints)
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(xml.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            _hudState.update { it.copy(pendingExportRoute = null) }
            _toastMessages.tryEmit(
                if (success) "Exported ${route.name}.gpx" else "Failed to export GPX file"
            )
        }
    }
}
