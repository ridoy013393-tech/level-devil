package com.example.data.db

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

class GameRepository(private val context: Context, private val dao: GameDao) {
  private val settingsMutex = Mutex()

  val progress: Flow<PlayerProgressEntity> =
    dao.observeProgress().map { it ?: PlayerProgressEntity() }

  val levelRecords: Flow<List<LevelRecordEntity>> = dao.observeLevelRecords()

  val achievements: Flow<List<AchievementEntity>> = dao.observeAchievements()

  val settings: Flow<GameSettingsEntity> =
    dao.observeSettings().map { it ?: GameSettingsEntity() }

  suspend fun initializeAndMigrateIfNeeded() {
    seedDefaultAchievements()
    if (dao.getSettingsOnce() == null) {
      dao.upsertSettings(GameSettingsEntity())
    }
    if (dao.getProgressOnce() == null) {
      val migrated = tryMigrateLegacyWebViewSave()
      if (!migrated) {
        dao.upsertProgress(PlayerProgressEntity())
      }
    }
  }

  private suspend fun seedDefaultAchievements() {
    val existing = dao.getAchievementsOnce().associateBy { it.id }
    val defaults =
      listOf(
        AchievementEntity("first_blood", "First Blood", "Die to your very first devil trap", 10),
        AchievementEntity("world_1_clear", "Orange Conqueror", "Clear World 1: Orange Devil World", 25),
        AchievementEntity("zero_death_ace", "Untouchable", "Clear any level with 0 deaths", 20),
        AchievementEntity("die_50", "Stubborn Soul", "Accumulate 50 total deaths", 15),
        AchievementEntity("secret_finder", "Secret Seeker", "Discover a hidden secret gem", 30),
        AchievementEntity("level_100", "Century Survivor", "Reach and clear Level 100", 50),
        AchievementEntity("survival_5", "Endurance Demon", "Survive 5 stages in Survival Mode", 35),
        AchievementEntity("boss_slayer", "Boss Slayer", "Defeat a World Boss in battle", 40),
        AchievementEntity("omega_champion", "Omega Devil Master", "Conquer Level 216 Final Boss", 100),
      )
    val merged =
      defaults.map { def ->
        val old = existing[def.id]
        if (old != null) def.copy(unlocked = old.unlocked, unlockedAtMillis = old.unlockedAtMillis) else def
      }
    dao.upsertAchievements(merged)
  }

