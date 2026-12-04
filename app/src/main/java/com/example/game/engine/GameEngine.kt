package com.example.game.engine

import com.example.audio.GameAudioSink
import com.example.audio.SfxType
import com.example.game.levels.LevelCatalog
import com.example.game.model.*
import kotlin.math.*

interface GameEngineCallbacks {
  fun onDeath(levelDeaths: Int, modeGameOver: Boolean)
  fun onWin(levelId: Int, deaths: Int, timeSec: Float, ghostJson: String, unlockedSecretId: Int?, gemsBonus: Int, bossDefeated: Boolean)
  fun onVibrate(ms: Long)
}

class GameEngine(
  private val audio: GameAudioSink,
  private val callbacks: GameEngineCallbacks,
) {
  companion object {
    const val FIXED_DT = 1f / 120f
    const val BASE_GRAVITY = 1720f
    const val MAX_FALL = 980f
    const val MOVE_SPEED = 290f
    const val GROUND_ACCEL = 2600f
    const val AIR_ACCEL = 1950f
    const val GROUND_FRICTION = 2500f
    const val ICE_FRICTION = 420f
    const val JUMP_VEL = -635f
    const val DOUBLE_JUMP_VEL = -570f
    const val DASH_SPEED = 660f
    const val COYOTE_TIME = 0.095f
    const val JUMP_BUFFER_TIME = 0.11f
  }

  @Volatile var state: EngineWorldState? = null
    private set

  private var levelTemplate: LevelDef? = null
  private var activeMode: GameMode = GameMode.CLASSIC
  private val solidScratch = ArrayList<RectBlock>(64)

  fun loadLevel(lvl: LevelDef, mode: GameMode, keepDeaths: Boolean = false, keepCheckpoint: Boolean = false) {
    levelTemplate = lvl
    activeMode = mode
    val prevState = state
    val prevDeaths = if (keepDeaths && prevState != null) prevState.deaths else 0
    val prevTime = if (keepDeaths && prevState != null) prevState.elapsed else 0f
    val prevCp = if (keepCheckpoint && prevState != null) prevState.checkpointReached else false

    val spawnPos = if (prevCp && lvl.checkpoint != null) lvl.checkpoint else lvl.spawn
    val theme = LevelCatalog.getWorld(lvl.world)

    val player = PlayerState(x = spawnPos.x, y = spawnPos.y)
    val worldState =
      EngineWorldState(
        level = lvl,
        theme = theme,
        mode = mode,
        deaths = prevDeaths,
        elapsed = prevTime,
        checkpointReached = prevCp,
        risingLavaY = lvl.risingLava?.startY ?: 600f,
        chaseWallX = lvl.chaseWall?.startX ?: -120f,
        player = player,
        crumbles = lvl.crumbles.map { RuntimeCrumble(it) },
        fallings = lvl.fallings.map { RuntimeFalling(it) },
        hiddenSpikes = lvl.hiddenSpikes.map { RuntimeHiddenSpike(it) },
        movingPlatforms = lvl.movingPlatforms.map { RuntimeMovingPlatform(it) },
        saws = lvl.saws.map { RuntimeSaw(it) },
        slidingBlocks = lvl.slidingBlocks.map { RuntimeSlidingBlock(it) },
        crushers = lvl.crushers.map { RuntimeCrusher(it) },
        lasers = lvl.lasers.map { RuntimeLaser(it) },
        fakeExits = lvl.fakeExits.map { RuntimeFakeExit(it) },
        reverseOrbs = lvl.reverseOrbs.map { RuntimeReverseOrb(it) },
        fakeCheckpoints = lvl.fakeCheckpoints.map { RuntimeFakeCheckpoint(it) },
        secretGems = lvl.secretGems.map { RuntimeSecretGem(it) },
        bounceCompress = FloatArray(lvl.bounces.size),
        enemies = lvl.enemies.map { RuntimeEnemy(it, it.x, it.y) },
        boss = lvl.boss?.let { RuntimeBoss(it, it.x, it.y, hp = it.hp, maxHp = it.hp) },
      )
    val maxCam = lvl.width - worldState.visibleWorldWidth
    worldState.cameraX =
      if (maxCam <= 0f) maxCam * 0.5f
      else (player.x - worldState.visibleWorldWidth * 0.38f).coerceIn(0f, maxCam)
    state = worldState
  }

  fun fullRestart() {
    levelTemplate?.let { loadLevel(it, activeMode, keepDeaths = false, keepCheckpoint = false) }
  }

  fun step(
    dt: Float,
    input: InputSnapshot,
    quality: GraphicsQuality,
    visibleWorldW: Float = 960f,
    controlConfig: ControlLayoutConfig = ControlLayoutConfig(),
  ) {
    val st = state ?: return
    st.visibleWorldWidth = visibleWorldW.coerceAtLeast(640f)
    st.animTime += dt
    if (st.shake > 0f) st.shake = max(0f, st.shake - dt * 36f)
    if (st.flashAlpha > 0f) st.flashAlpha = max(0f, st.flashAlpha - dt * 2.2f)
    if (st.spawnPop > 0f) st.spawnPop = max(0f, st.spawnPop - dt)
    if (st.toastTimer > 0f) st.toastTimer = max(0f, st.toastTimer - dt)
    if (st.curseTimer > 0f) st.curseTimer = max(0f, st.curseTimer - dt)

    updateParticles(st, dt)

    val p = st.player
    if (p.dead) {
      st.deadTimer -= dt
      if (st.deadTimer <= 0f) {
        if (st.mode == GameMode.SURVIVAL || st.mode == GameMode.BOSS_RUSH) {
          // Single-life survival/boss-rush triggers game over callback
          callbacks.onDeath(st.deaths, true)
        } else {
          levelTemplate?.let {
            loadLevel(it, activeMode, keepDeaths = true, keepCheckpoint = true)
            audio.playSfx(SfxType.RESPAWN)
          }
        }
      }
      return
    }
    if (st.won) return

    st.elapsed += dt
    if (st.mode == GameMode.TIME_ATTACK && st.elapsed > st.level.parTimeSec) {
      triggerDeath(st, "TIME UP! ⏱")
      return
    }

    // Record Ghost frame
    st.ghostSampleTimer += dt
    if (st.ghostSampleTimer >= 0.06f && st.recordedGhost.size < 900) {
      st.ghostSampleTimer = 0f
      st.recordedGhost.add(GhostFrame(st.elapsed, p.x, p.y, p.facing, p.gravityDir))
    }

    p.blinkTimer -= dt
    if (p.blinkTimer <= -0.14f) p.blinkTimer = 2.4f + (st.animTime % 2.1f)
    if (p.scaredTimer > 0f) p.scaredTimer = max(0f, p.scaredTimer - dt)
    if (p.teleportCooldown > 0f) p.teleportCooldown = max(0f, p.teleportCooldown - dt)
    if (p.dashCooldown > 0f) p.dashCooldown = max(0f, p.dashCooldown - dt)
    if (p.jumpTapSfxLockout > 0f) p.jumpTapSfxLockout = max(0f, p.jumpTapSfxLockout - dt)

    p.squashX += (1f - p.squashX) * min(1f, dt * 16f)
    p.squashY += (1f - p.squashY) * min(1f, dt * 16f)

    val speedMul =
      when (st.mode) {
        GameMode.NIGHTMARE -> 1.40f
        GameMode.PRACTICE -> 0.88f
        else -> 1.0f
      }

    updateTraps(st, dt, speedMul, quality)
    if (p.dead) return

    // Smart AI Enemies & Boss
    SmartAiSystem.updateEnemies(st.enemies, p.x, p.y, p.vy, dt, speedMul)
    SmartAiSystem.updateBoss(st.boss, p.x, p.y, dt, speedMul) {
      st.shake = max(st.shake, 7f)
      audio.playSfx(SfxType.TRAP)
    }

    // Moving platform carry
    for (mp in st.movingPlatforms) {
      val standing =
        if (p.gravityDir == 1) abs((p.y + p.h) - mp.prevY) <= 3.5f
        else abs(p.y - (mp.prevY + mp.def.h)) <= 3.5f
      if (p.onGround && standing && p.x + p.w > mp.prevX + 1f && p.x < mp.prevX + mp.def.w - 1f) {
        p.x += (mp.x - mp.prevX)
        p.y += (mp.y - mp.prevY)
        break
      }
    }

    // Dash input
    if (controlConfig.dashEnabled && input.dashPressedEdge && p.dashCooldown <= 0f && p.dashTimer <= 0f) {
      p.dashTimer = 0.16f
      p.dashCooldown = 0.85f
      p.vy = 0f
      p.vx = p.facing * DASH_SPEED
      p.squashX = 1.32f
      p.squashY = 0.72f
      audio.playSfx(SfxType.DASH)
      callbacks.onVibrate(18L)
    }

    // Slide input (shrinks player height to 16f; checks ceiling clearance before standing back up!)
    if (controlConfig.slideEnabled && input.slideHeld && p.onGround && p.dashTimer <= 0f) {
      if (p.slideTimer <= 0f) {
        audio.playSfx(SfxType.SLIDE)
        if (p.gravityDir == 1) p.y += 14f
        p.h = 16f
      }
      p.slideTimer = 0.12f
      p.vx = p.facing * MOVE_SPEED * 1.15f
    } else if (p.slideTimer > 0f) {
      p.slideTimer = max(0f, p.slideTimer - dt)
      if (p.slideTimer == 0f) {
        collectActiveSolids(st)
        val standY = if (p.gravityDir == 1) p.y - 14f else p.y
        var blocked = false
        for (i in 0 until solidScratch.size) {
          val s = solidScratch[i]
          if (overlap(p.x + 1f, standY, p.w - 2f, 30f, s.x, s.y, s.w, s.h)) {
            blocked = true
            break
          }
        }
        if (blocked) {
          p.slideTimer = 0.05f
          p.vx = p.facing * MOVE_SPEED * 0.65f
        } else {
          if (p.gravityDir == 1) p.y -= 14f
          p.h = 30f
        }
      }
    }

    // Horizontal Movement (supports continuous Joystick axis, D-Pad, Reverse Curse, Ice World Friction & 1-step-per-tap SFX)
    val moveTapEdge = input.leftPressedEdge || input.rightPressedEdge
    if (moveTapEdge) {
      p.stepSoundTimer = 0.24f
      audio.playSfx(SfxType.RUN, rate = 0.94f + (st.animTime % 0.14f))
    }

    if (p.dashTimer > 0f) {
      p.dashTimer = max(0f, p.dashTimer - dt)
      st.afterimages.add(Afterimage(p.x, p.y, p.w, p.h, 0.22f, p.facing))
    } else if (p.slideTimer <= 0f) {
      var axis = input.moveAxis.coerceIn(-1f, 1f)
      if (axis == 0f) axis = ((if (input.right) 1f else 0f) - (if (input.left) 1f else 0f))
      if (st.curseTimer > 0f) axis = -axis
      if (abs(axis) > 0.08f) {
        p.facing = if (axis > 0f) 1 else -1
        val targetMax = MOVE_SPEED * abs(axis)
        val accel = if (p.onGround) GROUND_ACCEL else AIR_ACCEL
        p.vx = (p.vx + sign(axis) * accel * dt).coerceIn(-targetMax, targetMax)
        if (p.onGround) {
          p.walkPhase += dt * 18f * abs(axis)
          p.stepSoundTimer -= dt
          if (p.stepSoundTimer <= 0f) {
            p.stepSoundTimer = 0.24f
            audio.playSfx(SfxType.RUN, rate = 0.94f + (st.animTime % 0.14f))
          }
        }
      } else {
        p.stepSoundTimer = 0f
        val fric =
          if (!p.onGround) AIR_ACCEL * 0.55f
          else if (st.theme.isSlipperyIce) ICE_FRICTION
          else GROUND_FRICTION
        if (abs(p.vx) <= fric * dt) p.vx = 0f else p.vx -= sign(p.vx) * fric * dt
      }
    }

    // Smart Auto-Jump when approaching gaps, walls, or visible spikes
    val autoJumpEdge =
      if (controlConfig.autoJumpEnabled && p.onGround && p.slideTimer <= 0f && abs(p.vx) > 40f) {
        collectActiveSolids(st)
        val dir = if (p.vx > 0f) 1 else -1
        val frontX = if (dir > 0) p.x + p.w + 14f else p.x - 14f
        val footY = if (p.gravityDir == 1) p.y + p.h + 8f else p.y - 8f
        var groundAhead = false
        var wallAhead = false
        for (i in 0 until solidScratch.size) {
          val s = solidScratch[i]
          if (frontX >= s.x && frontX <= s.x + s.w && footY >= s.y && footY <= s.y + s.h) groundAhead = true
          if (overlap(frontX - 4f, p.y + 4f, 8f, p.h - 8f, s.x, s.y, s.w, s.h)) wallAhead = true
        }
        val spikeAhead = st.level.spikes.any { sp -> overlap(frontX - 8f, p.y, 16f, p.h, sp.x, sp.y, sp.w, sp.h) }
        !groundAhead || wallAhead || spikeAhead
      } else {
        false
      }

    // Jump + Double Jump (respects doubleJumpEnabled toggle)
    val maxJumps = if (controlConfig.doubleJumpEnabled) 2 else 1
    if (input.jumpPressedEdge || autoJumpEdge) {
      p.jumpBuffer = JUMP_BUFFER_TIME
    } else if (p.jumpBuffer > 0f) {
      p.jumpBuffer = max(0f, p.jumpBuffer - dt)
    }

    if (p.onGround) {
      p.coyoteTimer = COYOTE_TIME
      p.jumpsRemaining = maxJumps
      p.jumpCutApplied = false
    } else {
      p.coyoteTimer = max(0f, p.coyoteTimer - dt)
      if (!controlConfig.doubleJumpEnabled && p.jumpsRemaining > 1) {
        p.jumpsRemaining = 1
      }
    }

    var jumpedThisStep = false
    if (p.jumpBuffer > 0f) {
      if (p.coyoteTimer > 0f && p.jumpsRemaining == maxJumps) {
        p.vy = JUMP_VEL * p.gravityDir
        p.onGround = false
        p.coyoteTimer = 0f
        p.jumpBuffer = 0f
        p.jumpsRemaining = maxJumps - 1
        p.jumpCutApplied = false
        p.squashX = 0.78f
        p.squashY = 1.24f
        spawnParticles(st, p.x + p.w * 0.5f, p.y + p.h, 6, 0xFFD9D4F0.toInt(), 90f, quality)
        if (p.jumpTapSfxLockout <= 0f) {
          audio.playSfx(SfxType.JUMP)
        }
        p.jumpTapSfxLockout = 0f
        jumpedThisStep = true
      } else if (controlConfig.doubleJumpEnabled && p.jumpsRemaining > 0) {
        p.vy = DOUBLE_JUMP_VEL * p.gravityDir
        p.jumpBuffer = 0f
        p.jumpsRemaining = 0
        p.jumpCutApplied = false
        p.squashX = 0.74f
        p.squashY = 1.28f
        spawnParticles(st, p.x + p.w * 0.5f, p.y + p.h * 0.5f, 10, 0xFF00E5FF.toInt(), 120f, quality)
        if (p.jumpTapSfxLockout <= 0f) {
          audio.playSfx(SfxType.DOUBLE_JUMP)
        }
        p.jumpTapSfxLockout = 0f
        jumpedThisStep = true
      }
    }
    if (input.jumpPressedEdge && !jumpedThisStep) {
      audio.playSfx(SfxType.JUMP, rate = 1.24f, volumeScale = 0.65f)
      p.jumpTapSfxLockout = JUMP_BUFFER_TIME
    }

    if (!input.jumpHeld && !autoJumpEdge && !p.jumpCutApplied) {
      if ((p.gravityDir == 1 && p.vy < -210f) || (p.gravityDir == -1 && p.vy > 210f)) {
        p.vy *= 0.54f
        p.jumpCutApplied = true
      }
    }

    if (p.dashTimer <= 0f) {
      val grav = BASE_GRAVITY * st.theme.defaultGravityScale * p.gravityDir
      p.vy += grav * dt
      if (p.gravityDir == 1 && p.vy > MAX_FALL) p.vy = MAX_FALL
      if (p.gravityDir == -1 && p.vy < -MAX_FALL) p.vy = -MAX_FALL
    }

    collectActiveSolids(st)

    // Move X
    p.x += p.vx * dt
    for (i in 0 until solidScratch.size) {
      val s = solidScratch[i]
      if (overlap(p.x, p.y, p.w, p.h, s.x, s.y, s.w, s.h)) {
        if (p.vx > 0f) {
          p.x = s.x - p.w
          p.vx = 0f
        } else if (p.vx < 0f) {
          p.x = s.x + s.w
          p.vx = 0f
        }
      }
    }

    // Move Y
    val wasOnGround = p.onGround
    p.onGround = false
    p.y += p.vy * dt
    for (i in 0 until solidScratch.size) {
      val s = solidScratch[i]
      if (overlap(p.x, p.y, p.w, p.h, s.x, s.y, s.w, s.h)) {
        if (p.vy > 0f) {
          p.y = s.y - p.h
          if (p.gravityDir == 1) {
            if (!wasOnGround && p.vy > 200f) {
              p.squashX = 1.22f
              p.squashY = 0.8f
              spawnParticles(st, p.x + p.w * 0.5f, p.y + p.h, 4, 0xFF9C95B8.toInt(), 65f, quality)
              audio.playSfx(SfxType.LAND)
            }
            p.onGround = true
          }
          p.vy = 0f
        } else if (p.vy < 0f) {
          p.y = s.y + s.h
          if (p.gravityDir == -1) {
            if (!wasOnGround && p.vy < -200f) audio.playSfx(SfxType.LAND)
            p.onGround = true
          }
          p.vy = 0f
        }
      }
    }

    // Trigger crumble if standing on one (supports normal and inverted gravity)
    if (p.onGround) {
      for (c in st.crumbles) {
        val touching =
          if (p.gravityDir == 1) abs((p.y + p.h) - c.def.y) <= 2.5f
          else abs(p.y - (c.def.y + c.def.h)) <= 2.5f
        if (!c.gone && !c.triggered && touching && p.x + p.w > c.def.x && p.x < c.def.x + c.def.w) {
          c.triggered = true
          c.timer = c.def.delay
        }
      }
    }

    // Bounce pads
    st.level.bounces.forEachIndexed { i, b ->
      if (overlap(p.x, p.y, p.w, p.h, b.x, b.y, b.w, b.h)) {
        p.vy = -b.power * p.gravityDir
        p.onGround = false
        p.coyoteTimer = 0f
        p.jumpsRemaining = 1
        p.jumpCutApplied = true
        st.bounceCompress[i] = 1f
        spawnParticles(st, b.x + b.w * 0.5f, b.y, 8, 0xFF00E5FF.toInt(), 140f, quality)
        audio.playSfx(SfxType.JUMP, rate = 1.3f)
      }
    }

    // Teleporters
    if (p.teleportCooldown <= 0f) {
      val pcx = p.x + p.w * 0.5f
      val pcy = p.y + p.h * 0.5f
      for (tp in st.level.teleporters) {
        if (hypot(pcx - tp.ax, pcy - tp.ay) < tp.radius + 8f) {
          p.x = tp.bx - p.w * 0.5f
          p.y = tp.by - p.h * 0.5f
          p.teleportCooldown = 0.7f
          spawnParticles(st, tp.bx, tp.by, 12, 0xFFFF007F.toInt(), 160f, quality)
          audio.playSfx(SfxType.TRAP, rate = 1.4f)
          break
        } else if (hypot(pcx - tp.bx, pcy - tp.by) < tp.radius + 8f) {
          p.x = tp.ax - p.w * 0.5f
          p.y = tp.ay - p.h * 0.5f
          p.teleportCooldown = 0.7f
          spawnParticles(st, tp.ax, tp.ay, 12, 0xFF00E5FF.toInt(), 160f, quality)
          audio.playSfx(SfxType.TRAP, rate = 1.4f)
          break
        }
      }
    }

    // Secret Gems & Indistinguishable Mimic Bait Gems
    for (sg in st.secretGems) {
      if (!sg.collected && hypot((p.x + p.w * 0.5f) - sg.def.x, (p.y + p.h * 0.5f) - sg.def.y) < 24f) {
        sg.collected = true
        if (sg.def.isTrap) {
          audio.playSfx(SfxType.SPIKE)
          triggerDeath(st, "BAIT GEM TRAP! 💎💀")
          return
        }
        st.collectedGemsCount += 3
        sg.def.unlocksSecretLevelId?.let { secId ->
          st.unlockedSecretLevelId = secId
          showToast(st, "SECRET LEVEL UNLOCKED! 👑")
        } ?: showToast(st, "+3 SECRET GEMS! 💎")
        spawnParticles(st, sg.def.x, sg.def.y, 14, 0xFFFFD166.toInt(), 180f, quality)
        audio.playSfx(SfxType.CHECKPOINT)
      }
    }

    // Checkpoint
    st.level.checkpoint?.let { cp ->
      if (!st.checkpointReached && overlap(p.x, p.y, p.w, p.h, cp.x - 10f, cp.y - 6f, 36f, 52f)) {
        st.checkpointReached = true
        spawnParticles(st, cp.x + 8f, cp.y + 16f, 16, 0xFF00E5FF.toInt(), 180f, quality)
        audio.playSfx(SfxType.CHECKPOINT)
        callbacks.onVibrate(22L)
        showToast(st, "CHECKPOINT SAVED! ⚑")
      }
    }

    // Hazards & Enemy/Boss interactions
    if (checkHazards(st, quality)) return

    // Real Exit (locked until Boss defeated if boss level!)
    val bossCleared = st.boss == null || st.boss?.defeated == true
    val ex = st.level.exit
    if (bossCleared && overlap(p.x, p.y, p.w, p.h, ex.x + 4f, ex.y + 4f, ex.w - 8f, ex.h - 6f)) {
      st.won = true
      spawnParticles(st, ex.x + ex.w * 0.5f, ex.y + ex.h * 0.5f, 30, 0xFF2EE59D.toInt(), 260f, quality)
      audio.playSfx(SfxType.DOOR)
      audio.playSfx(SfxType.VICTORY)
      callbacks.onVibrate(35L)
      val ghostJson = SmartAiSystem.serializeGhost(st.recordedGhost)
      callbacks.onWin(
        levelId = st.level.id,
        deaths = st.deaths,
        timeSec = st.elapsed,
        ghostJson = ghostJson,
        unlockedSecretId = st.unlockedSecretLevelId,
        gemsBonus = st.collectedGemsCount,
        bossDefeated = st.bossDefeated,
      )
      return
    }

    val visW = st.visibleWorldWidth
    val maxCam = st.level.width - visW
    val targetCam =
      if (maxCam <= 0f) maxCam * 0.5f
      else (p.x + p.w * 0.5f - visW * 0.38f).coerceIn(0f, maxCam)
    st.cameraX += (targetCam - st.cameraX) * min(1f, dt * 8.5f)
  }

  private fun checkHazards(st: EngineWorldState, quality: GraphicsQuality): Boolean {
    val p = st.player
    if (p.y > 580f || p.y + p.h < -60f) {
      triggerDeath(st, "FELL INTO VOID")
      return true
    }
    if (st.level.risingLava != null && p.y + p.h > st.risingLavaY + 6f) {
      triggerDeath(st, "BURNED IN LAVA! 🔥")
      return true
    }
    if (st.level.chaseWall != null && p.x < st.chaseWallX + 18f) {
      triggerDeath(st, "SHREDDED BY SAW WALL!")
      return true
    }
    for (sp in st.level.spikes) {
      if (overlap(p.x + 3f, p.y + 3f, p.w - 6f, p.h - 6f, sp.x + 3f, sp.y + 3f, sp.w - 6f, sp.h - 6f)) {
        audio.playSfx(SfxType.SPIKE)
        triggerDeath(st, "IMPALED!")
        return true
      }
    }
    for (hs in st.hiddenSpikes) {
      if (hs.active && hs.extend > 0.16f && overlap(p.x + 3f, p.y + 3f, p.w - 6f, p.h - 6f, hs.def.x + 3f, hs.def.y + 3f, hs.def.w - 6f, hs.def.h - 6f)) {
        audio.playSfx(SfxType.SPIKE)
        triggerDeath(st, "SURPRISE SPIKES! 😈")
        return true
      }
    }
    for (fe in st.fakeExits) {
      if (fe.spikeActive && overlap(p.x + 3f, p.y + 3f, p.w - 6f, p.h - 6f, fe.x + 4f, fe.y + 8f, fe.def.w - 8f, fe.def.h - 10f)) {
        audio.playSfx(SfxType.SPIKE)
        triggerDeath(st, "FAKE DOOR TRAP! 😈")
        return true
      }
    }
    for (ls in st.lasers) {
      if (!ls.active) continue
      val minX = min(ls.def.x1, ls.def.x2) - 4f
      val maxX = max(ls.def.x1, ls.def.x2) + 4f
      val minY = min(ls.def.y1, ls.def.y2) - 4f
      val maxY = max(ls.def.y1, ls.def.y2) + 4f
      if (overlap(p.x + 3f, p.y + 3f, p.w - 6f, p.h - 6f, minX, minY, maxX - minX, maxY - minY)) {
        triggerDeath(st, "ZAPPED BY LASER! ⚡")
        return true
      }
    }
    for (s in st.saws) {
      val cx = p.x.coerceAtLeast(s.cx).let { min(s.cx, p.x + p.w).coerceAtLeast(p.x) }
      val cy = min(s.cy, p.y + p.h).coerceAtLeast(p.y)
      if (hypot(s.cx - cx, s.cy - cy) < s.def.r * 0.82f) {
        triggerDeath(st, "SAWED IN HALF!")
        return true
      }
    }

    // Dash gives brief invulnerability through enemies!
    if (p.dashTimer <= 0f) {
      for (e in st.enemies) {
        if (!e.alive) continue
        if (overlap(p.x + 2f, p.y + 2f, p.w - 4f, p.h - 4f, e.x, e.y, e.w, e.h)) {
          val stompDown = p.gravityDir == 1 && p.vy > 40f && p.y + p.h - p.vy * FIXED_DT <= e.y + 12f
          val stompUp = p.gravityDir == -1 && p.vy < -40f && p.y - p.vy * FIXED_DT >= e.y + e.h - 12f
          if (stompDown || stompUp) {
            e.alive = false
            p.vy = -480f * p.gravityDir
            spawnParticles(st, e.x + e.w * 0.5f, e.y + e.h * 0.5f, 14, 0xFFFFB703.toInt(), 160f, quality)
            audio.playSfx(SfxType.TRAP)
          } else {
            triggerDeath(st, "CAUGHT BY GUARDIAN!")
            return true
          }
        }
      }

      st.boss?.let { b ->
        if (!b.defeated) {
          if (b.shockwaveActive &&
            (hypot((p.x + p.w * 0.5f) - b.shockwaveLeftX, (p.y + p.h * 0.5f) - b.shockwaveY) < 18f ||
              hypot((p.x + p.w * 0.5f) - b.shockwaveRightX, (p.y + p.h * 0.5f) - b.shockwaveY) < 18f)
          ) {
            triggerDeath(st, "BOSS SHOCKWAVE!")
            return true
          }
          if (overlap(p.x + 2f, p.y + 2f, p.w - 4f, p.h - 4f, b.x, b.y, b.w, b.h)) {
            val relativeDown = (p.vy - b.vy) > -30f
            val aboveBossHead = p.y + p.h <= b.y + 34f
            if (relativeDown && aboveBossHead && b.hurtTimer <= 0f) {
              b.hp -= 1
              b.hurtTimer = 0.75f
              p.vy = -580f
              p.jumpsRemaining = 2
              st.shake = 10f
              spawnParticles(st, b.x + b.w * 0.5f, b.y, 18, 0xFFFFD166.toInt(), 210f, quality)
              audio.playSfx(SfxType.LASER)
              if (b.hp <= 0) {
                b.defeated = true
                st.bossDefeated = true
                showToast(st, "BOSS DEFEATED! DOOR OPEN! 👑")
                audio.playSfx(SfxType.DOOR)
              }
            } else if (b.hurtTimer <= 0f) {
              triggerDeath(st, "CRUSHED BY BOSS!")
              return true
            }
          }
        }
      }
    }
    return false
  }

  private fun updateTraps(st: EngineWorldState, dt: Float, speedMul: Float, quality: GraphicsQuality) {
    val p = st.player
    val px = p.x + p.w * 0.5f
    val py = p.y + p.h * 0.5f

    for (mp in st.movingPlatforms) {
      mp.prevX = mp.x
      mp.prevY = mp.y
      if (!mp.awake) {
        val dist = hypot(px - (mp.x + mp.def.w * 0.5f), py - (mp.y + mp.def.h * 0.5f))
        val steppedOnMp =
          if (p.gravityDir == 1) abs((p.y + p.h) - mp.y) <= 4f
          else abs(p.y - (mp.y + mp.def.h)) <= 4f
        if (mp.def.triggerMode == MoveTriggerMode.ON_APPROACH && dist < mp.def.triggerDist) {
          mp.awake = true
          audio.playSfx(SfxType.TRAP)
        } else if (mp.def.triggerMode == MoveTriggerMode.ON_STEP && p.onGround && steppedOnMp && p.x + p.w > mp.x && p.x < mp.x + mp.def.w) {
          mp.awake = true
          audio.playSfx(SfxType.TRAP)
        }
      }
      if (mp.awake) {
        val total = hypot(mp.def.dx, mp.def.dy)
        if (total > 0f) {
          mp.progress += ((mp.def.speed * speedMul) / total) * dt * mp.dir
          if (mp.progress >= 1f) { mp.progress = 1f; mp.dir = -1f }
          else if (mp.progress <= 0f) { mp.progress = 0f; mp.dir = 1f }
          mp.x = mp.def.x + mp.def.dx * mp.progress
          mp.y = mp.def.y + mp.def.dy * mp.progress
        }
      }
    }

    for (c in st.crumbles) {
      if (c.gone) {
        c.respawnTimer -= dt
        if (c.respawnTimer <= 0f) { c.gone = false; c.triggered = false; c.shakeX = 0f }
      } else if (c.triggered) {
        c.timer -= dt * speedMul
        c.shakeX = (Math.random().toFloat() - 0.5f) * 4f
        if (c.timer <= 0f) {
          c.gone = true
          c.respawnTimer = c.def.respawn
          c.shakeX = 0f
          spawnParticles(st, c.def.x + c.def.w * 0.5f, c.def.y, 8, 0xFF9C95B8.toInt(), 120f, quality)
          audio.playSfx(SfxType.TRAP)
        }
      }
    }

    for (f in st.fallings) {
      if (!f.triggered) {
        val cx = f.def.x + f.def.w * 0.5f
        val stoodOn =
          p.onGround &&
            (if (p.gravityDir == 1) abs((p.y + p.h) - f.y) <= 4f else abs(p.y - (f.y + f.def.h)) <= 4f) &&
            p.x + p.w > f.def.x && p.x < f.def.x + f.def.w
        if (stoodOn || (abs(px - cx) < f.def.w * 0.5f + f.def.triggerDist && py < f.y && f.y - py < 90f && p.x + p.w > f.def.x - 16f)) {
          f.triggered = true
          p.scaredTimer = 0.35f
          audio.playSfx(SfxType.TRAP)
        }
      } else if (!f.falling) {
        f.delayTimer -= dt * speedMul
        if (f.delayTimer <= 0f) f.falling = true
      } else {
        f.vy = min(f.def.speed * speedMul, f.vy + 1900f * dt)
        f.y += f.vy * dt
      }
    }

    for (sb in st.slidingBlocks) {
      if (!sb.triggered && overlap(p.x, p.y, p.w, p.h, sb.def.triggerX, sb.def.triggerY, sb.def.triggerW, sb.def.triggerH)) {
        sb.triggered = true
        p.scaredTimer = 0.45f
        st.shake = max(st.shake, 4f)
        audio.playSfx(SfxType.TRAP)
      }
      if (sb.triggered && sb.progress < 1f) {
        val total = hypot(sb.def.dx, sb.def.dy)
        if (total > 0f) {
          sb.progress = min(1f, sb.progress + ((sb.def.speed * speedMul) / total) * dt)
          sb.x = sb.def.x + sb.def.dx * sb.progress
          sb.y = sb.def.y + sb.def.dy * sb.progress
        }
      }
    }

    for (hs in st.hiddenSpikes) {
      if (!hs.triggered && overlap(p.x, p.y, p.w, p.h, hs.def.triggerX, hs.def.triggerY, hs.def.triggerW, hs.def.triggerH)) {
        hs.triggered = true
        p.scaredTimer = 0.45f
        audio.playSfx(SfxType.SPIKE)
      }
      if (hs.triggered && !hs.active) {
        hs.delayTimer -= dt * speedMul
        if (hs.delayTimer <= 0f) hs.active = true
      }
      if (hs.active && hs.extend < 1f) hs.extend = min(1f, hs.extend + dt * 26f)
    }

    for (s in st.saws) {
      s.angle += dt * 10f * speedMul
      val total = hypot(s.def.dx, s.def.dy)
      if (total > 0f) {
        s.progress += ((s.def.speed * speedMul) / total) * dt * s.dir
        if (s.progress >= 1f) { s.progress = 1f; s.dir = -1f }
        else if (s.progress <= 0f) { s.progress = 0f; s.dir = 1f }
        s.cx = s.def.cx + s.def.dx * s.progress
        s.cy = s.def.cy + s.def.dy * s.progress
      }
    }

    for (cr in st.crushers) {
      when (cr.state) {
        0 -> if (overlap(p.x, p.y, p.w, p.h, cr.def.triggerX, cr.def.triggerY, cr.def.triggerW, cr.def.triggerH)) {
          cr.state = 1
          p.scaredTimer = 0.5f
          audio.playSfx(SfxType.TRAP)
        }
        1 -> {
          cr.y += cr.def.speed * speedMul * dt
          if (overlap(p.x + 2f, p.y + 2f, p.w - 4f, p.h - 4f, cr.def.x + 2f, cr.y + 2f, cr.def.w - 4f, cr.def.h)) {
            triggerDeath(st, "SMASHED BY PISTON!")
            return
          }
          if (cr.y >= cr.def.y + cr.def.dropDist) {
            cr.y = cr.def.y + cr.def.dropDist
            cr.state = 2
            cr.waitTimer = 0.28f
            st.shake = max(st.shake, 7f)
            spawnParticles(st, cr.def.x + cr.def.w * 0.5f, cr.y + cr.def.h, 10, 0xFFFF7B00.toInt(), 160f, quality)
            audio.playSfx(SfxType.LAND, rate = 0.7f)
          }
        }
        2 -> { cr.waitTimer -= dt; if (cr.waitTimer <= 0f) cr.state = 3 }
        3 -> { cr.y -= 215f * speedMul * dt; if (cr.y <= cr.def.y) { cr.y = cr.def.y; cr.state = 0 } }
      }
    }

    for (ls in st.lasers) {
      val cycle = ls.def.cycle / speedMul
      val onDur = ls.def.onDuration / speedMul
      val warnDur = 0.42f / speedMul
      ls.phase = (ls.phase + dt) % cycle
      val wasActive = ls.active
      ls.active = ls.phase >= cycle - onDur
      ls.warning = !ls.active && ls.phase >= cycle - onDur - warnDur
      if (ls.active && !wasActive) audio.playSfx(SfxType.LASER)
    }

    for (ro in st.reverseOrbs) {
      if (ro.cooldown > 0f) ro.cooldown -= dt
      else if (hypot(px - ro.def.x, py - ro.def.y) < ro.def.r + 14f) {
        ro.cooldown = 1.6f
        st.curseTimer = ro.def.duration
        showToast(st, "CONTROLS CURSED! ⇄")
        audio.playSfx(SfxType.TRAP, rate = 0.75f)
      }
    }

    for (gz in st.level.gravityZones) {
      if (overlap(p.x, p.y, p.w, p.h, gz.x, gz.y, gz.w, gz.h) && p.gravityDir != gz.dir) {
        p.gravityDir = gz.dir
        p.onGround = false
        p.coyoteTimer = 0f
        p.vy *= 0.35f
        showToast(st, if (gz.dir == -1) "GRAVITY FLIPPED! ⇅" else "GRAVITY NORMAL!")
        audio.playSfx(SfxType.JUMP, rate = 1.4f)
      }
    }

    for (fe in st.fakeExits) {
      if (fe.gone) continue
      if (!fe.triggered && hypot(px - (fe.x + fe.def.w * 0.5f), py - (fe.y + fe.def.h * 0.5f)) < 58f) {
        fe.triggered = true
        when (fe.def.mode) {
          FakeExitMode.SPIKES -> {
            fe.spikeActive = true
            audio.playSfx(SfxType.SPIKE)
            showToast(st, "FAKE EXIT! 😈")
          }
          FakeExitMode.FLEE -> {
            fe.fleeTimer = 0.35f
            audio.playSfx(SfxType.TRAP)
            showToast(st, "TOO SLOW! 💨")
          }
          FakeExitMode.DROP -> {
            fe.gone = true
            audio.playSfx(SfxType.TRAP)
            showToast(st, "MIRAGE DOOR! 👻")
          }
        }
      }
      if (fe.triggered && fe.def.mode == FakeExitMode.FLEE && fe.fleeTimer > 0f) {
        fe.fleeTimer -= dt
        fe.x += 360f * dt
        fe.y -= 160f * dt
        if (fe.fleeTimer <= 0f) fe.gone = true
      }
    }

    for (fc in st.fakeCheckpoints) {
      if (!fc.triggered && overlap(p.x, p.y, p.w, p.h, fc.pos.x - 10f, fc.pos.y - 6f, 36f, 52f)) {
        fc.triggered = true
        triggerDeath(st, "FAKE CHECKPOINT! 💀")
        return
      }
    }

    st.level.risingLava?.let { rl -> st.risingLavaY = max(rl.minY, st.risingLavaY - rl.speed * speedMul * dt) }
    st.level.chaseWall?.let { cw -> st.chaseWallX = min(cw.maxX, st.chaseWallX + cw.speed * speedMul * dt) }
    for (i in st.bounceCompress.indices) {
      if (st.bounceCompress[i] > 0f) st.bounceCompress[i] = max(0f, st.bounceCompress[i] - dt * 5f)
    }
  }

  private fun triggerDeath(st: EngineWorldState, msg: String) {
    val p = st.player
    if (p.dead || st.won) return
    p.dead = true
    st.deadTimer = 0.56f
    st.shake = 14f
    st.flashAlpha = 0.48f
    st.deaths += 1
    st.curseTimer = 0f
    showToast(st, msg)
    spawnParticles(st, p.x + p.w * 0.5f, p.y + p.h * 0.5f, 24, 0xFFFF2A54.toInt(), 320f, GraphicsQuality.HIGH)
    audio.playSfx(SfxType.DEATH)
    callbacks.onVibrate(45L)
    if (st.mode != GameMode.SURVIVAL && st.mode != GameMode.BOSS_RUSH) {
      callbacks.onDeath(st.deaths, false)
    }
  }

  private fun showToast(st: EngineWorldState, msg: String) {
    st.toastText = msg
    st.toastTimer = 1.6f
  }

  private fun collectActiveSolids(st: EngineWorldState) {
    solidScratch.clear()
    solidScratch.addAll(st.level.solids)
    for (c in st.crumbles) if (!c.gone) solidScratch.add(RectBlock(c.def.x, c.def.y, c.def.w, c.def.h))
    for (f in st.fallings) if (f.y < 600f) solidScratch.add(RectBlock(f.def.x, f.y, f.def.w, f.def.h))
    for (sb in st.slidingBlocks) solidScratch.add(RectBlock(sb.x, sb.y, sb.def.w, sb.def.h))
    for (mp in st.movingPlatforms) solidScratch.add(RectBlock(mp.x, mp.y, mp.def.w, mp.def.h))
    for (cr in st.crushers) solidScratch.add(RectBlock(cr.def.x, cr.y, cr.def.w, cr.def.h))
  }

  private fun spawnParticles(st: EngineWorldState, x: Float, y: Float, count: Int, color: Int, speed: Float, quality: GraphicsQuality) {
    val actual = (count * quality.particleScale).toInt().coerceAtLeast(2)
    for (i in 0 until actual) {
      val ang = Math.random().toFloat() * (Math.PI * 2.0).toFloat()
      val spd = (0.3f + Math.random().toFloat() * 0.7f) * speed
      st.particles.add(Particle(x, y, cos(ang) * spd, sin(ang) * spd - 60f, 3f + Math.random().toFloat() * 4f, 0.35f + Math.random().toFloat() * 0.35f, color))
    }
  }

  private fun updateParticles(st: EngineWorldState, dt: Float) {
    val pIt = st.particles.iterator()
    while (pIt.hasNext()) {
      val pt = pIt.next()
      pt.life -= dt
      if (pt.life <= 0f) pIt.remove()
      else {
        pt.vy += pt.gravity * dt
        pt.x += pt.vx * dt
        pt.y += pt.vy * dt
      }
    }
    val aIt = st.afterimages.iterator()
    while (aIt.hasNext()) {
      val ai = aIt.next()
      ai.life -= dt
      if (ai.life <= 0f) aIt.remove()
    }
  }

  private fun overlap(ax: Float, ay: Float, aw: Float, ah: Float, bx: Float, by: Float, bw: Float, bh: Float): Boolean =
    ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
}
