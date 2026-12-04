package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities = [
    SiteProfileEntity::class,
    RoomEntity::class,
    SinkEntity::class,
    MonthlyCheckEntity::class,
    FinalizedReportEntity::class,
    ReportRowEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AquaLogDatabase : RoomDatabase() {
  abstract fun aquaLogDao(): AquaLogDao

  companion object {
    @Volatile
    private var INSTANCE: AquaLogDatabase? = null

    fun getInstance(context: Context): AquaLogDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance = Room.databaseBuilder(
          context.applicationContext,
          AquaLogDatabase::class.java,
          "aqualog.db",
        ).build()
        INSTANCE = instance
        instance
      }
    }
  }
}
