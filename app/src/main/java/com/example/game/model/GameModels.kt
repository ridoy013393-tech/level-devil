package com.example.game.model

enum class GameMode(val title: String, val subtitle: String) {
  CLASSIC("CLASSIC", "220 levels across 12 treacherous worlds"),
  NIGHTMARE("NIGHTMARE", "1.25x faster traps, zero mercy"),
  TIME_ATTACK("TIME ATTACK", "Beat the target par clock before time runs out"),
  SURVIVAL("SURVIVAL", "Endless procedural gauntlets on 1 life"),
  BOSS_RUSH("BOSS RUSH", "Consecutive world boss encounters"),
  DAILY_CHALLENGE("DAILY CHALLENGE", "Unique daily seeded gauntlet"),
  PRACTICE("PRACTICE", "Unlimited retries with instant checkpoint focus"),
}

enum class GraphicsQuality(val label: String, val particleScale: Float, val enableShadows: Boolean) {
  LOW("LOW", 0.35f, false),
  MEDIUM("MEDIUM", 0.7f, true),
  HIGH("HIGH", 1.0f, true),
}

enum class SpikeDir {
  UP,
  DOWN,
  LEFT,
  RIGHT,
}

enum class FakeExitMode {
  SPIKES,
  FLEE,
  DROP,
}

enum class MoveTriggerMode {
  ALWAYS,
  ON_APPROACH,
  ON_STEP,
}

enum class EnemyKind {
  PATROL,
  STALKER,
  JUMPER,
}

data class CharacterSkin(
  val id: String,
  val name: String,
  val description: String,
  val bodyColorTop: Int,
  val bodyColorBottom: Int,
  val borderColor: Int,
  val hornColor: Int,
  val eyeColor: Int,
  val trailColor: Int,
  val unlockCostGems: Int,
  val requiredWorld: Int = 1,
)

