package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.db.LevelRecordEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.levels.LevelCatalog
import com.example.game.model.CharacterSkin
import com.example.game.model.SkinCatalog
import com.example.game.model.WorldTheme
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.delay

private fun DrawScope.drawCartoonDevil(
  skin: CharacterSkin,
  cx: Float,
  bottomY: Float,
  charSize: Float,
  facing: Int = 1,
  walkPhase: Float = 0f,
  isAirborne: Boolean = false,
  isBlinking: Boolean = false,
) {
  val bodyW = charSize * 0.66f
  val bodyH = charSize * 0.60f
  val stride = if (isAirborne) 0.35f else sin(walkPhase)
  val bounce = if (isAirborne) 0f else abs(sin(walkPhase)) * (charSize * 0.055f)
  val bodyLeft = cx - bodyW * 0.5f
  val bodyTop = bottomY - charSize * 0.19f - bodyH - bounce
  val bodyBottom = bodyTop + bodyH
  val limbColor = Color(skin.bodyColorBottom)
  val topColor = Color(skin.bodyColorTop)
  val borderColor = Color(skin.borderColor)
  val hornColor = Color(skin.hornColor)
  val dir = facing.toFloat()

  // 1. Wagging cartoon devil tail
  val tailWag = sin(walkPhase * 1.4f) * charSize * 0.06f
  val tailStartX = cx - dir * bodyW * 0.42f
  val tailStartY = bodyBottom - bodyH * 0.28f
  val tailMidX = tailStartX - dir * bodyW * 0.36f
  val tailMidY = tailStartY - bodyH * 0.14f + tailWag
  val tailTipX = tailStartX - dir * bodyW * 0.50f
  val tailTipY = tailStartY - bodyH * 0.34f + tailWag
  val tailPath =
    Path().apply {
      moveTo(tailStartX, tailStartY)
      quadraticTo(tailMidX, tailMidY + bodyH * 0.12f, tailTipX, tailTipY)
    }
  drawPath(tailPath, color = limbColor, style = Stroke(width = charSize * 0.065f, cap = StrokeCap.Round))
  val arrowPath =
    Path().apply {
      moveTo(tailTipX - dir * charSize * 0.08f, tailTipY - charSize * 0.05f)
      lineTo(tailTipX + dir * charSize * 0.03f, tailTipY - charSize * 0.02f)
      lineTo(tailTipX - dir * charSize * 0.01f, tailTipY + charSize * 0.08f)
      close()
    }
  drawPath(arrowPath, color = hornColor)

  // 2. Back cartoon arm
  val backArmAngle = -stride * charSize * 0.14f
  val backShoulderX = cx - dir * bodyW * 0.34f
  val backShoulderY = bodyTop + bodyH * 0.56f
  val backHandX = backShoulderX - dir * charSize * 0.08f + backArmAngle
  val backHandY = if (isAirborne) backShoulderY - charSize * 0.14f else backShoulderY + charSize * 0.15f
  drawLine(
    color = limbColor,
    start = Offset(backShoulderX, backShoulderY),
    end = Offset(backHandX, backHandY),
    strokeWidth = charSize * 0.08f,
    cap = StrokeCap.Round,
  )
  drawCircle(color = topColor, radius = charSize * 0.055f, center = Offset(backHandX, backHandY))

  // 3. Cartoon walking legs + cute little boots
  val legSwing = stride * charSize * 0.16f
  val leftLift = if (isAirborne) charSize * 0.06f else (-stride).coerceAtLeast(0f) * charSize * 0.07f
  val rightLift = if (isAirborne) charSize * 0.04f else stride.coerceAtLeast(0f) * charSize * 0.07f
  val hipY = bodyBottom - charSize * 0.03f
  val footA_X = cx - bodyW * 0.19f - legSwing
  val footA_Y = bottomY - charSize * 0.035f - leftLift
  val footB_X = cx + bodyW * 0.19f + legSwing
  val footB_Y = bottomY - charSize * 0.035f - rightLift

  drawLine(
    color = limbColor,
    start = Offset(cx - bodyW * 0.17f, hipY),
    end = Offset(footA_X, footA_Y),
    strokeWidth = charSize * 0.095f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = limbColor,
    start = Offset(cx + bodyW * 0.17f, hipY),
    end = Offset(footB_X, footB_Y),
    strokeWidth = charSize * 0.095f,
    cap = StrokeCap.Round,
  )
  // Cute boots
  val bootW = charSize * 0.14f
  val bootH = charSize * 0.075f
  drawRoundRect(
    color = borderColor,
    topLeft = Offset(footA_X - bootW * 0.45f + dir * bootW * 0.12f, footA_Y - bootH * 0.4f),
    size = Size(bootW, bootH),
    cornerRadius = CornerRadius(bootH * 0.5f, bootH * 0.5f),
  )
  drawRoundRect(
    color = borderColor,
    topLeft = Offset(footB_X - bootW * 0.45f + dir * bootW * 0.12f, footB_Y - bootH * 0.4f),
    size = Size(bootW, bootH),
    cornerRadius = CornerRadius(bootH * 0.5f, bootH * 0.5f),
  )

  // 4. Curved Cartoon Devil Horns
  val leftHorn =
    Path().apply {
      moveTo(bodyLeft + bodyW * 0.16f, bodyTop + bodyH * 0.10f)
      quadraticTo(bodyLeft - bodyW * 0.02f, bodyTop - bodyH * 0.18f, bodyLeft + bodyW * 0.06f, bodyTop - bodyH * 0.34f)
      quadraticTo(bodyLeft + bodyW * 0.24f, bodyTop - bodyH * 0.16f, bodyLeft + bodyW * 0.34f, bodyTop + bodyH * 0.04f)
      close()
    }
  val rightHorn =
    Path().apply {
      moveTo(bodyLeft + bodyW * 0.84f, bodyTop + bodyH * 0.10f)
      quadraticTo(bodyLeft + bodyW * 1.02f, bodyTop - bodyH * 0.18f, bodyLeft + bodyW * 0.94f, bodyTop - bodyH * 0.34f)
      quadraticTo(bodyLeft + bodyW * 0.76f, bodyTop - bodyH * 0.16f, bodyLeft + bodyW * 0.66f, bodyTop + bodyH * 0.04f)
      close()
    }
  drawPath(leftHorn, hornColor)
  drawPath(rightHorn, hornColor)

  // 5. Rounded Chibi Cartoon Body + Outline + Glossy Highlight
  drawRoundRect(
    brush = Brush.verticalGradient(listOf(topColor, limbColor), startY = bodyTop, endY = bodyBottom),
    topLeft = Offset(bodyLeft, bodyTop),
    size = Size(bodyW, bodyH),
    cornerRadius = CornerRadius(bodyW * 0.32f, bodyW * 0.32f),
  )
  drawRoundRect(
    color = borderColor,
    topLeft = Offset(bodyLeft, bodyTop),
    size = Size(bodyW, bodyH),
    cornerRadius = CornerRadius(bodyW * 0.32f, bodyW * 0.32f),
    style = Stroke(width = (charSize * 0.036f).coerceAtLeast(1.4f)),
  )
  drawOval(
    color = Color.White.copy(alpha = 0.18f),
    topLeft = Offset(bodyLeft + bodyW * 0.16f, bodyTop + bodyH * 0.09f),
    size = Size(bodyW * 0.30f, bodyH * 0.14f),
  )

  // 6. Big Expressive Cartoon Eyes & Mouth
  val lookOff = dir * bodyW * 0.07f
  val eyeY = bodyTop + bodyH * 0.43f
  val leftEyeX = cx - bodyW * 0.18f + lookOff
  val rightEyeX = cx + bodyW * 0.18f + lookOff
  val eyeColor = Color(skin.eyeColor)

  if (isBlinking) {
    val lineW = bodyW * 0.16f
    drawLine(eyeColor, Offset(leftEyeX - lineW * 0.5f, eyeY), Offset(leftEyeX + lineW * 0.5f, eyeY), strokeWidth = charSize * 0.045f, cap = StrokeCap.Round)
    drawLine(eyeColor, Offset(rightEyeX - lineW * 0.5f, eyeY), Offset(rightEyeX + lineW * 0.5f, eyeY), strokeWidth = charSize * 0.045f, cap = StrokeCap.Round)
  } else {
    val eyeR = bodyW * 0.125f
    drawCircle(eyeColor, radius = eyeR, center = Offset(leftEyeX, eyeY))
    drawCircle(eyeColor, radius = eyeR, center = Offset(rightEyeX, eyeY))
    val pupilR = eyeR * 0.52f
    val pupilOff = dir * eyeR * 0.24f
    drawCircle(Color(0xFF140B1C), radius = pupilR, center = Offset(leftEyeX + pupilOff, eyeY))
    drawCircle(Color(0xFF140B1C), radius = pupilR, center = Offset(rightEyeX + pupilOff, eyeY))
    drawCircle(Color.White, radius = pupilR * 0.42f, center = Offset(leftEyeX + pupilOff - pupilR * 0.28f, eyeY - pupilR * 0.34f))
    drawCircle(Color.White, radius = pupilR * 0.42f, center = Offset(rightEyeX + pupilOff - pupilR * 0.28f, eyeY - pupilR * 0.34f))
  }

  // Cute cartoon smile / surprised 'O' when jumping
  val mouthCx = cx + lookOff * 1.1f
  val mouthCy = bodyTop + bodyH * 0.67f
  if (isAirborne) {
    drawCircle(Color(0xFF140B1C), radius = bodyW * 0.075f, center = Offset(mouthCx, mouthCy))
  } else {
    val smilePath =
      Path().apply {
        moveTo(mouthCx - bodyW * 0.13f, mouthCy - bodyH * 0.02f)
        quadraticTo(mouthCx, mouthCy + bodyH * 0.10f, mouthCx + bodyW * 0.13f, mouthCy - bodyH * 0.02f)
      }
    drawPath(smilePath, color = Color(0xFF140B1C), style = Stroke(width = (charSize * 0.038f).coerceAtLeast(1.5f), cap = StrokeCap.Round))
  }

  // 7. Front swinging cartoon arm
  val frontArmSwing = stride * charSize * 0.14f
  val frontShoulderX = cx + dir * bodyW * 0.26f
  val frontShoulderY = bodyTop + bodyH * 0.58f
  val frontHandX = frontShoulderX + dir * charSize * 0.05f + frontArmSwing
  val frontHandY = if (isAirborne) frontShoulderY - charSize * 0.15f else frontShoulderY + charSize * 0.14f
  drawLine(
    color = topColor,
    start = Offset(frontShoulderX, frontShoulderY),
    end = Offset(frontHandX, frontHandY),
    strokeWidth = charSize * 0.085f,
    cap = StrokeCap.Round,
  )
  drawCircle(color = hornColor, radius = charSize * 0.058f, center = Offset(frontHandX, frontHandY))
}

