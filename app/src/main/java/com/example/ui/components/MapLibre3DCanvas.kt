package com.example.ui.components

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.GeoPoint
import com.example.data.model.MapStylePreset
import com.example.data.model.SimulationState
import com.example.data.model.SimulationStatus
import com.example.ui.CameraCommand
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val SRC_ROUTE = "geoshift-route-source"
private const val SRC_WAYPOINTS = "geoshift-waypoints-source"
private const val SRC_TARGET = "geoshift-target-source"
private const val SRC_ACTIVE = "geoshift-active-source"

private const val LAYER_ROUTE_CASING = "geoshift-route-casing"
private const val LAYER_ROUTE_LINE = "geoshift-route-line"
private const val LAYER_WAYPOINTS = "geoshift-waypoints-layer"
private const val LAYER_TARGET_HALO = "geoshift-target-halo"
private const val LAYER_TARGET_CORE = "geoshift-target-core"
private const val LAYER_ACTIVE_HALO = "geoshift-active-halo"
private const val LAYER_ACTIVE_CORE = "geoshift-active-core"

private val OFFLINE_FALLBACK_STYLE_JSON = """
{
  "version": 8,
  "name": "GeoShift Offline Dark",
  "sources": {},
  "layers": [
    {
      "id": "background",
      "type": "background",
      "paint": {
        "background-color": "#0B101B"
      }
    }
  ]
}
""".trimIndent()

@Composable
fun MapLibre3DCanvas(
    simulationState: SimulationState,
    mapStyle: MapStylePreset,
    is3DEnabled: Boolean,
    followBeacon: Boolean,
    cameraCommands: SharedFlow<CameraCommand>,
    onMapTap: (GeoPoint) -> Unit,
    onMapLongPress: (GeoPoint) -> Unit,
    onCameraMoved: (pitch: Double, bearing: Double, zoom: Double, byGesture: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnMapTap by rememberUpdatedState(onMapTap)
    val currentOnMapLongPress by rememberUpdatedState(onMapLongPress)
    val currentOnCameraMoved by rememberUpdatedState(onCameraMoved)
    val currentSimState by rememberUpdatedState(simulationState)

    remember { MapLibre.getInstance(context.applicationContext) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var activeStyle by remember { mutableStateOf<Style?>(null) }
    var loadedStyleUri by remember { mutableStateOf<String?>(null) }
    var fallbackApplied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        val currentState = lifecycleOwner.lifecycle.currentState
        if (currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false
                isTiltGesturesEnabled = true
                isRotateGesturesEnabled = true
            }
            map.setMaxPitchPreference(60.0)
            map.setMinZoomPreference(2.0)
            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(
                            LatLng(
                                currentSimState.currentPoint.latitude,
                                currentSimState.currentPoint.longitude
                            )
                        )
                        .zoom(15.8)
                        .tilt(if (is3DEnabled) 52.0 else 0.0)
                        .bearing(18.0)
                        .build()
                )
            )

            map.addOnMapClickListener { latLng ->
                currentOnMapTap(GeoPoint(latLng.latitude, latLng.longitude, currentSimState.currentPoint.altitude))
                true
            }
            map.addOnMapLongClickListener { latLng ->
                currentOnMapLongPress(GeoPoint(latLng.latitude, latLng.longitude, currentSimState.currentPoint.altitude))
                true
            }
            var gestureMove = false
            map.addOnCameraMoveStartedListener { reason ->
                gestureMove = reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE
            }
            map.addOnCameraIdleListener {
                val pos = map.cameraPosition
                currentOnCameraMoved(pos.tilt, pos.bearing, pos.zoom, gestureMove)
                gestureMove = false
            }

            mapView.addOnDidFailLoadingMapListener {
                if (!fallbackApplied) {
                    fallbackApplied = true
                    map.setStyle(Style.Builder().fromJson(OFFLINE_FALLBACK_STYLE_JSON)) { style ->
                        ensureOverlayLayers(style)
                        activeStyle = style
                        updateOverlaySources(style, currentSimState)
                    }
                }
            }

            mapLibreMap = map
        }
    }

    LaunchedEffect(mapLibreMap, mapStyle) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (loadedStyleUri == mapStyle.styleUrl) return@LaunchedEffect
        fallbackApplied = false
        loadedStyleUri = mapStyle.styleUrl
        map.setStyle(Style.Builder().fromUri(mapStyle.styleUrl)) { style ->
            ensureOverlayLayers(style)
            activeStyle = style
            updateOverlaySources(style, currentSimState)
        }
    }

    LaunchedEffect(activeStyle, simulationState) {
        val style = activeStyle ?: return@LaunchedEffect
        updateOverlaySources(style, simulationState)
    }

    LaunchedEffect(mapLibreMap, cameraCommands) {
        val map = mapLibreMap ?: return@LaunchedEffect
        cameraCommands.collectLatest { cmd ->
            val currentPos = map.cameraPosition
            val nextPosition = CameraPosition.Builder()
                .target(LatLng(cmd.target.latitude, cmd.target.longitude))
                .zoom(cmd.zoom ?: currentPos.zoom)
                .tilt((cmd.pitch ?: currentPos.tilt).coerceIn(0.0, 60.0))
                .bearing(cmd.bearing ?: currentPos.bearing)
                .build()
            val update = CameraUpdateFactory.newCameraPosition(nextPosition)
            if (cmd.animate) {
                map.animateCamera(update, 750)
            } else {
                map.moveCamera(update)
            }
        }
    }

    LaunchedEffect(mapLibreMap, simulationState.currentPoint, followBeacon, is3DEnabled) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!followBeacon) return@LaunchedEffect
        if (simulationState.simulationStatus != SimulationStatus.PLAYING_ROUTE &&
            !simulationState.isJoystickPushing
        ) {
            return@LaunchedEffect
        }
        val currentPos = map.cameraPosition
        val targetPosition = CameraPosition.Builder()
            .target(LatLng(simulationState.currentPoint.latitude, simulationState.currentPoint.longitude))
            .zoom(currentPos.zoom.coerceAtLeast(15.2))
            .tilt(if (is3DEnabled) currentPos.tilt.coerceIn(45.0, 60.0) else 0.0)
            .bearing(currentPos.bearing)
            .build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(targetPosition), 260)
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}

