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
}

@Database(
    entities = [RadarSnapshotEntity::class, TleCacheEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RadarDatabase : RoomDatabase() {
    abstract fun radarDao(): RadarDao

    companion object {
        @Volatile
        private var instance: RadarDatabase? = null

        fun getInstance(context: Context): RadarDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RadarDatabase::class.java,
                    "astronomy_radar.db"
                ).build().also { instance = it }
            }
        }
    }
}
