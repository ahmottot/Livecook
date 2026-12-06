package com.example.simulation

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.model.GeoPoint
import com.example.data.model.MockProviderStatus
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices

class MockLocationInjector(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    private var providersInitialized = false
    private var fusedMockModeEnabled = false

    fun isMockLocationAppSelected(): Boolean {
        return runCatching {
            val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_MOCK_LOCATION,
                    Process.myUid(),
                    appContext.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_MOCK_LOCATION,
                    Process.myUid(),
                    appContext.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun ensureTestProviders(): Boolean {
        val lm = locationManager ?: return false
        if (providersInitialized) return true
        return try {
            setupProvider(lm, LocationManager.GPS_PROVIDER, requiresSatellite = true, requiresNetwork = false)
            setupProvider(lm, LocationManager.NETWORK_PROVIDER, requiresSatellite = false, requiresNetwork = true)
            providersInitialized = true
            true
        } catch (_: SecurityException) {
            providersInitialized = false
            false
        } catch (_: IllegalArgumentException) {
            providersInitialized = true
            true
        }
    }

    @SuppressLint("WrongConstant")
    @Suppress("DEPRECATION")
    private fun setupProvider(
        lm: LocationManager,
        providerName: String,
        requiresSatellite: Boolean,
        requiresNetwork: Boolean
    ) {
        runCatching { lm.removeTestProvider(providerName) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val props = ProviderProperties.Builder()
                .setHasAltitudeSupport(true)
                .setHasSpeedSupport(true)
                .setHasBearingSupport(true)
                .setHasNetworkRequirement(requiresNetwork)
                .setHasSatelliteRequirement(requiresSatellite)
                .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                .setAccuracy(ProviderProperties.ACCURACY_FINE)
                .build()
            lm.addTestProvider(providerName, props)
        } else {
            lm.addTestProvider(
                providerName,
                requiresNetwork,
                requiresSatellite,
                false,
                false,
                true,
                true,
                true,
                android.location.Criteria.POWER_LOW,
                android.location.Criteria.ACCURACY_FINE
            )
        }
        lm.setTestProviderEnabled(providerName, true)
    }

    @SuppressLint("MissingPermission")
    fun pushLocation(
        point: GeoPoint,
        bearingDegrees: Float,
        speedMps: Float,
        accuracyMeters: Float
    ): MockProviderStatus {
        val mockSelected = isMockLocationAppSelected()
        if (!mockSelected) {
            return MockProviderStatus.MOCK_OPTION_REQUIRED
        }

        var injectedAny = false
        val lm = locationManager
        if (lm != null && ensureTestProviders()) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
                val loc = buildLocation(provider, point, bearingDegrees, speedMps, accuracyMeters)
                runCatching {
                    lm.setTestProviderLocation(provider, loc)
                    injectedAny = true
                }
            }
        }

        if (hasLocationPermission()) {
            runCatching {
                if (!fusedMockModeEnabled) {
                    fusedClient.setMockMode(true)
                        .addOnSuccessListener { fusedMockModeEnabled = true }
                        .addOnFailureListener { fusedMockModeEnabled = false }
                }
                val fusedLoc = buildLocation(
                    LocationManager.GPS_PROVIDER,
                    point,
                    bearingDegrees,
                    speedMps,
                    accuracyMeters
                )
                fusedClient.setMockLocation(fusedLoc)
                    .addOnFailureListener { /* Handled via AppOps & LocationManager status */ }
                injectedAny = true
            }
        }

        return if (injectedAny) MockProviderStatus.ACTIVE else MockProviderStatus.MOCK_OPTION_REQUIRED
    }

    private fun buildLocation(
        provider: String,
        point: GeoPoint,
        bearingDegrees: Float,
        speedMps: Float,
        accuracyMeters: Float
    ): Location {
        return Location(provider).apply {
            latitude = point.latitude
            longitude = point.longitude
            altitude = point.altitude
            bearing = bearingDegrees
            speed = speedMps
            accuracy = accuracyMeters
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                verticalAccuracyMeters = 3.2f
                speedAccuracyMetersPerSecond = 0.7f
                bearingAccuracyDegrees = 4.5f
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun releaseProviders() {
        val lm = locationManager
        if (lm != null && providersInitialized) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
                runCatching {
                    lm.setTestProviderEnabled(provider, false)
                    lm.removeTestProvider(provider)
                }
            }
        }
        providersInitialized = false

        if (fusedMockModeEnabled && hasLocationPermission()) {
            runCatching { fusedClient.setMockMode(false) }
        }
        fusedMockModeEnabled = false
    }
}
