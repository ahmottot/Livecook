package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.gpx.GpxCodec
import com.example.data.local.GeoShiftRepository
import com.example.data.model.GeoPoint
import com.example.data.model.LoopMode
import com.example.data.model.SimulationStatus
import com.example.data.model.TravelMode
import com.example.simulation.GeoMath
import com.example.simulation.SimulationController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeoShiftEngineTest {

    @Test
    fun parseCoordinateInput_handlesValidAndInvalidInputs() {
        val parsed = GeoMath.parseCoordinateInput("35.6595, 139.7004")
        assertNotNull(parsed)
        assertEquals(35.6595, parsed!!.latitude, 0.0001)
        assertEquals(139.7004, parsed.longitude, 0.0001)

        val spaceSeparated = GeoMath.parseCoordinateInput("40.7549 -73.9840")
        assertNotNull(spaceSeparated)
        assertEquals(40.7549, spaceSeparated!!.latitude, 0.0001)

        assertNull(GeoMath.parseCoordinateInput("Tokyo Shibuya"))
        assertNull(GeoMath.parseCoordinateInput("99.0, 200.0"))
    }

    @Test
    fun destinationAndDistance_areConsistent() {
        val origin = GeoPoint(35.6595, 139.7004, 30.0)
        val moved = GeoMath.destinationPoint(origin, bearingDeg = 90.0, distanceMeters = 500.0)
        val dist = GeoMath.distanceMeters(origin, moved)
        assertTrue(dist in 495.0..505.0)

        val bearing = GeoMath.bearingDegrees(origin, moved)
        assertTrue(bearing in 88f..92f)
    }

    @Test
    fun gpxExportAndImport_roundTripsWaypoints() {
        val waypoints = listOf(
            GeoPoint(35.6595, 139.7004, 34.0),
            GeoPoint(35.6619, 139.7037, 36.0),
            GeoPoint(35.6645, 139.7010, 38.0)
        )
        val gpxXml = GpxCodec.exportToGpx("Shibuya Loop", waypoints)
        val parsed = GpxCodec.parse(ByteArrayInputStream(gpxXml.toByteArray(Charsets.UTF_8)))

        assertEquals("Shibuya Loop", parsed.name)
        assertEquals(3, parsed.points.size)
        assertEquals(35.6595, parsed.points[0].latitude, 0.0001)
        assertEquals(139.7010, parsed.points[2].longitude, 0.0001)
    }

    @Test
    fun simulationController_teleportRouteAndJoystickLifecycleWorks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SimulationController.init(context)

        val target = GeoPoint(51.5054, -0.0235, 18.0)
        SimulationController.teleportTo(target, bearingDegrees = 45f)
        assertEquals(SimulationStatus.HOLDING_PIN, SimulationController.state.value.simulationStatus)
        assertEquals(51.5054, SimulationController.state.value.currentPoint.latitude, 0.0001)

        SimulationController.clearWaypoints()
        SimulationController.addWaypoint(GeoPoint(51.5054, -0.0235))
        SimulationController.addWaypoint(GeoPoint(51.5080, -0.0200))
        assertEquals(2, SimulationController.state.value.waypoints.size)
        assertTrue(SimulationController.state.value.totalDistanceMeters > 200.0)

        SimulationController.setTravelMode(TravelMode.DRIVE)
        assertEquals(TravelMode.DRIVE.defaultSpeedKmh, SimulationController.state.value.customSpeedKmh, 0.1)

        SimulationController.startRoute()
        assertEquals(SimulationStatus.PLAYING_ROUTE, SimulationController.state.value.simulationStatus)

        SimulationController.pauseRoute()
        assertEquals(SimulationStatus.PAUSED, SimulationController.state.value.simulationStatus)

        SimulationController.resumeRoute()
        assertEquals(SimulationStatus.PLAYING_ROUTE, SimulationController.state.value.simulationStatus)

        SimulationController.updateJoystickVector(0.8f, 0.6f)
        assertTrue(SimulationController.state.value.isJoystickPushing)

        SimulationController.updateJoystickVector(0f, 0f)
        SimulationController.stopSimulation()
        assertEquals(SimulationStatus.IDLE, SimulationController.state.value.simulationStatus)
    }

    @Test
    fun repository_savesAndReadsSpotsAndRoutes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GeoShiftRepository(context)

        val spotId = repo.saveSpot(
            name = "Test Tower",
            tag = "QA",
            point = GeoPoint(48.8584, 2.2945, 36.0),
            pitch = 52.0,
            bearing = 15.0,
            isQuickPreset = true
        )
        assertTrue(spotId > 0L)

        val spots = repo.spotsFlow.first()
        assertTrue(spots.any { it.name == "Test Tower" && it.tag == "QA" })

        val routeId = repo.saveRoute(
            name = "Test Route",
            travelMode = TravelMode.CYCLE,
            baseSpeedKmh = 20.0,
            realisticVariation = true,
            loopMode = LoopMode.LOOP,
            totalDistanceMeters = 450.0,
            waypoints = listOf(GeoPoint(48.8584, 2.2945), GeoPoint(48.8600, 2.2960))
        )
        assertTrue(routeId > 0L)

        val routes = repo.routesFlow.first()
        assertTrue(routes.any { it.name == "Test Route" && it.waypoints.size == 2 })
    }
}
