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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.LevelRecordEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.levels.LevelCatalog
import com.example.game.model.CharacterSkin
import com.example.game.model.SkinCatalog
import com.example.game.model.WorldTheme
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun DevilCharacterPreview(
  skin: CharacterSkin,
  modifier: Modifier = Modifier,
  bobOffset: Float = 0f,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val bodyW = w * 0.62f
    val bodyH = h * 0.62f
    val left = (w - bodyW) * 0.5f
    val top = (h - bodyH) * 0.56f + bobOffset

    // Horns
    val hornPaint = Color(skin.hornColor)
    val leftHorn =
      Path().apply {
        moveTo(left + bodyW * 0.16f, top + 2f)
        lineTo(left + bodyW * 0.04f, top - bodyH * 0.28f)
        lineTo(left + bodyW * 0.34f, top + 2f)
        close()
      }
    val rightHorn =
      Path().apply {
        moveTo(left + bodyW * 0.66f, top + 2f)
        lineTo(left + bodyW * 0.96f, top - bodyH * 0.28f)
        lineTo(left + bodyW * 0.84f, top + 2f)
        close()
      }
    drawPath(leftHorn, hornPaint)
    drawPath(rightHorn, hornPaint)

    // Body gradient
    drawRoundRect(
      brush = Brush.verticalGradient(listOf(Color(skin.bodyColorTop), Color(skin.bodyColorBottom))),
      topLeft = Offset(left, top),
      size = Size(bodyW, bodyH),
      cornerRadius = CornerRadius(bodyW * 0.22f, bodyW * 0.22f),
    )

    // Glowing eyes
    val eyeColor = Color(skin.eyeColor)
    drawCircle(eyeColor, radius = bodyW * 0.09f, center = Offset(left + bodyW * 0.38f, top + bodyH * 0.44f))
    drawCircle(eyeColor, radius = bodyW * 0.09f, center = Offset(left + bodyW * 0.72f, top + bodyH * 0.44f))
    drawCircle(Color(0xFF140B1C), radius = bodyW * 0.042f, center = Offset(left + bodyW * 0.40f, top + bodyH * 0.44f))
    drawCircle(Color(0xFF140B1C), radius = bodyW * 0.042f, center = Offset(left + bodyW * 0.74f, top + bodyH * 0.44f))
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
  onOpenModes: () -> Unit,
  onOpenWorlds: () -> Unit,
  onOpenShop: () -> Unit,
  onOpenAchievements: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onOpenGraphicsSettings: () -> Unit,
  onOpenControlCustomization: () -> Unit,
) {
  val activeSkin = remember(progress.selectedSkinId) { SkinCatalog.findById(progress.selectedSkinId) }
  val bob by rememberInfiniteTransition(label = "menu_bob").animateFloat(
    initialValue = -5f,
    targetValue = 5f,
    animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "mascot_bob",
  )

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
        GemBadge(gems = progress.gems)
      }

      // Main Hero Row (Landscape friendly 2-column split)
      Row(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left Branding + Primary Play CTA
        Surface(
          modifier = Modifier.weight(1.05f).fillMaxHeight(),
          shape = RoundedCornerShape(22.dp),
          color = ObsidianSurface.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, DevilCrimson.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(86.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF21163A)),
              contentAlignment = Alignment.Center,
            ) {
              DevilCharacterPreview(skin = activeSkin, modifier = Modifier.size(72.dp), bobOffset = bob)
            }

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
              icon = Icons.Filled.VolumeUp,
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