@Composable
fun DevilCharacterPreview(
  skin: CharacterSkin,
  modifier: Modifier = Modifier,
  bobOffset: Float = 0f,
) {
  Canvas(modifier = modifier) {
    val charSize = minOf(size.width, size.height) * 0.80f
    drawCartoonDevil(
      skin = skin,
      cx = size.width * 0.5f,
      bottomY = size.height * 0.88f + bobOffset,
      charSize = charSize,
      facing = 1,
      walkPhase = 0f,
      isAirborne = false,
      isBlinking = false,
    )
  }
}

private data class MiniDustPuff(
  var xNorm: Float,
  var yOffset: Float,
  var vx: Float,
  var vy: Float,
  var life: Float,
)

@Composable
fun CartoonWalkingStage(
  skin: CharacterSkin,
  onWalkStep: (Int) -> Unit,
  onJumpTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  var isResumed by remember { mutableStateOf(true) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isResumed = true
        Lifecycle.Event.ON_PAUSE -> isResumed = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val onWalkStepLatest by rememberUpdatedState(onWalkStep)
  var posNorm by remember { mutableFloatStateOf(0.28f) }
  var facing by remember { mutableIntStateOf(1) }
  var walkPhase by remember { mutableFloatStateOf(0f) }
  var hopY by remember { mutableFloatStateOf(0f) }
  var hopVel by remember { mutableFloatStateOf(0f) }
  var blinkTimer by remember { mutableFloatStateOf(2.1f) }
  val puffs = remember { mutableStateListOf<MiniDustPuff>() }

  LaunchedEffect(isResumed) {
    if (!isResumed) return@LaunchedEffect
    var lastNs = 0L
    var lastStepIdx = floor(walkPhase / PI).toInt()
    while (true) {
      withFrameNanos { nowNs ->
        val dt = if (lastNs == 0L) 0.016f else ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNs = nowNs

        posNorm += facing * 0.24f * dt
        if (posNorm >= 0.80f) {
          posNorm = 0.80f
          facing = -1
        } else if (posNorm <= 0.20f) {
          posNorm = 0.20f
          facing = 1
        }

        walkPhase += dt * 10.5f

        if (hopY > 0f || hopVel > 0f) {
          hopY += hopVel * dt
          hopVel -= 580f * dt
          if (hopY <= 0f) {
            hopY = 0f
            hopVel = 0f
            puffs.add(MiniDustPuff(posNorm - 0.04f, 0f, -0.10f, 18f, 0.34f))
            puffs.add(MiniDustPuff(posNorm + 0.04f, 0f, 0.10f, 18f, 0.34f))
            onWalkStepLatest(lastStepIdx + 1)
          }
        }

        val stepIdx = floor(walkPhase / PI).toInt()
        if (stepIdx != lastStepIdx) {
          lastStepIdx = stepIdx
          if (hopY <= 1f) {
            puffs.add(MiniDustPuff(posNorm - facing * 0.03f, 0f, -facing * 0.12f, 14f, 0.28f))
            onWalkStepLatest(stepIdx)
          }
        }

        blinkTimer -= dt
        if (blinkTimer <= -0.14f) {
          blinkTimer = 2.4f + ((walkPhase % 1.8f))
        }

        val it = puffs.listIterator()
        while (it.hasNext()) {
          val pf = it.next()
          pf.life -= dt
          if (pf.life <= 0f) {
            it.remove()
          } else {
            pf.xNorm += pf.vx * dt
            pf.yOffset += pf.vy * dt
          }
        }
      }
    }
  }

  Surface(
    modifier =
      modifier
        .clip(RoundedCornerShape(18.dp))
        .clickable {
          if (hopY <= 2f) {
            hopVel = 185f
            onJumpTap()
          }
        }
        .testTag("home_walking_stage"),
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFF150E28),
    border = BorderStroke(1.2.dp, DevilCrimson.copy(alpha = 0.45f)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val groundY = h * 0.78f

      // Sky gradient
      drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF21123B), Color(0xFF140C24))),
        size = Size(w, groundY),
      )

      // Twinkling cartoon stars + crescent moon
      drawCircle(Color(0xFFFFE599).copy(alpha = 0.85f), radius = minOf(w, h) * 0.075f, center = Offset(w * 0.80f, h * 0.22f))
      drawCircle(Color(0xFF21123B), radius = minOf(w, h) * 0.062f, center = Offset(w * 0.83f, h * 0.20f))
      drawCircle(Color.White.copy(alpha = 0.55f), radius = 1.6.dp.toPx(), center = Offset(w * 0.18f, h * 0.20f))
      drawCircle(Color.White.copy(alpha = 0.42f), radius = 1.3.dp.toPx(), center = Offset(w * 0.44f, h * 0.14f))
      drawCircle(Color.White.copy(alpha = 0.50f), radius = 1.5.dp.toPx(), center = Offset(w * 0.62f, h * 0.28f))

      // Mini platform ground + neon edge trim
      drawRect(
        color = Color(0xFF2B1C47),
        topLeft = Offset(0f, groundY),
        size = Size(w, h - groundY),
      )
      drawRect(
        color = DevilCrimson,
        topLeft = Offset(0f, groundY),
        size = Size(w, 3.dp.toPx()),
      )

      // Shadow under cartoon hero
      val charX = w * posNorm
      val shadowScale = (1f - (hopY / 50f)).coerceIn(0.45f, 1f)
      drawOval(
        color = Color.Black.copy(alpha = 0.42f * shadowScale),
        topLeft = Offset(charX - 14.dp.toPx() * shadowScale, groundY - 2.dp.toPx()),
        size = Size(28.dp.toPx() * shadowScale, 5.dp.toPx()),
      )

      // Step dust puffs
      for (pf in puffs) {
        val alpha = (pf.life / 0.34f).coerceIn(0f, 1f)
        drawCircle(
          color = Color(0xFFD9CFFF).copy(alpha = alpha * 0.65f),
          radius = 3.2.dp.toPx() * alpha,
          center = Offset(w * pf.xNorm, groundY - 3.dp.toPx() - pf.yOffset),
        )
      }

      // Small cute walking cartoon character
      val charSize = (h * 0.43f).coerceIn(34.dp.toPx(), 48.dp.toPx())
      drawCartoonDevil(
        skin = skin,
        cx = charX,
        bottomY = groundY - hopY,
        charSize = charSize,
        facing = facing,
        walkPhase = walkPhase,
        isAirborne = hopY > 2f,
        isBlinking = blinkTimer < 0f,
      )
    }
  }
}