  private suspend fun tryMigrateLegacyWebViewSave(): Boolean {
    val prefs = context.getSharedPreferences("level_devil_pro_prefs", Context.MODE_PRIVATE)
    val legacyJson = prefs.getString("save_json", null) ?: return false
    return try {
      val obj = JSONObject(legacyJson)
      val unlocked = obj.optInt("unlockedLevel", 1).coerceIn(1, 220)
      val current = obj.optInt("currentLevel", 1).coerceIn(1, unlocked)
      val totalDeaths = obj.optInt("totalDeaths", 0).coerceAtLeast(0)
      val clearedObj = obj.optJSONObject("clearedLevels")
      var clearedCount = 0
      if (clearedObj != null) {
        val keys = clearedObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val lvlId = k.toIntOrNull() ?: continue
          val rec = clearedObj.optJSONObject(k) ?: continue
          val bestDeaths = rec.optInt("bestDeaths", 0)
          val bestTime = rec.optDouble("bestTime", 99.0).toFloat()
          val zeroDeath = rec.optBoolean("zeroDeath", bestDeaths == 0)
          dao.upsertLevelRecord(
            LevelRecordEntity(
              levelId = lvlId,
              cleared = true,
              bestDeaths = bestDeaths,
              bestTimeSec = bestTime,
              zeroDeathMedal = zeroDeath,
            )
          )
          clearedCount++
        }
      }
      dao.upsertProgress(
        PlayerProgressEntity(
          unlockedLevel = unlocked,
          currentLevel = current,
          totalDeaths = totalDeaths,
          gems = clearedCount * 5,
        )
      )
      true
    } catch (_: Exception) {
      false
    }
  }

  suspend fun recordDeath(totalIncrement: Int = 1) {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val updated = cur.copy(totalDeaths = cur.totalDeaths + totalIncrement)
    dao.upsertProgress(updated)
    unlockAchievement("first_blood")
    if (updated.totalDeaths >= 50) unlockAchievement("die_50")
  }

  suspend fun recordLevelWin(
    levelId: Int,
    deaths: Int,
    timeSec: Float,
    ghostJson: String,
    unlockedSecretLevelId: Int?,
    collectedGemBonus: Int,
    defeatedBoss: Boolean,
  ): Int {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val prevRec = dao.getLevelRecordOnce(levelId)
    val firstClear = prevRec == null || !prevRec.cleared
    val bestDeaths = minOf(prevRec?.bestDeaths ?: Int.MAX_VALUE, deaths)
    val bestTime = minOf(prevRec?.bestTimeSec ?: Float.MAX_VALUE, timeSec)
    val zeroDeath = (prevRec?.zeroDeathMedal == true) || deaths == 0

    dao.upsertLevelRecord(
      LevelRecordEntity(
        levelId = levelId,
        cleared = true,
        bestDeaths = bestDeaths,
        bestTimeSec = bestTime,
        zeroDeathMedal = zeroDeath,
        ghostJson = if (ghostJson.isNotEmpty() && (prevRec == null || timeSec <= prevRec.bestTimeSec)) ghostJson else (prevRec?.ghostJson ?: ""),
      )
    )

    val nextUnlocked =
      if (levelId <= 216 && levelId >= cur.unlockedLevel && levelId < 216) levelId + 1 else cur.unlockedLevel
    val nextCurrent = if (levelId < 216) levelId + 1 else levelId
    val secretSet =
      cur.unlockedSecretLevelsCsv
        .split(",")
        .filter { it.isNotBlank() }
        .toMutableSet()
    if (unlockedSecretLevelId != null) {
      secretSet.add(unlockedSecretLevelId.toString())
    }

    val earnedGems = (if (firstClear) 8 else 2) + (if (deaths == 0) 5 else 0) + collectedGemBonus
    dao.upsertProgress(
      cur.copy(
        unlockedLevel = nextUnlocked,
        currentLevel = nextCurrent,
        gems = cur.gems + earnedGems,
        unlockedSecretLevelsCsv = secretSet.joinToString(","),
      )
    )

    if (deaths == 0) unlockAchievement("zero_death_ace")
    if (levelId >= 18) unlockAchievement("world_1_clear")
    if (levelId >= 100) unlockAchievement("level_100")
    if (levelId == 216) unlockAchievement("omega_champion")
    if (defeatedBoss) unlockAchievement("boss_slayer")
    if (unlockedSecretLevelId != null) unlockAchievement("secret_finder")

    return earnedGems
  }

  suspend fun saveCurrentLevel(levelId: Int) {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    dao.upsertProgress(cur.copy(currentLevel = levelId))
  }

  suspend fun recordSurvivalWave(wavesCleared: Int): Int {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val best = maxOf(cur.survivalBestScore, wavesCleared)
    val reward = wavesCleared * 3
    dao.upsertProgress(cur.copy(survivalBestScore = best, gems = cur.gems + reward))
    if (wavesCleared >= 5) unlockAchievement("survival_5")
    return reward
  }

  suspend fun recordDailyComplete(dateKey: String): Int {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val reward = if (cur.dailyCompletedDate != dateKey) 25 else 3
    dao.upsertProgress(cur.copy(dailyCompletedDate = dateKey, gems = cur.gems + reward))
    return reward
  }

  suspend fun recordBossRushWave(wave: Int): Int {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val isNewRecord = wave > cur.bossRushBestWave
    val best = maxOf(cur.bossRushBestWave, wave)
    val reward = 10 + (if (isNewRecord) 15 else 0)
    dao.upsertProgress(cur.copy(bossRushBestWave = best, gems = cur.gems + reward))
    return reward
  }

  suspend fun buyOrEquipSkin(skinId: String, cost: Int): Boolean {
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    val owned = cur.unlockedSkinsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
    if (owned.contains(skinId)) {
      dao.upsertProgress(cur.copy(selectedSkinId = skinId))
      return true
    }
    if (cur.gems < cost) return false
    owned.add(skinId)
    dao.upsertProgress(
      cur.copy(
        gems = cur.gems - cost,
        unlockedSkinsCsv = owned.joinToString(","),
        selectedSkinId = skinId,
      )
    )
    return true
  }

  suspend fun unlockAchievement(id: String) {
    val list = dao.getAchievementsOnce()
    val target = list.firstOrNull { it.id == id } ?: return
    if (target.unlocked) return
    val updated = target.copy(unlocked = true, unlockedAtMillis = System.currentTimeMillis())
    dao.upsertAchievements(listOf(updated))
    val cur = dao.getProgressOnce() ?: PlayerProgressEntity()
    dao.upsertProgress(cur.copy(gems = cur.gems + target.rewardGems))
  }

  suspend fun updateSettings(transform: (GameSettingsEntity) -> GameSettingsEntity) {
    settingsMutex.withLock {
      val cur = dao.getSettingsOnce() ?: GameSettingsEntity()
      dao.upsertSettings(transform(cur))
    }
  }

  suspend fun getLevelRecord(levelId: Int): LevelRecordEntity? = dao.getLevelRecordOnce(levelId)

  suspend fun resetAllProgress() {
    dao.clearLevelRecords()
    dao.upsertProgress(PlayerProgressEntity())
    val resetAch = dao.getAchievementsOnce().map { it.copy(unlocked = false, unlockedAtMillis = 0L) }
    dao.upsertAchievements(resetAch)
  }
}
