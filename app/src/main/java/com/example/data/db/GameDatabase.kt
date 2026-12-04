package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    PlayerProgressEntity::class,
    LevelRecordEntity::class,
    AchievementEntity::class,
    GameSettingsEntity::class,
  ],
  version = 5,
  exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
  abstract fun gameDao(): GameDao

  companion object {
    @Volatile private var INSTANCE: GameDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          val alters =
            listOf(
              "ALTER TABLE game_settings ADD COLUMN buttonSpacing REAL NOT NULL DEFAULT 1.0",
              "ALTER TABLE game_settings ADD COLUMN leftHanded INTEGER NOT NULL DEFAULT 0",
              "ALTER TABLE game_settings ADD COLUMN virtualJoystick INTEGER NOT NULL DEFAULT 0",
              "ALTER TABLE game_settings ADD COLUMN doubleJumpEnabled INTEGER NOT NULL DEFAULT 1",
              "ALTER TABLE game_settings ADD COLUMN dashEnabled INTEGER NOT NULL DEFAULT 1",
              "ALTER TABLE game_settings ADD COLUMN slideEnabled INTEGER NOT NULL DEFAULT 1",
              "ALTER TABLE game_settings ADD COLUMN autoJumpEnabled INTEGER NOT NULL DEFAULT 0",
              "ALTER TABLE game_settings ADD COLUMN leftBtnDx REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN leftBtnDy REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN rightBtnDx REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN rightBtnDy REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN jumpBtnDx REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN jumpBtnDy REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN dashBtnDx REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN dashBtnDy REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN slideBtnDx REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN slideBtnDy REAL NOT NULL DEFAULT 0.0",
              "ALTER TABLE game_settings ADD COLUMN activeControlProfile TEXT NOT NULL DEFAULT 'Default'",
              "ALTER TABLE game_settings ADD COLUMN savedProfilesBlob TEXT NOT NULL DEFAULT ''",
            )
          for (sql in alters) {
            db.execSQL(sql)
          }
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE game_settings ADD COLUMN bgmEnabled INTEGER NOT NULL DEFAULT 0")
        }
      }

    private val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE game_settings ADD COLUMN mutedAll INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE game_settings ADD COLUMN preMuteMusicVolume REAL NOT NULL DEFAULT 0.7")
          db.execSQL("ALTER TABLE game_settings ADD COLUMN preMuteSfxVolume REAL NOT NULL DEFAULT 0.9")
        }
      }

    private val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE game_settings ADD COLUMN updateDownloadUrl TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE game_settings ADD COLUMN updateManifestUrl TEXT NOT NULL DEFAULT ''")
        }
      }

    fun getInstance(context: Context): GameDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                GameDatabase::class.java,
                "level_devil_pro.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
              .fallbackToDestructiveMigration(true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
