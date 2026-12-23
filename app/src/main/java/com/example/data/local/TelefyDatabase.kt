package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FolderEntity::class,
        FileEntity::class,
        ChunkEntity::class,
        ActivityLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TelefyDatabase : RoomDatabase() {
    abstract fun telefyDao(): TelefyDao

    companion object {
        @Volatile
        private var INSTANCE: TelefyDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE files ADD COLUMN caption TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN thumbnailTelegramFileId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE files ADD COLUMN thumbnailLocalPath TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE files ADD COLUMN isVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chunks ADD COLUMN uploadStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE chunks ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chunks ADD COLUMN lastError TEXT DEFAULT NULL")
                // Backfill uploadStatus for chunks that already have a Telegram file_id
                db.execSQL("UPDATE chunks SET uploadStatus = 'COMPLETED' WHERE telegramFileId IS NOT NULL AND telegramFileId != ''")
                db.execSQL("UPDATE files SET isVerified = 1 WHERE telegramFileId IS NOT NULL AND telegramFileId != '' AND storageMode = 'TELEGRAM_SYNCED'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN savedMessageId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE files ADD COLUMN savedRemoteFileId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE files ADD COLUMN savedTdFileId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE chunks ADD COLUMN savedMessageId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE chunks ADD COLUMN savedRemoteFileId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE chunks ADD COLUMN savedTdFileId INTEGER DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): TelefyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TelefyDatabase::class.java,
                    "telefy_cloud.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
