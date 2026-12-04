package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.GameAudioEngine
import com.example.data.db.GameSettingsEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.engine.GameSurfaceView
import com.example.game.model.ControlLayoutConfig
import com.example.game.model.GameMode
import com.example.game.model.GraphicsQuality
import com.example.game.model.SkinCatalog
import com.example.ui.theme.*

@Composable
fun GameplayScreen(
  session: ActiveSessionState,
  progress: PlayerProgressEntity,
  settings: GameSettingsEntity,
  quality: GraphicsQuality,
  controlConfig: ControlLayoutConfig,
  audioEngine: GameAudioEngine,
  onPauseRequest: () -> Unit,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onNextAfterVictory: () -> Unit,
  onExitToMenu: () -> Unit,
  onUpdateAudio: (Float, Float, Float) -> Unit,
  onToggleBgm: (Boolean) -> Unit,
  onUpdateControls: (ControlLayoutConfig) -> Unit,
  onEngineDeath: (Int, Boolean) -> Unit,
  onEngineWin: (Int, Int, Float, String, Int?, Int, Boolean) -> Unit,
) {
  BackHandler {
    when (session.modal) {
      GameplayModal.NONE -> onPauseRequest()
      GameplayModal.PAUSE -> onResume()
      GameplayModal.VICTORY, GameplayModal.GAME_OVER -> onExitToMenu()
    }
  }

  val activeSkin = remember(progress.selectedSkinId) { SkinCatalog.findById(progress.selectedSkinId) }
  var launchedToken by remember { mutableLongStateOf(-1L) }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    AndroidView(
      modifier = Modifier.fillMaxSize().testTag("native_game_surface"),
      factory = { ctx ->
        GameSurfaceView(
          context = ctx,
          audioEngine = audioEngine,
          onPauseClicked = onPauseRequest,
          onLevelDeath = onEngineDeath,
          onLevelWin = onEngineWin,
        )
      },
      update = { view ->
        view.configure(
          skin = activeSkin,
          quality = quality,
          controlLayout = controlConfig,
          ghostData = session.ghostFrames,
          showGhostReplay = settings.showGhostReplay,
        )
        if (launchedToken != session.launchToken) {
          launchedToken = session.launchToken
          view.startLevel(session.level, session.mode)
        }
        if (session.modal != GameplayModal.NONE) {
          view.pauseGame()
        } else {
          view.resumeGame()
        }
      },
      onRelease = { view ->
        view.pauseGame()
      },
    )

    when (session.modal) {
      GameplayModal.NONE -> Unit
      GameplayModal.PAUSE ->
        PauseOverlay(
          session = session,
          settings = settings,
          controlConfig = controlConfig,
          onResume = onResume,
          onRestart = onRestart,
          onExitToMenu = onExitToMenu,
          onUpdateAudio = onUpdateAudio,
          onToggleBgm = onToggleBgm,
          onUpdateControls = onUpdateControls,
        )
      GameplayModal.VICTORY ->
        VictoryOverlay(
          session = session,
          onNext = onNextAfterVictory,
          onReplay = onRestart,
          onMenu = onExitToMenu,
        )
      GameplayModal.GAME_OVER ->
        GameOverOverlay(
          session = session,
          onRetry = onRestart,
          onMenu = onExitToMenu,
        )
    }
  }
}

private enum class PauseTab {
  MAIN,
  AUDIO,
  CONTROLS,
}

