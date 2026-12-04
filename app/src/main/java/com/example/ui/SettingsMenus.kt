package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.GameSettingsEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.model.ControlLayoutConfig
import com.example.game.model.GraphicsQuality
import com.example.ui.theme.*

@Composable
fun AudioSettingsScreen(
  progress: PlayerProgressEntity,
  settings: GameSettingsEntity,
  onBack: () -> Unit,
  onUpdateVolumes: (Float, Float, Float) -> Unit,
  onTestSfx: () -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(title = "AUDIO SETTINGS", gems = progress.gems, onBack = onBack)

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      VolumeSliderCard(
        title = "Master Volume",
        value = settings.masterVolume,
        testTag = "master_volume_slider",
        onValueChange = { onUpdateVolumes(it, settings.musicVolume, settings.sfxVolume) },
      )
      VolumeSliderCard(
        title = "Music Volume (Menu, 12 Worlds & Boss)",
        value = settings.musicVolume,
        testTag = "music_volume_slider",
        onValueChange = { onUpdateVolumes(settings.masterVolume, it, settings.sfxVolume) },
      )
      VolumeSliderCard(
        title = "SFX Volume (Jump, Traps, Lasers, Doors)",
        value = settings.sfxVolume,
        testTag = "sfx_volume_slider",
        onValueChange = { onUpdateVolumes(settings.masterVolume, settings.musicVolume, it) },
      )

      Button(
        onClick = onTestSfx,
        modifier = Modifier.height(48.dp).testTag("test_sfx_button"),
        colors = ButtonDefaults.buttonColors(containerColor = DevilCyan, contentColor = ObsidianDeep),
      ) {
        Icon(Icons.Filled.VolumeUp, contentDescription = "Test Sound")
        Spacer(Modifier.width(8.dp))
        Text("TEST SOUND EFFECT", fontWeight = FontWeight.Black)
      }
    }
  }
}

@Composable
private fun VolumeSliderCard(
  title: String,
  value: Float,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = ObsidianSurface,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
        Text("${(value * 100).toInt()}%", fontWeight = FontWeight.Black, color = DevilAmber, fontSize = 14.sp)
      }
      Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        colors = SliderDefaults.colors(thumbColor = DevilCrimson, activeTrackColor = DevilCrimson),
      )
    }
  }
}

@Composable
fun GraphicsSettingsScreen(
  progress: PlayerProgressEntity,
  settings: GameSettingsEntity,
  currentQuality: GraphicsQuality,
  onBack: () -> Unit,
  onUpdateGraphics: (GraphicsQuality, Boolean) -> Unit,
  onResetProgress: () -> Unit,
) {
  BackHandler(onBack = onBack)
  var showResetConfirm by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(title = "GRAPHICS & DATA", gems = progress.gems, onBack = onBack)

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("RENDER QUALITY (60 FPS TARGET)", fontWeight = FontWeight.Black, fontSize = 12.sp, color = DevilAmber)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GraphicsQuality.entries.forEach { q ->
          val selected = q == currentQuality
          Surface(
            onClick = { onUpdateGraphics(q, settings.showGhostReplay) },
            modifier = Modifier.weight(1f).height(84.dp).testTag("quality_${q.name}"),
            shape = RoundedCornerShape(14.dp),
            color = if (selected) Color(0xFF28183A) else ObsidianSurface,
            border = BorderStroke(1.5.dp, if (selected) DevilCyan else Color.White.copy(alpha = 0.14f)),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(12.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(q.label, fontWeight = FontWeight.Black, fontSize = 15.sp, color = if (selected) DevilCyan else TextLight)
              Text(
                text =
                  when (q) {
                    GraphicsQuality.LOW -> "Max Battery • Light Particles"
                    GraphicsQuality.MEDIUM -> "Balanced • Shadows On"
                    GraphicsQuality.HIGH -> "Full Glow, Particles & Trails"
                  },
                fontSize = 11.sp,
                color = TextLight.copy(alpha = 0.72f),
              )
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Ghost Replay Runner", fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
            Text("Race against your best recorded run on cleared levels", fontSize = 11.sp, color = TextLight.copy(alpha = 0.68f))
          }
          Switch(
            checked = settings.showGhostReplay,
            onCheckedChange = { onUpdateGraphics(currentQuality, it) },
            modifier = Modifier.testTag("ghost_toggle_switch"),
          )
        }
      }

      OutlinedButton(
        onClick = { showResetConfirm = true },
        modifier = Modifier.height(48.dp).testTag("reset_save_button"),
        border = BorderStroke(1.dp, DevilCrimson),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilCrimson),
      ) {
        Icon(Icons.Filled.DeleteForever, contentDescription = "Reset Progress")
        Spacer(Modifier.width(8.dp))
        Text("RESET ALL PROGRESS", fontWeight = FontWeight.Black)
      }
    }
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      containerColor = ObsidianSurface,
      title = { Text("Reset All Save Data?", color = TextLight, fontWeight = FontWeight.Black) },
      text = { Text("This clears all 220 level records, unlocked worlds, gems, and achievements.", color = TextLight.copy(alpha = 0.8f)) },
      confirmButton = {
        Button(
          onClick = {
            showResetConfirm = false
            onResetProgress()
          },
          colors = ButtonDefaults.buttonColors(containerColor = DevilCrimson),
        ) { Text("RESET", fontWeight = FontWeight.Black) }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL", color = TextLight) }
      },
    )
  }
}