object SkinCatalog {
  val ALL: List<CharacterSkin> =
    listOf(
      CharacterSkin(
        id = "crimson_devil",
        name = "Crimson Devil",
        description = "Original mischievous horned cube",
        bodyColorTop = 0xFFFF4D73.toInt(),
        bodyColorBottom = 0xFFC90F3C.toInt(),
        borderColor = 0xFFFF99AF.toInt(),
        hornColor = 0xFFFFB703.toInt(),
        eyeColor = 0xFFFFFFFF.toInt(),
        trailColor = 0xFFFF2A54.toInt(),
        unlockCostGems = 0,
        requiredWorld = 1,
      ),
      CharacterSkin(
        id = "orange_inferno",
        name = "Inferno Spark",
        description = "Blazing orange demon of World 1",
        bodyColorTop = 0xFFFF9F1C.toInt(),
        bodyColorBottom = 0xFFD9480F.toInt(),
        borderColor = 0xFFFFD166.toInt(),
        hornColor = 0xFFFFFFFF.toInt(),
        eyeColor = 0xFF140B1C.toInt(),
        trailColor = 0xFFFF7B00.toInt(),
        unlockCostGems = 15,
        requiredWorld = 1,
      ),
      CharacterSkin(
        id = "frost_yeti",
        name = "Frost Imp",
        description = "Crystalline ice walker with cyan aura",
        bodyColorTop = 0xFF48CAE4.toInt(),
        bodyColorBottom = 0xFF0077B6.toInt(),
        borderColor = 0xFFCAF0F8.toInt(),
        hornColor = 0xFFADE8F4.toInt(),
        eyeColor = 0xFFFFFFFF.toInt(),
        trailColor = 0xFF00E5FF.toInt(),
        unlockCostGems = 30,
        requiredWorld = 3,
      ),
      CharacterSkin(
        id = "cyber_neon",
        name = "Neon Phantom",
        description = "Electric synth-runner with hyper trail",
        bodyColorTop = 0xFF00F5D4.toInt(),
        bodyColorBottom = 0xFF7209B7.toInt(),
        borderColor = 0xFF00E5FF.toInt(),
        hornColor = 0xFFFF007F.toInt(),
        eyeColor = 0xFFFFFF00.toInt(),
        trailColor = 0xFF00F5D4.toInt(),
        unlockCostGems = 50,
        requiredWorld = 5,
      ),
      CharacterSkin(
        id = "forest_ranger",
        name = "Briar Sprite",
        description = "Nimble emerald spirit of the wilds",
        bodyColorTop = 0xFF52B788.toInt(),
        bodyColorBottom = 0xFF1B4332.toInt(),
        borderColor = 0xFFB7E4C7.toInt(),
        hornColor = 0xFFD8F3DC.toInt(),
        eyeColor = 0xFFFFE66D.toInt(),
        trailColor = 0xFF2EE59D.toInt(),
        unlockCostGems = 65,
        requiredWorld = 6,
      ),
      CharacterSkin(
        id = "haunted_wisp",
        name = "Spectral Wisp",
        description = "Eerie violet phantom from Haunted World",
        bodyColorTop = 0xFFC77DFF.toInt(),
        bodyColorBottom = 0xFF3C096C.toInt(),
        borderColor = 0xFFE0AAFF.toInt(),
        hornColor = 0xFF00E5FF.toInt(),
        eyeColor = 0xFFFFFFFF.toInt(),
        trailColor = 0xFFC77DFF.toInt(),
        unlockCostGems = 85,
        requiredWorld = 7,
      ),
      CharacterSkin(
        id = "mecha_bot",
        name = "Gearbox MK-II",
        description = "Armored clockwork automaton",
        bodyColorTop = 0xFFADB5BD.toInt(),
        bodyColorBottom = 0xFF495057.toInt(),
        borderColor = 0xFFFFB703.toInt(),
        hornColor = 0xFFFF595E.toInt(),
        eyeColor = 0xFF00E5FF.toInt(),
        trailColor = 0xFFFFB703.toInt(),
        unlockCostGems = 110,
        requiredWorld = 8,
      ),
      CharacterSkin(
        id = "omega_gold",
        name = "Omega Sovereign",
        description = "Golden crown-forged master of all 12 worlds",
        bodyColorTop = 0xFFFFE066.toInt(),
        bodyColorBottom = 0xFFD97706.toInt(),
        borderColor = 0xFFFFFFFF.toInt(),
        hornColor = 0xFFFF2A54.toInt(),
        eyeColor = 0xFF140B1C.toInt(),
        trailColor = 0xFFFFD166.toInt(),
        unlockCostGems = 150,
        requiredWorld = 10,
      ),
    )

