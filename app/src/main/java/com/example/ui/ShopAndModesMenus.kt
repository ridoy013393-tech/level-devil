package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.AchievementEntity
import com.example.data.db.PlayerProgressEntity
import com.example.game.model.CharacterSkin
import com.example.game.model.GameMode
import com.example.game.model.SkinCatalog
import com.example.ui.theme.*

@Composable
fun ModeSelectScreen(
  progress: PlayerProgressEntity,
  todayKey: String,
  onBack: () -> Unit,
  onSelectMode: (GameMode) -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(title = "GAME MODES", gems = progress.gems, onBack = onBack)

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 240.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(GameMode.entries, key = { it.name }) { mode ->
        val accent =
          when (mode) {
            GameMode.CLASSIC -> DevilCrimson
            GameMode.NIGHTMARE -> Color(0xFFFF0055)
            GameMode.TIME_ATTACK -> DevilCyan
            GameMode.SURVIVAL -> DevilAmber
            GameMode.BOSS_RUSH -> Color(0xFFC77DFF)
            GameMode.DAILY_CHALLENGE -> Color(0xFF2EE59D)
            GameMode.PRACTICE -> Color(0xFF48CAE4)
          }
        val extraInfo =
          when (mode) {
            GameMode.SURVIVAL -> "Best Wave: ${progress.survivalBestScore}"
            GameMode.BOSS_RUSH -> "Best Boss: ${progress.bossRushBestWave}/12"
            GameMode.DAILY_CHALLENGE ->
              if (progress.dailyCompletedDate == todayKey) "Completed Today ✓" else "Reward: +25 Gems"
            GameMode.CLASSIC -> "Level ${progress.currentLevel} • ${progress.unlockedLevel}/216 Unlocked"
            else -> "Ready to Play"
          }

        Surface(
          onClick = { onSelectMode(mode) },
          modifier = Modifier.height(106.dp).testTag("mode_card_${mode.name}"),
          shape = RoundedCornerShape(16.dp),
          color = ObsidianSurface,
          border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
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
                text = mode.title,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                color = accent,
              )
              Icon(Icons.Filled.PlayArrow, contentDescription = "Start ${mode.title}", tint = accent)
            }
            Text(
              text = mode.subtitle,
              fontSize = 12.sp,
              color = TextLight.copy(alpha = 0.8f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = extraInfo,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = DevilAmber,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CharacterShopScreen(
  progress: PlayerProgressEntity,
  onBack: () -> Unit,
  onBuyOrEquip: (CharacterSkin) -> Unit,
) {
  BackHandler(onBack = onBack)
  val ownedSet = remember(progress.unlockedSkinsCsv) {
    progress.unlockedSkinsCsv.split(",").filter { it.isNotBlank() }.toSet()
  }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(title = "DEVIL SKINS SHOP", gems = progress.gems, onBack = onBack)

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 230.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(SkinCatalog.ALL, key = { it.id }) { skin ->
        val owned = ownedSet.contains(skin.id) || skin.unlockCostGems == 0
        val equipped = progress.selectedSkinId == skin.id

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ObsidianSurface,
          border =
            BorderStroke(
              1.5.dp,
              if (equipped) DevilAmber else if (owned) Color(skin.borderColor).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f),
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            DevilCharacterPreview(skin = skin, modifier = Modifier.size(60.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(skin.name, fontWeight = FontWeight.Black, fontSize = 14.sp, color = TextLight, maxLines = 1)
              Text(
                skin.description,
                fontSize = 11.sp,
                color = TextLight.copy(alpha = 0.7f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Button(
                onClick = { onBuyOrEquip(skin) },
                modifier = Modifier.fillMaxWidth().height(42.dp).testTag("skin_btn_${skin.id}"),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor =
                      when {
                        equipped -> Color(0xFF2EE59D)
                        owned -> DevilCyan
                        progress.gems >= skin.unlockCostGems -> DevilAmber
                        else -> Color(0xFF28223A)
                      },
                    contentColor = if (equipped || owned || progress.gems >= skin.unlockCostGems) ObsidianDeep else TextLight.copy(alpha = 0.6f),
                  ),
                contentPadding = PaddingValues(horizontal = 10.dp),
              ) {
                Text(
                  text =
                    when {
                      equipped -> "EQUIPPED ✓"
                      owned -> "EQUIP"
                      else -> "UNLOCK (${skin.unlockCostGems} 💎)"
                    },
                  fontWeight = FontWeight.Black,
                  fontSize = 12.sp,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AchievementsScreen(
  progress: PlayerProgressEntity,
  achievements: List<AchievementEntity>,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val unlockedCount = achievements.count { it.unlocked }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    ScreenTopBar(
      title = "ACHIEVEMENTS ($unlockedCount/${achievements.size})",
      gems = progress.gems,
      onBack = onBack,
    )

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(achievements, key = { it.id }) { ach ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = ObsidianSurface,
          border = BorderStroke(1.dp, if (ach.unlocked) Color(0xFF2EE59D) else Color.White.copy(alpha = 0.12f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Icon(
              imageVector = if (ach.unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
              contentDescription = ach.title,
              tint = if (ach.unlocked) DevilAmber else Color.Gray,
              modifier = Modifier.size(30.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(ach.title, fontWeight = FontWeight.Black, fontSize = 15.sp, color = TextLight)
              Text(ach.description, fontSize = 12.sp, color = TextLight.copy(alpha = 0.72f))
            }
            Surface(
              shape = RoundedCornerShape(50),
              color = if (ach.unlocked) Color(0xFF143528) else Color(0xFF231B36),
            ) {
              Text(
                text = if (ach.unlocked) "CLAIMED +${ach.rewardGems}💎" else "+${ach.rewardGems}💎",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (ach.unlocked) Color(0xFF2EE59D) else DevilAmber,
              )
            }
          }
        }
      }
    }
  }
}
