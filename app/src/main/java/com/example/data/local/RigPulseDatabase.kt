package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ComputerHostEntity::class, TelemetrySampleEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class RigPulseDatabase : RoomDatabase() {
    abstract fun computerHostDao(): ComputerHostDao
    abstract fun telemetrySampleDao(): TelemetrySampleDao

    companion object {
        @Volatile
        private var INSTANCE: RigPulseDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN localHost TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN tailscaleHost TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN routeMode TEXT NOT NULL DEFAULT 'AUTO_LOCAL_FIRST'")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN sshUser TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN sshPort INTEGER NOT NULL DEFAULT 22")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN remoteDesktopProtocol TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN remoteDesktopPort INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN webAppUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE computer_hosts ADD COLUMN platform TEXT NOT NULL DEFAULT 'UNKNOWN'")
                // Backfill localHost from legacy host column so existing saved hosts work seamlessly
                db.execSQL("UPDATE computer_hosts SET localHost = host WHERE localHost = ''")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE telemetry_samples ADD COLUMN batteryTempC REAL DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): RigPulseDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RigPulseDatabase::class.java,
                    "rigpulse_telemetry.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
