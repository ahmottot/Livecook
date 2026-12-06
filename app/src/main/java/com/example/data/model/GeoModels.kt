package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 28.0
)

enum class TravelMode(
    val label: String,
    val shortBadge: String,
    val defaultSpeedKmh: Double,
    val minSpeedKmh: Double,
    val maxSpeedKmh: Double
) {
    WALK("Walk", "W", 5.0, 1.5, 10.0),
    CYCLE("Cycle", "C", 18.0, 8.0, 42.0),
    DRIVE("Drive", "D", 55.0, 20.0, 140.0),
    FLIGHT("Flight", "F", 320.0, 120.0, 950.0)
}

enum class LoopMode(val label: String) {
    NONE("One-Way"),
    LOOP("Loop"),
    PING_PONG("Round Trip")
}

enum class ControlMode(val label: String) {
    TELEPORT("Teleport"),
    ROUTE("Route"),
    JOYSTICK("Joystick")
}

enum class MapStylePreset(
    val label: String,
    val styleUrl: String
) {
    LIBERTY_3D("3D Liberty", "https://tiles.openfreemap.org/styles/liberty"),
    BRIGHT_3D("3D Bright", "https://tiles.openfreemap.org/styles/bright"),
    POSITRON_CLEAN("Clean Mono", "https://tiles.openfreemap.org/styles/positron")
}

enum class MockProviderStatus {
    ACTIVE,
    MOCK_OPTION_REQUIRED,
    SIMULATION_PREVIEW
}

enum class SimulationStatus {
    IDLE,
    HOLDING_PIN,
    PLAYING_ROUTE,
    PAUSED
}

data class SearchPlaceResult(
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
    val category: String
)

data class SimulationState(
    val currentPoint: GeoPoint = GeoPoint(35.6595, 139.7004, 34.0),
    val pendingTarget: GeoPoint? = null,
    val waypoints: List<GeoPoint> = emptyList(),
    val activeRouteName: String? = null,
    val bearingDegrees: Float = 0f,
    val liveSpeedKmh: Double = 0.0,
    val accuracyMeters: Float = 4.2f,
    val travelMode: TravelMode = TravelMode.WALK,
    val customSpeedKmh: Double = TravelMode.WALK.defaultSpeedKmh,
    val realisticVariation: Boolean = true,
    val loopMode: LoopMode = LoopMode.NONE,
    val simulationStatus: SimulationStatus = SimulationStatus.IDLE,
    val mockProviderStatus: MockProviderStatus = MockProviderStatus.SIMULATION_PREVIEW,
    val routeProgress: Float = 0f,
    val totalDistanceMeters: Double = 0.0,
    val remainingDistanceMeters: Double = 0.0,
    val etaSeconds: Long = 0L,
    val isFloatingJoystickVisible: Boolean = false,
    val isJoystickPushing: Boolean = false
)
