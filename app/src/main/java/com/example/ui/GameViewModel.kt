package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.GameAudioEngine
import com.example.audio.MusicTrack
import com.example.audio.SfxType
import com.example.data.db.*
import com.example.game.engine.SmartAiSystem
import com.example.game.levels.LevelCatalog
import com.example.game.model.*
import com.example.update.AppUpdateCheckState
import com.example.update.AppUpdateHelper
import java.util.Calendar
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface AppScreen {
  data object Splash : AppScreen
  data object MainMenu : AppScreen
  data object ModeSelect : AppScreen
  data object WorldSelect : AppScreen
  data class LevelSelect(val worldId: Int) : AppScreen
  data object CharacterShop : AppScreen
  data object Achievements : AppScreen
  data object AudioSettings : AppScreen
  data object GraphicsSettings : AppScreen
  data object ControlCustomization : AppScreen
  data object AppUpdate : AppScreen
  data object Gameplay : AppScreen
}

enum class GameplayModal {
  NONE,
  PAUSE,
  VICTORY,
  GAME_OVER,
}

data class ActiveSessionState(
  val mode: GameMode = GameMode.CLASSIC,
  val level: LevelDef = LevelCatalog.getLevel(1),
  val launchToken: Long = 0L,
  val ghostFrames: List<GhostFrame> = emptyList(),
  val modal: GameplayModal = GameplayModal.NONE,
  val lastDeaths: Int = 0,
  val lastTimeSec: Float = 0f,
  val lastEarnedGems: Int = 0,
  val lastUnlockedSecretId: Int? = null,
  val survivalWave: Int = 1,
  val bossRushIndex: Int = 0,
  val isBossRushComplete: Boolean = false,
  val dailyDateKey: String = "",
)

object SoundControlReducer {
  fun applyMusicVolume(s: GameSettingsEntity, vol: Float): GameSettingsEntity {
    val clamped = vol.coerceIn(0f, 1f)
    return s.copy(
      musicVolume = clamped,
      preMuteMusicVolume = clamped,
      mutedAll = false,
      bgmEnabled = if (clamped > 0.01f) true else s.bgmEnabled,
    )
  }

  fun applySfxVolume(s: GameSettingsEntity, vol: Float): GameSettingsEntity {
    val clamped = vol.coerceIn(0f, 1f)
    return s.copy(
      sfxVolume = clamped,
      preMuteSfxVolume = clamped,
      mutedAll = false,
    )
  }

  fun applyMuteAll(s: GameSettingsEntity, mute: Boolean): GameSettingsEntity =
    if (mute) {
      if (s.mutedAll) s
      else
        s.copy(
          mutedAll = true,
          preMuteMusicVolume = s.musicVolume,
          preMuteSfxVolume = s.sfxVolume,
          musicVolume = 0f,
          sfxVolume = 0f,
        )
    } else {
      s.copy(
        mutedAll = false,
        musicVolume = s.preMuteMusicVolume.coerceIn(0f, 1f),
        sfxVolume = s.preMuteSfxVolume.coerceIn(0f, 1f),
      )
    }

  fun applyStepDelta(s: GameSettingsEntity, delta: Float): GameSettingsEntity {
    val baseMusic = if (s.mutedAll) s.preMuteMusicVolume else s.musicVolume
    val baseSfx = if (s.mutedAll) s.preMuteSfxVolume else s.sfxVolume
    val nextMusic = (Math.round((baseMusic + delta) * 100f) / 100f).coerceIn(0f, 1f)
    val nextSfx = (Math.round((baseSfx + delta) * 100f) / 100f).coerceIn(0f, 1f)
    return s.copy(
      mutedAll = false,
      musicVolume = nextMusic,
      sfxVolume = nextSfx,
      preMuteMusicVolume = nextMusic,
      preMuteSfxVolume = nextSfx,
      bgmEnabled = if (delta > 0f && nextMusic > 0.01f) true else s.bgmEnabled,
    )
  }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val db = GameDatabase.getInstance(application)
  private val repo = GameRepository(application, db.gameDao())
  val audioEngine = GameAudioEngine(application)