private fun ensureOverlayLayers(style: Style) {
    if (style.getSource(SRC_ROUTE) == null) {
        style.addSource(GeoJsonSource(SRC_ROUTE))
    }
    if (style.getSource(SRC_WAYPOINTS) == null) {
        style.addSource(GeoJsonSource(SRC_WAYPOINTS))
    }
    if (style.getSource(SRC_TARGET) == null) {
        style.addSource(GeoJsonSource(SRC_TARGET))
    }
    if (style.getSource(SRC_ACTIVE) == null) {
        style.addSource(GeoJsonSource(SRC_ACTIVE))
    }

    if (style.getLayer(LAYER_ROUTE_CASING) == null) {
        style.addLayer(
            LineLayer(LAYER_ROUTE_CASING, SRC_ROUTE).withProperties(
                lineColor(Color.parseColor("#22D3EE")),
                lineWidth(10f),
                lineOpacity(0.28f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_ROUTE_LINE) == null) {
        style.addLayer(
            LineLayer(LAYER_ROUTE_LINE, SRC_ROUTE).withProperties(
                lineColor(Color.parseColor("#22D3EE")),
                lineWidth(4.2f),
                lineOpacity(0.95f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_WAYPOINTS) == null) {
        style.addLayer(
            CircleLayer(LAYER_WAYPOINTS, SRC_WAYPOINTS).withProperties(
                circleRadius(6f),
                circleColor(Color.parseColor("#0B101B")),
                circleStrokeColor(Color.parseColor("#22D3EE")),
                circleStrokeWidth(2.6f)
            )
        )
    }
    if (style.getLayer(LAYER_TARGET_HALO) == null) {
        style.addLayer(
            CircleLayer(LAYER_TARGET_HALO, SRC_TARGET).withProperties(
                circleRadius(16f),
                circleColor(Color.parseColor("#F59E0B")),
                circleOpacity(0.26f)
            )
        )
    }
    if (style.getLayer(LAYER_TARGET_CORE) == null) {
        style.addLayer(
            CircleLayer(LAYER_TARGET_CORE, SRC_TARGET).withProperties(
                circleRadius(7.5f),
                circleColor(Color.parseColor("#F59E0B")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(2.2f)
            )
        )
    }
    if (style.getLayer(LAYER_ACTIVE_HALO) == null) {
        style.addLayer(
            CircleLayer(LAYER_ACTIVE_HALO, SRC_ACTIVE).withProperties(
                circleRadius(20f),
                circleColor(Color.parseColor("#10B981")),
                circleOpacity(0.28f)
            )
        )
    }
    if (style.getLayer(LAYER_ACTIVE_CORE) == null) {
        style.addLayer(
            CircleLayer(LAYER_ACTIVE_CORE, SRC_ACTIVE).withProperties(
                circleRadius(8.5f),
                circleColor(Color.parseColor("#10B981")),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(2.8f)
            )
        )
    }
}

private fun updateOverlaySources(style: Style, state: SimulationState) {
    val routeSource = style.getSourceAs<GeoJsonSource>(SRC_ROUTE)
    val waypointsSource = style.getSourceAs<GeoJsonSource>(SRC_WAYPOINTS)
    val targetSource = style.getSourceAs<GeoJsonSource>(SRC_TARGET)
    val activeSource = style.getSourceAs<GeoJsonSource>(SRC_ACTIVE)

    if (state.waypoints.size >= 2) {
        val linePoints = state.waypoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        routeSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(linePoints)))
    } else {
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    val waypointFeatures = state.waypoints.map {
        Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude))
    }
    waypointsSource?.setGeoJson(FeatureCollection.fromFeatures(waypointFeatures))

    val target = state.pendingTarget
    if (target != null) {
        targetSource?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(target.longitude, target.latitude)))
    } else {
        targetSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    activeSource?.setGeoJson(
        Feature.fromGeometry(
            Point.fromLngLat(state.currentPoint.longitude, state.currentPoint.latitude)
        )
    )
}
