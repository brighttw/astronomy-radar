package com.astronomyradar.app.data.local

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "radar_snapshots")
data class RadarSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val payloadJson: String,
    val updatedAtEpochMillis: Long
)

@Entity(tableName = "tle_cache")
data class TleCacheEntity(
    @PrimaryKey val noradId: Int = 25544,
    val line1: String,
    val line2: String,
    val fetchedAtEpochMillis: Long
)

@Entity(tableName = "scheduled_reminders")
data class ScheduledReminderEntity(
    @PrimaryKey val eventId: String,
    val eventType: String,
    val title: String,
    val subtitle: String,
    val eventEpochMillis: Long,
    val triggerEpochMillis: Long,
    val createdAtEpochMillis: Long
)

@Entity(tableName = "custom_dark_sky_spots")
data class CustomDarkSkySpotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int,
    val bortleClass: Int,
    val createdAtEpochMillis: Long
)

@Entity(tableName = "observation_logs")
data class ObservationLogEntity(
    @PrimaryKey val id: String,
    val targetId: String,
    val targetName: String,
    val targetCategory: String,
    val observedAtEpochMillis: Long,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val equipment: String,
    val notes: String,
    val cloudCoverPercent: Int?,
    val moonIlluminationPercent: Int?,
    val targetAltitudeDeg: Int?,
    val photoPath: String?
)

@Entity(tableName = "dark_sky_cache")
data class DarkSkyCacheEntity(
    @PrimaryKey val id: Int = 1,
    val payloadJson: String,
    val updatedAtEpochMillis: Long
)

@Dao
interface RadarDao {
    @Query("SELECT * FROM radar_snapshots WHERE id = 1")
    fun observeLatestSnapshot(): Flow<RadarSnapshotEntity?>

    @Query("SELECT * FROM radar_snapshots WHERE id = 1")
    suspend fun getLatestSnapshot(): RadarSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(entity: RadarSnapshotEntity)

    @Query("SELECT * FROM tle_cache WHERE noradId = :noradId")
    suspend fun getTle(noradId: Int = 25544): TleCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTle(entity: TleCacheEntity)

    @Query("SELECT * FROM scheduled_reminders ORDER BY triggerEpochMillis ASC")
    fun observeReminders(): Flow<List<ScheduledReminderEntity>>

    @Query("SELECT * FROM scheduled_reminders WHERE triggerEpochMillis > :nowMillis ORDER BY triggerEpochMillis ASC")
    suspend fun getActiveReminders(nowMillis: Long): List<ScheduledReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(entity: ScheduledReminderEntity)

    @Query("DELETE FROM scheduled_reminders WHERE eventId = :eventId")
    suspend fun deleteReminder(eventId: String)

    @Query("DELETE FROM scheduled_reminders WHERE triggerEpochMillis <= :nowMillis")
    suspend fun deleteExpiredReminders(nowMillis: Long)

    @Query("SELECT * FROM custom_dark_sky_spots ORDER BY createdAtEpochMillis DESC")
    fun observeCustomSpots(): Flow<List<CustomDarkSkySpotEntity>>

    @Query("SELECT * FROM custom_dark_sky_spots ORDER BY createdAtEpochMillis DESC")
    suspend fun getCustomSpots(): List<CustomDarkSkySpotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomSpot(entity: CustomDarkSkySpotEntity)

    @Query("DELETE FROM custom_dark_sky_spots WHERE id = :id")
    suspend fun deleteCustomSpot(id: String)

    @Query("SELECT * FROM observation_logs ORDER BY observedAtEpochMillis DESC")
    fun observeObservationLogs(): Flow<List<ObservationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertObservationLog(entity: ObservationLogEntity)

    @Query("DELETE FROM observation_logs WHERE id = :id")
    suspend fun deleteObservationLog(id: String)

    @Query("SELECT * FROM dark_sky_cache WHERE id = 1")
    fun observeDarkSkyCache(): Flow<DarkSkyCacheEntity?>

    @Query("SELECT * FROM dark_sky_cache WHERE id = 1")
    suspend fun getDarkSkyCache(): DarkSkyCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDarkSkyCache(entity: DarkSkyCacheEntity)
}

@Database(
    entities = [
        RadarSnapshotEntity::class,
        TleCacheEntity::class,
        ScheduledReminderEntity::class,
        CustomDarkSkySpotEntity::class,
        ObservationLogEntity::class,
        DarkSkyCacheEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RadarDatabase : RoomDatabase() {
    abstract fun radarDao(): RadarDao

    companion object {
        @Volatile
        private var instance: RadarDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scheduled_reminders (
                        eventId TEXT NOT NULL PRIMARY KEY,
                        eventType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        eventEpochMillis INTEGER NOT NULL,
                        triggerEpochMillis INTEGER NOT NULL,
                        createdAtEpochMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_dark_sky_spots (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        region TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        elevationMeters INTEGER NOT NULL,
                        bortleClass INTEGER NOT NULL,
                        createdAtEpochMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS observation_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        targetId TEXT NOT NULL,
                        targetName TEXT NOT NULL,
                        targetCategory TEXT NOT NULL,
                        observedAtEpochMillis INTEGER NOT NULL,
                        locationName TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        equipment TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        cloudCoverPercent INTEGER,
                        moonIlluminationPercent INTEGER,
                        targetAltitudeDeg INTEGER,
                        photoPath TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dark_sky_cache (
                        id INTEGER NOT NULL PRIMARY KEY,
                        payloadJson TEXT NOT NULL,
                        updatedAtEpochMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): RadarDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RadarDatabase::class.java,
                    "astronomy_radar.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
