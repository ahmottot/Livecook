package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "favorite_spots")
data class FavoriteSpotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val tag: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 28.0,
    val cameraPitch: Double = 52.0,
    val cameraBearing: Double = 0.0,
    val isQuickPreset: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_routes")
data class SavedRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val travelMode: String,
    val baseSpeedKmh: Double,
    val realisticVariation: Boolean,
    val loopMode: String,
    val totalDistanceMeters: Double,
    val waypointsJson: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface SpotDao {
    @Query("SELECT * FROM favorite_spots ORDER BY isQuickPreset DESC, createdAtMillis DESC")
    fun observeAllSpots(): Flow<List<FavoriteSpotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpot(spot: FavoriteSpotEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSpots(spots: List<FavoriteSpotEntity>)

    @Query("UPDATE favorite_spots SET isQuickPreset = :isPreset WHERE id = :id")
    suspend fun updatePresetFlag(id: Long, isPreset: Boolean)

    @Query("DELETE FROM favorite_spots WHERE id = :id")
    suspend fun deleteSpotById(id: Long)
}

@Dao
interface RouteDao {
    @Query("SELECT * FROM saved_routes ORDER BY createdAtMillis DESC")
    fun observeAllRoutes(): Flow<List<SavedRouteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoute(route: SavedRouteEntity): Long

    @Query("DELETE FROM saved_routes WHERE id = :id")
    suspend fun deleteRouteById(id: Long)
}

@Database(
    entities = [FavoriteSpotEntity::class, SavedRouteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GeoShiftDatabase : RoomDatabase() {
    abstract fun spotDao(): SpotDao
    abstract fun routeDao(): RouteDao

    companion object {
        @Volatile
        private var INSTANCE: GeoShiftDatabase? = null

        fun getInstance(context: Context): GeoShiftDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): GeoShiftDatabase {
            return Room.databaseBuilder(
                appContext,
                GeoShiftDatabase::class.java,
                "geoshift_database.db"
            ).addCallback(object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        seedInitialPresets(getInstance(appContext))
                    }
                }
            }).build()
        }

        private suspend fun seedInitialPresets(database: GeoShiftDatabase) {
            val now = System.currentTimeMillis()
            database.spotDao().insertSpots(
                listOf(
                    FavoriteSpotEntity(
                        name = "Shibuya Crossing",
                        tag = "Tokyo 3D",
                        latitude = 35.6595,
                        longitude = 139.7004,
                        altitude = 34.0,
                        cameraPitch = 55.0,
                        cameraBearing = 22.0,
                        isQuickPreset = true,
                        createdAtMillis = now
                    ),
                    FavoriteSpotEntity(
                        name = "Midtown Manhattan",
                        tag = "NYC 3D",
                        latitude = 40.7549,
                        longitude = -73.9840,
                        altitude = 42.0,
                        cameraPitch = 58.0,
                        cameraBearing = -18.0,
                        isQuickPreset = true,
                        createdAtMillis = now - 1000
                    ),
                    FavoriteSpotEntity(
                        name = "Canary Wharf",
                        tag = "London 3D",
                        latitude = 51.5054,
                        longitude = -0.0235,
                        altitude = 18.0,
                        cameraPitch = 52.0,
                        cameraBearing = 12.0,
                        isQuickPreset = true,
                        createdAtMillis = now - 2000
                    ),
                    FavoriteSpotEntity(
                        name = "Eiffel District",
                        tag = "Paris 3D",
                        latitude = 48.8584,
                        longitude = 2.2945,
                        altitude = 36.0,
                        cameraPitch = 50.0,
                        cameraBearing = 35.0,
                        isQuickPreset = true,
                        createdAtMillis = now - 3000
                    ),
                    FavoriteSpotEntity(
                        name = "Embarcadero Pier",
                        tag = "SF Bay",
                        latitude = 37.7955,
                        longitude = -122.3937,
                        altitude = 12.0,
                        cameraPitch = 48.0,
                        cameraBearing = -30.0,
                        isQuickPreset = true,
                        createdAtMillis = now - 4000
                    )
                )
            )
            val shibuyaLoopJson = """
                [
                  {"latitude":35.6595,"longitude":139.7004,"altitude":34.0},
                  {"latitude":35.6619,"longitude":139.7037,"altitude":36.0},
                  {"latitude":35.6645,"longitude":139.7010,"altitude":38.0},
                  {"latitude":35.6621,"longitude":139.6968,"altitude":35.0},
                  {"latitude":35.6595,"longitude":139.7004,"altitude":34.0}
                ]
            """.trimIndent()
            database.routeDao().insertRoute(
                SavedRouteEntity(
                    name = "Shibuya Urban Walk",
                    travelMode = "WALK",
                    baseSpeedKmh = 5.2,
                    realisticVariation = true,
                    loopMode = "LOOP",
                    totalDistanceMeters = 1480.0,
                    waypointsJson = shibuyaLoopJson,
                    createdAtMillis = now
                )
            )
        }
    }
}
