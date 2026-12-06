package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.GeoPoint
import com.example.data.model.LoopMode
import com.example.data.model.MapStylePreset
import com.example.data.model.TravelMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.geoShiftDataStore: DataStore<Preferences> by preferencesDataStore(name = "geoshift_prefs")

data class SavedRoute(
    val id: Long,
    val name: String,
    val travelMode: TravelMode,
    val baseSpeedKmh: Double,
    val realisticVariation: Boolean,
    val loopMode: LoopMode,
    val totalDistanceMeters: Double,
    val waypoints: List<GeoPoint>,
    val createdAtMillis: Long
)

data class UserMapPreferences(
    val is3DEnabled: Boolean = true,
    val mapStyle: MapStylePreset = MapStylePreset.LIBERTY_3D,
    val lastLatitude: Double = 35.6595,
    val lastLongitude: Double = 139.7004,
    val realisticVariation: Boolean = true
)

class GeoShiftRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = GeoShiftDatabase.getInstance(appContext)
    private val spotDao = db.spotDao()
    private val routeDao = db.routeDao()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val waypointListType = Types.newParameterizedType(List::class.java, GeoPoint::class.java)
    private val waypointAdapter = moshi.adapter<List<GeoPoint>>(waypointListType)

    private object PrefKeys {
        val IS_3D = booleanPreferencesKey("is_3d_enabled")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val LAST_LAT = doublePreferencesKey("last_lat")
        val LAST_LNG = doublePreferencesKey("last_lng")
        val REALISTIC_VARIATION = booleanPreferencesKey("realistic_variation")
    }

    val spotsFlow: Flow<List<FavoriteSpotEntity>> = spotDao.observeAllSpots()

    val routesFlow: Flow<List<SavedRoute>> = routeDao.observeAllRoutes().map { entities ->
        entities.map { entity ->
            val points = runCatching {
                waypointAdapter.fromJson(entity.waypointsJson).orEmpty()
            }.getOrDefault(emptyList())
            val mode = TravelMode.entries.firstOrNull { it.name == entity.travelMode } ?: TravelMode.WALK
            val loop = LoopMode.entries.firstOrNull { it.name == entity.loopMode } ?: LoopMode.NONE
            SavedRoute(
                id = entity.id,
                name = entity.name,
                travelMode = mode,
                baseSpeedKmh = entity.baseSpeedKmh,
                realisticVariation = entity.realisticVariation,
                loopMode = loop,
                totalDistanceMeters = entity.totalDistanceMeters,
                waypoints = points,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    val preferencesFlow: Flow<UserMapPreferences> = appContext.geoShiftDataStore.data.map { prefs ->
        val styleName = prefs[PrefKeys.MAP_STYLE]
        val style = MapStylePreset.entries.firstOrNull { it.name == styleName } ?: MapStylePreset.LIBERTY_3D
        UserMapPreferences(
            is3DEnabled = prefs[PrefKeys.IS_3D] ?: true,
            mapStyle = style,
            lastLatitude = prefs[PrefKeys.LAST_LAT] ?: 35.6595,
            lastLongitude = prefs[PrefKeys.LAST_LNG] ?: 139.7004,
            realisticVariation = prefs[PrefKeys.REALISTIC_VARIATION] ?: true
        )
    }

    suspend fun saveSpot(
        name: String,
        tag: String,
        point: GeoPoint,
        pitch: Double,
        bearing: Double,
        isQuickPreset: Boolean
    ): Long {
        return spotDao.insertSpot(
            FavoriteSpotEntity(
                name = name.trim().ifEmpty { "Saved Pin" },
                tag = tag.trim().ifEmpty { "Custom" },
                latitude = point.latitude,
                longitude = point.longitude,
                altitude = point.altitude,
                cameraPitch = pitch,
                cameraBearing = bearing,
                isQuickPreset = isQuickPreset
            )
        )
    }

    suspend fun toggleSpotPreset(id: Long, isQuickPreset: Boolean) {
        spotDao.updatePresetFlag(id, isQuickPreset)
    }

    suspend fun deleteSpot(id: Long) {
        spotDao.deleteSpotById(id)
    }

    suspend fun saveRoute(
        name: String,
        travelMode: TravelMode,
        baseSpeedKmh: Double,
        realisticVariation: Boolean,
        loopMode: LoopMode,
        totalDistanceMeters: Double,
        waypoints: List<GeoPoint>
    ): Long {
        val json = waypointAdapter.toJson(waypoints)
        return routeDao.insertRoute(
            SavedRouteEntity(
                name = name.trim().ifEmpty { "Custom Route" },
                travelMode = travelMode.name,
                baseSpeedKmh = baseSpeedKmh,
                realisticVariation = realisticVariation,
                loopMode = loopMode.name,
                totalDistanceMeters = totalDistanceMeters,
                waypointsJson = json
            )
        )
    }

    suspend fun deleteRoute(id: Long) {
        routeDao.deleteRouteById(id)
    }

    suspend fun set3DEnabled(enabled: Boolean) {
        appContext.geoShiftDataStore.edit { it[PrefKeys.IS_3D] = enabled }
    }

    suspend fun setMapStyle(style: MapStylePreset) {
        appContext.geoShiftDataStore.edit { it[PrefKeys.MAP_STYLE] = style.name }
    }

    suspend fun saveLastCoordinate(latitude: Double, longitude: Double) {
        appContext.geoShiftDataStore.edit {
            it[PrefKeys.LAST_LAT] = latitude
            it[PrefKeys.LAST_LNG] = longitude
        }
    }

    suspend fun setRealisticVariationPref(enabled: Boolean) {
        appContext.geoShiftDataStore.edit { it[PrefKeys.REALISTIC_VARIATION] = enabled }
    }
}
