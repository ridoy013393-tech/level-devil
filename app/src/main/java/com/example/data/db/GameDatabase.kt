package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    PlayerProgressEntity::class,
    LevelRecordEntity::class,
    AchievementEntity::class,
    GameSettingsEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
  abstract fun gameDao(): GameDao

  companion object {
    @Volatile private var INSTANCE: GameDatabase? = null

    fun getInstance(context: Context): GameDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                GameDatabase::class.java,
                "level_devil_pro.db",
              )
              .fallbackToDestructiveMigration(true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
