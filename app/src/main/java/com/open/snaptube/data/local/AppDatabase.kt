package com.open.snaptube.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>): String = value.joinToString("\n")

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split("\n")
}

@Database(
    entities = [DownloadItemEntity::class, CookieItemEntity::class],
    version = 3,
    exportSchema = true,
)
@androidx.room.TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun cookieDao(): CookieDao

    companion object {
        /** v2: thumbnail/uploader/duration/progress metadata columns (2026-11-08). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN thumbnailUrl TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN uploader TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN durationSec INTEGER")
                db.execSQL("ALTER TABLE downloads ADD COLUMN progress INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN speedEta TEXT")
            }
        }

        /** v3: sizeLabel (hero-card size readout) (2026-11-08). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN sizeLabel TEXT")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "opensnaptube.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                // NEVER add fallbackToDestructiveMigration(): download history is user data.
                .build()
    }
}