@Composable
private fun PauseOverlay(
  session: ActiveSessionState,
  settings: GameSettingsEntity,
  controlConfig: ControlLayoutConfig,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onExitToMenu: () -> Unit,
  onUpdateAudio: (Float, Float, Float) -> Unit,
  onToggleBgm: (Boolean) -> Unit,
  onUpdateControls: (ControlLayoutConfig) -> Unit,
) {
  var activeTab by remember { mutableStateOf(PauseTab.MAIN) }

  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xAA06040D)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 460.dp).padding(16.dp),
      shape = RoundedCornerShape(22.dp),
      color = ObsidianSurface,
      border = BorderStroke(1.5.dp, DevilCrimson.copy(alpha = 0.65f)),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            when (activeTab) {
              PauseTab.MAIN -> "PAUSED"
              PauseTab.AUDIO -> "IN-GAME AUDIO"
              PauseTab.CONTROLS -> "IN-GAME CONTROLS"
            },
          fontSize = 22.sp,
          fontWeight = FontWeight.Black,
          color = TextLight,
        )
        Text(
          text = "W${session.level.world} • ${session.level.name} (${session.mode.title})",
          fontSize = 12.sp,
          color = DevilAmber,
          fontWeight = FontWeight.Bold,
        )

        when (activeTab) {
          PauseTab.MAIN -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { activeTab = PauseTab.AUDIO },
                modifier = Modifier.weight(1f).height(46.dp).testTag("pause_audio_button"),
                border = BorderStroke(1.dp, DevilAmber.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilAmber),
              ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Audio", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("AUDIO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
              OutlinedButton(
                onClick = { activeTab = PauseTab.CONTROLS },
                modifier = Modifier.weight(1f).height(46.dp).testTag("pause_controls_button"),
                border = BorderStroke(1.dp, DevilCyan.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilCyan),
              ) {
                Icon(Icons.Filled.Gamepad, contentDescription = "Controls", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("CONTROLS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
            }

            Button(
              onClick = onResume,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button"),
              colors = ButtonDefaults.buttonColors(containerColor = DevilCrimson),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = "Resume")
              Spacer(Modifier.width(8.dp))
              Text("RESUME", fontWeight = FontWeight.Black)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = onRestart,
                modifier = Modifier.weight(1f).height(48.dp).testTag("restart_button"),
                border = BorderStroke(1.dp, DevilCyan),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilCyan),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Restart")
                Spacer(Modifier.width(6.dp))
                Text("RESTART", fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = onExitToMenu,
                modifier = Modifier.weight(1f).height(48.dp).testTag("pause_menu_button"),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
              ) {
                Icon(Icons.Filled.Home, contentDescription = "Main Menu")
                Spacer(Modifier.width(6.dp))
                Text("MENU", fontWeight = FontWeight.Bold)
              }
            }
          }

          PauseTab.AUDIO -> {
            CompactPauseSwitch(
              label = "Background Music (BGM)",
              checked = settings.bgmEnabled,
              onCheckedChange = onToggleBgm,
            )
            CompactPauseSlider("Master (${(settings.masterVolume * 100).toInt()}%)", settings.masterVolume, 0f..1f) {
              onUpdateAudio(it, settings.musicVolume, settings.sfxVolume)
            }
            CompactPauseSlider("Music (${(settings.musicVolume * 100).toInt()}%)", settings.musicVolume, 0f..1f) {
              onUpdateAudio(settings.masterVolume, it, settings.sfxVolume)
            }
            CompactPauseSlider("SFX (${(settings.sfxVolume * 100).toInt()}%)", settings.sfxVolume, 0f..1f) {
              onUpdateAudio(settings.masterVolume, settings.musicVolume, it)
            }
            Button(
              onClick = { activeTab = PauseTab.MAIN },
              modifier = Modifier.fillMaxWidth().height(46.dp).testTag("pause_audio_done"),
              colors = ButtonDefaults.buttonColors(containerColor = DevilCrimson),
            ) { Text("DONE", fontWeight = FontWeight.Black) }
          }

          PauseTab.CONTROLS -> {
            Column(
              modifier = Modifier.fillMaxWidth().heightIn(max = 215.dp).verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              CompactPauseSlider(
                "Button Size (${(controlConfig.buttonScale * 100).toInt()}%)",
                controlConfig.buttonScale,
                0.50f..1.50f,
              ) {
                onUpdateControls(controlConfig.copy(buttonScale = it))
              }
              CompactPauseSlider(
                "Opacity (${(controlConfig.buttonAlpha * 100).toInt()}%)",
                controlConfig.buttonAlpha,
                0.20f..1.00f,
              ) {
                onUpdateControls(controlConfig.copy(buttonAlpha = it))
              }
              CompactPauseSwitch(
                label = "Virtual Joystick",
                checked = controlConfig.virtualJoystick,
                onCheckedChange = { onUpdateControls(controlConfig.copy(virtualJoystick = it)) },
              )
              CompactPauseSwitch(
                label = "Auto Jump",
                checked = controlConfig.autoJumpEnabled,
                onCheckedChange = { onUpdateControls(controlConfig.copy(autoJumpEnabled = it)) },
              )
              CompactPauseSwitch(
                label = "Vibration",
                checked = controlConfig.hapticsEnabled,
                onCheckedChange = { onUpdateControls(controlConfig.copy(hapticsEnabled = it)) },
              )
            }
            Button(
              onClick = { activeTab = PauseTab.MAIN },
              modifier = Modifier.fillMaxWidth().height(46.dp).testTag("pause_controls_done"),
              colors = ButtonDefaults.buttonColors(containerColor = DevilCyan, contentColor = ObsidianDeep),
            ) { Text("DONE", fontWeight = FontWeight.Black) }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactPauseSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun CompactPauseSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextLight)
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onChange,
      valueRange = range,
      colors = SliderDefaults.colors(thumbColor = DevilAmber, activeTrackColor = DevilAmber),
    )
  }
}

