package com.example.game.engine

import android.graphics.*
import android.view.MotionEvent
import com.example.game.model.ControlLayoutConfig
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class ControlButtonId {
  LEFT,
  RIGHT,
  JUMP,
  DASH,
  SLIDE,
  PAUSE,
  RESTART,
}

data class ControlButtonBox(
  val id: ControlButtonId,
  val label: String,
  val rect: RectF = RectF(),
  var pressed: Boolean = false,
  var pressAnim: Float = 0f,
  val pointers: MutableSet<Int> = mutableSetOf(),
  val isCircle: Boolean = true,
  var visible: Boolean = true,
)

data class InputSnapshot(
  val left: Boolean,
  val right: Boolean,
  val jumpHeld: Boolean,
  val jumpPressedEdge: Boolean,
  val dashPressedEdge: Boolean,
  val slideHeld: Boolean,
  val moveAxis: Float = (if (right) 1f else 0f) - (if (left) 1f else 0f),
  val leftPressedEdge: Boolean = false,
  val rightPressedEdge: Boolean = false,
)

class TouchController {
  @Volatile var config: ControlLayoutConfig = ControlLayoutConfig()

  private var viewW = 1280f
  private var viewH = 720f

  private val buttons =
    linkedMapOf(
      ControlButtonId.LEFT to ControlButtonBox(ControlButtonId.LEFT, "LEFT", isCircle = true),
      ControlButtonId.RIGHT to ControlButtonBox(ControlButtonId.RIGHT, "RIGHT", isCircle = true),
      ControlButtonId.JUMP to ControlButtonBox(ControlButtonId.JUMP, "JUMP", isCircle = true),
      ControlButtonId.DASH to ControlButtonBox(ControlButtonId.DASH, "DASH", isCircle = true),
      ControlButtonId.SLIDE to ControlButtonBox(ControlButtonId.SLIDE, "SLIDE", isCircle = true),
      ControlButtonId.PAUSE to ControlButtonBox(ControlButtonId.PAUSE, "PAUSE", isCircle = false),
      ControlButtonId.RESTART to ControlButtonBox(ControlButtonId.RESTART, "RESTART", isCircle = false),
    )

  // Virtual Joystick state
  private val joyCenter = PointF(160f, 560f)
  private var joyRadius = 86f
  private var joyPointerId: Int? = null
  private var joyKnobX = 0f
  private var joyKnobY = 0f
  @Volatile private var joyAxisX = 0f
  private var joyDirState = 0

  private var prevLeft = false
  private var prevRight = false
  private var prevJump = false
  private var prevDash = false
  private var leftEdgeQueued = false
  private var rightEdgeQueued = false
  private var jumpEdgeQueued = false
  private var dashEdgeQueued = false

