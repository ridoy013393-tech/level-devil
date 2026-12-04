package com.example.game.engine

import android.graphics.*
import com.example.game.model.*
import kotlin.math.*

class WorldRenderer {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
  private val rect = RectF()
  private val path = Path()

  private data class AmbientDot(var x: Float, var y: Float, val r: Float, val speed: Float, val alpha: Int)
  private val ambientDots =
    Array(42) { i ->
      AmbientDot(
        x = (i * 73 % 960).toFloat(),
        y = (i * 137 % 540).toFloat(),
        r = 1.4f + (i % 3) * 0.9f,
        speed = 12f + (i % 5) * 7f,
        alpha = 45 + (i % 4) * 35,
      )
    }

  fun updateAmbient(dt: Float, quality: GraphicsQuality) {
    val limit = (ambientDots.size * quality.particleScale).toInt().coerceAtLeast(8)
    for (i in 0 until limit) {
      val d = ambientDots[i]
      d.y -= d.speed * dt
      if (d.y < -6f) {
        d.y = 546f
        d.x = ((d.x + 193f) % 960f)
      }
    }
  }

  fun render(
    canvas: Canvas,
    viewW: Float,
    viewH: Float,
    state: EngineWorldState,
    skin: CharacterSkin,
    quality: GraphicsQuality,
    ghostFrames: List<GhostFrame>,
    showGhost: Boolean,
    touchController: TouchController,
    showTouchHudButtons: Boolean = true,
  ) {
    val worldH = 540f
    val scale = viewH / worldH
    val visibleWorldW = viewW / scale
    val theme = state.theme

    // Full-bleed sky gradient across entire display (NO black borders!)
    paint.shader =
      if (theme.id == 1) {
        LinearGradient(0f, 0f, 0f, viewH, 0xFF0A4DA8.toInt(), 0xFF63C5FF.toInt(), Shader.TileMode.CLAMP)
      } else {
        LinearGradient(0f, 0f, 0f, viewH, theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP)
      }
    canvas.drawRect(0f, 0f, viewW, viewH, paint)
    paint.shader = null

    canvas.save()
    canvas.scale(scale, scale)

    // World-specific ambient backdrop (clouds, castle, floating island & stars/embers)
    drawWorldBackdrop(canvas, visibleWorldW, worldH, state, quality)

    val shakeX = if (state.shake > 0f) ((Math.random().toFloat() - 0.5f) * state.shake) else 0f
    val shakeY = if (state.shake > 0f) ((Math.random().toFloat() - 0.5f) * state.shake) else 0f

    canvas.save()
    canvas.translate(-state.cameraX + shakeX, shakeY)

    val lvl = state.level

    // Gravity flip zones
    for (gz in lvl.gravityZones) {
      paint.color = if (gz.dir == -1) 0x2400E5FF else 0x242EE59D
      canvas.drawRect(gz.x, gz.y, gz.x + gz.w, gz.y + gz.h, paint)
      strokePaint.color = if (gz.dir == -1) 0xFF00E5FF.toInt() else 0xFF2EE59D.toInt()
      strokePaint.strokeWidth = 2f
      canvas.drawRect(gz.x, gz.y, gz.x + gz.w, gz.y + gz.h, strokePaint)
    }

    // Wooden GO signpost planted on ground near spawn
    val spawnGroundY =
      lvl.solids
        .filter { lvl.spawn.x >= it.x - 16f && lvl.spawn.x <= it.x + it.w + 16f && it.y >= lvl.spawn.y + 10f }
        .minOfOrNull { it.y } ?: (lvl.spawn.y + 30f)
    drawSpawnSignpost(canvas, lvl.spawn.x - 24f, spawnGroundY, theme)

    // Pass 1: Drop shadows underneath all terrain blocks BEFORE drawing fills (prevents shadow seams on flush trap edges!)
    if (quality.enableShadows) {
      for (s in lvl.solids) {
        if (s.w > 0f && s.h > 0f && s.y < 520f && s.x >= -10f && s.x <= lvl.width) {
          drawBlockShadow(canvas, s.x, s.y, s.w, s.h)
        }
      }
      for (sw in lvl.secretWalls) {
        if (sw.y < 520f) drawBlockShadow(canvas, sw.x, sw.y, sw.w, sw.h)
      }
      for (sb in state.slidingBlocks) {
        if (sb.y < 520f) drawBlockShadow(canvas, sb.x, sb.y, sb.def.w, sb.def.h)
      }
      for (f in state.fallings) {
        if (f.y < 520f && !f.falling) drawBlockShadow(canvas, f.def.x, f.y, f.def.w, f.def.h)
      }
      for (c in state.crumbles) {
        if (!c.gone && c.def.y < 520f) drawBlockShadow(canvas, c.def.x + c.shakeX, c.def.y, c.def.w, c.def.h)
      }
      for (mp in state.movingPlatforms) {
        if (!mp.awake && mp.def.triggerMode != MoveTriggerMode.ALWAYS && mp.y < 520f) {
          drawBlockShadow(canvas, mp.x, mp.y, mp.def.w, mp.def.h)
        }
      }
      for (cr in state.crushers) {
        if (cr.state == 0) drawBlockShadow(canvas, cr.def.x, cr.y, cr.def.w, cr.def.h)
      }
    }

    // Pass 2: Solids (textured stone blocks + lush turf/accent cap)
    for (s in lvl.solids) {
      if (s.w <= 0f || s.h <= 0f) continue
      drawTerrainBlock(
        canvas = canvas,
        x = s.x,
        y = s.y,
        w = s.w,
        h = s.h,
        theme = theme,
        isIce = s.isIce,
        triggeredAlert = false,
        useWorldGrid = true,
      )
    }

    // Secret passable walls (100% indistinguishable from normal solid walls!)
    for (sw in lvl.secretWalls) {
      drawTerrainBlock(
        canvas = canvas,
        x = sw.x,
        y = sw.y,
        w = sw.w,
        h = sw.h,
        theme = theme,
        isIce = sw.isIce,
        triggeredAlert = false,
        useWorldGrid = true,
      )
    }

    // Sliding blocks (100% indistinguishable from normal solids until triggered!)
    for (sb in state.slidingBlocks) {
      drawTerrainBlock(
        canvas = canvas,
        x = sb.x,
        y = sb.y,
        w = sb.def.w,
        h = sb.def.h,
        theme = theme,
        isIce = false,
        triggeredAlert = false,
        useWorldGrid = !sb.triggered,
      )
    }

    // Falling floors (100% identical to normal solids until triggered!)
    for (f in state.fallings) {
      val jit = if (f.triggered && !f.falling) ((Math.random().toFloat() - 0.5f) * 4f) else 0f
      drawTerrainBlock(
        canvas = canvas,
        x = f.def.x + jit,
        y = f.y,
        w = f.def.w,
        h = f.def.h,
        theme = theme,
        isIce = false,
        triggeredAlert = f.triggered,
        useWorldGrid = !f.triggered,
      )
    }

    // Crumbling platforms (100% identical to normal solids until stepped on!)
    for (c in state.crumbles) {
      if (!c.gone) {
        val cx = c.def.x + c.shakeX
        drawTerrainBlock(
          canvas = canvas,
          x = cx,
          y = c.def.y,
          w = c.def.w,
          h = c.def.h,
          theme = theme,
          isIce = false,
          triggeredAlert = c.triggered,
          useWorldGrid = !c.triggered,
        )
        if (c.triggered) {
          strokePaint.color = 0xCCFF6B86.toInt()
          strokePaint.strokeWidth = 1.6f
          canvas.drawLine(cx + c.def.w * 0.3f, c.def.y + 3f, cx + c.def.w * 0.45f, c.def.y + c.def.h - 2f, strokePaint)
          canvas.drawLine(cx + c.def.w * 0.7f, c.def.y + 2f, cx + c.def.w * 0.58f, c.def.y + c.def.h - 3f, strokePaint)
        }
      }
    }

    // Moving platforms (idle ON_STEP / ON_APPROACH platforms look identical to normal terrain until triggered!)
    for (mp in state.movingPlatforms) {
      if (!mp.awake && mp.def.triggerMode != MoveTriggerMode.ALWAYS) {
        drawTerrainBlock(
          canvas = canvas,
          x = mp.x,
          y = mp.y,
          w = mp.def.w,
          h = mp.def.h,
          theme = theme,
          isIce = false,
          triggeredAlert = false,
          useWorldGrid = true,
        )
      } else {
        paint.color = 0xFF163547.toInt()
        rect.set(mp.x, mp.y, mp.x + mp.def.w, mp.y + mp.def.h)
        canvas.drawRoundRect(rect, 6f, 6f, paint)
        paint.color = 0xFF00E5FF.toInt()
        canvas.drawRect(mp.x + 4f, mp.y, mp.x + mp.def.w - 4f, mp.y + 4f, paint)
      }
    }

    // Crushers (look like normal ceiling terrain when idle at cr.state == 0; snap out angry eyes + spikes when active!)
    for (cr in state.crushers) {
      if (cr.state == 0) {
        drawTerrainBlock(
          canvas = canvas,
          x = cr.def.x,
          y = cr.y,
          w = cr.def.w,
          h = cr.def.h,
          theme = theme,
          isIce = false,
          triggeredAlert = false,
          useWorldGrid = true,
        )
      } else {
        paint.color = 0xFF3B1228.toInt()
        rect.set(cr.def.x, cr.y, cr.def.x + cr.def.w, cr.y + cr.def.h)
        canvas.drawRoundRect(rect, 6f, 6f, paint)
        strokePaint.color = 0xFFFF4D6D.toInt()
        strokePaint.strokeWidth = 2.2f
        canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
        paint.color = 0xFFFFB703.toInt()
        canvas.drawRect(cr.def.x + cr.def.w * 0.22f, cr.y + cr.def.h * 0.35f, cr.def.x + cr.def.w * 0.35f, cr.y + cr.def.h * 0.5f, paint)
        canvas.drawRect(cr.def.x + cr.def.w * 0.65f, cr.y + cr.def.h * 0.35f, cr.def.x + cr.def.w * 0.78f, cr.y + cr.def.h * 0.5f, paint)
        drawSpikes(canvas, cr.def.x + 2f, cr.y + cr.def.h - 2f, cr.def.w - 4f, 12f, SpikeDir.DOWN, 1f)
      }
    }

    // Teleporters
    for (tp in lvl.teleporters) {
      drawTeleporter(canvas, tp.ax, tp.ay, tp.radius, state.animTime, 0xFF00E5FF.toInt())
      drawTeleporter(canvas, tp.bx, tp.by, tp.radius, state.animTime, 0xFFFF007F.toInt())
    }

    // Bounce pads
    lvl.bounces.forEachIndexed { i, b ->
      val comp = state.bounceCompress.getOrElse(i) { 0f } * 6f
      paint.color = 0xFF1C1733.toInt()
      canvas.drawRect(b.x + 4f, b.y + 8f + comp, b.x + b.w - 4f, b.y + b.h, paint)
      paint.color = 0xFF00E5FF.toInt()
      rect.set(b.x, b.y + comp, b.x + b.w, b.y + 8f + comp)
      canvas.drawRoundRect(rect, 4f, 4f, paint)
    }

    // Static & Hidden Spikes (Hidden spikes remain completely invisible until triggered!)
    for (sp in lvl.spikes) drawSpikes(canvas, sp.x, sp.y, sp.w, sp.h, sp.dir, 1f)
    for (hs in state.hiddenSpikes) {
      if (hs.active && hs.extend > 0f) {
        drawSpikes(canvas, hs.def.x, hs.def.y, hs.def.w, hs.def.h, hs.def.dir, hs.extend)
      }
    }

    // Lasers
    for (ls in state.lasers) {
      paint.color = 0xFF483D6B.toInt()
      canvas.drawCircle(ls.def.x1, ls.def.y1, 7f, paint)
      canvas.drawCircle(ls.def.x2, ls.def.y2, 7f, paint)
      if (ls.warning) {
        strokePaint.color = if (sin(state.animTime * 28f) > 0f) 0xCCFF2A54.toInt() else 0x33FF2A54
        strokePaint.strokeWidth = 2.5f
        canvas.drawLine(ls.def.x1, ls.def.y1, ls.def.x2, ls.def.y2, strokePaint)
      } else if (ls.active) {
        strokePaint.color = 0x66FF2A54
        strokePaint.strokeWidth = 16f
        canvas.drawLine(ls.def.x1, ls.def.y1, ls.def.x2, ls.def.y2, strokePaint)
        strokePaint.color = 0xFFFFFFFF.toInt()
        strokePaint.strokeWidth = 5f
        canvas.drawLine(ls.def.x1, ls.def.y1, ls.def.x2, ls.def.y2, strokePaint)
      }
    }

    // Reverse Orbs
    for (ro in state.reverseOrbs) {
      val pulse = 1f + sin(state.animTime * 6f) * 0.12f
      canvas.save()
      canvas.translate(ro.def.x, ro.def.y)
      canvas.scale(pulse, pulse)
      paint.color = if (ro.cooldown > 0f) 0x44C77DFF else 0xDDC77DFF.toInt()
      canvas.drawCircle(0f, 0f, ro.def.r, paint)
      strokePaint.color = 0xFFFFFFFF.toInt()
      strokePaint.strokeWidth = 2f
      canvas.drawCircle(0f, 0f, ro.def.r, strokePaint)
      textPaint.color = 0xFF140B1C.toInt()
      textPaint.textSize = 15f
      textPaint.textAlign = Paint.Align.CENTER
      canvas.drawText("⇄", 0f, 5f, textPaint)
      canvas.restore()
    }

    // Coins / Secret Gems (gleaming gold coins matching reference visual; mimic baits look 100% identical!)
    for (sg in state.secretGems) {
      if (sg.collected) continue
      val bob = sin(state.animTime * 4.5f + sg.def.x) * 3.5f
      val coinSpin = (0.72f + abs(cos(state.animTime * 3.6f + sg.def.x * 0.05f)) * 0.28f)
      val cy = sg.def.y + bob
      canvas.save()
      canvas.translate(sg.def.x, cy)
      canvas.scale(coinSpin, 1f)
      paint.color = 0xFFD97706.toInt()
      canvas.drawCircle(0f, 0f, 11.5f, paint)
      paint.color = 0xFFFFD166.toInt()
      canvas.drawCircle(0f, 0f, 9.2f, paint)
      strokePaint.color = 0xFFFFF3B0.toInt()
      strokePaint.strokeWidth = 1.6f
      canvas.drawCircle(0f, 0f, 8.2f, strokePaint)
      paint.color = 0xFFF59E0B.toInt()
      canvas.drawCircle(0f, 0f, 4.5f, paint)
      canvas.restore()
    }

    // Saws
    for (s in state.saws) drawSaw(canvas, s.cx, s.cy, s.def.r, s.angle)

    // Checkpoints
    lvl.checkpoint?.let { drawFlag(canvas, it, state.checkpointReached, state.animTime) }
    for (fc in state.fakeCheckpoints) {
      if (!fc.triggered) drawFlag(canvas, fc.pos, false, state.animTime)
      else drawSpikes(canvas, fc.pos.x - 4f, fc.pos.y + 22f, 32f, 22f, SpikeDir.UP, 1f)
    }

    // Fake Exits & Real Exit
    for (fe in state.fakeExits) {
      if (!fe.gone) drawDoor(canvas, fe.x, fe.y, fe.def.w, fe.def.h, state.animTime, isFake = true, spikeActive = fe.spikeActive, locked = false)
    }
    val bossLocked = state.boss != null && state.boss?.defeated == false
    drawDoor(canvas, lvl.exit.x, lvl.exit.y, lvl.exit.w, lvl.exit.h, state.animTime, isFake = false, spikeActive = false, locked = bossLocked)

    // Smart AI Enemies
    for (e in state.enemies) {
      if (!e.alive) continue
      drawEnemy(canvas, e, state.animTime)
    }

    // World Boss
    state.boss?.let { b ->
      if (!b.defeated) drawBoss(canvas, b, state.animTime)
    }

    // Ghost Replay Runner
    if (showGhost && ghostFrames.isNotEmpty() && !state.player.dead) {
      val gf = SmartAiSystem.sampleGhost(ghostFrames, state.elapsed)
      if (gf != null) {
        drawCharacterSprite(canvas, gf.x, gf.y, 26f, 30f, gf.facing, gf.gravityDir, skin, isGhost = true, animTime = state.animTime, walkPhase = 0f, isSliding = false, scared = false, blinking = false, popScale = 1f)
      }
    }

    // Dash Afterimages
    for (ai in state.afterimages) {
      paint.color = skin.trailColor
      paint.alpha = (ai.life / 0.22f * 130f).toInt().coerceIn(0, 140)
      rect.set(ai.x, ai.y, ai.x + ai.w, ai.y + ai.h)
      canvas.drawRoundRect(rect, 5f, 5f, paint)
    }
    paint.alpha = 255

    // Player Character
    val p = state.player
    if (!p.dead) {
      val popScale = if (state.spawnPop > 0f) 1f + state.spawnPop * 0.7f else 1f
      drawCharacterSprite(
        canvas = canvas,
        x = p.x,
        y = p.y,
        w = p.w,
        h = p.h,
        facing = p.facing,
        gravityDir = p.gravityDir,
        skin = skin,
        isGhost = false,
        animTime = state.animTime,
        walkPhase = p.walkPhase,
        isSliding = p.slideTimer > 0f,
        scared = p.scaredTimer > 0f,
        blinking = p.blinkTimer < 0f,
        popScale = popScale,
        squashX = p.squashX,
        squashY = p.squashY,
      )
    }

    // Rising Lava
    if (lvl.risingLava != null) {
      val ly = state.risingLavaY
      paint.shader = LinearGradient(0f, ly, 0f, 560f, 0xFFFF7B00.toInt(), 0xFF700018.toInt(), Shader.TileMode.CLAMP)
      canvas.drawRect(state.cameraX - 40f, ly, state.cameraX + visibleWorldW + 40f, 580f, paint)
      paint.shader = null
    }

    // Chasing Saw Wall
    if (lvl.chaseWall != null) {
      val wx = state.chaseWallX
      paint.color = 0xFF1F0812.toInt()
      canvas.drawRect(wx - 90f, 0f, wx, 540f, paint)
      var sy = 30f
      while (sy < 540f) {
        drawSaw(canvas, wx, sy, 26f, state.animTime * 10f)
        sy += 60f
      }
    }

    // Particles
    for (pt in state.particles) {
      paint.color = pt.color
      paint.alpha = ((pt.life / 0.35f) * 255f).toInt().coerceIn(0, 255)
      canvas.drawRect(pt.x - pt.size * 0.5f, pt.y - pt.size * 0.5f, pt.x + pt.size * 0.5f, pt.y + pt.size * 0.5f, paint)
    }
    paint.alpha = 255

    canvas.restore() // end camera transform

    // Shadow Spotlight
    lvl.darknessRadius?.let { rad ->
      val pxScreen = p.x + p.w * 0.5f - state.cameraX
      val pyScreen = p.y + p.h * 0.5f
      paint.shader =
        RadialGradient(
          pxScreen, pyScreen, rad,
          intArrayOf(0x0004020A, 0xD204020A.toInt(), 0xFA04020A.toInt()),
          floatArrayOf(0.38f, 0.78f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, 0f, visibleWorldW, worldH, paint)
      paint.shader = null

      // Exit beacon glow
      val exScreen = lvl.exit.x + lvl.exit.w * 0.5f - state.cameraX
      val eyScreen = lvl.exit.y + lvl.exit.h * 0.5f
      paint.color = 0x552EE59D
      canvas.drawCircle(exScreen, eyScreen, 12f + sin(state.animTime * 4f) * 3f, paint)
    }

    // Death Flash
    if (state.flashAlpha > 0f) {
      paint.color = Color.argb((state.flashAlpha * 255f).toInt().coerceIn(0, 180), 255, 42, 84)
      canvas.drawRect(0f, 0f, visibleWorldW, worldH, paint)
    }

    // Status alerts / Boss bar (Top HUD pills rendered by Jetpack Compose overlay!)
    drawHudOverlay(canvas, visibleWorldW, state)

    canvas.restore() // end world scale

    // Native Multi-Touch Controls in raw screen pixels
    touchController.draw(canvas, state.curseTimer > 0f, p.dashCooldown <= 0f, showHudButtons = showTouchHudButtons)
  }

  private fun drawBlockShadow(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    paint.color = 0x38000000
    canvas.drawRect(x + 5f, y + 6f, x + w + 5f, y + h + 6f, paint)
  }

  private fun drawTerrainBlock(
    canvas: Canvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    theme: WorldTheme,
    isIce: Boolean,
    triggeredAlert: Boolean,
    useWorldGrid: Boolean = true,
  ) {
    if (w <= 0f || h <= 0f) return
    val stoneColor =
      when {
        isIce -> 0xFF1A4B6E.toInt()
        theme.id == 1 -> 0xFF5D3A28.toInt()
        else -> theme.platformFill
      }
    val stoneBrick =
      when {
        isIce -> 0xFF27688F.toInt()
        theme.id == 1 -> 0xFF734832.toInt()
        else -> Color.argb(
          255,
          ((Color.red(theme.platformFill) + 22).coerceAtMost(255)),
          ((Color.green(theme.platformFill) + 18).coerceAtMost(255)),
          ((Color.blue(theme.platformFill) + 18).coerceAtMost(255)),
        )
      }
    val capColor =
      when {
        triggeredAlert -> 0xFFFF2A54.toInt()
        isIce -> 0xFF90E0EF.toInt()
        theme.id == 1 -> 0xFF3FD337.toInt()
        else -> theme.accentColor
      }

    // Base stone fill
    paint.color = stoneColor
    canvas.drawRect(x, y, x + w, y + h, paint)

    // Seamless rock/brick texture aligned to world coordinates so flush [solid][trap][solid] shares identical bricks!
    if (w >= 20f && h >= 18f) {
      paint.color = stoneBrick
      val tileStep = 26f
      val rowStep = 14f
      val minY = y + 9f
      val maxY = y + h - 3f
      val minX = x + 1f
      val maxX = x + w - 1f

      var rowIdx = if (useWorldGrid) ceil(minY / rowStep).toInt() else 0
      var ty = if (useWorldGrid) rowIdx * rowStep else minY
      while (ty < maxY - 3f) {
        val offset = if ((rowIdx and 1) == 0) 0f else 11f
        val startCol = if (useWorldGrid) floor((minX - offset) / tileStep).toInt() else 0
        var tx = if (useWorldGrid) startCol * tileStep + offset else x + 4f + offset
        while (tx < maxX - 3f) {
          val bx0 = max(tx, minX)
          val bx1 = min(tx + 16f, maxX)
          val bh = min(9f, maxY - ty)
          if (bx1 - bx0 > 4f && bh > 3f) {
            rect.set(bx0, ty, bx1, ty + bh)
            canvas.drawRoundRect(rect, 2f, 2f, paint)
          }
          tx += tileStep
        }
        ty += rowStep
        rowIdx++
      }
    }

    // Lush top grass/accent turf strip
    paint.color = capColor
    canvas.drawRect(x, y, x + w, y + min(5f, h), paint)
    if (theme.id == 1 && !isIce && !triggeredAlert && w >= 20f) {
      paint.color = 0xFF22A825.toInt()
      val grassStep = 16f
      var gx = if (useWorldGrid) ceil((x + 2f) / grassStep) * grassStep else x + 6f
      while (gx < x + w - 6f) {
        canvas.drawRect(gx, y + 5f, min(gx + 5f, x + w - 1f), y + min(8f, h), paint)
        gx += grassStep
      }
    }
  }

  private fun drawSpawnSignpost(canvas: Canvas, x: Float, groundY: Float, theme: WorldTheme) {
    if (x < -10f) return
    paint.color = 0xFF5C341E.toInt()
    canvas.drawRect(x + 12f, groundY - 34f, x + 18f, groundY, paint)
    paint.color = 0xFF9C5B2B.toInt()
    path.reset()
    path.moveTo(x - 2f, groundY - 46f)
    path.lineTo(x + 30f, groundY - 46f)
    path.lineTo(x + 40f, groundY - 35f)
    path.lineTo(x + 30f, groundY - 24f)
    path.lineTo(x - 2f, groundY - 24f)
    path.close()
    canvas.drawPath(path, paint)
    strokePaint.color = 0xFF472512.toInt()
    strokePaint.strokeWidth = 1.6f
    canvas.drawPath(path, strokePaint)
    textPaint.color = 0xFFFFFFFF.toInt()
    textPaint.textSize = 10f
    textPaint.textAlign = Paint.Align.CENTER
    canvas.drawText("GO ➔", x + 17f, groundY - 31f, textPaint)
  }

  private fun drawWorldBackdrop(canvas: Canvas, w: Float, h: Float, state: EngineWorldState, quality: GraphicsQuality) {
    val parallax = -(state.cameraX * 0.16f)
    if (state.theme.id == 1) {
      // Soft scenic clouds & distant castle + floating island matching reference picture
      paint.color = 0x44FFFFFF
      canvas.drawCircle(w * 0.22f + parallax * 0.4f, 155f, 44f, paint)
      canvas.drawCircle(w * 0.26f + parallax * 0.4f, 148f, 54f, paint)
      canvas.drawCircle(w * 0.32f + parallax * 0.4f, 160f, 38f, paint)
      canvas.drawCircle(w * 0.64f + parallax * 0.35f, 130f, 40f, paint)
      canvas.drawCircle(w * 0.69f + parallax * 0.35f, 122f, 52f, paint)
      canvas.drawCircle(w * 0.75f + parallax * 0.35f, 136f, 36f, paint)

      // Distant castle silhouette
      val cx = w * 0.56f + parallax * 0.55f
      val cy = 320f
      paint.color = 0x552B4978
      canvas.drawRect(cx - 58f, cy - 68f, cx + 58f, cy + 40f, paint)
      canvas.drawRect(cx - 46f, cy - 110f, cx - 22f, cy - 68f, paint)
      canvas.drawRect(cx + 22f, cy - 110f, cx + 46f, cy - 68f, paint)
      canvas.drawRect(cx - 16f, cy - 140f, cx + 16f, cy - 68f, paint)
      paint.color = 0x771E3A8A
      path.reset()
      path.moveTo(cx - 20f, cy - 140f)
      path.lineTo(cx, cy - 172f)
      path.lineTo(cx + 20f, cy - 140f)
      path.close()
      canvas.drawPath(path, paint)
    } else {
      val gridOff = -(state.cameraX * 0.25f) % 48f
      strokePaint.color = 0x0BFFFFFF
      strokePaint.strokeWidth = 1f
      var gx = gridOff
      while (gx < w) {
        canvas.drawLine(gx, 0f, gx, h, strokePaint)
        gx += 48f
      }
      var gy = 0f
      while (gy < h) {
        canvas.drawLine(0f, gy, w, gy, strokePaint)
        gy += 48f
      }
    }

    val limit = (ambientDots.size * quality.particleScale).toInt().coerceAtLeast(8)
    paint.color = state.theme.accentColor
    for (i in 0 until limit) {
      val d = ambientDots[i]
      paint.alpha = d.alpha
      canvas.drawCircle(d.x % w, d.y, d.r, paint)
    }
    paint.alpha = 255
  }

  private fun drawHudOverlay(canvas: Canvas, worldW: Float, state: EngineWorldState) {
    if (state.curseTimer > 0f) {
      val pulseAlpha = (160 + (sin(state.animTime * 12f) * 65f).toInt()).coerceIn(90, 235)
      paint.color = Color.argb(pulseAlpha, 114, 9, 183)
      rect.set(worldW * 0.5f - 132f, 64f, worldW * 0.5f + 132f, 88f)
      canvas.drawRoundRect(rect, 12f, 12f, paint)
      textPaint.color = 0xFFFFFFFF.toInt()
      textPaint.textAlign = Paint.Align.CENTER
      textPaint.textSize = 12f
      canvas.drawText(String.format("⇄ CURSED CONTROLS (%.1fs)", state.curseTimer), worldW * 0.5f, 80f, textPaint)
    } else if (state.toastTimer > 0f && state.toastText.isNotEmpty()) {
      paint.color = 0xDD1A0E2E.toInt()
      rect.set(worldW * 0.5f - 135f, 64f, worldW * 0.5f + 135f, 92f)
      canvas.drawRoundRect(rect, 14f, 14f, paint)
      textPaint.color = 0xFFFFB3C1.toInt()
      textPaint.textAlign = Paint.Align.CENTER
      textPaint.textSize = 13f
      canvas.drawText(state.toastText, worldW * 0.5f, 83f, textPaint)
    }

    state.boss?.let { b ->
      if (!b.defeated) {
        val barW = 240f
        val bx = worldW * 0.5f - barW * 0.5f
        paint.color = 0xCC1A0A14.toInt()
        rect.set(bx, 96f, bx + barW, 114f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.color = 0xFFFF2A54.toInt()
        val fillW = barW * (b.hp.toFloat() / b.maxHp.toFloat())
        rect.set(bx + 2f, 98f, bx + fillW - 2f, 112f)
        canvas.drawRoundRect(rect, 6f, 6f, paint)
        textPaint.color = 0xFFFFFFFF.toInt()
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 10f
        canvas.drawText("${b.config.name} (${b.hp}/${b.maxHp})", worldW * 0.5f, 109f, textPaint)
      }
    }
  }

  private fun drawCharacterSprite(
    canvas: Canvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    facing: Int,
    gravityDir: Int,
    skin: CharacterSkin,
    isGhost: Boolean,
    animTime: Float,
    walkPhase: Float,
    isSliding: Boolean,
    scared: Boolean,
    blinking: Boolean,
    popScale: Float,
    squashX: Float = 1f,
    squashY: Float = 1f,
  ) {
    canvas.save()
    val pivotX = x + w * 0.5f
    val pivotY = if (gravityDir == 1) y + h else y
    canvas.translate(pivotX, pivotY)
    canvas.scale(squashX * popScale, squashY * popScale * gravityDir)

    val hw = w * 0.5f
    val hh = h
    val alpha = if (isGhost) 95 else 255
    val dir = facing.toFloat()
    val stride = if (isSliding) 0f else sin(walkPhase)
    val bob = if (isSliding) 0f else abs(stride) * 1.4f
    val bodyTop = -hh - bob
    val bodyBottom = if (isSliding) -1.5f else -4.5f - bob
    val bodyH = bodyBottom - bodyTop

    // Flowing Crimson Cape (matches heroic silhouette look while keeping cartoon style!)
    if (!isGhost && !isSliding) {
      val flutter = sin(animTime * 11f) * 2.5f
      paint.color = 0xFFE11D48.toInt()
      paint.alpha = 235
      path.reset()
      path.moveTo(-dir * (hw - 4f), bodyTop + bodyH * 0.40f)
      path.quadTo(-dir * (hw + 9f), bodyTop + bodyH * 0.50f + flutter, -dir * (hw + 14f), bodyTop + bodyH * 0.85f + flutter)
      path.lineTo(-dir * (hw + 2f), bodyTop + bodyH * 0.72f)
      path.close()
      canvas.drawPath(path, paint)
      paint.alpha = alpha
    }

    // 1. Wagging cartoon devil tail
    if (!isGhost) {
      val wag = sin(animTime * 9f) * 2.2f
      strokePaint.color = skin.bodyColorBottom
      strokePaint.strokeWidth = 2.4f
      strokePaint.strokeCap = Paint.Cap.ROUND
      path.reset()
      path.moveTo(-dir * (hw - 2f), bodyBottom - 6f)
      path.quadTo(-dir * (hw + 7f), bodyBottom - 8f + wag, -dir * (hw + 9f), bodyBottom - 14f + wag)
      canvas.drawPath(path, strokePaint)
      paint.color = skin.hornColor
      paint.alpha = alpha
      path.reset()
      path.moveTo(-dir * (hw + 12f), bodyBottom - 16f + wag)
      path.lineTo(-dir * (hw + 7f), bodyBottom - 14.5f + wag)
      path.lineTo(-dir * (hw + 9.5f), bodyBottom - 10.5f + wag)
      path.close()
      canvas.drawPath(path, paint)
    }

    // 2. Back cartoon arm + round mitten
    if (!isSliding) {
      val backHandX = -dir * (hw + 2.5f) - stride * 4.5f
      val backHandY = bodyTop + bodyH * 0.66f
      strokePaint.color = skin.bodyColorBottom
      strokePaint.alpha = alpha
      strokePaint.strokeWidth = 3f
      strokePaint.strokeCap = Paint.Cap.ROUND
      canvas.drawLine(-dir * (hw - 3f), bodyTop + bodyH * 0.55f, backHandX, backHandY, strokePaint)
      paint.color = skin.bodyColorTop
      paint.alpha = alpha
      canvas.drawCircle(backHandX, backHandY, 2.2f, paint)
    }

    // 3. Cartoon legs & little boots
    if (!isSliding) {
      val swing = stride * 5.2f
      val leftLift = (-stride).coerceAtLeast(0f) * 2.8f
      val rightLift = stride.coerceAtLeast(0f) * 2.8f
      val footAX = -4.5f - swing
      val footAY = -1.2f - leftLift
      val footBX = 4.5f + swing
      val footBY = -1.2f - rightLift

      strokePaint.color = skin.bodyColorBottom
      strokePaint.alpha = alpha
      strokePaint.strokeWidth = 3.6f
      strokePaint.strokeCap = Paint.Cap.ROUND
      canvas.drawLine(-3.8f, bodyBottom + 1f, footAX, footAY, strokePaint)
      canvas.drawLine(3.8f, bodyBottom + 1f, footBX, footBY, strokePaint)

      paint.color = if (isGhost) 0x8800E5FF.toInt() else skin.borderColor
      paint.alpha = alpha
      rect.set(footAX - 2.4f + dir * 0.8f, footAY - 1.6f, footAX + 3.2f + dir * 0.8f, footAY + 1.6f)
      canvas.drawRoundRect(rect, 1.6f, 1.6f, paint)
      rect.set(footBX - 2.4f + dir * 0.8f, footBY - 1.6f, footBX + 3.2f + dir * 0.8f, footBY + 1.6f)
      canvas.drawRoundRect(rect, 1.6f, 1.6f, paint)
      strokePaint.strokeCap = Paint.Cap.BUTT
    }

    // 4. Curved Cartoon Devil Horns
    paint.color = skin.hornColor
    paint.alpha = alpha
    path.reset()
    path.moveTo(-hw + 3.5f, bodyTop + 3f)
    path.quadTo(-hw - 0.5f, bodyTop - 5f, -hw + 1.5f, bodyTop - 8.5f)
    path.quadTo(-hw + 6.5f, bodyTop - 4f, -hw + 8.5f, bodyTop + 1.5f)
    path.close()
    canvas.drawPath(path, paint)

    path.reset()
    path.moveTo(hw - 3.5f, bodyTop + 3f)
    path.quadTo(hw + 0.5f, bodyTop - 5f, hw - 1.5f, bodyTop - 8.5f)
    path.quadTo(hw - 6.5f, bodyTop - 4f, hw - 8.5f, bodyTop + 1.5f)
    path.close()
    canvas.drawPath(path, paint)

    // 5. Rounded Chibi Cartoon Body + Outline + Glossy Brow
    if (!isGhost) {
      paint.shader = LinearGradient(0f, bodyTop, 0f, bodyBottom, skin.bodyColorTop, skin.bodyColorBottom, Shader.TileMode.CLAMP)
    } else {
      paint.color = 0x6000E5FF
    }
    rect.set(-hw, bodyTop, hw, bodyBottom)
    canvas.drawRoundRect(rect, 8.5f, 8.5f, paint)
    paint.shader = null

    strokePaint.color = if (isGhost) 0x8800E5FF.toInt() else skin.borderColor
    strokePaint.alpha = alpha
    strokePaint.strokeWidth = 1.6f
    canvas.drawRoundRect(rect, 8.5f, 8.5f, strokePaint)

    if (!isGhost) {
      paint.color = 0x2EFFFFFF
      rect.set(-hw + 3.5f, bodyTop + 2.2f, -1f, bodyTop + 5.5f)
      canvas.drawOval(rect, paint)
    }

    // 6. Big Expressive Cartoon Eyes & Mouth
    if (!isGhost) {
      val lookOff = dir * 2.2f
      val eyeCy = bodyTop + bodyH * 0.43f
      val leftCx = -4.8f + lookOff
      val rightCx = 4.8f + lookOff
      paint.color = skin.eyeColor
      if (blinking) {
        strokePaint.color = skin.eyeColor
        strokePaint.strokeWidth = 2f
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(leftCx - 2.8f, eyeCy, leftCx + 2.8f, eyeCy, strokePaint)
        canvas.drawLine(rightCx - 2.8f, eyeCy, rightCx + 2.8f, eyeCy, strokePaint)
        strokePaint.strokeCap = Paint.Cap.BUTT
      } else if (scared) {
        canvas.drawCircle(leftCx, eyeCy, 3.8f, paint)
        canvas.drawCircle(rightCx, eyeCy, 3.8f, paint)
        paint.color = 0xFF140B1C.toInt()
        canvas.drawCircle(leftCx + dir * 0.6f, eyeCy, 1.3f, paint)
        canvas.drawCircle(rightCx + dir * 0.6f, eyeCy, 1.3f, paint)
        canvas.drawCircle(lookOff * 1.1f, bodyTop + bodyH * 0.72f, 2.2f, paint)
      } else {
        canvas.drawCircle(leftCx, eyeCy, 3.3f, paint)
        canvas.drawCircle(rightCx, eyeCy, 3.3f, paint)
        paint.color = 0xFF140B1C.toInt()
        canvas.drawCircle(leftCx + dir * 0.9f, eyeCy, 1.7f, paint)
        canvas.drawCircle(rightCx + dir * 0.9f, eyeCy, 1.7f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(leftCx + dir * 0.5f - 0.6f, eyeCy - 0.8f, 0.75f, paint)
        canvas.drawCircle(rightCx + dir * 0.5f - 0.6f, eyeCy - 0.8f, 0.75f, paint)
        if (!isSliding) {
          strokePaint.color = 0xFF140B1C.toInt()
          strokePaint.strokeWidth = 1.5f
          strokePaint.strokeCap = Paint.Cap.ROUND
          path.reset()
          path.moveTo(lookOff - 2.8f, bodyTop + bodyH * 0.69f)
          path.quadTo(lookOff, bodyTop + bodyH * 0.80f, lookOff + 2.8f, bodyTop + bodyH * 0.69f)
          canvas.drawPath(path, strokePaint)
          strokePaint.strokeCap = Paint.Cap.BUTT
        }
      }
    }

    // 7. Front cartoon arm + hand
    if (!isSliding) {
      val frontHandX = dir * (hw + 2f) + stride * 4.5f
      val frontHandY = bodyTop + bodyH * 0.66f
      strokePaint.color = skin.bodyColorTop
      strokePaint.alpha = alpha
      strokePaint.strokeWidth = 3f
      strokePaint.strokeCap = Paint.Cap.ROUND
      canvas.drawLine(dir * (hw - 3f), bodyTop + bodyH * 0.56f, frontHandX, frontHandY, strokePaint)
      paint.color = skin.hornColor
      paint.alpha = alpha
      canvas.drawCircle(frontHandX, frontHandY, 2.2f, paint)
      strokePaint.strokeCap = Paint.Cap.BUTT
    }

    paint.alpha = 255
    strokePaint.alpha = 255
    canvas.restore()
  }

  private fun drawEnemy(canvas: Canvas, e: RuntimeEnemy, animTime: Float) {
    val bob = sin(animTime * 8f + e.x * 0.1f) * 2f
    paint.color =
      when (e.spawn.kind) {
        EnemyKind.PATROL -> 0xFFFF595E.toInt()
        EnemyKind.STALKER -> 0xFFC77DFF.toInt()
        EnemyKind.JUMPER -> 0xFF2EE59D.toInt()
      }
    rect.set(e.x, e.y + bob, e.x + e.w, e.y + e.h + bob)
    canvas.drawRoundRect(rect, 6f, 6f, paint)
    paint.color = 0xFFFFFFFF.toInt()
    val eyeOff = e.facing * 2f
    canvas.drawCircle(e.x + 8f + eyeOff, e.y + 11f + bob, 3f, paint)
    canvas.drawCircle(e.x + 18f + eyeOff, e.y + 11f + bob, 3f, paint)
  }

  private fun drawBoss(canvas: Canvas, b: RuntimeBoss, animTime: Float) {
    val flash = b.hurtTimer > 0f && sin(animTime * 40f) > 0f
    paint.color = if (flash) 0xFFFFFFFF.toInt() else 0xFFD9043D.toInt()
    rect.set(b.x, b.y, b.x + b.w, b.y + b.h)
    canvas.drawRoundRect(rect, 12f, 12f, paint)
    strokePaint.color = 0xFFFFD166.toInt()
    strokePaint.strokeWidth = 3f
    canvas.drawRoundRect(rect, 12f, 12f, strokePaint)

    // Crown horns
    paint.color = 0xFFFFD166.toInt()
    path.reset()
    path.moveTo(b.x + 8f, b.y + 4f)
    path.lineTo(b.x + 4f, b.y - 16f)
    path.lineTo(b.x + 22f, b.y + 2f)
    path.close()
    canvas.drawPath(path, paint)

    path.reset()
    path.moveTo(b.x + b.w - 8f, b.y + 4f)
    path.lineTo(b.x + b.w - 4f, b.y - 16f)
    path.lineTo(b.x + b.w - 22f, b.y + 2f)
    path.close()
    canvas.drawPath(path, paint)

    // Glowing angry eyes
    paint.color = 0xFFFFFFFF.toInt()
    canvas.drawRect(b.x + 14f, b.y + 22f, b.x + 26f, b.y + 32f, paint)
    canvas.drawRect(b.x + b.w - 26f, b.y + 22f, b.x + b.w - 14f, b.y + 32f, paint)

    if (b.shockwaveActive) {
      paint.color = 0xCCFF7B00.toInt()
      canvas.drawCircle(b.shockwaveLeftX, b.shockwaveY, 14f, paint)
      canvas.drawCircle(b.shockwaveRightX, b.shockwaveY, 14f, paint)
      paint.color = 0xFFFFFFFF.toInt()
      canvas.drawCircle(b.shockwaveLeftX, b.shockwaveY, 6f, paint)
      canvas.drawCircle(b.shockwaveRightX, b.shockwaveY, 6f, paint)
    }
  }

  private fun drawSpikes(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, dir: SpikeDir, extend: Float) {
    if (dir == SpikeDir.UP || dir == SpikeDir.DOWN) {
      val count = max(2, (w / 14f).toInt())
      val sw = w / count
      for (i in 0 until count) {
        val midX = x + (i + 0.5f) * sw
        val lx = x + i * sw + 1f
        val rx = x + (i + 1f) * sw - 1f
        val baseY = if (dir == SpikeDir.UP) y + h else y
        val tipY = if (dir == SpikeDir.UP) y + h - h * extend else y + h * extend

        // Left bright steel half
        paint.color = 0xFFF1F5F9.toInt()
        path.reset()
        path.moveTo(lx, baseY)
        path.lineTo(midX, tipY)
        path.lineTo(midX, baseY)
        path.close()
        canvas.drawPath(path, paint)

        // Right shaded steel half
        paint.color = 0xFF64748B.toInt()
        path.reset()
        path.moveTo(midX, baseY)
        path.lineTo(midX, tipY)
        path.lineTo(rx, baseY)
        path.close()
        canvas.drawPath(path, paint)

        // Crisp dark metal edge
        strokePaint.color = 0xFF1E293B.toInt()
        strokePaint.strokeWidth = 1.1f
        path.reset()
        path.moveTo(lx, baseY)
        path.lineTo(midX, tipY)
        path.lineTo(rx, baseY)
        path.close()
        canvas.drawPath(path, strokePaint)
      }
    } else {
      val count = max(2, (h / 14f).toInt())
      val sh = h / count
      for (i in 0 until count) {
        val midY = y + (i + 0.5f) * sh
        val ty = y + i * sh + 1f
        val by = y + (i + 1f) * sh - 1f
        val baseX = if (dir == SpikeDir.LEFT) x + w else x
        val tipX = if (dir == SpikeDir.LEFT) x + w - w * extend else x + w * extend

        paint.color = 0xFFF1F5F9.toInt()
        path.reset()
        path.moveTo(baseX, ty)
        path.lineTo(tipX, midY)
        path.lineTo(baseX, midY)
        path.close()
        canvas.drawPath(path, paint)

        paint.color = 0xFF64748B.toInt()
        path.reset()
        path.moveTo(baseX, midY)
        path.lineTo(tipX, midY)
        path.lineTo(baseX, by)
        path.close()
        canvas.drawPath(path, paint)

        strokePaint.color = 0xFF1E293B.toInt()
        strokePaint.strokeWidth = 1.1f
        path.reset()
        path.moveTo(baseX, ty)
        path.lineTo(tipX, midY)
        path.lineTo(baseX, by)
        path.close()
        canvas.drawPath(path, strokePaint)
      }
    }
  }

  private fun drawSaw(canvas: Canvas, cx: Float, cy: Float, r: Float, angle: Float) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat())
    paint.color = 0xFFE61942.toInt()
    path.reset()
    val teeth = 10
    for (t in 0 until teeth * 2) {
      val rad = if (t % 2 == 0) r else r * 0.72f
      val a = (t * Math.PI / teeth).toFloat()
      val tx = cos(a) * rad
      val ty = sin(a) * rad
      if (t == 0) path.moveTo(tx, ty) else path.lineTo(tx, ty)
    }
    path.close()
    canvas.drawPath(path, paint)
    strokePaint.color = 0xFFFFD6DE.toInt()
    strokePaint.strokeWidth = 1.5f
    canvas.drawPath(path, strokePaint)
    paint.color = 0xFF140B1C.toInt()
    canvas.drawCircle(0f, 0f, r * 0.34f, paint)
    canvas.restore()
  }

  private fun drawTeleporter(canvas: Canvas, x: Float, y: Float, r: Float, animTime: Float, color: Int) {
    val pulse = r + sin(animTime * 6f) * 3f
    paint.color = (color and 0x00FFFFFF) or 0x44000000
    canvas.drawCircle(x, y, pulse, paint)
    strokePaint.color = color
    strokePaint.strokeWidth = 2.5f
    canvas.drawCircle(x, y, r * 0.72f, strokePaint)
  }

  private fun drawFlag(canvas: Canvas, cp: Point2f, active: Boolean, animTime: Float) {
    paint.color = 0xFF8A82AB.toInt()
    canvas.drawRect(cp.x + 6f, cp.y, cp.x + 10f, cp.y + 44f, paint)
    paint.color = if (active) 0xFF00E5FF.toInt() else 0xFF554C78.toInt()
    path.reset()
    path.moveTo(cp.x + 10f, cp.y + 2f)
    path.lineTo(cp.x + 32f, cp.y + 11f)
    path.lineTo(cp.x + 10f, cp.y + 20f)
    path.close()
    canvas.drawPath(path, paint)
    if (active) {
      paint.color = 0x4400E5FF
      canvas.drawCircle(cp.x + 8f, cp.y + 12f, 18f + sin(animTime * 5f) * 3f, paint)
    }
  }

  private fun drawDoor(
    canvas: Canvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    animTime: Float,
    isFake: Boolean,
    spikeActive: Boolean,
    locked: Boolean,
  ) {
    if (isFake && spikeActive) {
      drawSpikes(canvas, x, y + 18f, w, h - 18f, SpikeDir.UP, 1f)
      return
    }
    val glowCol = if (locked) 0xFFFF2A54.toInt() else 0xFF00D4FF.toInt()
    val coreCol = if (locked) 0xFF701028.toInt() else 0xFF1D4ED8.toInt()
    val innerGlow = if (locked) 0xCCFF4D6D.toInt() else 0xDD38BDF8.toInt()

    // Outer neon portal aura
    paint.color = (glowCol and 0x00FFFFFF) or 0x38000000
    rect.set(x - 5f, y - 5f, x + w + 5f, y + h + 2f)
    canvas.drawRoundRect(rect, w * 0.5f, w * 0.5f, paint)

    // Glowing stone archway
    paint.color = 0xFF93C5FD.toInt()
    rect.set(x, y, x + w, y + h)
    canvas.drawRoundRect(rect, w * 0.48f, w * 0.48f, paint)
    strokePaint.color = glowCol
    strokePaint.strokeWidth = 2.4f
    canvas.drawRoundRect(rect, w * 0.48f, w * 0.48f, strokePaint)

    // Inner portal vortex
    paint.shader = LinearGradient(x, y + 6f, x, y + h, coreCol, innerGlow, Shader.TileMode.CLAMP)
    rect.set(x + 5f, y + 6f, x + w - 5f, y + h - 2f)
    canvas.drawRoundRect(rect, (w - 10f) * 0.46f, (w - 10f) * 0.46f, paint)
    paint.shader = null

    // White shimmer swirl or padlock emblem when locked
    val cx = x + w * 0.5f
    val cy = y + h * 0.55f
    if (locked) {
      paint.color = 0xFFE2E8F0.toInt()
      rect.set(cx - 6f, cy - 2f, cx + 6f, cy + 8f)
      canvas.drawRoundRect(rect, 2.5f, 2.5f, paint)
      strokePaint.color = 0xFFE2E8F0.toInt()
      strokePaint.strokeWidth = 2f
      canvas.drawArc(cx - 4f, cy - 8f, cx + 4f, cy, 180f, 180f, false, strokePaint)
    } else {
      val pulse = 4f + sin(animTime * 6f) * 1.4f
      paint.color = 0xAAFFFFFF.toInt()
      canvas.drawCircle(cx, cy, pulse, paint)
    }
  }
}
