package com.example.game.engine

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.audio.GameAudioEngine
import com.example.game.model.*
import java.util.concurrent.atomic.AtomicBoolean

class GameSurfaceView(
  context: Context,
  private val audioEngine: GameAudioEngine,
  private val onPauseClicked: () -> Unit,
  private val onLevelDeath: (deaths: Int, gameOver: Boolean) -> Unit,
  private val onLevelWin: (levelId: Int, deaths: Int, timeSec: Float, ghostJson: String, secretId: Int?, gemsBonus: Int, bossDefeated: Boolean) -> Unit,
) : SurfaceView(context), SurfaceHolder.Callback {

  private val mainHandler = Handler(Looper.getMainLooper())
  private val touchController = TouchController()
  private val renderer = WorldRenderer()
  private val running = AtomicBoolean(false)
  private var gameThread: Thread? = null

  @Volatile var isPaused: Boolean = false
  @Volatile private var activeSkin: CharacterSkin = SkinCatalog.ALL.first()
  @Volatile private var activeQuality: GraphicsQuality = GraphicsQuality.HIGH
  @Volatile private var activeControlConfig: ControlLayoutConfig = ControlLayoutConfig()
  @Volatile private var ghostFrames: List<GhostFrame> = emptyList()
  @Volatile private var showGhost: Boolean = true
  @Volatile private var hapticsEnabled: Boolean = true

  private val engine =
    GameEngine(
      audio = audioEngine,
      callbacks =
        object : GameEngineCallbacks {
          override fun onDeath(levelDeaths: Int, modeGameOver: Boolean) {
            mainHandler.post { onLevelDeath(levelDeaths, modeGameOver) }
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
            mainHandler.post { onLevelWin(levelId, deaths, timeSec, ghostJson, unlockedSecretId, gemsBonus, bossDefeated) }
          }

          override fun onVibrate(ms: Long) {
            triggerHaptic(ms)
          }
        },
    )

  private fun triggerHaptic(ms: Long) {
    if (!hapticsEnabled) return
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

  private val lock = Any()

  init {
    holder.addCallback(this)
    isFocusable = true
    isFocusableInTouchMode = true
    keepScreenOn = true
    touchController.onPauseTap = {
      touchController.clearAll()
      mainHandler.post(onPauseClicked)
    }
    touchController.onRestartTap = {
      synchronized(lock) { engine.fullRestart() }
    }
    touchController.onPressHaptic = {
      mainHandler.post { triggerHaptic(10L) }
    }
  }

  fun configure(
    skin: CharacterSkin,
    quality: GraphicsQuality,
    controlLayout: ControlLayoutConfig,
    ghostData: List<GhostFrame>,
    showGhostReplay: Boolean,
  ) {
    activeSkin = skin
    activeQuality = quality
    activeControlConfig = controlLayout
    hapticsEnabled = controlLayout.hapticsEnabled
    touchController.applyConfig(controlLayout)
    ghostFrames = ghostData
    showGhost = showGhostReplay
  }

  fun startLevel(level: LevelDef, mode: GameMode) {
    synchronized(lock) {
      touchController.clearAll()
      engine.loadLevel(level, mode)
      isPaused = false
    }
  }

  fun restartLevel() {
    synchronized(lock) {
      touchController.clearAll()
      engine.fullRestart()
      isPaused = false
    }
  }

  fun pauseGame() {
    isPaused = true
    touchController.clearAll()
  }

  fun resumeGame() {
    isPaused = false
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (isPaused) return false
    return touchController.onTouchEvent(event)
  }

  override fun surfaceCreated(holder: SurfaceHolder) {
    startRenderThread()
  }

  override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
    touchController.updateBounds(width.toFloat(), height.toFloat())
  }

  override fun surfaceDestroyed(holder: SurfaceHolder) {
    stopRenderThread()
  }

  private fun startRenderThread() {
    if (running.getAndSet(true)) return
    gameThread =
      Thread(
          {
            var lastNs = System.nanoTime()
            var accumulator = 0f
            while (running.get()) {
              val nowNs = System.nanoTime()
              val rawDt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
              lastNs = nowNs

              val vw = width.toFloat()
              val vh = height.toFloat()
              val visibleWorldW = if (vh > 0f) (vw / (vh / 540f)).coerceAtLeast(640f) else 960f

              if (!isPaused) {
                accumulator += rawDt
                synchronized(lock) {
                  while (accumulator >= GameEngine.FIXED_DT) {
                    val snap = touchController.consumeSnapshot()
                    engine.step(GameEngine.FIXED_DT, snap, activeQuality, visibleWorldW, activeControlConfig)
                    accumulator -= GameEngine.FIXED_DT
                  }
                  renderer.updateAmbient(rawDt, activeQuality)
                }
              }

              if (vw > 0f && vh > 0f) {
                val canvas = holder.lockCanvas()
                if (canvas != null) {
                  try {
                    synchronized(lock) {
                      engine.state?.let { st ->
                        renderer.render(
                          canvas = canvas,
                          viewW = vw,
                          viewH = vh,
                          state = st,
                          skin = activeSkin,
                          quality = activeQuality,
                          ghostFrames = ghostFrames,
                          showGhost = showGhost,
                          touchController = touchController,
                          showTouchHudButtons = false,
                        )
                      }
                    }
                  } finally {
                    holder.unlockCanvasAndPost(canvas)
                  }
                }
              }

              val elapsedMs = (System.nanoTime() - nowNs) / 1_000_000L
              val sleepMs = 16L - elapsedMs
              if (sleepMs > 1L) {
                try {
                  Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {}
              }
            }
          },
          "LevelDevilRenderThread",
        )
        .apply { start() }
  }

  private fun stopRenderThread() {
    running.set(false)
    try {
      gameThread?.join(500)
    } catch (_: InterruptedException) {}
    gameThread = null
  }
}
