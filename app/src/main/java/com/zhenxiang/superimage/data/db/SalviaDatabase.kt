package com.zhenxiang.superimage.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [QueueItemEntity::class, HistoryItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SalviaDatabase : RoomDatabase() {
    abstract fun upscaleDao(): UpscaleDao

    companion object {
        @Volatile
        private var instance: SalviaDatabase? = null

        fun getInstance(context: Context): SalviaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SalviaDatabase::class.java,
                    "salvia_upxlr.db"
                ).build().also { instance = it }
            }
    }
}
