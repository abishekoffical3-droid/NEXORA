package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.LocalTrackDao
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.LocalTrackEntity

/**
 * Nexora local SQLite Database powered by Room.
 * Provides on-device persistence for habit tracking, goal management, local music playlists,
 * completion histories, and offline access.
 */
@Database(
    entities = [HabitEntity::class, GoalEntity::class, LocalTrackEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class NexoraDatabase : RoomDatabase() {

    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
    abstract fun localTrackDao(): LocalTrackDao

    companion object {
        private const val DATABASE_NAME = "nexora_local.db"

        @Volatile
        private var instance: NexoraDatabase? = null

        fun getInstance(context: Context): NexoraDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): NexoraDatabase {
            return Room.databaseBuilder(
                context,
                NexoraDatabase::class.java,
                DATABASE_NAME
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
        }
    }
}
