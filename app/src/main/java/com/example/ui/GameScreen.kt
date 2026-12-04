package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.GameAudioEngine
import com.example.data.db.GameSettingsEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.engine.GameSurfaceView
import com.example.game.levels.LevelCatalog
import com.example.game.model.ControlLayoutConfig
import com.example.game.model.GameMode
import com.example.game.model.GraphicsQuality
import com.example.game.model.SkinCatalog
import com.example.ui.theme.*
import kotlin.math.roundToInt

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
  onPanelMusicVolume: (Float) -> Unit,
  onPanelSfxVolume: (Float) -> Unit,
  onToggleMuteAll: (Boolean) -> Unit,
  onAdjustSoundStep: (Float) -> Unit,
  onUpdateControls: (ControlLayoutConfig) -> Unit,
  onEngineDeath: (Int, Boolean) -> Unit,
  onEngineWin: (Int, Int, Float, String, Int?, Int, Boolean) -> Unit,
) {
  var showSoundPanel by remember { mutableStateOf(false) }

  LaunchedEffect(session.launchToken, session.modal) {
    if (session.modal != GameplayModal.NONE) {
      showSoundPanel = false
    }
  }
  LaunchedEffect(session.launchToken) {
    showSoundPanel = false
  }

  BackHandler {
    when {
      showSoundPanel -> showSoundPanel = false
      session.modal == GameplayModal.NONE -> onPauseRequest()
      session.modal == GameplayModal.PAUSE -> onResume()
      else -> onExitToMenu()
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

    // Reference-style Top Gameplay HUD Bar (does not interrupt gameplay)
    ReferenceGameplayHudBar(
      session = session,
      progress = progress,
      activeSkin = activeSkin,
      isMuted = settings.mutedAll,
      soundPanelOpen = showSoundPanel,
      onToggleSoundPanel = { showSoundPanel = !showSoundPanel },
      onPauseClick = {
        showSoundPanel = false
        onPauseRequest()
      },
    )

    // 3D Glassmorphism In-Game Sound Control Panel (game continues live underneath!)
    AnimatedVisibility(
      visible = showSoundPanel && session.modal == GameplayModal.NONE,
      enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
      exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
      modifier =
        Modifier
          .align(Alignment.TopEnd)
          .statusBarsPadding()
          .padding(top = 58.dp, end = 12.dp, bottom = 8.dp),
    ) {
      InGameSoundControlPanel(
        settings = settings,
        onMusicVolumeChange = onPanelMusicVolume,
        onSfxVolumeChange = onPanelSfxVolume,
        onToggleMuteAll = onToggleMuteAll,
        onLower10 = { onAdjustSoundStep(-0.10f) },
        onRaise10 = { onAdjustSoundStep(+0.10f) },
        onClose = { showSoundPanel = false },
      )
    }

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

@Composable
private fun ReferenceGameplayHudBar(
  session: ActiveSessionState,
  progress: PlayerProgressEntity,
  activeSkin: com.example.game.model.CharacterSkin,
  isMuted: Boolean,
  soundPanelOpen: Boolean,
  onToggleSoundPanel: () -> Unit,
  onPauseClick: () -> Unit,
) {
  val heartsText =
    when (session.mode) {
      GameMode.SURVIVAL, GameMode.BOSS_RUSH, GameMode.TIME_ATTACK -> "1"
      else -> "∞"
    }
  val bannerSub =
    when (session.mode) {
      GameMode.CLASSIC -> "Level: ${session.level.id} / ${LevelCatalog.MAIN_LEVEL_COUNT}"
      GameMode.SURVIVAL -> "Survival Wave #${session.survivalWave}"
      GameMode.BOSS_RUSH -> "Boss Rush #${session.bossRushIndex + 1}/12"
      else -> "${session.mode.title} • Lvl ${session.level.id}"
    }

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left cluster: Neon avatar badge + Heart pill + Skull pill
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(44.dp)
            .shadow(8.dp, CircleShape, ambientColor = Color(0xFF00D4FF), spotColor = Color(0xFF00D4FF))
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF1D3B7A), Color(0xFF081026))))
            .border(2.dp, Color(0xFF00D4FF), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        DevilCharacterPreview(skin = activeSkin, modifier = Modifier.size(34.dp))
      }

      HudGlassStatPill(
        icon = {
          Icon(
            Icons.Filled.Favorite,
            contentDescription = "Lives",
            tint = Color(0xFFFF2E55),
            modifier = Modifier.size(16.dp),
          )
        },
        text = "× $heartsText",
      )

      HudGlassStatPill(
        icon = {
          Text("💀", fontSize = 13.sp)
        },
        text = "× ${progress.totalDeaths}",
      )
    }

    // Center cluster: Neon-bordered "LEVEL DEVIL PRO" banner
    Box(
      modifier =
        Modifier
          .shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = Color(0xFF9333EA), spotColor = Color(0xFF00D4FF))
          .clip(RoundedCornerShape(18.dp))
          .background(Brush.verticalGradient(listOf(Color(0xEA0C1634), Color(0xEA070B1E))))
          .border(
            width = 1.6.dp,
            brush = Brush.horizontalGradient(listOf(Color(0xFF00D4FF), Color(0xFFA855F7), Color(0xFF00D4FF))),
            shape = RoundedCornerShape(18.dp),
          )
          .padding(horizontal = 16.dp, vertical = 5.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("◀", color = Color(0xFFFFD166), fontSize = 11.sp, fontWeight = FontWeight.Black)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text =
              buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                  append("LEVEL DEVIL ")
                }
                withStyle(SpanStyle(color = Color(0xFFFF2A54), fontWeight = FontWeight.Black)) {
                  append("PRO")
                }
              },
            fontSize = 13.sp,
            lineHeight = 14.sp,
          )
          Text(
            text = bannerSub,
            color = Color(0xFFFFD166),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp,
          )
        }
        Text("▶", color = Color(0xFFFFD166), fontSize = 11.sp, fontWeight = FontWeight.Black)
      }
    }

    // Right cluster: Gold Coins pill + Circular Neon Sound Button + Circular Neon Pause Button
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HudGlassStatPill(
        icon = {
          Box(
            modifier =
              Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFFF3B0), Color(0xFFF59E0B))))
                .border(1.dp, Color(0xFFFFD166), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Text("$", color = Color(0xFF78350F), fontSize = 10.sp, fontWeight = FontWeight.Black)
          }
        },
        text = "× ${progress.gems}",
      )

      HudCircularNeonButton(
        testTag = "hud_sound_button",
        activeGlow = soundPanelOpen,
        borderColor = if (isMuted) Color(0xFFFF4D6D) else Color(0xFF00D4FF),
        onClick = onToggleSoundPanel,
      ) {
        Icon(
          imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
          contentDescription = "Sound Control",
          tint = if (isMuted) Color(0xFFFF6B86) else Color.White,
          modifier = Modifier.size(22.dp),
        )
      }

      HudCircularNeonButton(
        testTag = "hud_pause_button",
        activeGlow = false,
        borderColor = Color(0xFF00D4FF),
        onClick = onPauseClick,
      ) {
        Icon(
          imageVector = Icons.Filled.Pause,
          contentDescription = "Pause",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun HudGlassStatPill(
  icon: @Composable () -> Unit,
  text: String,
) {
  Row(
    modifier =
      Modifier
        .height(34.dp)
        .clip(RoundedCornerShape(50))
        .background(Brush.verticalGradient(listOf(Color(0xDD0D1E4D), Color(0xDD070E28))))
        .border(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.72f), RoundedCornerShape(50))
        .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    icon()
    Text(
      text = text,
      color = Color.White,
      fontSize = 12.sp,
      fontWeight = FontWeight.ExtraBold,
    )
  }
}

@Composable
private fun HudCircularNeonButton(
  testTag: String,
  activeGlow: Boolean,
  borderColor: Color,
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .size(48.dp)
        .shadow(if (activeGlow) 12.dp else 6.dp, CircleShape, ambientColor = borderColor, spotColor = borderColor)
        .clip(CircleShape)
        .background(
          Brush.radialGradient(
            colors =
              if (activeGlow) listOf(Color(0xFF1D4ED8), Color(0xFF0B183B))
              else listOf(Color(0xFF13265A), Color(0xFF070F26)),
          )
        )
        .border(if (activeGlow) 2.2.dp else 1.6.dp, borderColor, CircleShape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    content()
  }
}

@Composable
private fun InGameSoundControlPanel(
  settings: GameSettingsEntity,
  onMusicVolumeChange: (Float) -> Unit,
  onSfxVolumeChange: (Float) -> Unit,
  onToggleMuteAll: (Boolean) -> Unit,
  onLower10: () -> Unit,
  onRaise10: () -> Unit,
  onClose: () -> Unit,
) {
  val musicPct = (settings.musicVolume.coerceIn(0f, 1f) * 100f).roundToInt()
  val sfxPct = (settings.sfxVolume.coerceIn(0f, 1f) * 100f).roundToInt()

  Box(
    modifier =
      Modifier
        .width(288.dp)
        .shadow(
          elevation = 20.dp,
          shape = RoundedCornerShape(20.dp),
          ambientColor = Color(0xFF00D4FF),
          spotColor = Color(0xFFA855F7),
        )
        .clip(RoundedCornerShape(20.dp))
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xEA0C1B44), Color(0xEE090F2D), Color(0xEE13092D)),
          )
        )
        .border(
          width = 2.dp,
          brush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF6366F1), Color(0xFFD946EF))),
          shape = RoundedCornerShape(20.dp),
        )
        // Consume touches inside panel so SurfaceView below does not receive stray input
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        )
        .testTag("in_game_sound_panel"),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      // Header: 3D Speaker Icon + Sound Control + Red 3D Close Button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))))
                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.VolumeUp,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = "Sound Control",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }

        // Red 3D circular Close X button (48dp touch area)
        Box(
          modifier =
            Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onClose)
              .testTag("sound_panel_close_button"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier
                .size(34.dp)
                .shadow(6.dp, CircleShape, ambientColor = Color(0xFFFF2A54), spotColor = Color(0xFFFF2A54))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFF5C7C), Color(0xFFD90429))))
                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Close Sound Control",
              tint = Color.White,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      HorizontalDivider(color = Color(0xFF38BDF8).copy(alpha = 0.25f), thickness = 1.dp)

      // 1. Music Volume row + glowing Cyan 3D slider
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.MusicNote, contentDescription = "Music Volume", tint = Color(0xFFE0F2FE), modifier = Modifier.size(20.dp))
            Text("Music Volume", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
          Text(
            text = "$musicPct%",
            color = Color(0xFFFFD166),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.testTag("sound_panel_music_pct"),
          )
        }
        Neon3dSoundSlider(
          value = settings.musicVolume,
          trackColors = listOf(Color(0xFF00B4FF), Color(0xFF38BDF8)),
          glowColor = Color(0xFF00E5FF),
          testTag = "sound_panel_music_slider",
          onValueChange = onMusicVolumeChange,
        )
      }

      // 2. SFX Volume row + glowing Purple/Magenta 3D slider
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "SFX Volume", tint = Color(0xFFF3E8FF), modifier = Modifier.size(20.dp))
            Text("SFX Volume", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
          Text(
            text = "$sfxPct%",
            color = Color(0xFFFFD166),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.testTag("sound_panel_sfx_pct"),
          )
        }
        Neon3dSoundSlider(
          value = settings.sfxVolume,
          trackColors = listOf(Color(0xFFA855F7), Color(0xFFE879F9)),
          glowColor = Color(0xFFD946EF),
          testTag = "sound_panel_sfx_slider",
          onValueChange = onSfxVolumeChange,
        )
      }

      // 3. Mute All row + glossy 3D pill toggle
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = "Mute All",
            tint = Color(0xFFFF4D6D),
            modifier = Modifier.size(20.dp),
          )
          Text("Mute All", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        MutePillToggle(
          checked = settings.mutedAll,
          onToggle = { onToggleMuteAll(!settings.mutedAll) },
          modifier = Modifier.testTag("sound_panel_mute_switch"),
        )
      }

      // 4. Quick Sound Buttons: Blue Lower (-10%) & Green Raise (+10%)
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        QuickSound3dButton(
          label = "Lower",
          isRaise = false,
          topColor = Color(0xFF38BDF8),
          bottomColor = Color(0xFF1D4ED8),
          borderColor = Color(0xFF7DD3FC),
          modifier = Modifier.weight(1f).testTag("sound_panel_lower_button"),
          onClick = onLower10,
        )
        QuickSound3dButton(
          label = "Raise",
          isRaise = true,
          topColor = Color(0xFF4ADE80),
          bottomColor = Color(0xFF15803D),
          borderColor = Color(0xFF86EFAC),
          modifier = Modifier.weight(1f).testTag("sound_panel_raise_button"),
          onClick = onRaise10,
        )
      }
    }
  }
}

