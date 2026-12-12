package com.duskwall.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookmarkedWallpaperEntity::class, LocalWallpaperEntity::class],
    version = 3,
    exportSchema = true
)
abstract class DuskWallDatabase : RoomDatabase() {
    abstract fun bookmarkedWallpaperDao(): BookmarkedWallpaperDao
    abstract fun localWallpaperDao(): LocalWallpaperDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE bookmarked_wallpapers ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_wallpapers (
                        uri TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT,
                        isPersistableUri INTEGER NOT NULL,
                        isFavorite INTEGER NOT NULL DEFAULT 0,
                        addedAtEpochMs INTEGER NOT NULL,
                        lastUsedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE local_wallpapers ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'IMAGE'"
                )
                db.execSQL(
                    "ALTER TABLE local_wallpapers ADD COLUMN thumbnailUri TEXT"
                )
                db.execSQL(
                    "ALTER TABLE local_wallpapers ADD COLUMN durationMs INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE local_wallpapers ADD COLUMN width INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE local_wallpapers ADD COLUMN height INTEGER"
                )
            }
        }

        fun create(context: Context): DuskWallDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                DuskWallDatabase::class.java,
                "duskwall.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }
    }
}
