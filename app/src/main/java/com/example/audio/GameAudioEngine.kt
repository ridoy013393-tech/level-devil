package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R

enum class SfxType {
  JUMP,
  DOUBLE_JUMP,
  DASH,
  SLIDE,
  RUN,
  LAND,
  DEATH,
  RESPAWN,
  TRAP,
  SPIKE,
  LASER,
  DOOR,
  CHECKPOINT,
  VICTORY,
  BUTTON,
}

enum class MusicTrack {
  NONE,
  MENU,
  BOSS,
  WORLD_1,
  WORLD_2,
  WORLD_3,
  WORLD_4,
  WORLD_5,
  WORLD_6,
  WORLD_7,
  WORLD_8,
  WORLD_9,
  WORLD_10,
  WORLD_11,
  WORLD_12,
}

interface GameAudioSink {
  fun playSfx(type: SfxType, rate: Float = 1f)
  fun playSfx(type: SfxType, rate: Float, volumeScale: Float) {
    playSfx(type, rate)
  }
}

class GameAudioEngine(context: Context) : GameAudioSink {
  private val appContext = context.applicationContext
  private val soundPool: SoundPool
  private val soundIds = mutableMapOf<SfxType, Int>()
  private var mediaPlayer: MediaPlayer? = null
  private var currentTrack: MusicTrack = MusicTrack.NONE

  @Volatile private var masterVol: Float = 0.9f
  @Volatile private var musicVol: Float = 0.7f
  @Volatile private var sfxVol: Float = 0.9f
  @Volatile private var mutedAll: Boolean = false
  @Volatile private var isPausedByLifecycle = false

  init {
    val attrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    soundPool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build()

    loadSfx(SfxType.JUMP, R.raw.sfx_jump)
    loadSfx(SfxType.DOUBLE_JUMP, R.raw.sfx_double_jump)
    loadSfx(SfxType.DASH, R.raw.sfx_dash)
    loadSfx(SfxType.SLIDE, R.raw.sfx_slide)
    loadSfx(SfxType.RUN, R.raw.sfx_run)
    loadSfx(SfxType.LAND, R.raw.sfx_land)
    loadSfx(SfxType.DEATH, R.raw.sfx_death)
    loadSfx(SfxType.RESPAWN, R.raw.sfx_respawn)
    loadSfx(SfxType.TRAP, R.raw.sfx_trap)
    loadSfx(SfxType.SPIKE, R.raw.sfx_spike)
    loadSfx(SfxType.LASER, R.raw.sfx_laser)
    loadSfx(SfxType.DOOR, R.raw.sfx_door)
    loadSfx(SfxType.CHECKPOINT, R.raw.sfx_checkpoint)
    loadSfx(SfxType.VICTORY, R.raw.sfx_victory)
    loadSfx(SfxType.BUTTON, R.raw.sfx_button)
  }

  private fun loadSfx(type: SfxType, resId: Int) {
    soundIds[type] = soundPool.load(appContext, resId, 1)
  }

  fun setVolumes(master: Float, music: Float, sfx: Float, isMuted: Boolean = mutedAll) {
    masterVol = master.coerceIn(0f, 1f)
    musicVol = music.coerceIn(0f, 1f)
    sfxVol = sfx.coerceIn(0f, 1f)
    mutedAll = isMuted
    val effectiveMusic = if (mutedAll) 0f else masterVol * musicVol
    try {
      mediaPlayer?.setVolume(effectiveMusic, effectiveMusic)
    } catch (_: IllegalStateException) {}
  }

  override fun playSfx(type: SfxType, rate: Float) {
    playSfx(type, rate, 1f)
  }

  override fun playSfx(type: SfxType, rate: Float, volumeScale: Float) {
    if (mutedAll) return
    val vol = (masterVol * sfxVol * volumeScale).coerceIn(0f, 1f)
    if (vol <= 0.01f) return
    val id = soundIds[type] ?: return
    soundPool.play(id, vol, vol, 1, 0, rate)
  }

  fun playMusic(track: MusicTrack) {
    if (track == MusicTrack.NONE) {
      stopMusic()
      return
    }
    if (currentTrack == track && mediaPlayer != null) {
      if (!isPausedByLifecycle && mediaPlayer?.isPlaying == false) {
        try {
          mediaPlayer?.start()
        } catch (_: IllegalStateException) {}
      }
      return
    }
    stopMusic()
    currentTrack = track
    val resId = trackToRes(track)
    val mp = MediaPlayer.create(appContext, resId) ?: return
    mp.isLooping = true
    val effectiveMusic = if (mutedAll) 0f else masterVol * musicVol
    mp.setVolume(effectiveMusic, effectiveMusic)
    if (!isPausedByLifecycle) {
      mp.start()
    }
    mediaPlayer = mp
  }

  fun playWorldMusic(worldId: Int, isBoss: Boolean) {
    if (isBoss) {
      playMusic(MusicTrack.BOSS)
      return
    }
    val track =
      when (worldId.coerceIn(1, 12)) {
        1 -> MusicTrack.WORLD_1
        2 -> MusicTrack.WORLD_2
        3 -> MusicTrack.WORLD_3
        4 -> MusicTrack.WORLD_4
        5 -> MusicTrack.WORLD_5
        6 -> MusicTrack.WORLD_6
        7 -> MusicTrack.WORLD_7
        8 -> MusicTrack.WORLD_8
        9 -> MusicTrack.WORLD_9
        10 -> MusicTrack.WORLD_10
        11 -> MusicTrack.WORLD_11
        else -> MusicTrack.WORLD_12
      }
    playMusic(track)
  }

  private fun trackToRes(track: MusicTrack): Int =
    when (track) {
      MusicTrack.MENU, MusicTrack.NONE -> R.raw.mus_menu
      MusicTrack.BOSS -> R.raw.mus_boss
      MusicTrack.WORLD_1 -> R.raw.mus_world_1
      MusicTrack.WORLD_2 -> R.raw.mus_world_2
      MusicTrack.WORLD_3 -> R.raw.mus_world_3
      MusicTrack.WORLD_4 -> R.raw.mus_world_4
      MusicTrack.WORLD_5 -> R.raw.mus_world_5
      MusicTrack.WORLD_6 -> R.raw.mus_world_6
      MusicTrack.WORLD_7 -> R.raw.mus_world_7
      MusicTrack.WORLD_8 -> R.raw.mus_world_8
      MusicTrack.WORLD_9 -> R.raw.mus_world_9
      MusicTrack.WORLD_10 -> R.raw.mus_world_10
      MusicTrack.WORLD_11 -> R.raw.mus_world_11
      MusicTrack.WORLD_12 -> R.raw.mus_world_12
    }

  fun stopMusic() {
    currentTrack = MusicTrack.NONE
    try {
      mediaPlayer?.stop()
    } catch (_: IllegalStateException) {}
    try {
      mediaPlayer?.release()
    } catch (_: Exception) {}
    mediaPlayer = null
  }

  fun onLifecyclePause() {
    isPausedByLifecycle = true
    try {
      if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
    } catch (_: IllegalStateException) {}
    soundPool.autoPause()
  }

  fun onLifecycleResume() {
    isPausedByLifecycle = false
    soundPool.autoResume()
    try {
      if (currentTrack != MusicTrack.NONE && mediaPlayer?.isPlaying == false) {
        mediaPlayer?.start()
      }
    } catch (_: IllegalStateException) {}
  }

  fun release() {
    stopMusic()
    soundPool.release()
  }
}