  var onPauseTap: (() -> Unit)? = null
  var onRestartTap: (() -> Unit)? = null
  var onPressHaptic: (() -> Unit)? = null

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textAlign = Paint.Align.CENTER
      isFakeBoldText = true
    }
  private val iconPath = Path()

  fun updateBounds(w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    viewW = w
    viewH = h
    recomputeRects()
  }

  fun applyConfig(newConfig: ControlLayoutConfig) {
    config = newConfig.clamped()
    recomputeRects()
  }

  fun viewScaleX(): Float = viewW / 960f
  fun viewScaleY(): Float = viewH / 540f

  private fun recomputeRects() {
    val cfg = config
    val unit = (viewH / 7.2f).coerceIn(58f, 118f) * cfg.buttonScale
    val pad = (viewH * 0.05f).coerceAtLeast(22f)
    val sx = viewW / 960f
    val sy = viewH / 540f
    val sp = cfg.buttonSpacing

    val dpadCxBase =
      if (!cfg.leftHanded) {
        pad + unit * 1.15f + cfg.leftPadOffsetX * sx
      } else {
        viewW - pad - unit * 1.15f - cfg.leftPadOffsetX * sx
      }
    val dpadCyBase = viewH - pad - unit * 0.72f + cfg.leftPadOffsetY * sy

    // Joystick base
    joyRadius = (unit * 0.88f).coerceIn(56f, 136f)
    joyCenter.set(
      dpadCxBase.coerceIn(joyRadius + 10f, viewW - joyRadius - 10f),
      dpadCyBase.coerceIn(joyRadius + 10f, viewH - joyRadius - 10f),
    )

    // Left & Right Circular Buttons
    val moveSize = unit * 0.96f
    val moveHalfGap = moveSize * 0.62f * sp
    setCircleRect(
      id = ControlButtonId.LEFT,
      cx = dpadCxBase - moveHalfGap + cfg.leftBtnDx * sx,
      cy = dpadCyBase + cfg.leftBtnDy * sy,
      diameter = moveSize,
      visible = !cfg.virtualJoystick,
    )
    setCircleRect(
      id = ControlButtonId.RIGHT,
      cx = dpadCxBase + moveHalfGap + cfg.rightBtnDx * sx,
      cy = dpadCyBase + cfg.rightBtnDy * sy,
      diameter = moveSize,
      visible = !cfg.virtualJoystick,
    )

    // Right Control Area (JUMP, DASH, SLIDE) — mirrors cleanly if leftHanded
    val jumpSize = unit * 1.16f
    val actSize = unit * 0.82f
    val dirSign = if (!cfg.leftHanded) -1f else 1f
    val jumpBaseCx =
      if (!cfg.leftHanded) {
        viewW - pad - jumpSize * 0.56f + cfg.rightPadOffsetX * sx
      } else {
        pad + jumpSize * 0.56f - cfg.rightPadOffsetX * sx
      }
    val jumpBaseCy = viewH - pad - jumpSize * 0.56f + cfg.rightPadOffsetY * sy

    setCircleRect(
      id = ControlButtonId.JUMP,
      cx = jumpBaseCx + cfg.jumpBtnDx * sx,
      cy = jumpBaseCy + cfg.jumpBtnDy * sy,
      diameter = jumpSize,
      visible = true,
    )
    // DASH sits directly above JUMP (matching reference screenshot)
    val dashOffsetDist = (jumpSize * 0.5f + actSize * 0.5f + unit * 0.16f) * sp
    setCircleRect(
      id = ControlButtonId.DASH,
      cx = jumpBaseCx + cfg.dashBtnDx * sx,
      cy = jumpBaseCy - dashOffsetDist + cfg.dashBtnDy * sy,
      diameter = actSize,
      visible = cfg.dashEnabled,
    )
    // SLIDE sits to the inner left/right of JUMP (matching reference screenshot)
    val slideOffsetX = (jumpSize * 0.5f + actSize * 0.5f + unit * 0.18f) * sp * dirSign
    setCircleRect(
      id = ControlButtonId.SLIDE,
      cx = jumpBaseCx + slideOffsetX + cfg.slideBtnDx * sx,
      cy = jumpBaseCy + unit * 0.08f + cfg.slideBtnDy * sy,
      diameter = actSize,
      visible = cfg.slideEnabled,
    )

    // Top-left & Top-right / Quick HUD buttons matching reference corners
    val hudSize = (viewH * 0.09f).coerceIn(48f, 68f)
    buttons[ControlButtonId.PAUSE]?.rect?.set(pad * 0.7f, pad * 0.55f, pad * 0.7f + hudSize, pad * 0.55f + hudSize)
    buttons[ControlButtonId.RESTART]?.rect?.set(
      viewW - pad * 0.7f - hudSize,
      pad * 0.55f,
      viewW - pad * 0.7f,
      pad * 0.55f + hudSize,
    )
  }

  private fun setCircleRect(id: ControlButtonId, cx: Float, cy: Float, diameter: Float, visible: Boolean) {
    val box = buttons[id] ?: return
    box.visible = visible
    val r = diameter * 0.5f
    val clampedCx = cx.coerceIn(r + 6f, max(r + 6f, viewW - r - 6f))
    val clampedCy = cy.coerceIn(r + 6f, max(r + 6f, viewH - r - 6f))
    box.rect.set(clampedCx - r, clampedCy - r, clampedCx + r, clampedCy + r)
  }

  fun findPlayableButtonAt(x: Float, y: Float, slop: Float = 16f): ControlButtonId? {
    var best: ControlButtonId? = null
    var bestDist = Float.MAX_VALUE
    val checkIds = listOf(ControlButtonId.LEFT, ControlButtonId.RIGHT, ControlButtonId.JUMP, ControlButtonId.DASH, ControlButtonId.SLIDE)
    for (id in checkIds) {
      val box = buttons[id] ?: continue
      if (!box.visible) continue
      if (hitTest(box, x, y, slop)) {
        val d = hypot(x - box.rect.centerX(), y - box.rect.centerY())
        if (d < bestDist) {
          bestDist = d
          best = id
        }
      }
    }
    return best
  }

  fun getButtonRect(id: ControlButtonId): RectF? = buttons[id]?.rect

  fun onTouchEvent(event: MotionEvent): Boolean {
    val action = event.actionMasked
    val actionIdx = event.actionIndex

    when (action) {
      MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
        val pid = event.getPointerId(actionIdx)
        val x = event.getX(actionIdx)
        val y = event.getY(actionIdx)
        if (config.virtualJoystick && joyPointerId == null && hypot(x - joyCenter.x, y - joyCenter.y) <= joyRadius * 1.28f) {
          joyPointerId = pid
          updateJoystickVector(x, y)
          onPressHaptic?.invoke()
        } else {
          assignPointer(pid, x, y, triggerHudTap = true)
        }
      }
      MotionEvent.ACTION_MOVE -> {
        for (i in 0 until event.pointerCount) {
          val pid = event.getPointerId(i)
          val x = event.getX(i)
          val y = event.getY(i)
          if (pid == joyPointerId) {
            updateJoystickVector(x, y)
            continue
          }
          val bestMoveBox = findClosestHit(x, y, slop = 18f, includeHud = false)
          for (box in buttons.values) {
            if (!box.visible || box.id == ControlButtonId.PAUSE || box.id == ControlButtonId.RESTART) continue
            if (bestMoveBox?.id == box.id) {
              box.pointers.add(pid)
            } else {
              box.pointers.remove(pid)
            }
          }
        }
        refreshPressedStates()
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
        val pid = event.getPointerId(actionIdx)
        if (pid == joyPointerId) {
          joyPointerId = null
          joyKnobX = 0f
          joyKnobY = 0f
          joyAxisX = 0f
          joyDirState = 0
        }
        for (box in buttons.values) {
          box.pointers.remove(pid)
        }
        refreshPressedStates()
      }
      MotionEvent.ACTION_CANCEL -> {
        clearAll()
      }
    }
    return true
  }

  @Synchronized
  private fun updateJoystickVector(x: Float, y: Float) {
    val dx = x - joyCenter.x
    val dy = y - joyCenter.y
    val dist = hypot(dx, dy)
    val maxDist = joyRadius * 0.72f
    if (dist > maxDist && dist > 0f) {
      joyKnobX = dx / dist * maxDist
      joyKnobY = dy / dist * maxDist
    } else {
      joyKnobX = dx
      joyKnobY = dy
    }
    val normX = (joyKnobX / maxDist).coerceIn(-1f, 1f)
    joyAxisX = if (abs(normX) < 0.14f) 0f else normX
    val newDir =
      when {
        joyAxisX < -0.14f -> -1
        joyAxisX > 0.14f -> 1
        else -> 0
      }
    if (newDir != joyDirState) {
      if (newDir == -1) leftEdgeQueued = true
      if (newDir == 1) rightEdgeQueued = true
      joyDirState = newDir
    }
  }

  private fun assignPointer(pid: Int, x: Float, y: Float, triggerHudTap: Boolean) {
    val best = findClosestHit(x, y, slop = 14f, includeHud = true)
    if (best != null) {
      best.pointers.add(pid)
      onPressHaptic?.invoke()
      if (triggerHudTap) {
        if (best.id == ControlButtonId.PAUSE) onPauseTap?.invoke()
        if (best.id == ControlButtonId.RESTART) onRestartTap?.invoke()
      }
    }
    refreshPressedStates()
  }

  private fun findClosestHit(x: Float, y: Float, slop: Float, includeHud: Boolean): ControlButtonBox? {
    var best: ControlButtonBox? = null
    var bestDist = Float.MAX_VALUE
    for (box in buttons.values) {
      if (!box.visible) continue
      if (!includeHud && (box.id == ControlButtonId.PAUSE || box.id == ControlButtonId.RESTART)) continue
      if (hitTest(box, x, y, slop)) {
        val d = hypot(x - box.rect.centerX(), y - box.rect.centerY())
        if (d < bestDist) {
          bestDist = d
          best = box
        }
      }
    }
    return best
  }

  private fun hitTest(box: ControlButtonBox, x: Float, y: Float, slop: Float): Boolean {
    val r = box.rect
    if (box.isCircle) {
      val cx = r.centerX()
      val cy = r.centerY()
      val rad = (r.width() * 0.5f) + slop
      return hypot(x - cx, y - cy) <= rad
    }
    return x >= r.left - slop && x <= r.right + slop && y >= r.top - slop && y <= r.bottom + slop
  }

  @Synchronized
  private fun refreshPressedStates() {
    for (box in buttons.values) {
      box.pressed = box.visible && box.pointers.isNotEmpty()
    }
    val l = buttons[ControlButtonId.LEFT]?.pressed == true
    val r = buttons[ControlButtonId.RIGHT]?.pressed == true
    val j = buttons[ControlButtonId.JUMP]?.pressed == true
    val d = buttons[ControlButtonId.DASH]?.pressed == true
    if (l && !prevLeft) leftEdgeQueued = true
    if (r && !prevRight) rightEdgeQueued = true
    if (j && !prevJump) jumpEdgeQueued = true
    if (d && !prevDash) dashEdgeQueued = true
    prevLeft = l
    prevRight = r
    prevJump = j
    prevDash = d
  }

  @Synchronized
  fun clearAll() {
    joyPointerId = null
    joyKnobX = 0f
    joyKnobY = 0f
    joyAxisX = 0f
    joyDirState = 0
    for (box in buttons.values) {
      box.pointers.clear()
      box.pressed = false
      box.pressAnim = 0f
    }
    prevLeft = false
    prevRight = false
    prevJump = false
    prevDash = false
    leftEdgeQueued = false
    rightEdgeQueued = false
    jumpEdgeQueued = false
    dashEdgeQueued = false
  }

  @Synchronized
  fun consumeSnapshot(): InputSnapshot {
    val leftBtn = buttons[ControlButtonId.LEFT]?.pressed == true
    val rightBtn = buttons[ControlButtonId.RIGHT]?.pressed == true
    val axis =
      if (config.virtualJoystick) joyAxisX
      else (if (rightBtn) 1f else 0f) - (if (leftBtn) 1f else 0f)
    val snap =
      InputSnapshot(
        left = if (config.virtualJoystick) joyAxisX < -0.14f else leftBtn,
        right = if (config.virtualJoystick) joyAxisX > 0.14f else rightBtn,
        jumpHeld = buttons[ControlButtonId.JUMP]?.pressed == true,
        jumpPressedEdge = jumpEdgeQueued,
        dashPressedEdge = dashEdgeQueued && config.dashEnabled,
        slideHeld = buttons[ControlButtonId.SLIDE]?.pressed == true && config.slideEnabled,
        moveAxis = axis,
        leftPressedEdge = leftEdgeQueued,
        rightPressedEdge = rightEdgeQueued,
      )
    leftEdgeQueued = false
    rightEdgeQueued = false
    jumpEdgeQueued = false
    dashEdgeQueued = false
    return snap
  }

  fun currentPressedLabels(): List<String> {
    val active = mutableListOf<String>()
    if (config.virtualJoystick) {
      if (joyAxisX < -0.14f) active.add("JOY ◀")
      else if (joyAxisX > 0.14f) active.add("JOY ▶")
    } else {
      if (buttons[ControlButtonId.LEFT]?.pressed == true) active.add("LEFT")
      if (buttons[ControlButtonId.RIGHT]?.pressed == true) active.add("RIGHT")
    }
    if (buttons[ControlButtonId.JUMP]?.pressed == true) active.add("JUMP")
    if (buttons[ControlButtonId.DASH]?.pressed == true) active.add("DASH")
    if (buttons[ControlButtonId.SLIDE]?.pressed == true) active.add("SLIDE")
    return active
  }

  fun draw(canvas: Canvas, cursedActive: Boolean, dashReady: Boolean, showHudButtons: Boolean = true) {
    val alphaInt = (config.buttonAlpha.coerceIn(0.20f, 1.0f) * 255).toInt()

    // Subtle outer halo around LEFT/RIGHT pad matching reference design
    if (!config.virtualJoystick) {
      val lBox = buttons[ControlButtonId.LEFT]
      val rBox = buttons[ControlButtonId.RIGHT]
      if (lBox != null && rBox != null && lBox.visible && rBox.visible) {
        val midX = (lBox.rect.centerX() + rBox.rect.centerX()) * 0.5f
        val midY = (lBox.rect.centerY() + rBox.rect.centerY()) * 0.5f
        val outerR = hypot(rBox.rect.centerX() - lBox.rect.centerX(), rBox.rect.centerY() - lBox.rect.centerY()) * 0.5f + lBox.rect.width() * 0.68f
        strokePaint.color = 0x558AC7FF
        strokePaint.strokeWidth = 2f
        strokePaint.alpha = (alphaInt * 0.32f).toInt()
        canvas.drawCircle(midX, midY, outerR, strokePaint)
      }
    } else {
      drawVirtualJoystick(canvas, alphaInt, cursedActive)
    }

    for (box in buttons.values) {
      if (!box.visible) continue
      if (!showHudButtons && (box.id == ControlButtonId.PAUSE || box.id == ControlButtonId.RESTART)) continue
      val r = box.rect
      if (r.width() <= 0f) continue

      val targetAnim = if (box.pressed) 1f else 0f
      box.pressAnim += (targetAnim - box.pressAnim) * 0.35f
      val scale = 1f - box.pressAnim * 0.09f
      val cx = r.centerX()
      val cy = r.centerY()
      val rad = r.width() * 0.5f

      canvas.save()
      canvas.scale(scale, scale, cx, cy)

      if (box.isCircle) {
        val isJump = box.id == ControlButtonId.JUMP
        val isDash = box.id == ControlButtonId.DASH
        val neonColor =
          when {
            isJump -> 0xFFB54CFF.toInt() // Purple neon JUMP
            cursedActive && (box.id == ControlButtonId.LEFT || box.id == ControlButtonId.RIGHT) -> 0xFFE040FB.toInt()
            isDash && !dashReady -> 0xFF475569.toInt()
            else -> 0xFF00B4FF.toInt() // Blue neon outline
          }
        val innerFill =
          when {
            isJump && box.pressed -> 0xFF5A1699.toInt()
            isJump -> 0xFF280B4D.toInt()
            box.pressed -> 0xFF143A6B.toInt()
            else -> 0xFF0A1024.toInt()
          }

        // Layered outer neon bloom
        glowPaint.color = neonColor
        glowPaint.strokeWidth = 10f
        glowPaint.alpha = ((alphaInt * (0.20f + box.pressAnim * 0.35f)).toInt()).coerceIn(0, 220)
        canvas.drawCircle(cx, cy, rad + 2.5f, glowPaint)

        glowPaint.strokeWidth = 5f
        glowPaint.alpha = ((alphaInt * (0.45f + box.pressAnim * 0.4f)).toInt()).coerceIn(0, 240)
        canvas.drawCircle(cx, cy, rad + 0.5f, glowPaint)

        // Dark translucent body fill
        fillPaint.color = innerFill
        fillPaint.alpha = if (box.pressed) min(245, alphaInt + 45) else (alphaInt * 0.84f).toInt()
        canvas.drawCircle(cx, cy, rad, fillPaint)

        // Bright crisp neon edge stroke
        strokePaint.color = if (box.pressed) 0xFFFFFFFF.toInt() else neonColor
        strokePaint.strokeWidth = 2.8f
        strokePaint.alpha = min(255, alphaInt + 45)
        canvas.drawCircle(cx, cy, rad, strokePaint)

        drawButtonVectorAndLabel(canvas, box, cx, cy, rad, alphaInt, isDash && !dashReady)
      } else {
        // Rounded-square top HUD button (PAUSE / RESTART)
        fillPaint.color = if (box.pressed) 0xFF242B4D.toInt() else 0xFF101326.toInt()
        fillPaint.alpha = min(240, alphaInt + 20)
        canvas.drawRoundRect(r, r.width() * 0.24f, r.width() * 0.24f, fillPaint)

        strokePaint.color = 0xFF94A3E8.toInt()
        strokePaint.strokeWidth = 2.4f
        strokePaint.alpha = alphaInt
        canvas.drawRoundRect(r, r.width() * 0.24f, r.width() * 0.24f, strokePaint)

        drawHudIcon(canvas, box.id, cx, cy, r.width() * 0.32f, min(255, alphaInt + 40))
      }

      canvas.restore()
    }
  }

  private fun drawVirtualJoystick(canvas: Canvas, alphaInt: Int, cursedActive: Boolean) {
    val neon = if (cursedActive) 0xFFE040FB.toInt() else 0xFF00B4FF.toInt()
    fillPaint.color = 0xFF0A1024.toInt()
    fillPaint.alpha = (alphaInt * 0.65f).toInt()
    canvas.drawCircle(joyCenter.x, joyCenter.y, joyRadius, fillPaint)

    glowPaint.color = neon
    glowPaint.strokeWidth = 6f
    glowPaint.alpha = (alphaInt * 0.35f).toInt()
    canvas.drawCircle(joyCenter.x, joyCenter.y, joyRadius, glowPaint)

    strokePaint.color = neon
    strokePaint.strokeWidth = 2.6f
    strokePaint.alpha = alphaInt
    canvas.drawCircle(joyCenter.x, joyCenter.y, joyRadius, strokePaint)

    // Left / Right guide triangles on joystick ring
    iconPaint.color = 0xFFFFFFFF.toInt()
    iconPaint.alpha = (alphaInt * 0.45f).toInt()
    drawTriangle(canvas, joyCenter.x - joyRadius * 0.65f, joyCenter.y, joyRadius * 0.14f, dir = -1)
    drawTriangle(canvas, joyCenter.x + joyRadius * 0.65f, joyCenter.y, joyRadius * 0.14f, dir = 1)

    // Movable thumbstick puck
    val kx = joyCenter.x + joyKnobX
    val ky = joyCenter.y + joyKnobY
    val knobR = joyRadius * 0.38f
    fillPaint.color = if (joyPointerId != null) 0xFF1964A8.toInt() else 0xFF11264D.toInt()
    fillPaint.alpha = min(250, alphaInt + 35)
    canvas.drawCircle(kx, ky, knobR, fillPaint)

    strokePaint.color = if (joyPointerId != null) 0xFFFFFFFF.toInt() else neon
    strokePaint.strokeWidth = 2.5f
    strokePaint.alpha = min(255, alphaInt + 45)
    canvas.drawCircle(kx, ky, knobR, strokePaint)
  }

  private fun drawButtonVectorAndLabel(
    canvas: Canvas,
    box: ControlButtonBox,
    cx: Float,
    cy: Float,
    rad: Float,
    alphaInt: Int,
    dimmed: Boolean,
  ) {
    val contentAlpha = if (dimmed) (alphaInt * 0.55f).toInt() else min(255, alphaInt + 50)
    iconPaint.color = 0xFFFFFFFF.toInt()
    iconPaint.alpha = contentAlpha
    iconPaint.style = Paint.Style.FILL

    val iconCy = cy - rad * 0.14f
    val iconSize = rad * 0.34f
    when (box.id) {
      ControlButtonId.LEFT -> drawTriangle(canvas, cx - rad * 0.04f, iconCy, iconSize, dir = -1)
      ControlButtonId.RIGHT -> drawTriangle(canvas, cx + rad * 0.04f, iconCy, iconSize, dir = 1)
      ControlButtonId.JUMP -> drawUpTriangle(canvas, cx, iconCy, iconSize * 1.08f)
      ControlButtonId.DASH -> drawDashRunnerIcon(canvas, cx, iconCy, iconSize, contentAlpha)
      ControlButtonId.SLIDE -> drawSlideRunnerIcon(canvas, cx, iconCy, iconSize, contentAlpha)
      else -> Unit
    }

    textPaint.color = 0xFFFFFFFF.toInt()
    textPaint.alpha = contentAlpha
    textPaint.textSize = (rad * 0.31f).coerceIn(11f, 22f)
    canvas.drawText(box.label, cx, cy + rad * 0.58f, textPaint)
  }

  private fun drawTriangle(canvas: Canvas, cx: Float, cy: Float, s: Float, dir: Int) {
    iconPath.reset()
    iconPath.moveTo(cx + dir * s, cy)
    iconPath.lineTo(cx - dir * s * 0.8f, cy - s * 0.9f)
    iconPath.lineTo(cx - dir * s * 0.8f, cy + s * 0.9f)
    iconPath.close()
    canvas.drawPath(iconPath, iconPaint)
  }

  private fun drawUpTriangle(canvas: Canvas, cx: Float, cy: Float, s: Float) {
    iconPath.reset()
    iconPath.moveTo(cx, cy - s * 0.95f)
    iconPath.lineTo(cx + s * 0.98f, cy + s * 0.72f)
    iconPath.lineTo(cx - s * 0.98f, cy + s * 0.72f)
    iconPath.close()
    canvas.drawPath(iconPath, iconPaint)
  }

  private fun drawDashRunnerIcon(canvas: Canvas, cx: Float, cy: Float, s: Float, alpha: Int) {
    iconPaint.alpha = alpha
    canvas.drawCircle(cx + s * 0.25f, cy - s * 0.55f, s * 0.25f, iconPaint)
    strokePaint.color = 0xFFFFFFFF.toInt()
    strokePaint.alpha = alpha
    strokePaint.strokeWidth = max(2.5f, s * 0.22f)
    strokePaint.strokeCap = Paint.Cap.ROUND
    // Speed lines + tilted sprint pose
    canvas.drawLine(cx - s * 1.05f, cy - s * 0.25f, cx - s * 0.4f, cy - s * 0.25f, strokePaint)
    canvas.drawLine(cx - s * 0.95f, cy + s * 0.12f, cx - s * 0.3f, cy + s * 0.12f, strokePaint)
    canvas.drawLine(cx + s * 0.18f, cy - s * 0.25f, cx - s * 0.12f, cy + s * 0.35f, strokePaint)
    canvas.drawLine(cx - s * 0.12f, cy + s * 0.35f, cx + s * 0.55f, cy + s * 0.65f, strokePaint)
    canvas.drawLine(cx + s * 0.05f, cy + s * 0.02f, cx + s * 0.65f, cy - s * 0.1f, strokePaint)
    strokePaint.strokeCap = Paint.Cap.BUTT
  }

  private fun drawSlideRunnerIcon(canvas: Canvas, cx: Float, cy: Float, s: Float, alpha: Int) {
    iconPaint.alpha = alpha
    canvas.drawCircle(cx - s * 0.28f, cy - s * 0.45f, s * 0.24f, iconPaint)
    strokePaint.color = 0xFFFFFFFF.toInt()
    strokePaint.alpha = alpha
    strokePaint.strokeWidth = max(2.5f, s * 0.22f)
    strokePaint.strokeCap = Paint.Cap.ROUND
    // Low baseball-slide pose
    canvas.drawLine(cx - s * 0.22f, cy - s * 0.18f, cx - s * 0.05f, cy + s * 0.32f, strokePaint)
    canvas.drawLine(cx - s * 0.05f, cy + s * 0.32f, cx + s * 0.78f, cy + s * 0.48f, strokePaint)
    canvas.drawLine(cx - s * 0.15f, cy + s * 0.05f, cx - s * 0.65f, cy + s * 0.42f, strokePaint)
    strokePaint.strokeCap = Paint.Cap.BUTT
  }

  private fun drawHudIcon(canvas: Canvas, id: ControlButtonId, cx: Float, cy: Float, s: Float, alpha: Int) {
    iconPaint.color = 0xFFFFFFFF.toInt()
    iconPaint.alpha = alpha
    if (id == ControlButtonId.PAUSE) {
      val barW = s * 0.36f
      canvas.drawRoundRect(cx - s * 0.68f, cy - s * 0.85f, cx - s * 0.68f + barW, cy + s * 0.85f, 3f, 3f, iconPaint)
      canvas.drawRoundRect(cx + s * 0.68f - barW, cy - s * 0.85f, cx + s * 0.68f, cy + s * 0.85f, 3f, 3f, iconPaint)
    } else {
      strokePaint.color = 0xFFFFFFFF.toInt()
      strokePaint.alpha = alpha
      strokePaint.strokeWidth = max(2.6f, s * 0.24f)
      strokePaint.strokeCap = Paint.Cap.ROUND
      canvas.drawArc(cx - s * 0.8f, cy - s * 0.8f, cx + s * 0.8f, cy + s * 0.8f, -55f, 285f, false, strokePaint)
      strokePaint.strokeCap = Paint.Cap.BUTT
    }
  }
}
