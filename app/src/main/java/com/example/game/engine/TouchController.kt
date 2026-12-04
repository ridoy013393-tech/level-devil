package com.example.game.engine

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.example.game.model.ControlLayoutConfig
import kotlin.math.hypot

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
  val pointers: MutableSet<Int> = mutableSetOf(),
  val isCircle: Boolean = false,
)

data class InputSnapshot(
  val left: Boolean,
  val right: Boolean,
  val jumpHeld: Boolean,
  val jumpPressedEdge: Boolean,
  val dashPressedEdge: Boolean,
  val slideHeld: Boolean,
)

class TouchController {
  @Volatile var config: ControlLayoutConfig = ControlLayoutConfig()

  private var viewW = 1280f
  private var viewH = 720f

  private val buttons =
    mapOf(
      ControlButtonId.LEFT to ControlButtonBox(ControlButtonId.LEFT, "◀"),
      ControlButtonId.RIGHT to ControlButtonBox(ControlButtonId.RIGHT, "▶"),
      ControlButtonId.JUMP to ControlButtonBox(ControlButtonId.JUMP, "JUMP", isCircle = true),
      ControlButtonId.DASH to ControlButtonBox(ControlButtonId.DASH, "DASH", isCircle = true),
      ControlButtonId.SLIDE to ControlButtonBox(ControlButtonId.SLIDE, "SLIDE", isCircle = true),
      ControlButtonId.PAUSE to ControlButtonBox(ControlButtonId.PAUSE, "⏸"),
      ControlButtonId.RESTART to ControlButtonBox(ControlButtonId.RESTART, "↻"),
    )

  private var prevJump = false
  private var prevDash = false
  private var jumpEdgeQueued = false
  private var dashEdgeQueued = false

