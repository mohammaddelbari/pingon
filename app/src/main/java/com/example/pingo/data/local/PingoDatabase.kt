package com.example.pingo.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * پایگاه داده محلی Room برای ذخیره سوابق جلسات و نتایج پینگ
 */
@Database(
    entities = [PingSessionEntity::class, PingResultEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PingoDatabase : RoomDatabase() {
    abstract fun pingDao(): PingDao

    companion object {
        private const val DATABASE_NAME = "pingo_database.db"

        fun create(context: Context): PingoDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PingoDatabase::class.java,
                DATABASE_NAME
            ).fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
