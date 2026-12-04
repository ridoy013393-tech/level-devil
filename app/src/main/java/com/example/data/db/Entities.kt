package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
  @PrimaryKey val id: Int = 1,
  val unlockedLevel: Int = 1,
  val currentLevel: Int = 1,
  val totalDeaths: Int = 0,
  val gems: Int = 0,
  val selectedSkinId: String = "crimson_devil",
  val unlockedSkinsCsv: String = "crimson_devil",
  val unlockedSecretLevelsCsv: String = "",
  val survivalBestScore: Int = 0,
  val dailyCompletedDate: String = "",
  val bossRushBestWave: Int = 0,
)

@Entity(tableName = "level_records")
data class LevelRecordEntity(
  @PrimaryKey val levelId: Int,
  val cleared: Boolean = false,
  val bestDeaths: Int = Int.MAX_VALUE,
  val bestTimeSec: Float = Float.MAX_VALUE,
  val zeroDeathMedal: Boolean = false,
  val ghostJson: String = "",
)

@Entity(tableName = "achievements")
data class AchievementEntity(
  @PrimaryKey val id: String,
  val title: String,
  val description: String,
  val rewardGems: Int,
  val unlocked: Boolean = false,
  val unlockedAtMillis: Long = 0L,
)

@Entity(tableName = "game_settings")
data class GameSettingsEntity(
  @PrimaryKey val id: Int = 1,
  val masterVolume: Float = 0.9f,
  val musicVolume: Float = 0.7f,
  val sfxVolume: Float = 0.9f,
  val graphicsQuality: String = "HIGH",
  val showGhostReplay: Boolean = true,
  val buttonScale: Float = 1.0f,
  val buttonAlpha: Float = 0.80f,
  val leftPadOffsetX: Float = 0f,
  val leftPadOffsetY: Float = 0f,
  val rightPadOffsetX: Float = 0f,
  val rightPadOffsetY: Float = 0f,
  val hapticsEnabled: Boolean = true,
)