  var onPauseTap: (() -> Unit)? = null
  var onRestartTap: (() -> Unit)? = null

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textAlign = Paint.Align.CENTER
      isFakeBoldText = true
    }

  fun updateBounds(w: Float, h: Float) {
    viewW = w
    viewH = h
    recomputeRects()
  }

  fun applyConfig(newConfig: ControlLayoutConfig) {
    config = newConfig
    recomputeRects()
  }

  private fun recomputeRects() {
    val unit = (viewH / 10f).coerceIn(48f, 92f) * config.buttonScale
    val pad = (viewH * 0.045f).coerceAtLeast(18f)
    val lx = pad + config.leftPadOffsetX * (viewW / 400f)
    val ly = viewH - pad - unit + config.leftPadOffsetY * (viewH / 250f)

    buttons[ControlButtonId.LEFT]?.rect?.set(lx, ly, lx + unit * 1.05f, ly + unit)
    val rx = lx + unit * 1.22f
    buttons[ControlButtonId.RIGHT]?.rect?.set(rx, ly, rx + unit * 1.05f, ly + unit)

    val jSize = unit * 1.18f
    val jx = viewW - pad - jSize + config.rightPadOffsetX * (viewW / 400f)
    val jy = viewH - pad - jSize + config.rightPadOffsetY * (viewH / 250f)
    buttons[ControlButtonId.JUMP]?.rect?.set(jx, jy, jx + jSize, jy + jSize)

    val actSize = unit * 0.86f
    val dx = jx - actSize - unit * 0.24f
    val dy = jy + (jSize - actSize) * 0.45f
    buttons[ControlButtonId.DASH]?.rect?.set(dx, dy, dx + actSize, dy + actSize)

    val sx = jx + (jSize - actSize) * 0.35f
    val sy = jy - actSize - unit * 0.2f
    buttons[ControlButtonId.SLIDE]?.rect?.set(sx, sy, sx + actSize, sy + actSize)

    // Top-left & top-right quick HUD buttons
    val hudSize = (viewH * 0.085f).coerceIn(46f, 68f)
    buttons[ControlButtonId.PAUSE]?.rect?.set(pad, pad * 0.6f, pad + hudSize, pad * 0.6f + hudSize)
    buttons[ControlButtonId.RESTART]?.rect?.set(pad + hudSize + 14f, pad * 0.6f, pad + hudSize * 2f + 14f, pad * 0.6f + hudSize)
  }

  fun onTouchEvent(event: MotionEvent): Boolean {
    val action = event.actionMasked
    val actionIdx = event.actionIndex

    when (action) {
      MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
        val pid = event.getPointerId(actionIdx)
        val x = event.getX(actionIdx)
        val y = event.getY(actionIdx)
        assignPointer(pid, x, y, triggerHudTap = true)
      }
      MotionEvent.ACTION_MOVE -> {
        for (i in 0 until event.pointerCount) {
          val pid = event.getPointerId(i)
          val x = event.getX(i)
          val y = event.getY(i)
          val bestMoveBox = findClosestHit(x, y, slop = 16f, includeHud = false)
          for (box in buttons.values) {
            if (box.id == ControlButtonId.PAUSE || box.id == ControlButtonId.RESTART) continue
            if (bestMoveBox?.id == box.id) box.pointers.add(pid) else box.pointers.remove(pid)
          }
        }
        refreshPressedStates()
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
        val pid = event.getPointerId(actionIdx)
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

  private fun assignPointer(pid: Int, x: Float, y: Float, triggerHudTap: Boolean) {
    val best = findClosestHit(x, y, slop = 12f, includeHud = true)
    if (best != null) {
      best.pointers.add(pid)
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
      box.pressed = box.pointers.isNotEmpty()
    }
    val j = buttons[ControlButtonId.JUMP]?.pressed == true
    val d = buttons[ControlButtonId.DASH]?.pressed == true
    if (j && !prevJump) jumpEdgeQueued = true
    if (d && !prevDash) dashEdgeQueued = true
    prevJump = j
    prevDash = d
  }

  @Synchronized
  fun clearAll() {
    for (box in buttons.values) {
      box.pointers.clear()
      box.pressed = false
    }
    prevJump = false
    prevDash = false
    jumpEdgeQueued = false
    dashEdgeQueued = false
  }

  @Synchronized
  fun consumeSnapshot(): InputSnapshot {
    val snap =
      InputSnapshot(
        left = buttons[ControlButtonId.LEFT]?.pressed == true,
        right = buttons[ControlButtonId.RIGHT]?.pressed == true,
        jumpHeld = buttons[ControlButtonId.JUMP]?.pressed == true,
        jumpPressedEdge = jumpEdgeQueued,
        dashPressedEdge = dashEdgeQueued,
        slideHeld = buttons[ControlButtonId.SLIDE]?.pressed == true,
      )
    jumpEdgeQueued = false
    dashEdgeQueued = false
    return snap
  }

  fun draw(canvas: Canvas, cursedActive: Boolean, dashReady: Boolean) {
    val alphaInt = (config.buttonAlpha.coerceIn(0.25f, 1f) * 255).toInt()
    for (box in buttons.values) {
      val r = box.rect
      if (r.width() <= 0f) continue
      val scale = if (box.pressed) 0.92f else 1.0f
      val cx = r.centerX()
      val cy = r.centerY()

      canvas.save()
      canvas.scale(scale, scale, cx, cy)

      val isAction = box.id == ControlButtonId.JUMP
      val isDash = box.id == ControlButtonId.DASH
      val isSlide = box.id == ControlButtonId.SLIDE

      fillPaint.color =
        when {
          isAction && box.pressed -> 0xFFFF4D73.toInt()
          isAction -> 0xFFD9043D.toInt()
          isDash && dashReady -> 0xFF0096C7.toInt()
          isDash -> 0xFF1A2A3A.toInt()
          isSlide -> 0xFF7209B7.toInt()
          cursedActive && (box.id == ControlButtonId.LEFT || box.id == ControlButtonId.RIGHT) -> 0xFF5A189A.toInt()
          box.pressed -> 0xFF33295A.toInt()
          else -> 0xFF18132E.toInt()
        }
      fillPaint.alpha = if (box.pressed) 245 else alphaInt

      strokePaint.strokeWidth = 3f
      strokePaint.color =
        when {
          isAction -> 0xFFFFB3C1.toInt()
          cursedActive && (box.id == ControlButtonId.LEFT || box.id == ControlButtonId.RIGHT) -> 0xFFE0AAFF.toInt()
          else -> 0x88FFFFFF.toInt()
        }
      strokePaint.alpha = alphaInt

      if (box.isCircle) {
        val rad = r.width() * 0.5f
        canvas.drawCircle(cx, cy, rad, fillPaint)
        canvas.drawCircle(cx, cy, rad, strokePaint)
      } else {
        canvas.drawRoundRect(r, 18f, 18f, fillPaint)
        canvas.drawRoundRect(r, 18f, 18f, strokePaint)
      }

      textPaint.color = 0xFFFFFFFF.toInt()
      textPaint.alpha = (alphaInt + 35).coerceAtMost(255)
      textPaint.textSize = if (box.label.length > 2) r.height() * 0.24f else r.height() * 0.44f
      val fm = textPaint.fontMetrics
      val textY = cy - (fm.ascent + fm.descent) * 0.5f
      canvas.drawText(box.label, cx, textY, textPaint)

      canvas.restore()
    }
  }
}
