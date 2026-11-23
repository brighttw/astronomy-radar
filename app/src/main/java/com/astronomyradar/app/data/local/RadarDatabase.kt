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
}

@Database(
    entities = [RadarSnapshotEntity::class, TleCacheEntity::class, ScheduledReminderEntity::class],
    version = 2,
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

        fun getInstance(context: Context): RadarDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RadarDatabase::class.java,
                    "astronomy_radar.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
