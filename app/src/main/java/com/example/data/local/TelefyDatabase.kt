package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FolderEntity::class,
        FileEntity::class,
        ChunkEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TelefyDatabase : RoomDatabase() {
    abstract fun telefyDao(): TelefyDao

    companion object {
        @Volatile
        private var INSTANCE: TelefyDatabase? = null

        fun getInstance(context: Context): TelefyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TelefyDatabase::class.java,
                    "telefy_cloud.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