  val progress: StateFlow<PlayerProgressEntity> =
    repo.progress.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerProgressEntity())

  val levelRecords: StateFlow<Map<Int, LevelRecordEntity>> =
    repo.levelRecords
      .map { list -> list.associateBy { it.levelId } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

  val achievements: StateFlow<List<AchievementEntity>> =
    repo.achievements.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val _liveSettings = MutableStateFlow(GameSettingsEntity())
  val settings: StateFlow<GameSettingsEntity> = _liveSettings.asStateFlow()

  private val _screen = MutableStateFlow<AppScreen>(AppScreen.Splash)
  val screen: StateFlow<AppScreen> = _screen.asStateFlow()

  private val _session = MutableStateFlow(ActiveSessionState())
  val session: StateFlow<ActiveSessionState> = _session.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  private val _updateCheckState = MutableStateFlow<AppUpdateCheckState>(AppUpdateCheckState.Idle)
  val updateCheckState: StateFlow<AppUpdateCheckState> = _updateCheckState.asStateFlow()

  private var launchCounter = 1L

  init {
    viewModelScope.launch {
      repo.initializeAndMigrateIfNeeded()
    }
    viewModelScope.launch {
      repo.settings.collect { s ->
        _liveSettings.value = s
        audioEngine.setVolumes(s.masterVolume, s.musicVolume, s.sfxVolume, s.mutedAll)
        if (!s.bgmEnabled) {
          audioEngine.stopMusic()
        }
      }
    }
  }

  fun playButtonSfx() {
    audioEngine.playSfx(SfxType.BUTTON)
  }

  fun playMascotWalkStep(stepIndex: Int) {
    if (_screen.value != AppScreen.MainMenu) return
    val rate = if (stepIndex % 2 == 0) 0.94f else 1.08f
    audioEngine.playSfx(SfxType.RUN, rate = rate, volumeScale = 0.52f)
  }

  fun playMascotJump() {
    if (_screen.value != AppScreen.MainMenu) return
    audioEngine.playSfx(SfxType.JUMP, rate = 1.08f, volumeScale = 0.72f)
  }

  fun navigateTo(target: AppScreen) {
    _screen.value = target
    if (target != AppScreen.Splash && target != AppScreen.Gameplay) {
      if (settings.value.bgmEnabled) {
        audioEngine.playMusic(MusicTrack.MENU)
      } else {
        audioEngine.stopMusic()
      }
    }
  }

  fun handleBackPressed(): Boolean {
    return when (val cur = _screen.value) {
      AppScreen.Splash -> true
      AppScreen.MainMenu -> false
      is AppScreen.LevelSelect -> {
        playButtonSfx()
        navigateTo(AppScreen.WorldSelect)
        true
      }
      AppScreen.Gameplay -> {
        val mod = _session.value.modal
        if (mod == GameplayModal.NONE) {
          pauseGameplay()
        } else if (mod == GameplayModal.PAUSE) {
          resumeGameplay()
        } else {
          exitGameplayToMenu()
        }
        true
      }
      else -> {
        playButtonSfx()
        navigateTo(AppScreen.MainMenu)
        true
      }
    }
  }

  fun startContinueClassic() {
    val curLevel = progress.value.currentLevel.coerceIn(1, progress.value.unlockedLevel)
    startLevel(curLevel, GameMode.CLASSIC)
  }

  fun startMode(mode: GameMode) {
    playButtonSfx()
    when (mode) {
      GameMode.CLASSIC, GameMode.NIGHTMARE, GameMode.TIME_ATTACK, GameMode.PRACTICE -> {
        val lvl = progress.value.currentLevel.coerceIn(1, progress.value.unlockedLevel)
        startLevel(lvl, mode)
      }
      GameMode.SURVIVAL -> {
        val wave = 1
        val seed = System.currentTimeMillis()
        val lvl = LevelCatalog.generateProceduralLevel(seed, difficultyBias = 0.32f, label = "SURVIVAL WAVE #$wave")
        launchGameplaySession(
          ActiveSessionState(
            mode = GameMode.SURVIVAL,
            level = lvl,
            launchToken = ++launchCounter,
            survivalWave = wave,
          )
        )
      }
      GameMode.BOSS_RUSH -> {
        val bosses = LevelCatalog.getBossLevels()
        val firstBoss = bosses.first()
        launchGameplaySession(
          ActiveSessionState(
            mode = GameMode.BOSS_RUSH,
            level = firstBoss,
            launchToken = ++launchCounter,
            bossRushIndex = 0,
          )
        )
      }
      GameMode.DAILY_CHALLENGE -> {
        val dateKey = todayDateKey()
        val seed = dateKey.hashCode().toLong() * 31337L + 7919L
        val lvl = LevelCatalog.generateProceduralLevel(seed, difficultyBias = 0.65f, label = "DAILY $dateKey")
        launchGameplaySession(
          ActiveSessionState(
            mode = GameMode.DAILY_CHALLENGE,
            level = lvl,
            launchToken = ++launchCounter,
            dailyDateKey = dateKey,
          )
        )
      }
    }
  }

  fun startLevel(levelId: Int, mode: GameMode = GameMode.CLASSIC) {
    playButtonSfx()
    val lvl = LevelCatalog.getLevel(levelId)
    viewModelScope.launch {
      if (mode == GameMode.CLASSIC && levelId <= LevelCatalog.MAIN_LEVEL_COUNT) {
        repo.saveCurrentLevel(levelId)
      }
      val rec = repo.getLevelRecord(levelId)
      val ghost = if (rec != null && rec.ghostJson.isNotBlank()) SmartAiSystem.parseGhost(rec.ghostJson) else emptyList()
      launchGameplaySession(
        ActiveSessionState(
          mode = mode,
          level = lvl,
          launchToken = ++launchCounter,
          ghostFrames = ghost,
        )
      )
    }
  }

  private fun launchGameplaySession(newSession: ActiveSessionState) {
    _session.value = newSession
    _screen.value = AppScreen.Gameplay
    if (settings.value.bgmEnabled) {
      audioEngine.playWorldMusic(newSession.level.world, newSession.level.boss != null)
    } else {
      audioEngine.stopMusic()
    }
  }

  fun pauseGameplay() {
    if (_session.value.modal == GameplayModal.NONE) {
      playButtonSfx()
      _session.update { it.copy(modal = GameplayModal.PAUSE) }
    }
  }

  fun resumeGameplay() {
    playButtonSfx()
    _session.update { it.copy(modal = GameplayModal.NONE) }
  }

  fun restartActiveLevel() {
    playButtonSfx()
    val cur = _session.value
    if (cur.mode == GameMode.SURVIVAL) {
      startMode(GameMode.SURVIVAL)
    } else if (cur.mode == GameMode.BOSS_RUSH) {
      startMode(GameMode.BOSS_RUSH)
    } else {
      _session.update {
        it.copy(
          launchToken = ++launchCounter,
          modal = GameplayModal.NONE,
        )
      }
    }
  }

  fun nextAfterVictory() {
    playButtonSfx()
    val cur = _session.value
    when (cur.mode) {
      GameMode.SURVIVAL -> {
        val nextWave = cur.survivalWave + 1
        val diff = (0.30f + nextWave * 0.06f).coerceAtMost(1.0f)
        val lvl = LevelCatalog.generateProceduralLevel(System.currentTimeMillis() + nextWave * 97L, diff, "SURVIVAL WAVE #$nextWave")
        launchGameplaySession(
          cur.copy(
            level = lvl,
            launchToken = ++launchCounter,
            modal = GameplayModal.NONE,
            survivalWave = nextWave,
          )
        )
      }
      GameMode.BOSS_RUSH -> {
        val bosses = LevelCatalog.getBossLevels()
        val nextIdx = cur.bossRushIndex + 1
        if (nextIdx < bosses.size) {
          launchGameplaySession(
            cur.copy(
              level = bosses[nextIdx],
              launchToken = ++launchCounter,
              modal = GameplayModal.NONE,
              bossRushIndex = nextIdx,
            )
          )
        } else {
          exitGameplayToMenu()
        }
      }
      GameMode.DAILY_CHALLENGE -> {
        exitGameplayToMenu()
      }
      else -> {
        val curId = cur.level.id
        if (curId < LevelCatalog.MAIN_LEVEL_COUNT) {
          startLevel(curId + 1, cur.mode)
        } else if (curId in (LevelCatalog.MAIN_LEVEL_COUNT + 1) until LevelCatalog.TOTAL_LEVEL_COUNT) {
          startLevel(curId + 1, cur.mode)
        } else {
          exitGameplayToMenu()
        }
      }
    }
  }

  fun onEngineDeath(deaths: Int, gameOver: Boolean) {
    viewModelScope.launch {
      repo.recordDeath(1)
      if (gameOver) {
        _session.update { it.copy(modal = GameplayModal.GAME_OVER, lastDeaths = deaths) }
      }
    }
  }

  fun onEngineWin(
    levelId: Int,
    deaths: Int,
    timeSec: Float,
    ghostJson: String,
    unlockedSecretId: Int?,
    gemsBonus: Int,
    bossDefeated: Boolean,
  ) {
    viewModelScope.launch {
      val cur = _session.value
      var earnedGems = gemsBonus
      var bossRushFinished = false
      when (cur.mode) {
        GameMode.SURVIVAL -> {
          earnedGems += repo.recordSurvivalWave(cur.survivalWave)
        }
        GameMode.BOSS_RUSH -> {
          val waveCleared = cur.bossRushIndex + 1
          earnedGems += repo.recordBossRushWave(waveCleared)
          if (waveCleared >= LevelCatalog.getBossLevels().size) {
            bossRushFinished = true
          }
        }
        GameMode.DAILY_CHALLENGE -> {
          earnedGems += repo.recordDailyComplete(cur.dailyDateKey)
        }
        else -> {
          earnedGems =
            repo.recordLevelWin(
              levelId = levelId,
              deaths = deaths,
              timeSec = timeSec,
              ghostJson = ghostJson,
              unlockedSecretLevelId = unlockedSecretId,
              collectedGemBonus = gemsBonus,
              defeatedBoss = bossDefeated,
            )
        }
      }

      _session.update {
        it.copy(
          modal = GameplayModal.VICTORY,
          lastDeaths = deaths,
          lastTimeSec = timeSec,
          lastEarnedGems = earnedGems,
          lastUnlockedSecretId = unlockedSecretId,
          isBossRushComplete = bossRushFinished,
        )
      }
    }
  }

  fun exitGameplayToMenu() {
    playButtonSfx()
    _session.update { it.copy(modal = GameplayModal.NONE) }
    navigateTo(AppScreen.MainMenu)
  }

  fun buyOrEquipSkin(skin: CharacterSkin) {
    playButtonSfx()
    viewModelScope.launch {
      val ok = repo.buyOrEquipSkin(skin.id, skin.unlockCostGems)
      _toastMessage.value =
        if (ok) "Equipped ${skin.name}!"
        else "Need ${skin.unlockCostGems} gems to unlock ${skin.name}"
    }
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun updateAudioSettings(master: Float, music: Float, sfx: Float) {
    val cur = _liveSettings.value
    val m = master.coerceIn(0f, 1f)
    val mu = music.coerceIn(0f, 1f)
    val sf = sfx.coerceIn(0f, 1f)
    val nextMuted = if (cur.mutedAll && (mu > 0.01f || sf > 0.01f)) false else cur.mutedAll
    val next =
      cur.copy(
        masterVolume = m,
        musicVolume = mu,
        sfxVolume = sf,
        mutedAll = nextMuted,
        preMuteMusicVolume = if (nextMuted) cur.preMuteMusicVolume else mu,
        preMuteSfxVolume = if (nextMuted) cur.preMuteSfxVolume else sf,
      )
    _liveSettings.value = next
    audioEngine.setVolumes(m, mu, sf, nextMuted)
    viewModelScope.launch {
      repo.updateSettings {
        val m2 = master.coerceIn(0f, 1f)
        val mu2 = music.coerceIn(0f, 1f)
        val sf2 = sfx.coerceIn(0f, 1f)
        val unmuted = if (it.mutedAll && (mu2 > 0.01f || sf2 > 0.01f)) false else it.mutedAll
        it.copy(
          masterVolume = m2,
          musicVolume = mu2,
          sfxVolume = sf2,
          mutedAll = unmuted,
          preMuteMusicVolume = if (unmuted) it.preMuteMusicVolume else mu2,
          preMuteSfxVolume = if (unmuted) it.preMuteSfxVolume else sf2,
        )
      }
    }
  }

  fun setSoundPanelMusicVolume(volume: Float) {
    val next = SoundControlReducer.applyMusicVolume(_liveSettings.value, volume)
    _liveSettings.value = next
    applySoundSettingsImmediately(next)
    viewModelScope.launch {
      repo.updateSettings { SoundControlReducer.applyMusicVolume(it, volume) }
    }
  }

  fun setSoundPanelSfxVolume(volume: Float) {
    val next = SoundControlReducer.applySfxVolume(_liveSettings.value, volume)
    _liveSettings.value = next
    applySoundSettingsImmediately(next)
    viewModelScope.launch {
      repo.updateSettings { SoundControlReducer.applySfxVolume(it, volume) }
    }
  }

  fun toggleMuteAll(mute: Boolean) {
    val next = SoundControlReducer.applyMuteAll(_liveSettings.value, mute)
    _liveSettings.value = next
    applySoundSettingsImmediately(next)
    if (!mute) {
      audioEngine.playSfx(SfxType.BUTTON)
    }
    viewModelScope.launch {
      repo.updateSettings { SoundControlReducer.applyMuteAll(it, mute) }
    }
  }

  fun adjustSoundByStep(delta: Float) {
    val next = SoundControlReducer.applyStepDelta(_liveSettings.value, delta)
    _liveSettings.value = next
    applySoundSettingsImmediately(next)
    audioEngine.playSfx(SfxType.BUTTON)
    viewModelScope.launch {
      repo.updateSettings { SoundControlReducer.applyStepDelta(it, delta) }
    }
  }

  private fun applySoundSettingsImmediately(s: GameSettingsEntity) {
    audioEngine.setVolumes(s.masterVolume, s.musicVolume, s.sfxVolume, s.mutedAll)
    if (s.mutedAll || !s.bgmEnabled) {
      if (!s.bgmEnabled) audioEngine.stopMusic()
    } else if (_screen.value == AppScreen.Gameplay) {
      audioEngine.playWorldMusic(_session.value.level.world, _session.value.level.boss != null)
    }
  }

  fun updateBgmEnabled(enabled: Boolean) {
    playButtonSfx()
    _liveSettings.value = _liveSettings.value.copy(bgmEnabled = enabled)
    viewModelScope.launch {
      repo.updateSettings { it.copy(bgmEnabled = enabled) }
    }
    if (!enabled) {
      audioEngine.stopMusic()
    } else {
      when (_screen.value) {
        AppScreen.Gameplay ->
          audioEngine.playWorldMusic(_session.value.level.world, _session.value.level.boss != null)
        AppScreen.Splash -> Unit
        else -> audioEngine.playMusic(MusicTrack.MENU)
      }
    }
  }

  fun updateGraphicsSettings(quality: GraphicsQuality, showGhost: Boolean) {
    playButtonSfx()
    viewModelScope.launch {
      repo.updateSettings {
        it.copy(graphicsQuality = quality.name, showGhostReplay = showGhost)
      }
    }
  }

  fun updateControlSettings(config: ControlLayoutConfig) {
    val c = config.clamped()
    viewModelScope.launch {
      repo.updateSettings {
        it.copy(
          buttonScale = c.buttonScale,
          buttonAlpha = c.buttonAlpha,
          buttonSpacing = c.buttonSpacing,
          leftPadOffsetX = c.leftPadOffsetX,
          leftPadOffsetY = c.leftPadOffsetY,
          rightPadOffsetX = c.rightPadOffsetX,
          rightPadOffsetY = c.rightPadOffsetY,
          hapticsEnabled = c.hapticsEnabled,
          leftHanded = c.leftHanded,
          virtualJoystick = c.virtualJoystick,
          doubleJumpEnabled = c.doubleJumpEnabled,
          dashEnabled = c.dashEnabled,
          slideEnabled = c.slideEnabled,
          autoJumpEnabled = c.autoJumpEnabled,
          leftBtnDx = c.leftBtnDx,
          leftBtnDy = c.leftBtnDy,
          rightBtnDx = c.rightBtnDx,
          rightBtnDy = c.rightBtnDy,
          jumpBtnDx = c.jumpBtnDx,
          jumpBtnDy = c.jumpBtnDy,
          dashBtnDx = c.dashBtnDx,
          dashBtnDy = c.dashBtnDy,
          slideBtnDx = c.slideBtnDx,
          slideBtnDy = c.slideBtnDy,
          activeControlProfile = c.activeProfile,
        )
      }
    }
  }

  fun saveControlProfile(profileName: String, config: ControlLayoutConfig) {
    playButtonSfx()
    val c = config.clamped().copy(activeProfile = profileName)
    viewModelScope.launch {
      repo.updateSettings { s ->
        val map = parseProfilesBlob(s.savedProfilesBlob).toMutableMap()
        map[profileName] = c.toCompactString()
        val blob = map.entries.joinToString(";;") { "${it.key}=${it.value}" }
        s.copy(
          buttonScale = c.buttonScale,
          buttonAlpha = c.buttonAlpha,
          buttonSpacing = c.buttonSpacing,
          leftPadOffsetX = c.leftPadOffsetX,
          leftPadOffsetY = c.leftPadOffsetY,
          rightPadOffsetX = c.rightPadOffsetX,
          rightPadOffsetY = c.rightPadOffsetY,
          hapticsEnabled = c.hapticsEnabled,
          leftHanded = c.leftHanded,
          virtualJoystick = c.virtualJoystick,
          doubleJumpEnabled = c.doubleJumpEnabled,
          dashEnabled = c.dashEnabled,
          slideEnabled = c.slideEnabled,
          autoJumpEnabled = c.autoJumpEnabled,
          leftBtnDx = c.leftBtnDx,
          leftBtnDy = c.leftBtnDy,
          rightBtnDx = c.rightBtnDx,
          rightBtnDy = c.rightBtnDy,
          jumpBtnDx = c.jumpBtnDx,
          jumpBtnDy = c.jumpBtnDy,
          dashBtnDx = c.dashBtnDx,
          dashBtnDy = c.dashBtnDy,
          slideBtnDx = c.slideBtnDx,
          slideBtnDy = c.slideBtnDy,
          activeControlProfile = profileName,
          savedProfilesBlob = blob,
        )
      }
      _toastMessage.value = "Saved profile '$profileName'"
    }
  }

  fun loadControlProfile(profileName: String) {
    playButtonSfx()
    val s = settings.value
    val map = parseProfilesBlob(s.savedProfilesBlob)
    val loaded =
      map[profileName]?.let { ControlLayoutConfig.fromCompactString(it, profileName) }
        ?: ControlLayoutConfig.presetFor(profileName)
    updateControlSettings(loaded)
    _toastMessage.value = "Loaded profile '$profileName'"
  }

  private fun parseProfilesBlob(blob: String): Map<String, String> {
    if (blob.isBlank()) return emptyMap()
    val out = linkedMapOf<String, String>()
    for (entry in blob.split(";;")) {
      val idx = entry.indexOf('=')
      if (idx > 0) {
        out[entry.substring(0, idx)] = entry.substring(idx + 1)
      }
    }
    return out
  }

  fun resetAllProgress() {
    playButtonSfx()
    viewModelScope.launch {
      repo.resetAllProgress()
      _toastMessage.value = "All save data reset."
    }
  }

  fun toControlConfig(s: GameSettingsEntity): ControlLayoutConfig =
    ControlLayoutConfig(
      buttonScale = s.buttonScale,
      buttonAlpha = s.buttonAlpha,
      buttonSpacing = s.buttonSpacing,
      leftPadOffsetX = s.leftPadOffsetX,
      leftPadOffsetY = s.leftPadOffsetY,
      rightPadOffsetX = s.rightPadOffsetX,
      rightPadOffsetY = s.rightPadOffsetY,
      hapticsEnabled = s.hapticsEnabled,
      leftHanded = s.leftHanded,
      virtualJoystick = s.virtualJoystick,
      doubleJumpEnabled = s.doubleJumpEnabled,
      dashEnabled = s.dashEnabled,
      slideEnabled = s.slideEnabled,
      autoJumpEnabled = s.autoJumpEnabled,
      leftBtnDx = s.leftBtnDx,
      leftBtnDy = s.leftBtnDy,
      rightBtnDx = s.rightBtnDx,
      rightBtnDy = s.rightBtnDy,
      jumpBtnDx = s.jumpBtnDx,
      jumpBtnDy = s.jumpBtnDy,
      dashBtnDx = s.dashBtnDx,
      dashBtnDy = s.dashBtnDy,
      slideBtnDx = s.slideBtnDx,
      slideBtnDy = s.slideBtnDy,
      activeProfile = s.activeControlProfile,
    ).clamped()

  fun toGraphicsQuality(s: GameSettingsEntity): GraphicsQuality =
    GraphicsQuality.entries.firstOrNull { it.name == s.graphicsQuality } ?: GraphicsQuality.HIGH

  fun effectiveDownloadUrl(s: GameSettingsEntity = _liveSettings.value): String =
    AppUpdateHelper.resolveEffectiveDownloadUrl(s.updateDownloadUrl, BuildConfig.APP_UPDATE_URL)

  fun effectiveManifestUrl(s: GameSettingsEntity = _liveSettings.value): String =
    AppUpdateHelper.resolveEffectiveDownloadUrl(s.updateManifestUrl, BuildConfig.APP_UPDATE_MANIFEST_URL)

  fun saveUpdateUrls(downloadUrl: String, manifestUrl: String) {
    playButtonSfx()
    val cleanDl = AppUpdateHelper.normalizeUrl(downloadUrl)
    val cleanManifest = AppUpdateHelper.normalizeUrl(manifestUrl)
    if (cleanDl.isNotEmpty() && !AppUpdateHelper.isValidHttpsUrl(cleanDl)) {
      _toastMessage.value = "Download URL must start with https://"
      return
    }
    if (cleanManifest.isNotEmpty() && !AppUpdateHelper.isValidHttpsUrl(cleanManifest)) {
      _toastMessage.value = "Release/Manifest URL must start with https://"
      return
    }
    _liveSettings.value = _liveSettings.value.copy(updateDownloadUrl = cleanDl, updateManifestUrl = cleanManifest)
    viewModelScope.launch {
      repo.updateSettings {
        it.copy(updateDownloadUrl = cleanDl, updateManifestUrl = cleanManifest)
      }
      _toastMessage.value = "Update link saved."
    }
  }

  fun checkForAppUpdate(manifestUrlOverride: String? = null) {
    playButtonSfx()
    val targetManifest =
      manifestUrlOverride?.trim()?.takeIf { it.isNotEmpty() } ?: effectiveManifestUrl()
    val fallbackDl = effectiveDownloadUrl()
    if (!AppUpdateHelper.isValidHttpsUrl(targetManifest)) {
      _updateCheckState.value = AppUpdateCheckState.Error("Add a valid HTTPS release or JSON manifest URL to check remote versions.")
      return
    }
    _updateCheckState.value = AppUpdateCheckState.Checking
    viewModelScope.launch {
      val result =
        AppUpdateHelper.fetchUpdateStatus(
          manifestUrl = targetManifest,
          currentVersionCode = BuildConfig.VERSION_CODE,
          currentVersionName = BuildConfig.VERSION_NAME,
          fallbackDownloadUrl = fallbackDl,
        )
      _updateCheckState.value = result
    }
  }

  fun triggerOneClickDownload(urlOverride: String? = null) {
    playButtonSfx()
    val candidate = AppUpdateHelper.normalizeUrl(urlOverride ?: "")
    val target =
      if (candidate.isNotEmpty()) candidate
      else when (val st = _updateCheckState.value) {
        is AppUpdateCheckState.UpdateAvailable -> st.downloadUrl
        else -> effectiveDownloadUrl()
      }
    if (!AppUpdateHelper.isValidHttpsUrl(target)) {
      _toastMessage.value = "Enter a valid https:// APK or release link first."
      navigateTo(AppScreen.AppUpdate)
      return
    }
    if (candidate.isNotEmpty() && candidate != _liveSettings.value.updateDownloadUrl) {
      _liveSettings.value = _liveSettings.value.copy(updateDownloadUrl = candidate)
      viewModelScope.launch {
        repo.updateSettings { it.copy(updateDownloadUrl = candidate) }
      }
    }
    val opened = AppUpdateHelper.openExternalDownloadUrl(getApplication(), target)
    if (!opened) {
      _toastMessage.value = "No browser app found to open download link."
    }
  }

  fun openPlayStoreUpdate() {
    playButtonSfx()
    if (!AppUpdateHelper.openPlayStoreListing(getApplication())) {
      _toastMessage.value = "Could not open Play Store or browser."
    }
  }

  fun todayDateKey(): String {
    val cal = Calendar.getInstance()
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH) + 1
    val d = cal.get(Calendar.DAY_OF_MONTH)
    return "%04d-%02d-%02d".format(y, m, d)
  }

  fun onAppPause() {
    audioEngine.onLifecyclePause()
    if (_screen.value == AppScreen.Gameplay && _session.value.modal == GameplayModal.NONE) {
      _session.update { it.copy(modal = GameplayModal.PAUSE) }
    }
  }

  fun onAppResume() {
    audioEngine.onLifecycleResume()
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release()
  }
}