  fun findById(id: String): CharacterSkin = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

data class WorldTheme(
  val id: Int,
  val name: String,
  val subtitle: String,
  val bgTop: Int,
  val bgBottom: Int,
  val accentColor: Int,
  val platformFill: Int,
  val isSlipperyIce: Boolean = false,
  val defaultGravityScale: Float = 1f,
  val ambientType: String = "embers",
)

data class RectBlock(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val isIce: Boolean = false,
)

data class CrumblePlatform(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val delay: Float = 0.22f,
  val respawn: Float = 2.0f,
)

data class FallingFloor(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val triggerDist: Float = 44f,
  val delay: Float = 0.08f,
  val speed: Float = 640f,
)

data class SpikeTrap(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dir: SpikeDir = SpikeDir.UP,
)

data class HiddenSpike(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dir: SpikeDir,
  val triggerX: Float,
  val triggerY: Float,
  val triggerW: Float,
  val triggerH: Float,
  val delay: Float = 0.03f,
)

data class MovingPlatform(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dx: Float,
  val dy: Float,
  val speed: Float,
  val triggerMode: MoveTriggerMode = MoveTriggerMode.ALWAYS,
  val triggerDist: Float = 90f,
)

data class SawObstacle(
  val cx: Float,
  val cy: Float,
  val r: Float,
  val dx: Float,
  val dy: Float,
  val speed: Float,
)

data class SlidingBlock(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dx: Float,
  val dy: Float,
  val speed: Float,
  val triggerX: Float,
  val triggerY: Float,
  val triggerW: Float,
  val triggerH: Float,
)

data class BouncePad(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val power: Float = 850f,
)

data class SlamCrusher(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dropDist: Float,
  val speed: Float,
  val triggerX: Float,
  val triggerY: Float,
  val triggerW: Float,
  val triggerH: Float,
)

data class LaserBeam(
  val x1: Float,
  val y1: Float,
  val x2: Float,
  val y2: Float,
  val cycle: Float = 2.5f,
  val onDuration: Float = 0.85f,
  val offset: Float = 0f,
)

data class ReverseOrb(
  val x: Float,
  val y: Float,
  val r: Float = 15f,
  val duration: Float = 3.4f,
)

data class GravityZone(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
  val dir: Int, // -1 or +1
)

data class TeleportPair(
  val ax: Float,
  val ay: Float,
  val bx: Float,
  val by: Float,
  val radius: Float = 20f,
)

data class EnemySpawn(
  val x: Float,
  val y: Float,
  val patrolLeft: Float,
  val patrolRight: Float,
  val kind: EnemyKind = EnemyKind.PATROL,
  val speed: Float = 120f,
)

data class BossConfig(
  val name: String,
  val x: Float,
  val y: Float,
  val hp: Int,
  val arenaLeft: Float,
  val arenaRight: Float,
)

data class SecretGem(
  val x: Float,
  val y: Float,
  val unlocksSecretLevelId: Int? = null,
)

data class FakeExit(
  val x: Float,
  val y: Float,
  val w: Float = 38f,
  val h: Float = 52f,
  val mode: FakeExitMode = FakeExitMode.SPIKES,
)

data class RisingLavaConfig(
  val startY: Float,
  val minY: Float,
  val speed: Float,
)

data class ChaseWallConfig(
  val startX: Float,
  val maxX: Float,
  val speed: Float,
)

data class Point2f(val x: Float, val y: Float)

data class ExitDoor(val x: Float, val y: Float, val w: Float = 38f, val h: Float = 52f)

data class GhostFrame(val t: Float, val x: Float, val y: Float, val facing: Int, val gravityDir: Int)

data class LevelDef(
  val id: Int,
  val world: Int,
  val name: String,
  val width: Float,
  val height: Float = 540f,
  val spawn: Point2f,
  val checkpoint: Point2f? = null,
  val fakeCheckpoints: List<Point2f> = emptyList(),
  val exit: ExitDoor,
  val fakeExits: List<FakeExit> = emptyList(),
  val solids: List<RectBlock> = emptyList(),
  val secretWalls: List<RectBlock> = emptyList(),
  val crumbles: List<CrumblePlatform> = emptyList(),
  val fallings: List<FallingFloor> = emptyList(),
  val spikes: List<SpikeTrap> = emptyList(),
  val hiddenSpikes: List<HiddenSpike> = emptyList(),
  val movingPlatforms: List<MovingPlatform> = emptyList(),
  val saws: List<SawObstacle> = emptyList(),
  val slidingBlocks: List<SlidingBlock> = emptyList(),
  val bounces: List<BouncePad> = emptyList(),
  val crushers: List<SlamCrusher> = emptyList(),
  val lasers: List<LaserBeam> = emptyList(),
  val reverseOrbs: List<ReverseOrb> = emptyList(),
  val gravityZones: List<GravityZone> = emptyList(),
  val teleporters: List<TeleportPair> = emptyList(),
  val enemies: List<EnemySpawn> = emptyList(),
  val boss: BossConfig? = null,
  val secretGems: List<SecretGem> = emptyList(),
  val risingLava: RisingLavaConfig? = null,
  val chaseWall: ChaseWallConfig? = null,
  val darknessRadius: Float? = null,
  val parTimeSec: Float = 25f,
  val isSecretLevel: Boolean = false,
)

data class ControlLayoutConfig(
  val buttonScale: Float = 1.0f, // 0.75..1.35
  val buttonAlpha: Float = 0.80f, // 0.25..1.0
  val leftPadOffsetX: Float = 0f, // -40..80 dp-like virtual units
  val leftPadOffsetY: Float = 0f, // -60..40
  val rightPadOffsetX: Float = 0f,
  val rightPadOffsetY: Float = 0f,
  val hapticsEnabled: Boolean = true,
)
