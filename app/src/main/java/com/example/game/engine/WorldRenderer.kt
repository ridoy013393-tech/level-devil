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
  ) {
    val worldH = 540f
    val scale = viewH / worldH
    val visibleWorldW = viewW / scale
    val theme = state.theme

    // Full-bleed sky gradient across entire display (NO black borders!)
    paint.shader =
      LinearGradient(0f, 0f, 0f, viewH, theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, viewW, viewH, paint)
    paint.shader = null

    canvas.save()
    canvas.scale(scale, scale)

    // World-specific ambient backdrop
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

    // Solids (with ice sheen or world bevel)
    for (s in lvl.solids) {
      if (s.w <= 0f || s.h <= 0f) continue
      if (quality.enableShadows && s.y < 520f && s.x >= -10f && s.x <= lvl.width) {
        paint.color = 0x38000000
        canvas.drawRect(s.x + 5f, s.y + 6f, s.x + s.w + 5f, s.y + s.h + 6f, paint)
      }
      paint.color = if (s.isIce) 0xFF1A4B6E.toInt() else theme.platformFill
      canvas.drawRect(s.x, s.y, s.x + s.w, s.y + s.h, paint)
      paint.color = if (s.isIce) 0xFF90E0EF.toInt() else theme.accentColor
      canvas.drawRect(s.x, s.y, s.x + s.w, s.y + 4f, paint)
    }

    // Secret passable walls (subtle shimmer)
    for (sw in lvl.secretWalls) {
      paint.color = theme.platformFill
      paint.alpha = 215
      canvas.drawRect(sw.x, sw.y, sw.x + sw.w, sw.y + sw.h, paint)
      paint.alpha = 255
    }

    // Sliding blocks (100% indistinguishable from normal solids before moving!)
    for (sb in state.slidingBlocks) {
      if (quality.enableShadows && sb.y < 520f) {
        paint.color = 0x38000000
        canvas.drawRect(sb.x + 5f, sb.y + 6f, sb.x + sb.def.w + 5f, sb.y + sb.def.h + 6f, paint)
      }
      paint.color = theme.platformFill
      canvas.drawRect(sb.x, sb.y, sb.x + sb.def.w, sb.y + sb.def.h, paint)
      paint.color = theme.accentColor
      canvas.drawRect(sb.x, sb.y, sb.x + sb.def.w, sb.y + 4f, paint)
    }

    // Falling floors (100% identical to normal solids until triggered!)
    for (f in state.fallings) {
      val jit = if (f.triggered && !f.falling) ((Math.random().toFloat() - 0.5f) * 4f) else 0f
      if (quality.enableShadows && f.y < 520f && !f.falling) {
        paint.color = 0x38000000
        canvas.drawRect(f.def.x + jit + 5f, f.y + 6f, f.def.x + jit + f.def.w + 5f, f.y + f.def.h + 6f, paint)
      }
      paint.color = theme.platformFill
      canvas.drawRect(f.def.x + jit, f.y, f.def.x + f.def.w + jit, f.y + f.def.h, paint)
      paint.color = if (f.triggered) 0xFFFF2A54.toInt() else theme.accentColor
      canvas.drawRect(f.def.x + jit, f.y, f.def.x + f.def.w + jit, f.y + 4f, paint)
    }

    // Crumbling platforms
    for (c in state.crumbles) {
      if (c.gone) {
        strokePaint.color = 0x33FFFFFF
        strokePaint.strokeWidth = 1.5f
        canvas.drawRect(c.def.x, c.def.y, c.def.x + c.def.w, c.def.y + c.def.h, strokePaint)
      } else {
        val cx = c.def.x + c.shakeX
        paint.color = if (c.triggered) 0xFF5A2538.toInt() else 0xFF332954.toInt()
        rect.set(cx, c.def.y, cx + c.def.w, c.def.y + c.def.h)
        canvas.drawRoundRect(rect, 5f, 5f, paint)
        strokePaint.color = if (c.triggered) 0xFFFF6B86.toInt() else 0xFF8E84BF.toInt()
        strokePaint.strokeWidth = 1.8f
        canvas.drawRoundRect(rect, 5f, 5f, strokePaint)
      }
    }

    // Moving platforms
    for (mp in state.movingPlatforms) {
      paint.color = 0xFF163547.toInt()
      rect.set(mp.x, mp.y, mp.x + mp.def.w, mp.y + mp.def.h)
      canvas.drawRoundRect(rect, 6f, 6f, paint)
      paint.color = 0xFF00E5FF.toInt()
      canvas.drawRect(mp.x + 4f, mp.y, mp.x + mp.def.w - 4f, mp.y + 4f, paint)
    }

    // Crushers
    for (cr in state.crushers) {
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

    // Secret Gems
    for (sg in state.secretGems) {
      if (sg.collected) continue
      val bob = sin(state.animTime * 5f + sg.def.x) * 4f
      paint.color = if (sg.def.unlocksSecretLevelId != null) 0xFFFFD166.toInt() else 0xFF00F5D4.toInt()
      path.reset()
      path.moveTo(sg.def.x, sg.def.y - 11f + bob)
      path.lineTo(sg.def.x + 9f, sg.def.y + bob)
      path.lineTo(sg.def.x, sg.def.y + 11f + bob)
      path.lineTo(sg.def.x - 9f, sg.def.y + bob)
      path.close()
      canvas.drawPath(path, paint)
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

    // Top Gameplay HUD
    drawHudOverlay(canvas, visibleWorldW, state)

    canvas.restore() // end world scale

    // Native Multi-Touch Controls in raw screen pixels
    touchController.draw(canvas, state.curseTimer > 0f, p.dashCooldown <= 0f)
  }

  private fun drawWorldBackdrop(canvas: Canvas, w: Float, h: Float, state: EngineWorldState, quality: GraphicsQuality) {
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
    paint.color = 0xAA0A0716.toInt()
    rect.set(worldW * 0.5f - 205f, 10f, worldW * 0.5f + 205f, 54f)
    canvas.drawRoundRect(rect, 14f, 14f, paint)
    strokePaint.color = 0x33FFFFFF
    strokePaint.strokeWidth = 1.5f
    canvas.drawRoundRect(rect, 14f, 14f, strokePaint)

    textPaint.textAlign = Paint.Align.CENTER
    textPaint.color = 0xFFFFB703.toInt()
    textPaint.textSize = 14f
    val modeLabel =
      when (state.mode) {
        GameMode.CLASSIC -> "LVL ${state.level.id}"
        GameMode.BOSS_RUSH -> "BOSS RUSH (${state.level.world}/12)"
        else -> state.mode.title
      }
    canvas.drawText("$modeLabel  •  ${state.level.name}", worldW * 0.5f, 28f, textPaint)

    val isTimeAttack = state.mode == GameMode.TIME_ATTACK
    val displayTime =
      if (isTimeAttack) max(0f, state.level.parTimeSec - state.elapsed) else state.elapsed
    val timeUrgent = isTimeAttack && displayTime < 6f
    textPaint.color = if (timeUrgent && sin(state.animTime * 16f) > 0f) 0xFFFF2A54.toInt() else 0xFFD9D4F0.toInt()
    textPaint.textSize = 12f
    val timeStr = String.format("%.1fs", displayTime)
    val timePrefix = if (isTimeAttack) "⏳" else "⏱"
    canvas.drawText("💀 ${state.deaths}    $timePrefix $timeStr    💎 ${state.collectedGemsCount}", worldW * 0.5f, 45f, textPaint)

    if (state.curseTimer > 0f) {
      val pulseAlpha = (160 + (sin(state.animTime * 12f) * 65f).toInt()).coerceIn(90, 235)
      paint.color = Color.argb(pulseAlpha, 114, 9, 183)
      rect.set(worldW * 0.5f - 132f, 60f, worldW * 0.5f + 132f, 84f)
      canvas.drawRoundRect(rect, 12f, 12f, paint)
      textPaint.color = 0xFFFFFFFF.toInt()
      textPaint.textSize = 12f
      canvas.drawText(String.format("⇄ CURSED CONTROLS (%.1fs)", state.curseTimer), worldW * 0.5f, 76f, textPaint)
    } else if (state.toastTimer > 0f && state.toastText.isNotEmpty()) {
      paint.color = 0xDD1A0E2E.toInt()
      rect.set(worldW * 0.5f - 135f, 62f, worldW * 0.5f + 135f, 90f)
      canvas.drawRoundRect(rect, 14f, 14f, paint)
      textPaint.color = 0xFFFFB3C1.toInt()
      textPaint.textSize = 13f
      canvas.drawText(state.toastText, worldW * 0.5f, 81f, textPaint)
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
    paint.color = 0xFFFF2A54.toInt()
    strokePaint.color = 0xFFFFD6DE.toInt()
    strokePaint.strokeWidth = 1.2f

    if (dir == SpikeDir.UP || dir == SpikeDir.DOWN) {
      val count = max(2, (w / 14f).toInt())
      val sw = w / count
      for (i in 0 until count) {
        path.reset()
        if (dir == SpikeDir.UP) {
          val tipY = y + h - h * extend
          path.moveTo(x + i * sw + 1f, y + h)
          path.lineTo(x + (i + 0.5f) * sw, tipY)
          path.lineTo(x + (i + 1f) * sw - 1f, y + h)
        } else {
          val tipY = y + h * extend
          path.moveTo(x + i * sw + 1f, y)
          path.lineTo(x + (i + 0.5f) * sw, tipY)
          path.lineTo(x + (i + 1f) * sw - 1f, y)
        }
        path.close()
        canvas.drawPath(path, paint)
        canvas.drawPath(path, strokePaint)
      }
    } else {
      val count = max(2, (h / 14f).toInt())
      val sh = h / count
      for (i in 0 until count) {
        path.reset()
        if (dir == SpikeDir.LEFT) {
          val tipX = x + w - w * extend
          path.moveTo(x + w, y + i * sh + 1f)
          path.lineTo(tipX, y + (i + 0.5f) * sh)
          path.lineTo(x + w, y + (i + 1f) * sh - 1f)
        } else {
          val tipX = x + w * extend
          path.moveTo(x, y + i * sh + 1f)
          path.lineTo(tipX, y + (i + 0.5f) * sh)
          path.lineTo(x, y + (i + 1f) * sh - 1f)
        }
        path.close()
        canvas.drawPath(path, paint)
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
    paint.color = 0xFF221A3B.toInt()
    rect.set(x, y, x + w, y + h)
    canvas.drawRoundRect(rect, 8f, 8f, paint)
    strokePaint.color = if (locked) 0xFFFF2A54.toInt() else 0xFF2EE59D.toInt()
    strokePaint.strokeWidth = 2.5f
    canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

    paint.color = if (locked) 0x66FF2A54 else 0xCC2EE59D.toInt()
    rect.set(x + 5f, y + 6f, x + w - 5f, y + h - 4f)
    canvas.drawRoundRect(rect, 5f, 5f, paint)
  }
}
