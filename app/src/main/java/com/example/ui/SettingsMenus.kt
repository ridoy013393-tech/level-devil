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
import com.example.data.db.GameSettingsEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.model.GraphicsQuality
import com.example.ui.theme.*

@Composable
fun AudioSettingsScreen(
  progress: PlayerProgressEntity,
  settings: GameSettingsEntity,
  onBack: () -> Unit,
  onUpdateVolumes: (Float, Float, Float) -> Unit,
  onToggleBgm: (Boolean) -> Unit,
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
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Background Music (BGM)", fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
            Text(
              if (settings.bgmEnabled) "Menu & World music enabled" else "Off by default — only walking, jump & gameplay SFX play",
              fontSize = 11.sp,
              color = TextLight.copy(alpha = 0.68f),
            )
          }
          Switch(
            checked = settings.bgmEnabled,
            onCheckedChange = onToggleBgm,
            modifier = Modifier.testTag("bgm_toggle_switch"),
          )
        }
      }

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
        title = "SFX Volume (Walk, Jump, Traps, Doors)",
        value = settings.sfxVolume,
        testTag = "sfx_volume_slider",
        onValueChange = { onUpdateVolumes(settings.masterVolume, settings.musicVolume, it) },
      )

      Button(
        onClick = onTestSfx,
        modifier = Modifier.height(48.dp).testTag("test_sfx_button"),
        colors = ButtonDefaults.buttonColors(containerColor = DevilCyan, contentColor = ObsidianDeep),
      ) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Test Sound")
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