@Composable
private fun VictoryOverlay(
  session: ActiveSessionState,
  onNext: () -> Unit,
  onReplay: () -> Unit,
  onMenu: () -> Unit,
) {
  val isFinalCampaign = session.mode == GameMode.CLASSIC && session.level.id == 216
  val showNext = !session.isBossRushComplete && session.mode != GameMode.DAILY_CHALLENGE && !isFinalCampaign

  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xB306040D)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 460.dp).padding(16.dp),
      shape = RoundedCornerShape(22.dp),
      color = ObsidianSurface,
      border = BorderStroke(2.dp, Color(0xFF2EE59D)),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Filled.EmojiEvents, contentDescription = "Victory", tint = DevilAmber, modifier = Modifier.size(40.dp))
        Text(
          text =
            when {
              session.isBossRushComplete -> "BOSS RUSH CONQUERED!"
              isFinalCampaign -> "OMEGA DEVIL DEFEATED!"
              else -> "STAGE CLEARED!"
            },
          fontSize = 22.sp,
          fontWeight = FontWeight.Black,
          color = Color(0xFF2EE59D),
        )
        Text(
          text = session.level.name,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = TextLight,
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          VictoryStatPill("TIME", "${"%.2f".format(session.lastTimeSec)}s", DevilCyan)
          VictoryStatPill("DEATHS", "${session.lastDeaths}", if (session.lastDeaths == 0) DevilAmber else DevilCrimson)
          VictoryStatPill("GEMS", "+${session.lastEarnedGems} 💎", DevilAmber)
        }

        if (session.lastDeaths == 0) {
          Text("👑 ZERO-DEATH CROWN EARNED!", color = DevilAmber, fontWeight = FontWeight.Black, fontSize = 12.sp)
        }
        if (session.lastUnlockedSecretId != null) {
          Text(
            "🔑 SECRET LEVEL #${session.lastUnlockedSecretId} UNLOCKED!",
            color = Color(0xFFC77DFF),
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          if (showNext) {
            Button(
              onClick = onNext,
              modifier = Modifier.weight(1.2f).height(48.dp).testTag("next_level_button"),
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2EE59D), contentColor = ObsidianDeep),
            ) {
              Text(
                text =
                  when (session.mode) {
                    GameMode.SURVIVAL -> "NEXT WAVE"
                    GameMode.BOSS_RUSH -> "NEXT BOSS"
                    else -> "NEXT LEVEL"
                  },
                fontWeight = FontWeight.Black,
              )
            }
          }
          OutlinedButton(
            onClick = onReplay,
            modifier = Modifier.weight(1f).height(48.dp).testTag("victory_replay_button"),
            border = BorderStroke(1.dp, DevilCyan),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilCyan),
          ) { Text("REPLAY", fontWeight = FontWeight.Bold) }
          OutlinedButton(
            onClick = onMenu,
            modifier = Modifier.weight(0.9f).height(48.dp).testTag("victory_menu_button"),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
          ) { Text("MENU", fontWeight = FontWeight.Bold) }
        }
      }
    }
  }
}

@Composable
private fun VictoryStatPill(label: String, value: String, accent: Color) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Color(0xFF1E1734),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(label, fontSize = 10.sp, color = TextLight.copy(alpha = 0.65f), fontWeight = FontWeight.Bold)
      Text(value, fontSize = 15.sp, color = accent, fontWeight = FontWeight.Black)
    }
  }
}

@Composable
private fun GameOverOverlay(
  session: ActiveSessionState,
  onRetry: () -> Unit,
  onMenu: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xBD120309)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 420.dp).padding(16.dp),
      shape = RoundedCornerShape(22.dp),
      color = ObsidianSurface,
      border = BorderStroke(2.dp, DevilCrimson),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(Icons.Filled.Warning, contentDescription = "Game Over", tint = DevilCrimson, modifier = Modifier.size(40.dp))
        Text("GAME OVER", fontSize = 24.sp, fontWeight = FontWeight.Black, color = DevilCrimson)
        Text(
          text =
            when (session.mode) {
              GameMode.SURVIVAL -> "Reached Survival Wave #${session.survivalWave}"
              GameMode.BOSS_RUSH -> "Fell on Boss #${session.bossRushIndex + 1}/12"
              else -> session.level.name
            },
          fontSize = 13.sp,
          color = TextLight,
          fontWeight = FontWeight.SemiBold,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = onRetry,
            modifier = Modifier.weight(1f).height(48.dp).testTag("gameover_retry_button"),
            colors = ButtonDefaults.buttonColors(containerColor = DevilCrimson),
          ) { Text("TRY AGAIN", fontWeight = FontWeight.Black) }
          OutlinedButton(
            onClick = onMenu,
            modifier = Modifier.weight(1f).height(48.dp).testTag("gameover_menu_button"),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
          ) { Text("MAIN MENU", fontWeight = FontWeight.Bold) }
        }
      }
    }
  }
}
