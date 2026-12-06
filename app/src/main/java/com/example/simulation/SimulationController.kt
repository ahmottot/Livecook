package com.example.simulation

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.model.GeoPoint
import com.example.data.model.LoopMode
import com.example.data.model.MockProviderStatus
import com.example.data.model.SimulationState
import com.example.data.model.SimulationStatus
import com.example.data.model.TravelMode
import com.example.service.LocationSimulationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object SimulationController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(SimulationState())
    val state: StateFlow<SimulationState> = _state.asStateFlow()

    private var injector: MockLocationInjector? = null
    private var appContext: Context? = null

    private var activeTickerJob: Job? = null
    private var joystickVectorX: Float = 0f
    private var joystickVectorY: Float = 0f

    private var currentRoutePoints: List<GeoPoint> = emptyList()
    private var segmentIndex: Int = 0
    private var segmentProgressMeters: Double = 0.0
    private var pingPongReverse: Boolean = false
    private var elapsedPhaseSeconds: Double = 0.0

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            injector = MockLocationInjector(context.applicationContext)
        }
        refreshMockStatus()
    }

    fun refreshMockStatus() {
        val inj = injector ?: return
        val status = if (inj.isMockLocationAppSelected()) {
            if (_state.value.simulationStatus == SimulationStatus.IDLE) {
                MockProviderStatus.ACTIVE
            } else {
                _state.value.mockProviderStatus
            }
        } else {
            MockProviderStatus.MOCK_OPTION_REQUIRED
        }
        _state.update { it.copy(mockProviderStatus = status) }
    }

    fun isOverlayPermissionGranted(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun setInitialCoordinate(point: GeoPoint) {
        _state.update { it.copy(currentPoint = point) }
    }

    fun setPendingTarget(point: GeoPoint?) {
        _state.update { it.copy(pendingTarget = point) }
    }

    fun teleportTo(point: GeoPoint, bearingDegrees: Float = _state.value.bearingDegrees) {
        activeTickerJob?.cancel()
        joystickVectorX = 0f
        joystickVectorY = 0f

        _state.update {
            it.copy(
                currentPoint = point,
                pendingTarget = null,
                bearingDegrees = bearingDegrees,
                liveSpeedKmh = 0.0,
                simulationStatus = SimulationStatus.HOLDING_PIN,
                isJoystickPushing = false
            )
        }
        pushCurrentLocationToProvider(speedMps = 0f)
        startHoldLoop()
        ensureForegroundServiceRunning()
    }

    fun addWaypoint(point: GeoPoint) {
        _state.update { current ->
            val updated = current.waypoints + point
            val totalDist = GeoMath.totalRouteDistanceMeters(updated)
            val eta = estimateEtaSeconds(totalDist, current.customSpeedKmh)
            current.copy(
                waypoints = updated,
                pendingTarget = null,
                totalDistanceMeters = totalDist,
                remainingDistanceMeters = totalDist,
                etaSeconds = eta
            )
        }
    }

    fun removeLastWaypoint() {
        _state.update { current ->
            if (current.waypoints.isEmpty()) return@update current
            val updated = current.waypoints.dropLast(1)
            val totalDist = GeoMath.totalRouteDistanceMeters(updated)
            val eta = estimateEtaSeconds(totalDist, current.customSpeedKmh)
            current.copy(
                waypoints = updated,
                totalDistanceMeters = totalDist,
                remainingDistanceMeters = totalDist,
                etaSeconds = eta
            )
        }
    }

    fun clearWaypoints() {
        if (_state.value.simulationStatus == SimulationStatus.PLAYING_ROUTE ||
            _state.value.simulationStatus == SimulationStatus.PAUSED
        ) {
            stopSimulation()
        }
        _state.update {
            it.copy(
                waypoints = emptyList(),
                activeRouteName = null,
                routeProgress = 0f,
                totalDistanceMeters = 0.0,
                remainingDistanceMeters = 0.0,
                etaSeconds = 0L
            )
        }
    }

    fun loadRoute(
        name: String?,
        waypoints: List<GeoPoint>,
        travelMode: TravelMode? = null,
        speedKmh: Double? = null,
        realisticVariation: Boolean? = null,
        loopMode: LoopMode? = null
    ) {
        activeTickerJob?.cancel()
        val resolvedMode = travelMode ?: _state.value.travelMode
        val resolvedSpeed = speedKmh ?: resolvedMode.defaultSpeedKmh
        val resolvedTotal = GeoMath.totalRouteDistanceMeters(waypoints)
        val first = waypoints.firstOrNull() ?: _state.value.currentPoint
        _state.update {
            it.copy(
                currentPoint = first,
                pendingTarget = null,
                waypoints = waypoints,
                activeRouteName = name,
                travelMode = resolvedMode,
                customSpeedKmh = resolvedSpeed,
                realisticVariation = realisticVariation ?: it.realisticVariation,
                loopMode = loopMode ?: it.loopMode,
                routeProgress = 0f,
                totalDistanceMeters = resolvedTotal,
                remainingDistanceMeters = resolvedTotal,
                etaSeconds = estimateEtaSeconds(resolvedTotal, resolvedSpeed),
                simulationStatus = SimulationStatus.HOLDING_PIN,
                liveSpeedKmh = 0.0
            )
        }
        pushCurrentLocationToProvider(0f)
    }

    fun setTravelMode(mode: TravelMode) {
        _state.update { current ->
            val eta = estimateEtaSeconds(current.remainingDistanceMeters, mode.defaultSpeedKmh)
            current.copy(
                travelMode = mode,
                customSpeedKmh = mode.defaultSpeedKmh,
                etaSeconds = eta
            )
        }
    }

    fun setCustomSpeedKmh(speedKmh: Double) {
        _state.update { current ->
            val clamped = speedKmh.coerceIn(1.0, 950.0)
            current.copy(
                customSpeedKmh = clamped,
                etaSeconds = estimateEtaSeconds(current.remainingDistanceMeters, clamped)
            )
        }
    }

    fun setRealisticVariation(enabled: Boolean) {
        _state.update { it.copy(realisticVariation = enabled) }
    }

    fun setLoopMode(loopMode: LoopMode) {
        _state.update { it.copy(loopMode = loopMode) }
    }

    fun startRoute() {
        val points = _state.value.waypoints
        if (points.size < 2) return

        currentRoutePoints = points
        segmentIndex = 0
        segmentProgressMeters = 0.0
        pingPongReverse = false
        elapsedPhaseSeconds = 0.0

        val totalDist = GeoMath.totalRouteDistanceMeters(points)
        val initialBearing = GeoMath.bearingDegrees(points[0], points[1])
        _state.update {
            it.copy(
                currentPoint = points[0],
                pendingTarget = null,
                bearingDegrees = initialBearing,
                routeProgress = 0f,
                totalDistanceMeters = totalDist,
                remainingDistanceMeters = totalDist,
                etaSeconds = estimateEtaSeconds(totalDist, it.customSpeedKmh),
                simulationStatus = SimulationStatus.PLAYING_ROUTE
            )
        }
        ensureForegroundServiceRunning()
        startRoutePlaybackLoop()
    }

    fun pauseRoute() {
        if (_state.value.simulationStatus != SimulationStatus.PLAYING_ROUTE) return
        activeTickerJob?.cancel()
        _state.update {
            it.copy(
                simulationStatus = SimulationStatus.PAUSED,
                liveSpeedKmh = 0.0
            )
        }
        pushCurrentLocationToProvider(0f)
        startHoldLoop()
    }

    fun resumeRoute() {
        if (_state.value.simulationStatus != SimulationStatus.PAUSED) return
        if (currentRoutePoints.size < 2) {
            currentRoutePoints = _state.value.waypoints
        }
        if (currentRoutePoints.size < 2) return
        _state.update { it.copy(simulationStatus = SimulationStatus.PLAYING_ROUTE) }
        ensureForegroundServiceRunning()
        startRoutePlaybackLoop()
    }

    fun stopSimulation() {
        activeTickerJob?.cancel()
        joystickVectorX = 0f
        joystickVectorY = 0f
        injector?.releaseProviders()
        _state.update {
            it.copy(
                simulationStatus = SimulationStatus.IDLE,
                liveSpeedKmh = 0.0,
                routeProgress = 0f,
                isJoystickPushing = false,
                isFloatingJoystickVisible = false
            )
        }
        stopForegroundService()
    }

    fun setFloatingJoystickVisible(visible: Boolean) {
        _state.update { it.copy(isFloatingJoystickVisible = visible) }
        if (visible || _state.value.simulationStatus != SimulationStatus.IDLE) {
            ensureForegroundServiceRunning()
        } else {
            stopForegroundService()
        }
    }

    fun updateJoystickVector(dx: Float, dy: Float) {
        joystickVectorX = dx.coerceIn(-1f, 1f)
        joystickVectorY = dy.coerceIn(-1f, 1f)
        val magnitude = hypot(joystickVectorX.toDouble(), joystickVectorY.toDouble())
        if (magnitude < 0.08) {
            joystickVectorX = 0f
            joystickVectorY = 0f
            _state.update {
                it.copy(
                    isJoystickPushing = false,
                    liveSpeedKmh = if (it.simulationStatus == SimulationStatus.PLAYING_ROUTE) it.liveSpeedKmh else 0.0
                )
            }
            if (_state.value.simulationStatus != SimulationStatus.PLAYING_ROUTE &&
                _state.value.simulationStatus != SimulationStatus.IDLE
            ) {
                startHoldLoop()
            }
            return
        }

        if (_state.value.simulationStatus == SimulationStatus.PLAYING_ROUTE) {
            pauseRoute()
        }

        if (_state.value.simulationStatus == SimulationStatus.IDLE) {
            _state.update { it.copy(simulationStatus = SimulationStatus.HOLDING_PIN) }
        }
        _state.update { it.copy(isJoystickPushing = true) }
        ensureForegroundServiceRunning()
        startJoystickLoopIfNeeded()
    }

    private fun startHoldLoop() {
        activeTickerJob?.cancel()
        activeTickerJob = scope.launch {
            while (isActive) {
                val status = _state.value.simulationStatus
                if (status != SimulationStatus.HOLDING_PIN && status != SimulationStatus.PAUSED) {
                    break
                }
                if (!_state.value.isJoystickPushing) {
                    pushCurrentLocationToProvider(0f)
                }
                delay(1000L)
            }
        }
    }

    private fun startJoystickLoopIfNeeded() {
        if (activeTickerJob?.isActive == true && _state.value.isJoystickPushing) return
        activeTickerJob?.cancel()
        activeTickerJob = scope.launch {
            val tickMs = 100L
            val dtSeconds = tickMs / 1000.0
            while (isActive) {
                val mag = hypot(joystickVectorX.toDouble(), joystickVectorY.toDouble()).coerceIn(0.0, 1.0)
                if (mag < 0.08) {
                    _state.update { it.copy(isJoystickPushing = false, liveSpeedKmh = 0.0) }
                    startHoldLoop()
                    break
                }

                val current = _state.value
                // East is +X, North is +Y -> bearing clockwise from North
                val rawBearing = Math.toDegrees(atan2(joystickVectorX.toDouble(), joystickVectorY.toDouble()))
                val bearingDeg = ((rawBearing + 360.0) % 360.0)
                val jitterFactor = if (current.realisticVariation) {
                    1.0 + 0.08 * sin(elapsedPhaseSeconds * 2.1)
                } else {
                    1.0
                }
                elapsedPhaseSeconds += dtSeconds
                val speedKmh = current.customSpeedKmh * mag * jitterFactor
                val speedMps = speedKmh / 3.6
                val stepMeters = speedMps * dtSeconds

                val nextPoint = GeoMath.destinationPoint(current.currentPoint, bearingDeg, stepMeters)
                _state.update {
                    it.copy(
                        currentPoint = nextPoint,
                        bearingDegrees = bearingDeg.toFloat(),
                        liveSpeedKmh = speedKmh,
                        accuracyMeters = if (it.realisticVariation) {
                            (3.5f + (abs(sin(elapsedPhaseSeconds * 1.4)) * 3.8).toFloat())
                        } else {
                            3.0f
                        },
                        simulationStatus = SimulationStatus.HOLDING_PIN,
                        isJoystickPushing = true
                    )
                }
                pushCurrentLocationToProvider(speedMps.toFloat())
                delay(tickMs)
            }
        }
    }

    private fun startRoutePlaybackLoop() {
        activeTickerJob?.cancel()
        activeTickerJob = scope.launch {
            val tickMs = 200L
            val dtSeconds = tickMs / 1000.0
            while (isActive && _state.value.simulationStatus == SimulationStatus.PLAYING_ROUTE) {
                val pts = currentRoutePoints
                if (pts.size < 2) break

                val current = _state.value
                val fromIdx = if (!pingPongReverse) segmentIndex else (pts.lastIndex - segmentIndex)
                val toIdx = if (!pingPongReverse) segmentIndex + 1 else (pts.lastIndex - segmentIndex - 1)

                if (fromIdx !in pts.indices || toIdx !in pts.indices) {
                    handleRouteEnd()
                    continue
                }

                val startPt = pts[fromIdx]
                val endPt = pts[toIdx]
                val segLen = GeoMath.distanceMeters(startPt, endPt).coerceAtLeast(0.5)
                val segBearing = GeoMath.bearingDegrees(startPt, endPt)

                // Realistic speed variation: sinusoidal pace drift + corner deceleration
                elapsedPhaseSeconds += dtSeconds
                val speedMultiplier = if (current.realisticVariation) {
                    val wave = 1.0 + 0.14 * sin(elapsedPhaseSeconds * 0.9) + 0.05 * sin(elapsedPhaseSeconds * 2.7)
                    val cornerFactor = if (segmentProgressMeters < 18.0 || (segLen - segmentProgressMeters) < 18.0) {
                        0.72
                    } else {
                        1.0
                    }
                    (wave * cornerFactor).coerceIn(0.55, 1.25)
                } else {
                    1.0
                }

                val activeSpeedKmh = current.customSpeedKmh * speedMultiplier
                val activeSpeedMps = activeSpeedKmh / 3.6
                segmentProgressMeters += activeSpeedMps * dtSeconds

                while (segmentProgressMeters >= segLen) {
                    segmentProgressMeters -= segLen
                    segmentIndex++
                    if (segmentIndex >= pts.lastIndex) {
                        val shouldContinue = handleRouteEnd()
                        if (!shouldContinue) return@launch
                        break
                    }
                }

                val safeFromIdx = if (!pingPongReverse) {
                    segmentIndex.coerceIn(0, pts.lastIndex - 1)
                } else {
                    (pts.lastIndex - segmentIndex).coerceIn(1, pts.lastIndex)
                }
                val safeToIdx = if (!pingPongReverse) safeFromIdx + 1 else safeFromIdx - 1
                val curA = pts[safeFromIdx]
                val curB = pts[safeToIdx]
                val curSegLen = GeoMath.distanceMeters(curA, curB).coerceAtLeast(0.5)
                val frac = (segmentProgressMeters / curSegLen).coerceIn(0.0, 1.0)

                var interpolated = GeoMath.interpolate(curA, curB, frac)
                if (current.realisticVariation) {
                    val altUndulation = sin(elapsedPhaseSeconds * 0.6) * 1.4
                    interpolated = interpolated.copy(altitude = interpolated.altitude + altUndulation)
                }

                val coveredMeters = computeCoveredMeters(pts, segmentIndex, segmentProgressMeters, pingPongReverse)
                val totalDist = current.totalDistanceMeters.coerceAtLeast(1.0)
                val remaining = (totalDist - coveredMeters).coerceAtLeast(0.0)
                val progress = (coveredMeters / totalDist).toFloat().coerceIn(0f, 1f)
                val accuracy = if (current.realisticVariation) {
                    3.2f + (Random.nextFloat() * 3.2f)
                } else {
                    2.5f
                }

                _state.update {
                    it.copy(
                        currentPoint = interpolated,
                        bearingDegrees = GeoMath.bearingDegrees(curA, curB),
                        liveSpeedKmh = activeSpeedKmh,
                        accuracyMeters = accuracy,
                        routeProgress = progress,
                        remainingDistanceMeters = remaining,
                        etaSeconds = estimateEtaSeconds(remaining, activeSpeedKmh)
                    )
                }
                pushCurrentLocationToProvider(activeSpeedMps.toFloat())
                delay(tickMs)
            }
        }
    }

    private fun handleRouteEnd(): Boolean {
        return when (_state.value.loopMode) {
            LoopMode.NONE -> {
                val endPt = currentRoutePoints.last()
                _state.update {
                    it.copy(
                        currentPoint = endPt,
                        routeProgress = 1f,
                        remainingDistanceMeters = 0.0,
                        etaSeconds = 0L,
                        liveSpeedKmh = 0.0,
                        simulationStatus = SimulationStatus.HOLDING_PIN
                    )
                }
                pushCurrentLocationToProvider(0f)
                startHoldLoop()
                false
            }
            LoopMode.LOOP -> {
                segmentIndex = 0
                segmentProgressMeters = 0.0
                true
            }
            LoopMode.PING_PONG -> {
                pingPongReverse = !pingPongReverse
                segmentIndex = 0
                segmentProgressMeters = 0.0
                true
            }
        }
    }

    private fun computeCoveredMeters(
        pts: List<GeoPoint>,
        segIdx: Int,
        segProgMeters: Double,
        reversed: Boolean
    ): Double {
        var covered = 0.0
        for (i in 0 until segIdx.coerceAtMost(pts.lastIndex)) {
            val aIdx = if (!reversed) i else pts.lastIndex - i
            val bIdx = if (!reversed) i + 1 else pts.lastIndex - i - 1
            if (aIdx in pts.indices && bIdx in pts.indices) {
                covered += GeoMath.distanceMeters(pts[aIdx], pts[bIdx])
            }
        }
        return covered + segProgMeters
    }

    private fun estimateEtaSeconds(distanceMeters: Double, speedKmh: Double): Long {
        if (distanceMeters <= 0.0 || speedKmh <= 0.1) return 0L
        val speedMps = speedKmh / 3.6
        return (distanceMeters / speedMps).toLong()
    }

    private fun pushCurrentLocationToProvider(speedMps: Float) {
        val current = _state.value
        val inj = injector ?: return
        val status = inj.pushLocation(
            point = current.currentPoint,
            bearingDegrees = current.bearingDegrees,
            speedMps = speedMps,
            accuracyMeters = current.accuracyMeters
        )
        if (status != current.mockProviderStatus) {
            _state.update { it.copy(mockProviderStatus = status) }
        }
    }

    private fun ensureForegroundServiceRunning() {
        val ctx = appContext ?: return
        val intent = Intent(ctx, LocationSimulationService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }

    private fun stopForegroundService() {
        val ctx = appContext ?: return
        val intent = Intent(ctx, LocationSimulationService::class.java)
        runCatching { ctx.stopService(intent) }
    }
}
