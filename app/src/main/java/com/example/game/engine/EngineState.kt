package com.example.game.engine

import com.example.game.model.*

data class Particle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var size: Float,
  var life: Float,
  var color: Int,
  var gravity: Float = 580f,
)

data class Afterimage(
  var x: Float,
  var y: Float,
  var w: Float,
  var h: Float,
  var life: Float,
  var facing: Int,
)

data class RuntimeCrumble(
  val def: CrumblePlatform,
  var triggered: Boolean = false,
  var timer: Float = 0f,
  var gone: Boolean = false,
  var respawnTimer: Float = 0f,
  var shakeX: Float = 0f,
)

data class RuntimeFalling(
  val def: FallingFloor,
  var y: Float = def.y,
  var triggered: Boolean = false,
  var delayTimer: Float = def.delay,
  var falling: Boolean = false,
  var vy: Float = 0f,
)

data class RuntimeHiddenSpike(
  val def: HiddenSpike,
  var triggered: Boolean = false,
  var delayTimer: Float = def.delay,
  var active: Boolean = false,
  var extend: Float = 0f,
)

data class RuntimeMovingPlatform(
  val def: MovingPlatform,
  var x: Float = def.x,
  var y: Float = def.y,
  var prevX: Float = def.x,
  var prevY: Float = def.y,
  var progress: Float = 0f,
  var dir: Float = 1f,
  var awake: Boolean = def.triggerMode == MoveTriggerMode.ALWAYS,
)

data class RuntimeSaw(
  val def: SawObstacle,
  var cx: Float = def.cx,
  var cy: Float = def.cy,
  var progress: Float = 0f,
  var dir: Float = 1f,
  var angle: Float = 0f,
)

data class RuntimeSlidingBlock(
  val def: SlidingBlock,
  var x: Float = def.x,
  var y: Float = def.y,
  var triggered: Boolean = false,
  var progress: Float = 0f,
)

data class RuntimeCrusher(
  val def: SlamCrusher,
  var y: Float = def.y,
  var state: Int = 0, // 0=idle, 1=slamming, 2=paused, 3=retracting
  var waitTimer: Float = 0f,
)

data class RuntimeLaser(
  val def: LaserBeam,
  var phase: Float = def.offset,
  var active: Boolean = false,
  var warning: Boolean = false,
)

data class RuntimeFakeExit(
  val def: FakeExit,
  var x: Float = def.x,
  var y: Float = def.y,
  var triggered: Boolean = false,
  var spikeActive: Boolean = false,
  var gone: Boolean = false,
  var fleeTimer: Float = 0f,
)

data class RuntimeReverseOrb(
  val def: ReverseOrb,
  var cooldown: Float = 0f,
)

data class RuntimeSecretGem(
  val def: SecretGem,
  var collected: Boolean = false,
)

data class RuntimeFakeCheckpoint(
  val pos: Point2f,
  var triggered: Boolean = false,
)

data class PlayerState(
  var x: Float,
  var y: Float,
  var w: Float = 26f,
  var h: Float = 30f,
  var vx: Float = 0f,
  var vy: Float = 0f,
  var facing: Int = 1,
  var gravityDir: Int = 1,
  var onGround: Boolean = false,
  var coyoteTimer: Float = 0f,
  var jumpBuffer: Float = 0f,
  var jumpsRemaining: Int = 2,
  var jumpCutApplied: Boolean = false,
  var dashTimer: Float = 0f,
  var dashCooldown: Float = 0f,
  var slideTimer: Float = 0f,
  var squashX: Float = 1f,
  var squashY: Float = 1f,
  var walkPhase: Float = 0f,
  var stepSoundTimer: Float = 0f,
  var jumpTapSfxLockout: Float = 0f,
  var blinkTimer: Float = 2.4f,
  var scaredTimer: Float = 0f,
  var teleportCooldown: Float = 0f,
  var dead: Boolean = false,
)

class EngineWorldState(
  val level: LevelDef,
  val theme: WorldTheme,
  val mode: GameMode,
  var deaths: Int = 0,
  var elapsed: Float = 0f,
  var checkpointReached: Boolean = false,
  var cameraX: Float = 0f,
  var visibleWorldWidth: Float = 960f,
  var shake: Float = 0f,
  var flashAlpha: Float = 0f,
  var deadTimer: Float = 0f,
  var won: Boolean = false,
  var animTime: Float = 0f,
  var spawnPop: Float = 0.28f,
  var curseTimer: Float = 0f,
  var risingLavaY: Float = 600f,
  var chaseWallX: Float = -120f,
  var toastText: String = "",
  var toastTimer: Float = 0f,
  var collectedGemsCount: Int = 0,
  var unlockedSecretLevelId: Int? = null,
  var bossDefeated: Boolean = false,
  val player: PlayerState,
  val crumbles: List<RuntimeCrumble>,
  val fallings: List<RuntimeFalling>,
  val hiddenSpikes: List<RuntimeHiddenSpike>,
  val movingPlatforms: List<RuntimeMovingPlatform>,
  val saws: List<RuntimeSaw>,
  val slidingBlocks: List<RuntimeSlidingBlock>,
  val crushers: List<RuntimeCrusher>,
  val lasers: List<RuntimeLaser>,
  val fakeExits: List<RuntimeFakeExit>,
  val reverseOrbs: List<RuntimeReverseOrb>,
  val fakeCheckpoints: List<RuntimeFakeCheckpoint>,
  val secretGems: List<RuntimeSecretGem>,
  val bounceCompress: FloatArray,
  val enemies: List<RuntimeEnemy>,
  var boss: RuntimeBoss?,
  val particles: MutableList<Particle> = mutableListOf(),
  val afterimages: MutableList<Afterimage> = mutableListOf(),
  val recordedGhost: MutableList<GhostFrame> = mutableListOf(),
  var ghostSampleTimer: Float = 0f,
)
