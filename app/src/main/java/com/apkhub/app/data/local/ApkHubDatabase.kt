package com.apkhub.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackedAppEntity::class,
        CachedReleaseEntity::class,
        DownloadTaskEntity::class,
        ActivityHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ApkHubDatabase : RoomDatabase() {
    abstract fun trackedAppDao(): TrackedAppDao
    abstract fun cachedReleaseDao(): CachedReleaseDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun activityHistoryDao(): ActivityHistoryDao

    companion object {
        // v2 adds fields to tracked_apps only. ALTER TABLE preserves every row and
        // original ID, including references from cached_releases and task/history rows.
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaManifestUrl TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaVersionName TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaVersionCode INTEGER")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaApkUrl TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaSha256 TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaSizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaSource TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN otaCheckedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN ruStoreVersionName TEXT")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN ruStoreVersionCode INTEGER")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN ruStoreCheckedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN lastBuildRunId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracked_apps ADD COLUMN lastBuildConclusion TEXT")
            }
        }

        fun build(context: Context): ApkHubDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ApkHubDatabase::class.java,
                "apkhub.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
