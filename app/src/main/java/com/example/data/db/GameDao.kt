package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
  @Query("SELECT * FROM player_progress WHERE id = 1")
  fun observeProgress(): Flow<PlayerProgressEntity?>

  @Query("SELECT * FROM player_progress WHERE id = 1")
  suspend fun getProgressOnce(): PlayerProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgress(progress: PlayerProgressEntity)

  @Query("SELECT * FROM level_records ORDER BY levelId ASC")
  fun observeLevelRecords(): Flow<List<LevelRecordEntity>>

  @Query("SELECT * FROM level_records WHERE levelId = :levelId")
  suspend fun getLevelRecordOnce(levelId: Int): LevelRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLevelRecord(record: LevelRecordEntity)

  @Query("DELETE FROM level_records")
  suspend fun clearLevelRecords()

  @Query("SELECT * FROM achievements ORDER BY unlocked DESC, rewardGems ASC")
  fun observeAchievements(): Flow<List<AchievementEntity>>

  @Query("SELECT * FROM achievements")
  suspend fun getAchievementsOnce(): List<AchievementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAchievements(items: List<AchievementEntity>)

  @Query("SELECT * FROM game_settings WHERE id = 1")
  fun observeSettings(): Flow<GameSettingsEntity?>

  @Query("SELECT * FROM game_settings WHERE id = 1")
  suspend fun getSettingsOnce(): GameSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSettings(settings: GameSettingsEntity)
}