@Composable
private fun Neon3dSoundSlider(
  value: Float,
  trackColors: List<Color>,
  glowColor: Color,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  val clamped = value.coerceIn(0f, 1f)
  var widthPx by remember { mutableIntStateOf(1) }
  val padPx = with(LocalDensity.current) { 11.dp.toPx() }
  val latestOnChange by rememberUpdatedState(onValueChange)

  fun ratioForX(x: Float): Float {
    val trackW = (widthPx.toFloat() - padPx * 2f).coerceAtLeast(1f)
    return ((x - padPx) / trackW).coerceIn(0f, 1f)
  }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(26.dp)
        .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
        .pointerInput(padPx) {
          detectTapGestures { offset ->
            latestOnChange(ratioForX(offset.x))
          }
        }
        .pointerInput(padPx) {
          detectHorizontalDragGestures { change, _ ->
            change.consume()
            latestOnChange(ratioForX(change.position.x))
          }
        }
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val pad = 11.dp.toPx()
      val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
      val cy = size.height * 0.5f
      val trackH = 8.dp.toPx()
      val thumbX = pad + trackW * clamped

      // Dark inset groove
      drawRoundRect(
        color = Color(0xFF161D3A),
        topLeft = Offset(pad, cy - trackH * 0.5f),
        size = Size(trackW, trackH),
        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f),
      )

      // Outer neon glow behind active portion
      if (clamped > 0.01f) {
        drawRoundRect(
          color = glowColor.copy(alpha = 0.36f),
          topLeft = Offset(pad - 1.dp.toPx(), cy - trackH * 0.85f),
          size = Size((thumbX - pad) + 2.dp.toPx(), trackH * 1.7f),
          cornerRadius = CornerRadius(trackH, trackH),
        )
        drawRoundRect(
          brush = Brush.horizontalGradient(trackColors, startX = pad, endX = thumbX),
          topLeft = Offset(pad, cy - trackH * 0.5f),
          size = Size(thumbX - pad, trackH),
          cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f),
        )
      }

      // 3D glowing orb thumb
      val orbR = 9.5.dp.toPx()
      drawCircle(color = glowColor.copy(alpha = 0.45f), radius = orbR + 3.dp.toPx(), center = Offset(thumbX, cy))
      drawCircle(color = glowColor, radius = orbR, center = Offset(thumbX, cy))
      drawCircle(
        brush = Brush.radialGradient(listOf(Color.White, trackColors.last()), center = Offset(thumbX - 2.dp.toPx(), cy - 2.dp.toPx())),
        radius = orbR - 2.dp.toPx(),
        center = Offset(thumbX, cy),
      )
    }
  }
}

