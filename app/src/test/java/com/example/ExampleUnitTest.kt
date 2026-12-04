package com.example

import com.example.audio.GameAudioSink
import com.example.audio.SfxType
import com.example.game.engine.GameEngine
import com.example.game.engine.GameEngineCallbacks
import com.example.game.engine.InputSnapshot
import com.example.game.levels.LevelCatalog
import com.example.game.model.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

  private class NoOpAudio : GameAudioSink {
    val played = mutableListOf<SfxType>()
    override fun playSfx(type: SfxType, rate: Float) {
      played.add(type)
    }

    override fun playSfx(type: SfxType, rate: Float, volumeScale: Float) {
      played.add(type)
    }
  }

  private fun idleInput(
    left: Boolean = false,
    right: Boolean = false,
    jumpHeld: Boolean = false,
    jumpPressedEdge: Boolean = false,
    dashPressedEdge: Boolean = false,
    slideHeld: Boolean = false,
    moveAxis: Float = (if (right) 1f else 0f) - (if (left) 1f else 0f),
    leftPressedEdge: Boolean = false,
    rightPressedEdge: Boolean = false,
  ) =
    InputSnapshot(
      left = left,
      right = right,
      jumpHeld = jumpHeld,
      jumpPressedEdge = jumpPressedEdge,
      dashPressedEdge = dashPressedEdge,
      slideHeld = slideHeld,
      moveAxis = moveAxis,
      leftPressedEdge = leftPressedEdge,
      rightPressedEdge = rightPressedEdge,
    )

  @Test
  fun nativeWavAudioAssetsExistAndValid() {
    val rawFiles =
      listOf(
        "sfx_jump.wav",
        "sfx_double_jump.wav",
        "sfx_dash.wav",
        "sfx_slide.wav",
        "sfx_run.wav",
        "sfx_land.wav",
        "sfx_death.wav",
        "sfx_respawn.wav",
        "sfx_trap.wav",
        "sfx_spike.wav",
        "sfx_laser.wav",
        "sfx_door.wav",
        "sfx_checkpoint.wav",
        "sfx_victory.wav",
        "sfx_button.wav",
        "mus_menu.wav",
        "mus_boss.wav",
      ) + (1..12).map { "mus_world_$it.wav" }

    for (name in rawFiles) {
      val file = File("src/main/res/raw/$name")
      assertTrue("Missing audio file: ${file.absolutePath}", file.exists())
      assertTrue("Empty WAV file: $name", file.length() > 44L)
    }
  }

  @Test
  fun legacyWebViewAssetsRemoved() {
    assertFalse("index.html must be removed", File("src/main/assets/index.html").exists())
    assertFalse("engine.js must be removed", File("src/main/assets/js/engine.js").exists())
  }

  @Test
  fun worldsAnd220LevelsCatalogIntegrity() {
    assertEquals(12, LevelCatalog.WORLDS.size)
    assertEquals(12, LevelCatalog.getBossLevels().size)

    for (id in 1..LevelCatalog.TOTAL_LEVEL_COUNT) {
      val lvl = LevelCatalog.getLevel(id)
      assertEquals(id, lvl.id)
      assertTrue("Level $id width must be >= 960", lvl.width >= 960f)
      assertTrue("Level $id must have solid geometry", lvl.solids.isNotEmpty())
      if (id <= LevelCatalog.MAIN_LEVEL_COUNT && id % 18 == 0) {
        assertNotNull("World boss level $id missing boss config", lvl.boss)
      }
    }

    val survivalLvl = LevelCatalog.generateProceduralLevel(123456789L, 0.5f, "SURVIVAL TEST")
    assertEquals("SURVIVAL TEST", survivalLvl.name)
    assertTrue(survivalLvl.solids.isNotEmpty())
    assertEquals(8, SkinCatalog.ALL.size)
  }

  @Test
  fun nativePhysicsJumpDoubleJumpDashAndSlideWork() {
    val audio = NoOpAudio()
    var deathCount = 0
    var winLevelId = -1
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {
              deathCount = levelDeaths
            }

            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {
              winLevelId = levelId
            }

            override fun onVibrate(ms: Long) {}
          },
      )

    val testLevel =
      LevelDef(
        id = 999,
        world = 1,
        name = "PHYSICS TEST",
        width = 960f,
        spawn = Point2f(60f, 380f),
        exit = ExitDoor(580f, 388f),
        solids = listOf(RectBlock(0f, 440f, 960f, 100f)),
      )
    engine.loadLevel(testLevel, GameMode.CLASSIC)

    // Let player settle on floor
    repeat(60) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    val st = engine.state!!
    assertTrue("Player should stand on ground", st.player.onGround)
    assertEquals(440f - st.player.h, st.player.y, 0.5f)

    // Jump + Double Jump
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    assertTrue("Jump should launch upward", st.player.vy < -500f)
    assertTrue(audio.played.contains(SfxType.JUMP))

    repeat(10) { engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true), GraphicsQuality.MEDIUM) }
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    assertTrue("Double jump sound should trigger", audio.played.contains(SfxType.DOUBLE_JUMP))

    // Dash
    engine.step(GameEngine.FIXED_DT, idleInput(right = true, dashPressedEdge = true), GraphicsQuality.MEDIUM)
    assertTrue("Dash should boost horizontal speed", st.player.vx > 500f)
    assertTrue(audio.played.contains(SfxType.DASH))

    // Settle back on ground & Slide
    repeat(180) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    assertTrue("Player should have landed back on floor", st.player.onGround)
    engine.step(GameEngine.FIXED_DT, idleInput(slideHeld = true), GraphicsQuality.MEDIUM)
    assertEquals("Slide shrinks hitbox height to 16f", 16f, st.player.h, 0.1f)
    assertTrue(audio.played.contains(SfxType.SLIDE))

    // Run to exit door
    repeat(360) {
      if (!st.won) {
        engine.step(GameEngine.FIXED_DT, idleInput(right = true), GraphicsQuality.MEDIUM)
      }
    }
    assertTrue("Player should reach exit door", st.won)
    assertEquals(999, winLevelId)
    assertEquals(0, deathCount)

    // Verify pure-Kotlin ghost replay serialization & sampling
    val ghostJson = com.example.game.engine.SmartAiSystem.serializeGhost(st.recordedGhost)
    assertTrue("Ghost JSON should not be empty", ghostJson.startsWith("["))
    val parsed = com.example.game.engine.SmartAiSystem.parseGhost(ghostJson)
    assertEquals(st.recordedGhost.size, parsed.size)
    assertNotNull(com.example.game.engine.SmartAiSystem.sampleGhost(parsed, 0.5f))
  }

  @Test
  fun ceilingSafeSlideAndWideCameraClamping() {
    val engine =
      GameEngine(
        audio = NoOpAudio(),
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {}
            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}
            override fun onVibrate(ms: Long) {}
          },
      )

    // Floor at y=440, low ceiling from x=120..300 at y=400..420 (gap=20f high -> player height 30f wouldn't fit unless sliding at 16f!)
    val tunnelLevel =
      LevelDef(
        id = 998,
        world = 1,
        name = "TUNNEL TEST",
        width = 960f,
        spawn = Point2f(60f, 380f),
        exit = ExitDoor(860f, 388f),
        solids =
          listOf(
            RectBlock(0f, 440f, 960f, 100f),
            RectBlock(120f, 400f, 180f, 20f),
          ),
      )
    engine.loadLevel(tunnelLevel, GameMode.CLASSIC)
    repeat(90) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM, visibleWorldW = 1200f) }

    val st = engine.state!!
    // Wide screen (1200f) on 960f stage should center cameraX at -120f rather than clamping >=0 with right void
    assertEquals(-120f, st.cameraX, 2f)

    // Hold slide right into tunnel
    repeat(30) { engine.step(GameEngine.FIXED_DT, idleInput(right = true, slideHeld = true), GraphicsQuality.MEDIUM, visibleWorldW = 1200f) }
    assertTrue("Player should be inside low tunnel", st.player.x > 120f && st.player.x < 280f)
    assertEquals("Player must stay crouched at 16f", 16f, st.player.h, 0.1f)

    // Release slide while STILL under the low ceiling -> must stay crouched instead of clipping into ceiling!
    repeat(20) { engine.step(GameEngine.FIXED_DT, idleInput(slideHeld = false), GraphicsQuality.MEDIUM, visibleWorldW = 1200f) }
    assertEquals("Player must remain crouched under ceiling", 16f, st.player.h, 0.1f)
  }

  @Test
  fun simultaneousMultitouchCombosAndAnalogJoystickWork() {
    val audio = NoOpAudio()
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {}
            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}
            override fun onVibrate(ms: Long) {}
          },
      )
    val flatLevel =
      LevelDef(
        id = 997,
        world = 1,
        name = "COMBO TEST",
        width = 960f,
        spawn = Point2f(300f, 380f),
        exit = ExitDoor(880f, 388f),
        solids = listOf(RectBlock(0f, 440f, 960f, 100f)),
      )
    engine.loadLevel(flatLevel, GameMode.CLASSIC)
    repeat(40) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    val st = engine.state!!

    // Simultaneous LEFT + JUMP
    val startX = st.player.x
    engine.step(
      GameEngine.FIXED_DT,
      idleInput(left = true, jumpHeld = true, jumpPressedEdge = true),
      GraphicsQuality.MEDIUM,
    )
    repeat(8) {
      engine.step(GameEngine.FIXED_DT, idleInput(left = true, jumpHeld = true), GraphicsQuality.MEDIUM)
    }
    assertTrue("LEFT + JUMP must move left while airborne", st.player.x < startX && !st.player.onGround)

    // Settle back on ground
    repeat(90) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    assertTrue(st.player.onGround)

    // Simultaneous RIGHT + JUMP
    val midX = st.player.x
    engine.step(
      GameEngine.FIXED_DT,
      idleInput(right = true, jumpHeld = true, jumpPressedEdge = true),
      GraphicsQuality.MEDIUM,
    )
    repeat(8) {
      engine.step(GameEngine.FIXED_DT, idleInput(right = true, jumpHeld = true), GraphicsQuality.MEDIUM)
    }
    assertTrue("RIGHT + JUMP must move right while airborne", st.player.x > midX && !st.player.onGround)

    // Settle back on ground & test analog Virtual Joystick half-speed vs full-speed
    repeat(90) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    repeat(30) {
      engine.step(
        GameEngine.FIXED_DT,
        idleInput(right = true, moveAxis = 0.45f),
        GraphicsQuality.MEDIUM,
      )
    }
    val halfVx = st.player.vx
    assertTrue("Analog joystick half-tilt should scale velocity proportionally", halfVx in 90f..140f)

    // Simultaneous DASH + movement
    engine.step(
      GameEngine.FIXED_DT,
      idleInput(right = true, dashPressedEdge = true),
      GraphicsQuality.MEDIUM,
    )
    assertTrue("DASH + RIGHT must burst velocity above normal run speed", st.player.vx > 500f)
  }

  @Test
  fun controlTogglesAndAutoJumpBehaveCorrectly() {
    val audio = NoOpAudio()
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {}
            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}
            override fun onVibrate(ms: Long) {}
          },
      )
    val gapLevel =
      LevelDef(
        id = 996,
        world = 1,
        name = "TOGGLE & AUTOJUMP TEST",
        width = 960f,
        spawn = Point2f(60f, 380f),
        exit = ExitDoor(860f, 388f),
        // Pit gap between x=240..330
        solids =
          listOf(
            RectBlock(0f, 440f, 240f, 100f),
            RectBlock(330f, 440f, 630f, 100f),
          ),
      )
    engine.loadLevel(gapLevel, GameMode.CLASSIC)
    repeat(40) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    val st = engine.state!!

    // Disable Double Jump, Dash, and Slide -> none should activate
    val disabledCfg =
      ControlLayoutConfig(
        doubleJumpEnabled = false,
        dashEnabled = false,
        slideEnabled = false,
      )
    engine.step(GameEngine.FIXED_DT, idleInput(dashPressedEdge = true), GraphicsQuality.MEDIUM, controlConfig = disabledCfg)
    assertFalse("Dash must stay disabled when dashEnabled=false", audio.played.contains(SfxType.DASH))

    engine.step(GameEngine.FIXED_DT, idleInput(slideHeld = true), GraphicsQuality.MEDIUM, controlConfig = disabledCfg)
    assertEquals("Slide must stay disabled when slideEnabled=false", 30f, st.player.h, 0.1f)

    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM, controlConfig = disabledCfg)
    repeat(10) { engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true), GraphicsQuality.MEDIUM, controlConfig = disabledCfg) }
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM, controlConfig = disabledCfg)
    assertFalse("Double jump must stay disabled when doubleJumpEnabled=false", audio.played.contains(SfxType.DOUBLE_JUMP))

    // Wait to land back at spawn, then run right across the pit gap with autoJumpEnabled=true (no manual jump input!)
    repeat(90) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    audio.played.clear()
    val autoCfg = ControlLayoutConfig(autoJumpEnabled = true)
    repeat(160) {
      engine.step(GameEngine.FIXED_DT, idleInput(right = true), GraphicsQuality.MEDIUM, controlConfig = autoCfg)
    }
    assertTrue("Auto Jump should trigger jump at pit edge", audio.played.contains(SfxType.JUMP))
    assertTrue("Auto Jump should safely carry player across pit", st.player.x > 330f && !st.player.dead)
  }

  @Test
  fun controlLayoutConfigSerializationPresetsAndBounds() {
    val extreme =
      ControlLayoutConfig(
        buttonScale = 2.5f,
        buttonAlpha = 0.05f,
        buttonSpacing = 3.0f,
      ).clamped()
    assertEquals(1.50f, extreme.buttonScale, 0.001f)
    assertEquals(0.20f, extreme.buttonAlpha, 0.001f)
    assertEquals(1.45f, extreme.buttonSpacing, 0.001f)

    val custom =
      ControlLayoutConfig(
        buttonScale = 1.25f,
        buttonAlpha = 0.72f,
        buttonSpacing = 1.15f,
        leftHanded = true,
        virtualJoystick = true,
        hapticsEnabled = false,
        doubleJumpEnabled = false,
        dashEnabled = true,
        slideEnabled = false,
        autoJumpEnabled = true,
        leftBtnDx = 22f,
        jumpBtnDy = -45f,
        activeProfile = "Custom 1",
      )
    val serialized = custom.toCompactString()
    val restored = ControlLayoutConfig.fromCompactString(serialized, "Custom 1")
    assertNotNull(restored)
    assertEquals(custom, restored)

    assertEquals(5, ControlLayoutConfig.PRESET_NAMES.size)
    assertTrue(ControlLayoutConfig.presetFor("Left-Handed").leftHanded)
    assertTrue(ControlLayoutConfig.presetFor("Joystick Pro").virtualJoystick)
  }

  @Test
  fun baitGemTrapsKillPlayerAndBossDualShockwavesWork() {
    val audio = NoOpAudio()
    var deaths = 0
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {
              deaths = levelDeaths
            }

            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}

            override fun onVibrate(ms: Long) {}
          },
      )

    val baitLevel =
      LevelDef(
        id = 995,
        world = 1,
        name = "BAIT GEM TEST",
        width = 960f,
        spawn = Point2f(60f, 380f),
        exit = ExitDoor(860f, 388f),
        solids = listOf(RectBlock(0f, 440f, 960f, 100f)),
        secretGems = listOf(SecretGem(170f, 422f, isTrap = true)),
        boss = BossConfig("TEST TITAN", x = 600f, y = 364f, hp = 4, arenaLeft = 350f, arenaRight = 900f),
      )
    engine.loadLevel(baitLevel, GameMode.CLASSIC)
    repeat(30) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }

    // Walk into indistinguishable bait gem -> must kill player cleanly!
    repeat(60) {
      if (!engine.state!!.player.dead) {
        engine.step(GameEngine.FIXED_DT, idleInput(right = true), GraphicsQuality.MEDIUM)
      }
    }
    assertTrue("Touching bait gem with isTrap=true must kill player", engine.state!!.player.dead)
    assertEquals(1, deaths)

    // Verify boss dual shockwave expands in both directions on slam
    val boss = engine.state!!.boss!!
    boss.actionTimer = 0.01f
    repeat(180) {
      com.example.game.engine.SmartAiSystem.updateBoss(boss, 500f, 400f, GameEngine.FIXED_DT, 1f) {}
    }
    assertTrue("Boss shockwaveLeftX must travel left of boss", boss.shockwaveLeftX < boss.x)
    assertTrue("Boss shockwaveRightX must travel right of boss", boss.shockwaveRightX > boss.x)
  }

  @Test
  fun perTapJumpAndMoveSoundsAndBgmDefaultOff() {
    assertFalse("Background music must be OFF by default", com.example.data.db.GameSettingsEntity().bgmEnabled)

    val audio = NoOpAudio()
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {}
            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}
            override fun onVibrate(ms: Long) {}
          },
      )
    val stage =
      LevelDef(
        id = 994,
        world = 1,
        name = "TAP SFX TEST",
        width = 960f,
        spawn = Point2f(300f, 380f),
        exit = ExitDoor(880f, 388f),
        solids = listOf(RectBlock(0f, 440f, 960f, 100f)),
      )
    engine.loadLevel(stage, GameMode.CLASSIC)
    repeat(40) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    audio.played.clear()

    // Holding Jump fires exactly 1 jump SFX (never repeats while held)
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    repeat(15) { engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true), GraphicsQuality.MEDIUM) }
    assertEquals(1, audio.played.count { it == SfxType.JUMP })

    // Additional Jump taps mid-air (double jump + 2 extra taps) fire 1 SFX per tap
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = false), GraphicsQuality.MEDIUM)
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = false), GraphicsQuality.MEDIUM)
    engine.step(GameEngine.FIXED_DT, idleInput(jumpHeld = true, jumpPressedEdge = true), GraphicsQuality.MEDIUM)
    assertEquals(4, audio.played.count { it == SfxType.JUMP || it == SfxType.DOUBLE_JUMP })

    // Settle back on ground and test Left/Right rapid taps -> 1 RUN SFX per tap
    repeat(120) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    audio.played.clear()

    repeat(3) {
      engine.step(GameEngine.FIXED_DT, idleInput(right = true, rightPressedEdge = true), GraphicsQuality.MEDIUM)
      engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM)
    }
    repeat(2) {
      engine.step(GameEngine.FIXED_DT, idleInput(left = true, leftPressedEdge = true), GraphicsQuality.MEDIUM)
      engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM)
    }
    assertEquals("Each Left/Right tap must emit 1 step SFX", 5, audio.played.count { it == SfxType.RUN })
  }

  @Test
  fun inGameSoundControlPanelReducerTests() {
    val initial =
      com.example.data.db.GameSettingsEntity(
        musicVolume = 0.70f,
        sfxVolume = 0.80f,
        mutedAll = false,
        preMuteMusicVolume = 0.70f,
        preMuteSfxVolume = 0.80f,
      )

    // Mute All remembers previous volumes and sets active output volumes to 0
    val muted = com.example.ui.SoundControlReducer.applyMuteAll(initial, true)
    assertTrue(muted.mutedAll)
    assertEquals(0f, muted.musicVolume, 0.001f)
    assertEquals(0f, muted.sfxVolume, 0.001f)
    assertEquals(0.70f, muted.preMuteMusicVolume, 0.001f)
    assertEquals(0.80f, muted.preMuteSfxVolume, 0.001f)

    // Unmute restores exact pre-mute volumes
    val unmuted = com.example.ui.SoundControlReducer.applyMuteAll(muted, false)
    assertFalse(unmuted.mutedAll)
    assertEquals(0.70f, unmuted.musicVolume, 0.001f)
    assertEquals(0.80f, unmuted.sfxVolume, 0.001f)

    // Lower (-10%) and Raise (+10%) buttons adjust both channels cleanly without float drift
    val lowered = com.example.ui.SoundControlReducer.applyStepDelta(unmuted, -0.10f)
    assertEquals(0.60f, lowered.musicVolume, 0.0001f)
    assertEquals(0.70f, lowered.sfxVolume, 0.0001f)

    val raisedFromMuted = com.example.ui.SoundControlReducer.applyStepDelta(muted, +0.10f)
    assertFalse(raisedFromMuted.mutedAll)
    assertEquals(0.80f, raisedFromMuted.musicVolume, 0.0001f)
    assertEquals(0.90f, raisedFromMuted.sfxVolume, 0.0001f)
    assertTrue("Raising music volume above 0 enables BGM immediately", raisedFromMuted.bgmEnabled)

    // Slider updates unmute and clamp within 0..1
    val customMusic = com.example.ui.SoundControlReducer.applyMusicVolume(muted, 0.45f)
    assertFalse(customMusic.mutedAll)
    assertEquals(0.45f, customMusic.musicVolume, 0.001f)
    assertTrue(customMusic.bgmEnabled)

    val customSfx = com.example.ui.SoundControlReducer.applySfxVolume(muted, 1.35f)
    assertFalse(customSfx.mutedAll)
    assertEquals(1f, customSfx.sfxVolume, 0.001f)
  }

  @Test
  fun invertedGravityMovingPlatformAndFallingTriggers() {
    val audio = NoOpAudio()
    val engine =
      GameEngine(
        audio = audio,
        callbacks =
          object : GameEngineCallbacks {
            override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {}
            override fun onWin(
              levelId: Int,
              deaths: Int,
              timeSec: Float,
              ghostJson: String,
              unlockedSecretId: Int?,
              gemsBonus: Int,
              bossDefeated: Boolean,
            ) {}
            override fun onVibrate(ms: Long) {}
          },
      )
    val lvl =
      LevelDef(
        id = 993,
        world = 1,
        name = "UPSIDE DOWN TRAPS",
        width = 960f,
        spawn = Point2f(60f, 380f),
        exit = ExitDoor(860f, 388f),
        solids = listOf(RectBlock(0f, 440f, 960f, 100f)),
        gravityZones = listOf(GravityZone(40f, 100f, 120f, 360f, -1)),
        movingPlatforms =
          listOf(
            MovingPlatform(40f, 140f, 140f, 24f, 120f, 0f, 150f, MoveTriggerMode.ON_STEP, 60f),
          ),
        fallings =
          listOf(
            FallingFloor(190f, 140f, 120f, 24f, 40f, 0.05f, 600f),
          ),
      )
    engine.loadLevel(lvl, GameMode.CLASSIC)
    repeat(110) { engine.step(GameEngine.FIXED_DT, idleInput(), GraphicsQuality.MEDIUM) }
    val st = engine.state!!
    assertEquals("Gravity must flip upside down", -1, st.player.gravityDir)
    assertTrue("Inverted player standing under ON_STEP platform must wake it up", st.movingPlatforms.first().awake)
  }

  @Test
  fun appUpdateHelperValidationAndManifestParsingTests() {
    assertTrue(com.example.update.AppUpdateHelper.isValidHttpsUrl("https://github.com/user/repo/releases/latest/download/app.apk"))
    assertFalse("Non-HTTPS must be rejected", com.example.update.AppUpdateHelper.isValidHttpsUrl("http://example.com/app.apk"))
    assertFalse("File URI must be rejected", com.example.update.AppUpdateHelper.isValidHttpsUrl("file:///sdcard/app.apk"))
    assertFalse("Blank must be rejected", com.example.update.AppUpdateHelper.isValidHttpsUrl("   "))

    assertEquals(
      "https://example.org/build.apk",
      com.example.update.AppUpdateHelper.resolveEffectiveDownloadUrl("", "https://example.org/build.apk"),
    )
    assertEquals(
      "https://saved.example.org/app.apk",
      com.example.update.AppUpdateHelper.resolveEffectiveDownloadUrl("https://saved.example.org/app.apk", "https://example.org/build.apk"),
    )

    val manifestNewer =
      """
      {
        "versionCode": 2,
        "versionName": "1.1.0",
        "downloadUrl": "https://cdn.example.org/level-devil-pro-1.1.0.apk",
        "notes": "New traps and optimizations"
      }
      """.trimIndent()
    val res1 = com.example.update.AppUpdateHelper.parseManifestJson(manifestNewer, currentVersionCode = 1, currentVersionName = "1.0")
    assertTrue(res1 is com.example.update.AppUpdateCheckState.UpdateAvailable)
    val avail = res1 as com.example.update.AppUpdateCheckState.UpdateAvailable
    assertEquals("1.1.0", avail.remoteVersionName)
    assertEquals(2, avail.remoteVersionCode)
    assertEquals("https://cdn.example.org/level-devil-pro-1.1.0.apk", avail.downloadUrl)

    val githubRelease =
      """
      {
        "tag_name": "v1.2.0",
        "body": "Direct GitHub APK release",
        "html_url": "https://github.com/user/app/releases/tag/v1.2.0",
        "assets": [
          {"browser_download_url": "https://github.com/user/app/releases/download/v1.2.0/level-devil-pro.apk"}
        ]
      }
      """.trimIndent()
    val res2 = com.example.update.AppUpdateHelper.parseManifestJson(githubRelease, currentVersionCode = 1, currentVersionName = "1.0")
    assertTrue(res2 is com.example.update.AppUpdateCheckState.UpdateAvailable)
    val gh = res2 as com.example.update.AppUpdateCheckState.UpdateAvailable
    assertEquals("https://github.com/user/app/releases/download/v1.2.0/level-devil-pro.apk", gh.downloadUrl)

    val sameVersion = """{"versionCode": 1, "versionName": "1.0", "downloadUrl": "https://cdn.example.org/app.apk"}"""
    val res3 = com.example.update.AppUpdateHelper.parseManifestJson(sameVersion, currentVersionCode = 1, currentVersionName = "1.0")
    assertTrue(res3 is com.example.update.AppUpdateCheckState.UpToDate)
  }
}

