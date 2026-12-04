package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.sign

data class RuntimeEnemy(
  val spawn: EnemySpawn,
  var x: Float,
  var y: Float,
  val w: Float = 26f,
  val h: Float = 28f,
  var vx: Float = 0f,
  var vy: Float = 0f,
  var facing: Int = 1,
  var jumpCooldown: Float = 1.2f,
  var alive: Boolean = true,
)

data class RuntimeBoss(
  val config: BossConfig,
  var x: Float,
  var y: Float,
  val w: Float = 64f,
  val h: Float = 68f,
  var vx: Float = 110f,
  var vy: Float = 0f,
  var hp: Int,
  val maxHp: Int,
  var hurtTimer: Float = 0f,
  var actionTimer: Float = 2.0f,
  var shockwaveX: Float = -999f,
  var shockwaveY: Float = 0f,
  var shockwaveDir: Int = 0,
  var defeated: Boolean = false,
)

object SmartAiSystem {

  fun updateEnemies(
    enemies: List<RuntimeEnemy>,
    playerX: Float,
    playerY: Float,
    playerVy: Float,
    dt: Float,
    speedMul: Float,
  ) {
    for (e in enemies) {
      if (!e.alive) continue
      val dx = playerX - e.x
      val dy = playerY - e.y
      val absDx = abs(dx)

      when (e.spawn.kind) {
        EnemyKind.PATROL -> {
          val chaseBoost = if (absDx < 180f && abs(dy) < 40f) 1.35f else 1f
          if (e.vx == 0f) e.vx = e.spawn.speed
          e.x += sign(e.vx) * e.spawn.speed * chaseBoost * speedMul * dt
          if (e.x <= e.spawn.patrolLeft) {
            e.x = e.spawn.patrolLeft
            e.vx = e.spawn.speed
          } else if (e.x + e.w >= e.spawn.patrolRight) {
            e.x = e.spawn.patrolRight - e.w
            e.vx = -e.spawn.speed
          }
          e.facing = if (e.vx >= 0f) 1 else -1
        }
        EnemyKind.STALKER -> {
          // Intelligent pursuit within range, respects ledge bounds
          val desiredDir = if (absDx > 8f) sign(dx) else e.facing.toFloat()
          val speed = if (absDx < 240f) e.spawn.speed * 1.4f else e.spawn.speed * 0.7f
          e.vx = desiredDir * speed * speedMul
          e.x = (e.x + e.vx * dt).coerceIn(e.spawn.patrolLeft, e.spawn.patrolRight - e.w)
          e.facing = if (desiredDir >= 0f) 1 else -1
        }
        EnemyKind.JUMPER -> {
          // Patrols AND reacts by jumping when player jumps nearby
          if (e.vx == 0f) e.vx = e.spawn.speed * 0.9f
          e.x += sign(e.vx) * e.spawn.speed * 0.9f * speedMul * dt
          if (e.x <= e.spawn.patrolLeft) {
            e.x = e.spawn.patrolLeft
            e.vx = e.spawn.speed * 0.9f
          } else if (e.x + e.w >= e.spawn.patrolRight) {
            e.x = e.spawn.patrolRight - e.w
            e.vx = -e.spawn.speed * 0.9f
          }
          e.facing = if (e.vx >= 0f) 1 else -1

          e.jumpCooldown -= dt
          val playerJumpingNearby = absDx < 150f && playerVy < -120f
          if ((e.jumpCooldown <= 0f || playerJumpingNearby) && e.y >= e.spawn.y - 1f && e.vy == 0f) {
            e.vy = -460f
            e.jumpCooldown = 1.6f
          }
          e.vy += 1400f * dt
          e.y += e.vy * dt
          if (e.y >= e.spawn.y) {
            e.y = e.spawn.y
            e.vy = 0f
          }
        }
      }
    }
  }

  fun updateBoss(
    boss: RuntimeBoss?,
    playerX: Float,
    playerY: Float,
    dt: Float,
    speedMul: Float,
    onSlam: () -> Unit,
  ) {
    if (boss == null || boss.defeated) return
    if (boss.hurtTimer > 0f) boss.hurtTimer = (boss.hurtTimer - dt).coerceAtLeast(0f)

    // Move toward player horizontally with adaptive phase speed
    val phaseBoost = 1f + (boss.maxHp - boss.hp) * 0.18f
    val dir = if (playerX > boss.x + boss.w * 0.5f) 1f else -1f
    boss.vx = dir * 125f * phaseBoost * speedMul
    boss.x = (boss.x + boss.vx * dt).coerceIn(boss.config.arenaLeft, boss.config.arenaRight - boss.w)

    // Periodic leap & ground-pound shockwave
    boss.actionTimer -= dt * phaseBoost * speedMul
    if (boss.actionTimer <= 0f && boss.vy == 0f && boss.y >= boss.config.y - 1f) {
      boss.vy = -520f
      boss.actionTimer = 2.4f
    }

    if (boss.y < boss.config.y || boss.vy < 0f) {
      boss.vy += 1450f * dt
      boss.y += boss.vy * dt
      if (boss.y >= boss.config.y) {
        boss.y = boss.config.y
        boss.vy = 0f
        boss.shockwaveX = boss.x + boss.w * 0.5f
        boss.shockwaveY = boss.y + boss.h - 14f
        boss.shockwaveDir = if (playerX < boss.x) -1 else 1
        onSlam()
      }
    }

    if (boss.shockwaveDir != 0) {
      boss.shockwaveX += boss.shockwaveDir * 310f * speedMul * dt
      if (boss.shockwaveX < boss.config.arenaLeft - 80f || boss.shockwaveX > boss.config.arenaRight + 80f) {
        boss.shockwaveDir = 0
      }
    }
  }

  fun serializeGhost(frames: List<GhostFrame>): String {
    if (frames.isEmpty()) return ""
    val sb = StringBuilder(frames.size * 22)
    sb.append('[')
    for (i in frames.indices) {
      if (i > 0) sb.append(',')
      val f = frames[i]
      val tRounded = (f.t * 100f).toInt() / 100f
      sb.append('[')
        .append(tRounded)
        .append(',')
        .append(f.x.toInt())
        .append(',')
        .append(f.y.toInt())
        .append(',')
        .append(f.facing)
        .append(',')
        .append(f.gravityDir)
        .append(']')
    }
    sb.append(']')
    return sb.toString()
  }

  fun parseGhost(json: String): List<GhostFrame> {
    if (json.isBlank()) return emptyList()
    return try {
      val trimmed = json.trim().removePrefix("[").removeSuffix("]")
      if (trimmed.isBlank()) return emptyList()
      val entries = trimmed.split("],[")
      val list = ArrayList<GhostFrame>(entries.size)
      for (entry in entries) {
        val parts = entry.removePrefix("[").removeSuffix("]").split(",")
        if (parts.size >= 5) {
          list.add(
            GhostFrame(
              t = parts[0].trim().toFloat(),
              x = parts[1].trim().toFloat(),
              y = parts[2].trim().toFloat(),
              facing = parts[3].trim().toInt(),
              gravityDir = parts[4].trim().toInt(),
            )
          )
        }
      }
      list
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun sampleGhost(frames: List<GhostFrame>, time: Float): GhostFrame? {
    if (frames.isEmpty()) return null
    var low = 0
    var high = frames.lastIndex
    while (low < high) {
      val mid = (low + high + 1) ushr 1
      if (frames[mid].t <= time) low = mid else high = mid - 1
    }
    return frames[low]
  }
}