@Composable
fun ScreenTopBar(
  title: String,
  gems: Int,
  onBack: () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      FilledTonalIconButton(
        onClick = onBack,
        modifier = Modifier.size(48.dp).testTag("back_button"),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = ObsidianSurface, contentColor = TextLight),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Black,
        color = TextLight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      trailingContent()
      GemBadge(gems = gems)
    }
  }
}

@Composable
fun GemBadge(gems: Int) {
  Surface(
    shape = RoundedCornerShape(50),
    color = Color(0xFF211738),
    border = BorderStroke(1.dp, DevilAmber.copy(alpha = 0.65f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(Icons.Filled.Diamond, contentDescription = "Gems", tint = DevilAmber, modifier = Modifier.size(16.dp))
      Text(
        text = "$gems",
        color = DevilAmber,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
      )
    }
  }
}

@Composable
fun SplashScreen(onFinished: () -> Unit) {
  val pulse by rememberInfiniteTransition(label = "splash").animateFloat(
    initialValue = -6f,
    targetValue = 6f,
    animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "bob",
  )

  LaunchedEffect(Unit) {
    delay(1300)
    onFinished()
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0xFF2E102B), ObsidianDeep),
          )
        )
        .clickable { onFinished() }
        .testTag("splash_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
      DevilCharacterPreview(
        skin = SkinCatalog.ALL.first(),
        modifier = Modifier.size(88.dp),
        bobOffset = pulse,
      )
      Text(
        text = "LEVEL DEVIL PRO",
        fontSize = 36.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 3.sp,
        color = TextLight,
      )
      Text(
        text = "12 WORLDS • 220 LEVELS • NATIVE 60 FPS ENGINE",
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        color = DevilAmber,
      )
    }
  }
}

