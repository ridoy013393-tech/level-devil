package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.GameAudioSink
import com.example.data.db.PlayerProgressEntity
import com.example.game.model.ControlLayoutConfig
import com.example.game.model.SkinCatalog
import com.example.ui.theme.*
import kotlin.math.hypot

private enum class ControlStudioTab {
  SETTINGS,
  DRAG_EDITOR,
  TEST_CONTROLS,
}

@Composable
fun ControlCustomizationScreen(
  progress: PlayerProgressEntity,
  config: ControlLayoutConfig,
  audioSink: GameAudioSink,
  onBack: () -> Unit,
  onUpdateConfig: (ControlLayoutConfig) -> Unit,
  onSaveProfile: (String, ControlLayoutConfig) -> Unit,
  onLoadProfile: (String) -> Unit,
) {
  var activeTab by remember { mutableStateOf(ControlStudioTab.SETTINGS) }
  var activeInputs by remember { mutableStateOf<List<String>>(emptyList()) }
  val activeSkin = remember(progress.selectedSkinId) { SkinCatalog.findById(progress.selectedSkinId) }

  BackHandler {
    if (activeTab != ControlStudioTab.SETTINGS) {
      activeTab = ControlStudioTab.SETTINGS
    } else {
      onBack()
    }
  }

  if (activeTab == ControlStudioTab.DRAG_EDITOR || activeTab == ControlStudioTab.TEST_CONTROLS) {
    val labMode =
      if (activeTab == ControlStudioTab.DRAG_EDITOR) ControlLabMode.DRAG_EDITOR
      else ControlLabMode.TEST_ARENA

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
      AndroidView(
        modifier = Modifier.fillMaxSize().testTag("control_lab_surface"),
        factory = { ctx ->
          ControlLabSurfaceView(
            context = ctx,
            audioSink = audioSink,
            onLayoutDragged = { updated -> onUpdateConfig(updated) },
            onActiveInputsChanged = { labels -> activeInputs = labels },
          )
        },
        update = { view ->
          view.configure(config, activeSkin, labMode)
        },
      )

      // Floating Top Studio Bar
      Surface(
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
        shape = RoundedCornerShape(50),
        color = Color(0xDD101326),
        border = BorderStroke(1.dp, Color(0xFF00B4FF).copy(alpha = 0.7f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalIconButton(
            onClick = { activeTab = ControlStudioTab.SETTINGS },
            modifier = Modifier.size(40.dp).testTag("lab_back_button"),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = ObsidianSurface, contentColor = TextLight),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
          }

          Text(
            text = if (labMode == ControlLabMode.DRAG_EDITOR) "LAYOUT EDITOR" else "TEST CONTROLS",
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            color = Color(0xFF38BDF8),
          )

          if (labMode == ControlLabMode.DRAG_EDITOR) {
            OutlinedButton(
              onClick = {
                onUpdateConfig(
                  config.copy(
                    leftBtnDx = 0f,
                    leftBtnDy = 0f,
                    rightBtnDx = 0f,
                    rightBtnDy = 0f,
                    jumpBtnDx = 0f,
                    jumpBtnDy = 0f,
                    dashBtnDx = 0f,
                    dashBtnDy = 0f,
                    slideBtnDx = 0f,
                    slideBtnDy = 0f,
                    leftPadOffsetX = 0f,
                    leftPadOffsetY = 0f,
                    rightPadOffsetX = 0f,
                    rightPadOffsetY = 0f,
                  )
                )
              },
              modifier = Modifier.height(38.dp).testTag("reset_drag_positions_button"),
              contentPadding = PaddingValues(horizontal = 10.dp),
              border = BorderStroke(1.dp, DevilAmber),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilAmber),
            ) {
              Text("RESET POS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          } else {
            val comboText = if (activeInputs.isEmpty()) "READY (TRY MULTI-TOUCH!)" else activeInputs.joinToString(" + ")
            Surface(shape = RoundedCornerShape(50), color = Color(0xFF280B4D), border = BorderStroke(1.dp, Color(0xFFB54CFF))) {
              Text(
                text = comboText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                color = TextLight,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
              )
            }
          }

          Button(
            onClick = {
              onSaveProfile(config.activeProfile, config)
              activeTab = ControlStudioTab.SETTINGS
            },
            modifier = Modifier.height(38.dp).testTag("save_and_done_lab_button"),
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B4FF), contentColor = ObsidianDeep),
          ) {
            Text("SAVE & DONE", fontSize = 11.sp, fontWeight = FontWeight.Black)
          }
        }
      }
    }
    return
  }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(
      title = "CONTROL SETTINGS",
      gems = progress.gems,
      onBack = onBack,
      trailingContent = {
        OutlinedButton(
          onClick = { activeTab = ControlStudioTab.DRAG_EDITOR },
          modifier = Modifier.height(44.dp).testTag("open_drag_editor_button"),
          border = BorderStroke(1.dp, Color(0xFF00B4FF)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(Icons.Filled.OpenWith, contentDescription = "Drag Layout Editor", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("LAYOUT EDITOR", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Button(
          onClick = { activeTab = ControlStudioTab.TEST_CONTROLS },
          modifier = Modifier.height(44.dp).testTag("open_test_controls_button"),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB54CFF), contentColor = TextLight),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(Icons.Filled.SportsEsports, contentDescription = "Test Controls", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("TEST CONTROLS", fontWeight = FontWeight.Black, fontSize = 11.sp)
        }
        OutlinedButton(
          onClick = { onUpdateConfig(ControlLayoutConfig()) },
          modifier = Modifier.height(44.dp).testTag("restore_default_controls_button"),
          border = BorderStroke(1.dp, DevilAmber),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilAmber),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Text("RESTORE DEFAULT", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
      },
    )

    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Left Side: Scrollable Customization Controls + Profiles
      Column(
        modifier = Modifier.weight(1.18f).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Control Profiles Bar
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = ObsidianSurface,
          border = BorderStroke(1.dp, Color(0xFF00B4FF).copy(alpha = 0.35f)),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("CONTROL PROFILES", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFF38BDF8))
              TextButton(
                onClick = { onSaveProfile(config.activeProfile, config) },
                modifier = Modifier.height(32.dp).testTag("save_profile_button"),
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Icon(Icons.Filled.Save, contentDescription = "Save Profile", tint = DevilAmber, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("SAVE CURRENT", fontSize = 11.sp, color = DevilAmber, fontWeight = FontWeight.Black)
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ControlLayoutConfig.PRESET_NAMES.forEach { profileName ->
                val selected = config.activeProfile == profileName
                FilterChip(
                  selected = selected,
                  onClick = { onLoadProfile(profileName) },
                  label = { Text(profileName, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                  modifier = Modifier.testTag("profile_chip_$profileName"),
                )
              }
            }
          }
        }

        // Sliders (Size 50%-150%, Opacity 20%-100%, Spacing, Position)
        ControlStudioSlider(
          label = "Button Size (${(config.buttonScale * 100).toInt()}%)",
          value = config.buttonScale,
          range = 0.50f..1.50f,
          testTag = "slider_button_size",
          onChange = { onUpdateConfig(config.copy(buttonScale = it)) },
        )
        ControlStudioSlider(
          label = "Button Opacity (${(config.buttonAlpha * 100).toInt()}%)",
          value = config.buttonAlpha,
          range = 0.20f..1.00f,
          testTag = "slider_button_opacity",
          onChange = { onUpdateConfig(config.copy(buttonAlpha = it)) },
        )
        ControlStudioSlider(
          label = "Button Spacing (${(config.buttonSpacing * 100).toInt()}%)",
          value = config.buttonSpacing,
          range = 0.75f..1.45f,
          testTag = "slider_button_spacing",
          onChange = { onUpdateConfig(config.copy(buttonSpacing = it)) },
        )
        ControlStudioSlider(
          label = "Vertical Position (${config.leftPadOffsetY.toInt()})",
          value = config.leftPadOffsetY,
          range = -80f..40f,
          testTag = "slider_button_position",
          onChange = { onUpdateConfig(config.copy(leftPadOffsetY = it, rightPadOffsetY = it)) },
        )

        // All Required Feature Toggles
        ControlStudioToggle("Left-Handed Layout (Mirror Pads)", config.leftHanded, "toggle_left_handed") {
          onUpdateConfig(config.copy(leftHanded = it))
        }
        ControlStudioToggle("Virtual Joystick Mode", config.virtualJoystick, "toggle_virtual_joystick") {
          onUpdateConfig(config.copy(virtualJoystick = it))
        }
        ControlStudioToggle("Vibration Feedback", config.hapticsEnabled, "toggle_vibration") {
          onUpdateConfig(config.copy(hapticsEnabled = it))
        }
        ControlStudioToggle("Double Jump", config.doubleJumpEnabled, "toggle_double_jump") {
          onUpdateConfig(config.copy(doubleJumpEnabled = it))
        }
        ControlStudioToggle("Dash Ability & Button", config.dashEnabled, "toggle_dash") {
          onUpdateConfig(config.copy(dashEnabled = it))
        }
        ControlStudioToggle("Slide Ability & Button", config.slideEnabled, "toggle_slide") {
          onUpdateConfig(config.copy(slideEnabled = it))
        }
        ControlStudioToggle("Auto Jump (Gaps & Walls)", config.autoJumpEnabled, "toggle_auto_jump") {
          onUpdateConfig(config.copy(autoJumpEnabled = it))
        }
      }

      // Right Side: Neon Live Controller Preview matching reference screenshot
      Surface(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A0817),
        border = BorderStroke(1.5.dp, Color(0xFF00B4FF).copy(alpha = 0.55f)),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          Column(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "LIVE CONTROLLER PREVIEW",
              fontSize = 11.sp,
              fontWeight = FontWeight.Black,
              color = Color(0xFF38BDF8),
            )
            Text(
              text = "${config.activeProfile} • ${if (config.leftHanded) "Left-Handed" else "Right-Handed"} • ${if (config.virtualJoystick) "Joystick" else "Dual D-Pad"}",
              fontSize = 10.sp,
              color = TextLight.copy(alpha = 0.65f),
            )
          }

          LiveControllerPreviewCanvas(
            config = config,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}

@Composable
private fun LiveControllerPreviewCanvas(config: ControlLayoutConfig, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val vw = size.width
    val vh = size.height
    val unit = (vh / 6.2f).coerceIn(28f, 64f) * config.buttonScale
    val pad = (vh * 0.08f).coerceAtLeast(14f)
    val sx = vw / 960f
    val sy = vh / 540f
    val sp = config.buttonSpacing
    val alpha = config.buttonAlpha.coerceIn(0.20f, 1.0f)

    val dpadCx =
      if (!config.leftHanded) pad + unit * 1.15f + config.leftPadOffsetX * sx
      else vw - pad - unit * 1.15f - config.leftPadOffsetX * sx
    val dpadCy = vh - pad - unit * 0.72f + config.leftPadOffsetY * sy

    val neonBlue = Color(0xFF00B4FF)
    val neonPurple = Color(0xFFB54CFF)

    if (config.virtualJoystick) {
      val jRad = (unit * 0.88f).coerceIn(24f, 68f)
      drawNeonCircle(Offset(dpadCx, dpadCy), jRad, Color(0xFF0A1024), neonBlue, alpha)
      drawCircle(Color(0xFF1964A8).copy(alpha = alpha), radius = jRad * 0.38f, center = Offset(dpadCx, dpadCy))
    } else {
      val moveR = unit * 0.48f
      val halfGap = unit * 0.96f * 0.62f * sp
      val lPos = Offset(dpadCx - halfGap + config.leftBtnDx * sx, dpadCy + config.leftBtnDy * sy)
      val rPos = Offset(dpadCx + halfGap + config.rightBtnDx * sx, dpadCy + config.rightBtnDy * sy)
      val outerR = hypot(rPos.x - lPos.x, rPos.y - lPos.y) * 0.5f + moveR * 1.35f
      drawCircle(Color(0xFF8AC7FF).copy(alpha = alpha * 0.25f), radius = outerR, center = Offset((lPos.x + rPos.x) * 0.5f, (lPos.y + rPos.y) * 0.5f), style = Stroke(width = 1.5f))
      drawNeonCircle(lPos, moveR, Color(0xFF0A1024), neonBlue, alpha)
      drawPreviewArrow(lPos, moveR * 0.36f, -1, alpha)
      drawNeonCircle(rPos, moveR, Color(0xFF0A1024), neonBlue, alpha)
      drawPreviewArrow(rPos, moveR * 0.36f, 1, alpha)
    }

    val jumpR = unit * 0.58f
    val actR = unit * 0.41f
    val dirSign = if (!config.leftHanded) -1f else 1f
    val jumpBaseX =
      if (!config.leftHanded) vw - pad - jumpR * 1.12f + config.rightPadOffsetX * sx
      else pad + jumpR * 1.12f - config.rightPadOffsetX * sx
    val jumpBaseY = vh - pad - jumpR * 1.12f + config.rightPadOffsetY * sy

    val jCenter = Offset(jumpBaseX + config.jumpBtnDx * sx, jumpBaseY + config.jumpBtnDy * sy)
    drawNeonCircle(jCenter, jumpR, Color(0xFF280B4D), neonPurple, alpha)
    drawPreviewUpArrow(jCenter, jumpR * 0.36f, alpha)

    if (config.dashEnabled) {
      val dashDist = (jumpR + actR + unit * 0.16f) * sp
      val dCenter = Offset(jumpBaseX + config.dashBtnDx * sx, jumpBaseY - dashDist + config.dashBtnDy * sy)
      drawNeonCircle(dCenter, actR, Color(0xFF0A1024), neonBlue, alpha)
    }
    if (config.slideEnabled) {
      val slideDist = (jumpR + actR + unit * 0.18f) * sp * dirSign
      val sCenter = Offset(jumpBaseX + slideDist + config.slideBtnDx * sx, jumpBaseY + unit * 0.08f + config.slideBtnDy * sy)
      drawNeonCircle(sCenter, actR, Color(0xFF0A1024), neonBlue, alpha)
    }
  }
}

private fun DrawScope.drawNeonCircle(center: Offset, radius: Float, fill: Color, neon: Color, alpha: Float) {
  drawCircle(neon.copy(alpha = alpha * 0.28f), radius = radius + 3f, center = center, style = Stroke(width = 6f))
  drawCircle(fill.copy(alpha = alpha * 0.85f), radius = radius, center = center)
  drawCircle(neon.copy(alpha = alpha), radius = radius, center = center, style = Stroke(width = 2.2f))
}

private fun DrawScope.drawPreviewArrow(c: Offset, s: Float, dir: Int, alpha: Float) {
  val p = Path().apply {
    moveTo(c.x + dir * s, c.y)
    lineTo(c.x - dir * s * 0.8f, c.y - s * 0.85f)
    lineTo(c.x - dir * s * 0.8f, c.y + s * 0.85f)
    close()
  }
  drawPath(p, Color.White.copy(alpha = alpha))
}

private fun DrawScope.drawPreviewUpArrow(c: Offset, s: Float, alpha: Float) {
  val p = Path().apply {
    moveTo(c.x, c.y - s * 0.9f)
    lineTo(c.x + s * 0.95f, c.y + s * 0.7f)
    lineTo(c.x - s * 0.95f, c.y + s * 0.7f)
    close()
  }
  drawPath(p, Color.White.copy(alpha = alpha))
}

@Composable
private fun ControlStudioSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  testTag: String,
  onChange: (Float) -> Unit,
) {
  Surface(shape = RoundedCornerShape(12.dp), color = ObsidianSurface) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
      Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextLight)
      Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange,
        valueRange = range,
        modifier = Modifier.testTag(testTag),
        colors = SliderDefaults.colors(thumbColor = Color(0xFF00B4FF), activeTrackColor = Color(0xFF00B4FF)),
      )
    }
  }
}

@Composable
private fun ControlStudioToggle(
  label: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Surface(shape = RoundedCornerShape(12.dp), color = ObsidianSurface) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextLight)
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}