@Composable
private fun MutePillToggle(
  checked: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .height(48.dp)
        .clip(RoundedCornerShape(50))
        .clickable(onClick = onToggle),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .width(74.dp)
          .height(30.dp)
          .clip(RoundedCornerShape(50))
          .background(
            if (checked) Brush.horizontalGradient(listOf(Color(0xFF991B1B), Color(0xFFDC2626)))
            else Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF475569)))
          )
          .border(1.dp, if (checked) Color(0xFFFF6B86) else Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
          .padding(horizontal = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (checked) {
          Text("ON", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 6.dp))
          Box(
            modifier =
              Modifier
                .size(22.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
          )
        } else {
          Box(
            modifier =
              Modifier
                .size(22.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
          )
          Text("OFF", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 6.dp))
        }
      }
    }
  }
}

@Composable
private fun QuickSound3dButton(
  label: String,
  isRaise: Boolean,
  topColor: Color,
  bottomColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      modifier
        .height(48.dp)
        .shadow(8.dp, RoundedCornerShape(50), ambientColor = topColor, spotColor = topColor)
        .clip(RoundedCornerShape(50))
        .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
        .border(1.5.dp, borderColor, RoundedCornerShape(50))
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = if (isRaise) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
        contentDescription = label,
        tint = Color.White,
        modifier = Modifier.size(19.dp),
      )
      if (isRaise) {
        Icon(
          imageVector = Icons.Filled.ArrowUpward,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(14.dp),
        )
      }
      Text(
        text = label,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold,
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