@Composable
fun MainMenuScreen(
  progress: PlayerProgressEntity,
  onPlayContinue: () -> Unit,
  onMascotWalkStep: (Int) -> Unit = {},
  onMascotJump: () -> Unit = {},
  onOpenModes: () -> Unit,
  onOpenWorlds: () -> Unit,
  onOpenShop: () -> Unit,
  onOpenAchievements: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onOpenGraphicsSettings: () -> Unit,
  onOpenControlCustomization: () -> Unit,
  isCheckingUpdate: Boolean = false,
  onCheckForUpdate: () -> Unit = {},
) {
  val activeSkin = remember(progress.selectedSkinId) { SkinCatalog.findById(progress.selectedSkinId) }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xFF1F0C24), ObsidianDeep),
          )
        )
        .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
      // Top Stats Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = DevilCrimson.copy(alpha = 0.2f),
            border = BorderStroke(1.dp, DevilCrimson),
          ) {
            Text(
              text = "NATIVE ENGINE",
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              color = DevilCrimson,
              fontSize = 11.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }
          Text(
            text = "DEATHS: ${progress.totalDeaths}  •  UNLOCKED: ${progress.unlockedLevel}/216",
            color = TextLight.copy(alpha = 0.78f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            onClick = onCheckForUpdate,
            enabled = !isCheckingUpdate,
            modifier = Modifier.heightIn(min = 48.dp).testTag("home_update_button"),
            shape = RoundedCornerShape(50),
            color = Color(0xFF0E2A38),
            border = BorderStroke(1.2.dp, Color(0xFF2EE59D)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (isCheckingUpdate) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = Color(0xFF2EE59D),
                )
              } else {
                Icon(
                  imageVector = Icons.Filled.SystemUpdateAlt,
                  contentDescription = "Update Check",
                  tint = Color(0xFF2EE59D),
                  modifier = Modifier.size(16.dp),
                )
              }
              Text(
                text = if (isCheckingUpdate) "CHECKING..." else "UPDATE CHECK",
                color = Color(0xFF2EE59D),
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
              )
            }
          }
          GemBadge(gems = progress.gems)
        }
      }

      // Main Hero Row (Landscape friendly 2-column split)
      Row(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left Branding + Cartoon Walking Mini Stage + Primary Play CTA
        Surface(
          modifier = Modifier.weight(1.05f).fillMaxHeight(),
          shape = RoundedCornerShape(22.dp),
          color = ObsidianSurface.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, DevilCrimson.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            CartoonWalkingStage(
              skin = activeSkin,
              onWalkStep = onMascotWalkStep,
              onJumpTap = onMascotJump,
              modifier = Modifier.width(124.dp).heightIn(min = 96.dp, max = 148.dp).fillMaxHeight(0.86f),
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "LEVEL DEVIL PRO",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                color = TextLight,
              )
              Text(
                text = "World ${LevelCatalog.worldForLevel(progress.currentLevel)} • Level ${progress.currentLevel}",
                fontSize = 13.sp,
                color = DevilAmber,
                fontWeight = FontWeight.Bold,
              )
              Button(
                onClick = onPlayContinue,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("play_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DevilCrimson, contentColor = TextLight),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                Spacer(Modifier.width(8.dp))
                Text("PLAY LEVEL ${progress.currentLevel}", fontWeight = FontWeight.Black, fontSize = 15.sp)
              }
            }
          }
        }

        // Right Action Grid (Modes, Worlds, Shop, Achievements, Settings)
        Column(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuTileButton(
              label = "GAME MODES",
              subtitle = "7 Modes + Boss Rush",
              icon = Icons.Filled.SportsEsports,
              accent = DevilCyan,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("modes_button"),
              onClick = onOpenModes,
            )
            MenuTileButton(
              label = "12 WORLDS",
              subtitle = "220 Levels + Secrets",
              icon = Icons.Filled.Public,
              accent = DevilAmber,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("worlds_button"),
              onClick = onOpenWorlds,
            )
          }
          Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuTileButton(
              label = "CHARACTERS",
              subtitle = "8 Devil Skins",
              icon = Icons.Filled.Face,
              accent = Color(0xFFC77DFF),
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("shop_button"),
              onClick = onOpenShop,
            )
            MenuTileButton(
              label = "ACHIEVEMENTS",
              subtitle = "Trophies & Gems",
              icon = Icons.Filled.EmojiEvents,
              accent = Color(0xFF2EE59D),
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("achievements_button"),
              onClick = onOpenAchievements,
            )
          }
          Row(modifier = Modifier.height(52.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CompactSettingChip(
              label = "AUDIO",
              icon = Icons.AutoMirrored.Filled.VolumeUp,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("audio_settings_button"),
              onClick = onOpenAudioSettings,
            )
            CompactSettingChip(
              label = "GRAPHICS",
              icon = Icons.Filled.Tune,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("graphics_settings_button"),
              onClick = onOpenGraphicsSettings,
            )
            CompactSettingChip(
              label = "CONTROLS",
              icon = Icons.Filled.Gamepad,
              modifier = Modifier.weight(1f).fillMaxHeight().testTag("controls_settings_button"),
              onClick = onOpenControlCustomization,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MenuTileButton(
  label: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = ObsidianSurface,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(26.dp))
      Column {
        Text(label, fontWeight = FontWeight.Black, fontSize = 13.sp, color = TextLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, fontSize = 11.sp, color = TextLight.copy(alpha = 0.68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

@Composable
private fun CompactSettingChip(
  label: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = Color(0xFF1B1530),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(icon, contentDescription = label, tint = TextLight, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TextLight, maxLines = 1)
    }
  }
}

@Composable
fun WorldSelectScreen(
  progress: PlayerProgressEntity,
  records: Map<Int, LevelRecordEntity>,
  onBack: () -> Unit,
  onSelectWorld: (Int) -> Unit,
  onSelectSecrets: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val unlockedSecretCount = remember(progress.unlockedSecretLevelsCsv) {
    progress.unlockedSecretLevelsCsv.split(",").count { it.isNotBlank() }
  }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(
      title = "SELECT WORLD (12 WORLDS)",
      gems = progress.gems,
      onBack = onBack,
      trailingContent = {
        OutlinedButton(
          onClick = onSelectSecrets,
          modifier = Modifier.height(48.dp).testTag("secret_vault_button"),
          border = BorderStroke(1.dp, DevilAmber),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = DevilAmber),
        ) {
          Icon(Icons.Filled.Key, contentDescription = "Secret Vault", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("SECRETS ($unlockedSecretCount/4)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      },
    )

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 230.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(LevelCatalog.WORLDS, key = { it.id }) { world: WorldTheme ->
        val startLvl = (world.id - 1) * 18 + 1
        val endLvl = world.id * 18
        val clearedInWorld = (startLvl..endLvl).count { records[it]?.cleared == true }
        val worldUnlocked = progress.unlockedLevel >= startLvl

        Surface(
          onClick = { if (worldUnlocked) onSelectWorld(world.id) },
          modifier = Modifier.height(106.dp).testTag("world_card_${world.id}"),
          shape = RoundedCornerShape(16.dp),
          color = if (worldUnlocked) Color(world.bgTop) else Color(0xFF13101C),
          border = BorderStroke(1.5.dp, if (worldUnlocked) Color(world.accentColor) else Color.White.copy(alpha = 0.12f)),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "W${world.id}: ${world.name}",
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                color = if (worldUnlocked) TextLight else TextLight.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              if (!worldUnlocked) {
                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = TextLight.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
              } else {
                Text(
                  text = "$clearedInWorld/18",
                  color = Color(world.accentColor),
                  fontWeight = FontWeight.Black,
                  fontSize = 13.sp,
                )
              }
            }
            Text(
              text = world.subtitle,
              fontSize = 11.sp,
              color = TextLight.copy(alpha = if (worldUnlocked) 0.78f else 0.35f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(
              progress = { clearedInWorld / 18f },
              modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
              color = Color(world.accentColor),
              trackColor = Color.White.copy(alpha = 0.12f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun LevelSelectScreen(
  worldId: Int,
  progress: PlayerProgressEntity,
  records: Map<Int, LevelRecordEntity>,
  onBack: () -> Unit,
  onSelectLevel: (Int) -> Unit,
) {
  BackHandler(onBack = onBack)
  val isSecretTab = worldId <= 0
  val levelIds = remember(worldId) {
    if (isSecretTab) (217..220).toList()
    else {
      val s = (worldId - 1) * 18 + 1
      (s until s + 18).toList()
    }
  }
  val unlockedSecretSet = remember(progress.unlockedSecretLevelsCsv) {
    progress.unlockedSecretLevelsCsv.split(",").mapNotNull { it.toIntOrNull() }.toSet()
  }
  val theme = remember(worldId) { LevelCatalog.getWorld(if (isSecretTab) 12 else worldId) }
  val title = if (isSecretTab) "SECRET VAULT LEVELS (217–220)" else "WORLD $worldId: ${theme.name.uppercase()}"

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(title = title, gems = progress.gems, onBack = onBack)

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 148.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(levelIds, key = { it }) { lvlId ->
        val lvl = LevelCatalog.getLevel(lvlId)
        val rec = records[lvlId]
        val unlocked =
          if (isSecretTab) unlockedSecretSet.contains(lvlId)
          else lvlId <= progress.unlockedLevel
        val isBoss = lvl.boss != null

        Surface(
          onClick = { if (unlocked) onSelectLevel(lvlId) },
          modifier = Modifier.height(88.dp).testTag("level_card_$lvlId"),
          shape = RoundedCornerShape(14.dp),
          color = if (unlocked) ObsidianSurface else Color(0xFF110E1A),
          border =
            BorderStroke(
              1.5.dp,
              when {
                !unlocked -> Color.White.copy(alpha = 0.1f)
                rec?.zeroDeathMedal == true -> DevilAmber
                isBoss -> DevilCrimson
                rec?.cleared == true -> Color(0xFF2EE59D)
                else -> Color(theme.accentColor).copy(alpha = 0.6f)
              },
            ),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isBoss) "BOSS #$lvlId" else "LVL $lvlId",
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                color = if (unlocked) TextLight else TextLight.copy(alpha = 0.4f),
              )
              when {
                !unlocked -> Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(16.dp))
                rec?.zeroDeathMedal == true -> Icon(Icons.Filled.WorkspacePremium, contentDescription = "Zero Death Crown", tint = DevilAmber, modifier = Modifier.size(18.dp))
                rec?.cleared == true -> Icon(Icons.Filled.CheckCircle, contentDescription = "Cleared", tint = Color(0xFF2EE59D), modifier = Modifier.size(16.dp))
              }
            }
            Text(
              text = lvl.name,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextLight.copy(alpha = if (unlocked) 0.78f else 0.35f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (rec != null && rec.cleared) "${"%.1f".format(rec.bestTimeSec)}s • ${rec.bestDeaths} deaths"
                else if (unlocked) if (isBoss) "Boss Battle!" else "Tap to Play"
                else if (isSecretTab) "Find Secret Gem"
                else "Locked",
              fontSize = 10.sp,
              color = if (rec?.cleared == true) DevilCyan else TextLight.copy(alpha = 0.52f),
            )
          }
        }
      }
    }
  }
}
