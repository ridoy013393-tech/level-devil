package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.audio.GameAudioSink
import com.example.audio.SfxType
import com.example.game.engine.*
import com.example.game.model.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

enum class ControlLabMode {
  DRAG_EDITOR,
  TEST_ARENA,
}

class ControlLabSurfaceView(
  context: Context,
  private val audioSink: GameAudioSink,
  private val onLayoutDragged: (ControlLayoutConfig) -> Unit,
  private val onActiveInputsChanged: (List<String>) -> Unit,
) : SurfaceView(context), SurfaceHolder.Callback {

  private val mainHandler = Handler(Looper.getMainLooper())
  private val touchController = TouchController()
  private val renderer = WorldRenderer()
  private val running = AtomicBoolean(false)
  private var thread: Thread? = null
  private val lock = Any()

  @Volatile var labMode: ControlLabMode = ControlLabMode.DRAG_EDITOR
  @Volatile private var currentConfig: ControlLayoutConfig = ControlLayoutConfig()
  @Volatile private var activeSkin: CharacterSkin = SkinCatalog.ALL.first()
  @Volatile private var draggingId: ControlButtonId? = null
  private var dragLastX = 0f
  private var dragLastY = 0f
  private var dragPointerId: Int? = null
  private var lastReportedInputs: List<String> = emptyList()

  private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f }
  private val highlightPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 4f
      color = 0xFFFFD166.toInt()
    }
  private val bannerPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textAlign = Paint.Align.CENTER
      isFakeBoldText = true
      color = 0xFFE2E8F0.toInt()
    }

  private val testLevel =
    LevelDef(
      id = 900,
      world = 1,
      name = "CONTROLLER TEST ARENA",
      width = 1120f,
      spawn = Point2f(70f, 380f),
      exit = ExitDoor(1020f, 388f),
      solids =
        listOf(
          RectBlock(-30f, 0f, 30f, 540f),
          RectBlock(1120f, 0f, 30f, 540f),
          RectBlock(0f, -30f, 1120f, 30f),
          RectBlock(0f, 440f, 420f, 100f),
          RectBlock(510f, 440f, 610f, 100f),
          RectBlock(280f, 330f, 130f, 22f),
          RectBlock(640f, 392f, 160f, 24f), // Low tunnel for Slide test!
        ),
      bounces = listOf(BouncePad(850f, 422f, 46f, 18f, 820f)),
      spikes = listOf(SpikeTrap(560f, 418f, 36f, 22f, SpikeDir.UP)),
    )

  private val engine =
    GameEngine(
      audio = audioSink,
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
          ) {
            mainHandler.post {
              synchronized(lock) { loadArena() }
            }
          }

          override fun onVibrate(ms: Long) {
            triggerHaptic(ms)
          }
        },
    )

  init {
    holder.addCallback(this)
    touchController.onPressHaptic = { mainHandler.post { triggerHaptic(10L) } }
    loadArena()
  }

  private fun loadArena() {
    engine.loadLevel(testLevel, GameMode.PRACTICE)
  }

  fun configure(config: ControlLayoutConfig, skin: CharacterSkin, mode: ControlLabMode) {
    synchronized(lock) {
      currentConfig = config.clamped()
      activeSkin = skin
      if (labMode != mode) {
        touchController.clearAll()
        draggingId = null
        dragPointerId = null
      }
      labMode = mode
      touchController.applyConfig(currentConfig)
    }
  }

  private fun triggerHaptic(ms: Long) {
    if (!currentConfig.hapticsEnabled) return
    try {
      val vib =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
      if (vib != null && vib.hasVibrator()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          vib.vibrate(ms)
        }
      }
    } catch (_: Exception) {}
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (labMode == ControlLabMode.TEST_ARENA) {
      return touchController.onTouchEvent(event)
    }
    return handleDragEditorTouch(event)
  }

  private fun handleDragEditorTouch(event: MotionEvent): Boolean {
    val action = event.actionMasked
    val idx = event.actionIndex
    when (action) {
      MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
        if (dragPointerId == null) {
          val x = event.getX(idx)
          val y = event.getY(idx)
          val hit = touchController.findPlayableButtonAt(x, y, slop = 22f)
          if (hit != null) {
            dragPointerId = event.getPointerId(idx)
            draggingId = hit
            dragLastX = x
            dragLastY = y
            triggerHaptic(12L)
          }
        }
      }
      MotionEvent.ACTION_MOVE -> {
        val pid = dragPointerId ?: return true
        val ptrIdx = event.findPointerIndex(pid)
        if (ptrIdx < 0) return true
        val x = event.getX(ptrIdx)
        val y = event.getY(ptrIdx)
        val dxPx = x - dragLastX
        val dyPx = y - dragLastY
        dragLastX = x
        dragLastY = y

        val sx = touchController.viewScaleX().coerceAtLeast(0.25f)
        val sy = touchController.viewScaleY().coerceAtLeast(0.25f)
        val dvx = dxPx / sx
        val dvy = dyPx / sy

        synchronized(lock) {
          val updated =
            when (draggingId) {
              ControlButtonId.LEFT -> currentConfig.copy(leftBtnDx = currentConfig.leftBtnDx + dvx, leftBtnDy = currentConfig.leftBtnDy + dvy)
              ControlButtonId.RIGHT -> currentConfig.copy(rightBtnDx = currentConfig.rightBtnDx + dvx, rightBtnDy = currentConfig.rightBtnDy + dvy)
              ControlButtonId.JUMP -> currentConfig.copy(jumpBtnDx = currentConfig.jumpBtnDx + dvx, jumpBtnDy = currentConfig.jumpBtnDy + dvy)
              ControlButtonId.DASH -> currentConfig.copy(dashBtnDx = currentConfig.dashBtnDx + dvx, dashBtnDy = currentConfig.dashBtnDy + dvy)
              ControlButtonId.SLIDE -> currentConfig.copy(slideBtnDx = currentConfig.slideBtnDx + dvx, slideBtnDy = currentConfig.slideBtnDy + dvy)
              else -> currentConfig
            }.clamped()
          currentConfig = updated
          touchController.applyConfig(updated)
        }
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
        val pid = event.getPointerId(idx)
        if (pid == dragPointerId || action == MotionEvent.ACTION_CANCEL) {
          dragPointerId = null
          draggingId = null
          val finalCfg = currentConfig
          mainHandler.post { onLayoutDragged(finalCfg) }
        }
      }
    }
    return true
  }

  override fun surfaceCreated(holder: SurfaceHolder) {
    startThread()
  }

  override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
    touchController.updateBounds(width.toFloat(), height.toFloat())
  }

  override fun surfaceDestroyed(holder: SurfaceHolder) {
    stopThread()
  }

  private fun startThread() {
    if (running.getAndSet(true)) return
    thread =
      Thread(
          {
            var lastNs = System.nanoTime()
            var acc = 0f
            while (running.get()) {
              val nowNs = System.nanoTime()
              val rawDt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
              lastNs = nowNs

              val vw = width.toFloat()
              val vh = height.toFloat()
              val visibleW = if (vh > 0f) (vw / (vh / 540f)).coerceAtLeast(640f) else 960f

              if (labMode == ControlLabMode.TEST_ARENA) {
                acc += rawDt
                synchronized(lock) {
                  while (acc >= GameEngine.FIXED_DT) {
                    val snap = touchController.consumeSnapshot()
                    engine.step(GameEngine.FIXED_DT, snap, GraphicsQuality.HIGH, visibleW, currentConfig)
                    acc -= GameEngine.FIXED_DT
                  }
                  renderer.updateAmbient(rawDt, GraphicsQuality.HIGH)
                }
                val pressedNow = touchController.currentPressedLabels()
                if (pressedNow != lastReportedInputs) {
                  lastReportedInputs = pressedNow
                  mainHandler.post { onActiveInputsChanged(pressedNow) }
                }
              }

              if (vw > 0f && vh > 0f) {
                val canvas = holder.lockCanvas()
                if (canvas != null) {
                  try {
                    synchronized(lock) {
                      renderFrame(canvas, vw, vh)
                    }
                  } finally {
                    holder.unlockCanvasAndPost(canvas)
                  }
                }
              }
              val elapsedMs = (System.nanoTime() - nowNs) / 1_000_000L
              if (16L - elapsedMs > 1L) {
                try {
                  Thread.sleep(16L - elapsedMs)
                } catch (_: InterruptedException) {}
              }
            }
          },
          "ControlLabThread",
        )
        .apply { start() }
  }

  private fun renderFrame(canvas: Canvas, vw: Float, vh: Float) {
    if (labMode == ControlLabMode.TEST_ARENA) {
      engine.state?.let { st ->
        renderer.render(
          canvas = canvas,
          viewW = vw,
          viewH = vh,
          state = st,
          skin = activeSkin,
          quality = GraphicsQuality.HIGH,
          ghostFrames = emptyList(),
          showGhost = false,
          touchController = touchController,
        )
      }
      return
    }

    // DRAG EDITOR visual canvas with grid lines & drag handle highlight
    canvas.drawColor(0xFF0A0817.toInt())
    gridPaint.color = 0x16FFFFFF
    var gx = 0f
    while (gx < vw) {
      canvas.drawLine(gx, 0f, gx, vh, gridPaint)
      gx += 64f
    }
    var gy = 0f
    while (gy < vh) {
      canvas.drawLine(0f, gy, vw, gy, gridPaint)
      gy += 64f
    }
    gridPaint.color = 0x3300E5FF
    canvas.drawLine(vw * 0.5f, 0f, vw * 0.5f, vh, gridPaint)

    bannerPaint.textSize = (vh * 0.042f).coerceIn(16f, 28f)
    val hint =
      if (currentConfig.virtualJoystick) "Virtual Joystick mode active — toggle D-Pad in Settings to drag LEFT/RIGHT"
      else "DRAG ANY BUTTON TO REPOSITION"
    canvas.drawText(hint, vw * 0.5f, vh * 0.44f, bannerPaint)

    touchController.draw(canvas, cursedActive = false, dashReady = true, showHudButtons = false)

    draggingId?.let { id ->
      touchController.getButtonRect(id)?.let { r ->
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() * 0.58f, highlightPaint)
      }
    }
  }

  private fun stopThread() {
    running.set(false)
    try {
      thread?.join(500)
    } catch (_: InterruptedException) {}
    thread = null
  }
}