@Composable
fun ControlCustomizationScreen(
  progress: PlayerProgressEntity,
  config: ControlLayoutConfig,
  onBack: () -> Unit,
  onUpdateConfig: (ControlLayoutConfig) -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(
      title = "CUSTOMIZE CONTROLS",
      gems = progress.gems,
      onBack = onBack,
      trailingContent = {
        OutlinedButton(
          onClick = { onUpdateConfig(ControlLayoutConfig()) },
          modifier = Modifier.height(48.dp).testTag("reset_controls_button"),
          border = BorderStroke(1.dp, DevilCyan),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilCyan),
        ) {
          Text("RESET DEFAULT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      },
    )

    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Live Preview Box matching TouchController math
      Surface(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0B0816),
        border = BorderStroke(1.5.dp, DevilCyan.copy(alpha = 0.45f)),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          Text(
            text = "LIVE CONTROLLER PREVIEW",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight.copy(alpha = 0.55f),
          )
          Canvas(modifier = Modifier.fillMaxSize()) {
            val vw = size.width
            val vh = size.height
            val unit = (vh / 5.4f).coerceIn(24f, 52f) * config.buttonScale
            val pad = (vh * 0.08f).coerceAtLeast(12f)
            val lx = pad + config.leftPadOffsetX * (vw / 400f)
            val ly = vh - pad - unit + config.leftPadOffsetY * (vh / 250f)
            val alpha = config.buttonAlpha.coerceIn(0.25f, 1f)

            // LEFT / RIGHT
            drawRoundRect(
              color = Color(0xFF281F4A).copy(alpha = alpha),
              topLeft = Offset(lx, ly),
              size = Size(unit * 1.05f, unit),
              cornerRadius = CornerRadius(10f, 10f),
            )
            drawRoundRect(
              color = Color.White.copy(alpha = alpha * 0.7f),
              topLeft = Offset(lx, ly),
              size = Size(unit * 1.05f, unit),
              cornerRadius = CornerRadius(10f, 10f),
              style = Stroke(width = 2f),
            )
            val rx = lx + unit * 1.22f
            drawRoundRect(
              color = Color(0xFF281F4A).copy(alpha = alpha),
              topLeft = Offset(rx, ly),
              size = Size(unit * 1.05f, unit),
              cornerRadius = CornerRadius(10f, 10f),
            )
            drawRoundRect(
              color = Color.White.copy(alpha = alpha * 0.7f),
              topLeft = Offset(rx, ly),
              size = Size(unit * 1.05f, unit),
              cornerRadius = CornerRadius(10f, 10f),
              style = Stroke(width = 2f),
            )

            // JUMP / DASH / SLIDE
            val jSize = unit * 1.18f
            val jx = vw - pad - jSize + config.rightPadOffsetX * (vw / 400f)
            val jy = vh - pad - jSize + config.rightPadOffsetY * (vh / 250f)
            drawCircle(
              color = DevilCrimson.copy(alpha = alpha),
              radius = jSize * 0.5f,
              center = Offset(jx + jSize * 0.5f, jy + jSize * 0.5f),
            )

            val actSize = unit * 0.86f
            val dx = jx - actSize - unit * 0.24f
            val dy = jy + (jSize - actSize) * 0.45f
            drawCircle(
              color = Color(0xFF0096C7).copy(alpha = alpha),
              radius = actSize * 0.5f,
              center = Offset(dx + actSize * 0.5f, dy + actSize * 0.5f),
            )

            val sx = jx + (jSize - actSize) * 0.35f
            val sy = jy - actSize - unit * 0.2f
            drawCircle(
              color = Color(0xFF7209B7).copy(alpha = alpha),
              radius = actSize * 0.5f,
              center = Offset(sx + actSize * 0.5f, sy + actSize * 0.5f),
            )
          }
        }
      }

      // Sliders column
      Column(
        modifier = Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CompactControlSlider(
          label = "Button Size (${(config.buttonScale * 100).toInt()}%)",
          value = config.buttonScale,
          range = 0.75f..1.35f,
          onChange = { onUpdateConfig(config.copy(buttonScale = it)) },
        )
        CompactControlSlider(
          label = "Transparency (${(config.buttonAlpha * 100).toInt()}%)",
          value = config.buttonAlpha,
          range = 0.25f..1.0f,
          onChange = { onUpdateConfig(config.copy(buttonAlpha = it)) },
        )
        CompactControlSlider(
          label = "D-Pad Horizontal Offset",
          value = config.leftPadOffsetX,
          range = -30f..70f,
          onChange = { onUpdateConfig(config.copy(leftPadOffsetX = it)) },
        )
        CompactControlSlider(
          label = "D-Pad Vertical Offset",
          value = config.leftPadOffsetY,
          range = -55f..30f,
          onChange = { onUpdateConfig(config.copy(leftPadOffsetY = it)) },
        )
        CompactControlSlider(
          label = "Action Pad Horizontal Offset",
          value = config.rightPadOffsetX,
          range = -70f..30f,
          onChange = { onUpdateConfig(config.copy(rightPadOffsetX = it)) },
        )
        CompactControlSlider(
          label = "Action Pad Vertical Offset",
          value = config.rightPadOffsetY,
          range = -55f..30f,
          onChange = { onUpdateConfig(config.copy(rightPadOffsetY = it)) },
        )
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Vibration Haptics", color = TextLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          Switch(
            checked = config.hapticsEnabled,
            onCheckedChange = { onUpdateConfig(config.copy(hapticsEnabled = it)) },
            modifier = Modifier.testTag("haptics_switch"),
          )
        }
      }
    }
  }
}

@Composable
private fun CompactControlSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = ObsidianSurface,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
      Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextLight)
      Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(thumbColor = DevilAmber, activeTrackColor = DevilAmber),
      )
    }
  }
}
