package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ComputerHostEntity::class, TelemetrySampleEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class RigPulseDatabase : RoomDatabase() {
    abstract fun computerHostDao(): ComputerHostDao
    abstract fun telemetrySampleDao(): TelemetrySampleDao

    companion object {
        @Volatile
        private var INSTANCE: RigPulseDatabase? = null

        fun getInstance(context: Context): RigPulseDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RigPulseDatabase::class.java,
                    "rigpulse_telemetry.db",
                ).build().also { INSTANCE = it }
            }
    }
}
