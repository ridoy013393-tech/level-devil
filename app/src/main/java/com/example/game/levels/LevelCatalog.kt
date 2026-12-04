package com.example.game.levels

import com.example.game.model.*
import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object LevelCatalog {
  const val MAIN_LEVEL_COUNT = 216
  const val TOTAL_LEVEL_COUNT = 220

  val WORLDS: List<WorldTheme> =
    listOf(
      WorldTheme(1, "Orange Devil World", "Hidden spikes, sliding pits & orange trickery", 0xFF28120B.toInt(), 0xFF0E0605.toInt(), 0xFFFF7B00.toInt(), 0xFF2B1810.toInt(), ambientType = "embers"),
      WorldTheme(2, "Lava World", "Rising molten lava & fiery traps", 0xFF2E0B0B.toInt(), 0xFF100404.toInt(), 0xFFFF2A54.toInt(), 0xFF2A1114.toInt(), ambientType = "sparks"),
      WorldTheme(3, "Ice World", "Slippery ice physics & shattering ledges", 0xFF0B2239.toInt(), 0xFF050D1A.toInt(), 0xFF48CAE4.toInt(), 0xFF132D46.toInt(), isSlipperyIce = true, ambientType = "snow"),
      WorldTheme(4, "Dark World", "Pitch-black spotlight & deceptive flags", 0xFF120C22.toInt(), 0xFF05030A.toInt(), 0xFF9D4EDD.toInt(), 0xFF1B1430.toInt(), ambientType = "wisps"),
      WorldTheme(5, "Neon World", "Plasma laser grids & warp teleporters", 0xFF091D2C.toInt(), 0xFF040914.toInt(), 0xFF00F5D4.toInt(), 0xFF102538.toInt(), ambientType = "grid"),
      WorldTheme(6, "Forest World", "Wild guardians, secret walls & vine crushers", 0xFF0B2418.toInt(), 0xFF040F0A.toInt(), 0xFF2EE59D.toInt(), 0xFF143022.toInt(), ambientType = "leaves"),
      WorldTheme(7, "Haunted World", "Stalker ghosts, reverse curses & fake doors", 0xFF1F0D2E.toInt(), 0xFF090412.toInt(), 0xFFC77DFF.toInt(), 0xFF271438.toInt(), ambientType = "wisps"),
      WorldTheme(8, "Mechanical World", "Clockwork pistons, crushers & saw corridors", 0xFF1F1D18.toInt(), 0xFF0B0A08.toInt(), 0xFFFFB703.toInt(), 0xFF2B2720.toInt(), ambientType = "sparks"),
      WorldTheme(9, "Space World", "Low gravity, flip portals & orbital lasers", 0xFF080F29.toInt(), 0xFF02040D.toInt(), 0xFF38BDF8.toInt(), 0xFF121C3D.toInt(), defaultGravityScale = 0.76f, ambientType = "stars"),
      WorldTheme(10, "Underground World", "Falling ceilings, wall darts & crystal pits", 0xFF1E1426.toInt(), 0xFF09060E.toInt(), 0xFFE07A5F.toInt(), 0xFF2B1D36.toInt(), ambientType = "dust"),
      WorldTheme(11, "Shadow World", "Chasing saw walls, darkness & smart AI", 0xFF170B1E.toInt(), 0xFF040208.toInt(), 0xFFF43F5E.toInt(), 0xFF1E1026.toInt(), ambientType = "wisps"),
      WorldTheme(12, "Final Boss World", "Ultimate gauntlets & the Omega Devil King", 0xFF291406.toInt(), 0xFF0A0402.toInt(), 0xFFFFD166.toInt(), 0xFF2E1A0B.toInt(), ambientType = "embers"),
    )

  fun getWorld(worldId: Int): WorldTheme = WORLDS[(worldId - 1).coerceIn(0, WORLDS.lastIndex)]

  fun worldForLevel(levelId: Int): Int {
    if (levelId > MAIN_LEVEL_COUNT) return 12
    return ((levelId - 1) / 18) + 1
  }

  private val ALL_LEVELS: List<LevelDef> by lazy {
    (1..TOTAL_LEVEL_COUNT).map { id ->
      when {
        id <= 10 -> buildClassicHandcrafted(id)
        id in 19..24 -> buildClassicHandcrafted(id - 8) // Preserve classic 11..16 inside World 2!
        id > MAIN_LEVEL_COUNT -> buildSecretLevel(id)
        else -> buildExpandedLevel(id)
      }
    }
  }

  fun getLevel(id: Int): LevelDef = ALL_LEVELS[(id - 1).coerceIn(0, ALL_LEVELS.lastIndex)]

  fun getBossLevels(): List<LevelDef> = (1..12).map { w -> getLevel(w * 18) }

  fun generateProceduralLevel(seed: Long, difficultyBias: Float = 0.45f, label: String = "SURVIVAL"): LevelDef {
    val worldId = ((seed % 12 + 12) % 12).toInt() + 1
    return buildProceduralBody(
      id = (seed and 0x7FFF).toInt(),
      world = worldId,
      name = label,
      rng = Random(seed),
      difficulty = difficultyBias.coerceIn(0.15f, 1.0f),
      isBoss = false,
      secretUnlockId = null,
    )
  }

  private fun addBounds(
    width: Float,
    solids: MutableList<RectBlock>,
  ) {
    solids.add(RectBlock(-30f, 0f, 30f, 540f))
    solids.add(RectBlock(width, 0f, 30f, 540f))
    solids.add(RectBlock(0f, -30f, width, 30f))
  }

  /**
   * Preserves the iconic handcrafted opening levels 1..16 from the original game,
   * enhanced with secret walls, dash/slide shortcuts, and native world theming.
   */
  private fun buildClassicHandcrafted(slot: Int): LevelDef {
    val solids = mutableListOf<RectBlock>()
    val secretWalls = mutableListOf<RectBlock>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val fallings = mutableListOf<FallingFloor>()
    val spikes = mutableListOf<SpikeTrap>()
    val hiddenSpikes = mutableListOf<HiddenSpike>()
    val movingPlatforms = mutableListOf<MovingPlatform>()
    val saws = mutableListOf<SawObstacle>()
    val slidingBlocks = mutableListOf<SlidingBlock>()
    val bounces = mutableListOf<BouncePad>()
    val crushers = mutableListOf<SlamCrusher>()
    val lasers = mutableListOf<LaserBeam>()
    val reverseOrbs = mutableListOf<ReverseOrb>()
    val fakeExits = mutableListOf<FakeExit>()
    val fakeCheckpoints = mutableListOf<Point2f>()
    val enemies = mutableListOf<EnemySpawn>()
    val secretGems = mutableListOf<SecretGem>()

    var width = 960f
    var checkpoint: Point2f? = null
    var exit = ExitDoor(874f, 388f)
    var name = "TRUST ISSUES"
    var world = 1
    var id = slot

    when (slot) {
      1 -> {
        name = "TRUST ISSUES"
        width = 1040f
        solids.add(RectBlock(0f, 440f, 340f, 100f))
        slidingBlocks.add(SlidingBlock(340f, 440f, 115f, 100f, 0f, 155f, 650f, 285f, 310f, 105f, 140f))
        secretGems.add(SecretGem(398f, 372f, isTrap = true))
        solids.add(RectBlock(455f, 440f, 150f, 100f))
        hiddenSpikes.add(HiddenSpike(515f, 418f, 46f, 22f, SpikeDir.UP, 475f, 330f, 105f, 110f, 0.02f))
        fallings.add(FallingFloor(605f, 440f, 110f, 100f, 48f, 0.05f, 740f))
        solids.add(RectBlock(715f, 440f, 325f, 100f))
        fakeExits.add(FakeExit(945f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(745f, 360f, 85f, 22f))
        solids.add(RectBlock(850f, 290f, 130f, 24f))
        exit = ExitDoor(905f, 238f)
      }
      2 -> {
        name = "FAKE DOOR"
        width = 1020f
        solids.add(RectBlock(0f, 440f, 290f, 100f))
        solids.add(RectBlock(290f, 380f, 95f, 60f))
        fakeCheckpoints.add(Point2f(328f, 336f))
        fallings.add(FallingFloor(385f, 440f, 105f, 100f, 44f, 0.05f, 740f))
        solids.add(RectBlock(490f, 440f, 530f, 100f))
        hiddenSpikes.add(HiddenSpike(510f, 418f, 56f, 22f, SpikeDir.UP, 470f, 330f, 105f, 115f, 0.02f))
        fakeExits.add(FakeExit(920f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(600f, 360f, 105f, 22f))
        hiddenSpikes.add(HiddenSpike(645f, 338f, 40f, 22f, SpikeDir.UP, 615f, 260f, 85f, 105f, 0.02f))
        solids.add(RectBlock(755f, 285f, 185f, 24f))
        solids.add(RectBlock(740f, 145f, 175f, 28f))
        hiddenSpikes.add(HiddenSpike(775f, 173f, 70f, 22f, SpikeDir.DOWN, 745f, 175f, 110f, 120f, 0.02f))
        exit = ExitDoor(880f, 233f)
      }
      3 -> {
        name = "FALLING APART"
        width = 1020f
        solids.add(RectBlock(0f, 440f, 210f, 100f))
        fallings.add(FallingFloor(210f, 440f, 115f, 100f, 48f, 0.045f, 760f))
        solids.add(RectBlock(325f, 440f, 130f, 100f))
        hiddenSpikes.add(HiddenSpike(365f, 418f, 46f, 22f, SpikeDir.UP, 335f, 340f, 90f, 100f, 0.02f))
        fallings.add(FallingFloor(455f, 440f, 115f, 100f, 48f, 0.04f, 780f))
        secretGems.add(SecretGem(512f, 388f, isTrap = true))
        solids.add(RectBlock(570f, 440f, 450f, 100f))
        slidingBlocks.add(SlidingBlock(715f, 440f, 95f, 100f, 0f, 150f, 640f, 675f, 320f, 100f, 130f))
        hiddenSpikes.add(HiddenSpike(840f, 418f, 48f, 22f, SpikeDir.UP, 800f, 330f, 105f, 110f, 0.02f))
        exit = ExitDoor(935f, 388f)
      }
      4 -> {
        name = "CEILING CRUSH"
        solids.add(RectBlock(0f, 440f, 385f, 100f))
        fallings.add(FallingFloor(385f, 440f, 100f, 100f, 45f, 0.04f, 750f))
        solids.add(RectBlock(485f, 440f, 475f, 100f))
        solids.add(RectBlock(315f, 165f, 290f, 34f))
        hiddenSpikes.add(HiddenSpike(390f, 199f, 120f, 24f, SpikeDir.DOWN, 350f, 200f, 185f, 240f, 0.02f))
        spikes.add(SpikeTrap(610f, 418f, 46f, 22f, SpikeDir.UP))
        hiddenSpikes.add(HiddenSpike(695f, 418f, 48f, 22f, SpikeDir.UP, 665f, 335f, 95f, 105f, 0.02f))
        fakeExits.add(FakeExit(790f, 388f, mode = FakeExitMode.DROP))
      }
      5 -> {
        name = "RUNAWAY EXIT"
        width = 1080f
        solids.add(RectBlock(0f, 440f, 290f, 100f))
        fallings.add(FallingFloor(290f, 440f, 90f, 100f, 45f, 0.04f, 760f))
        solids.add(RectBlock(440f, 440f, 165f, 100f))
        spikes.add(SpikeTrap(495f, 418f, 44f, 22f, SpikeDir.UP))
        hiddenSpikes.add(HiddenSpike(555f, 418f, 44f, 22f, SpikeDir.UP, 520f, 340f, 85f, 100f, 0.02f))
        solids.add(RectBlock(685f, 440f, 395f, 100f))
        fakeExits.add(FakeExit(750f, 388f, mode = FakeExitMode.FLEE))
        hiddenSpikes.add(HiddenSpike(845f, 418f, 54f, 22f, SpikeDir.UP, 810f, 340f, 105f, 100f, 0.02f))
        fakeExits.add(FakeExit(995f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(895f, 346f, 130f, 24f))
        exit = ExitDoor(945f, 294f)
      }
      6 -> {
        name = "SHY PLATFORM"
        width = 1040f
        solids.add(RectBlock(0f, 440f, 200f, 100f))
        movingPlatforms.add(MovingPlatform(255f, 400f, 95f, 22f, 125f, 0f, 285f, MoveTriggerMode.ON_APPROACH, 95f))
        solids.add(RectBlock(485f, 390f, 115f, 150f))
        fakeCheckpoints.add(Point2f(525f, 346f))
        crumbles.add(CrumblePlatform(645f, 360f, 85f, 22f, 0.14f, 1.9f))
        saws.add(SawObstacle(755f, 340f, 21f, 0f, -105f, 195f))
        solids.add(RectBlock(800f, 440f, 240f, 100f))
        hiddenSpikes.add(HiddenSpike(855f, 418f, 48f, 22f, SpikeDir.UP, 825f, 340f, 95f, 100f, 0.02f))
        exit = ExitDoor(955f, 388f)
      }
      7 -> {
        name = "DOUBLE BLUFF"
        width = 1140f
        solids.add(RectBlock(0f, 440f, 260f, 100f))
        hiddenSpikes.add(HiddenSpike(185f, 418f, 48f, 22f, SpikeDir.UP, 155f, 350f, 90f, 90f, 0.02f))
        solids.add(RectBlock(355f, 385f, 100f, 24f))
        fallings.add(FallingFloor(505f, 385f, 95f, 24f, 44f, 0.045f, 720f))
        secretGems.add(SecretGem(552f, 336f, isTrap = true))
        solids.add(RectBlock(665f, 440f, 475f, 100f))
        checkpoint = Point2f(695f, 396f)
        slidingBlocks.add(SlidingBlock(815f, 440f, 105f, 100f, 0f, 150f, 640f, 775f, 325f, 115f, 125f))
        hiddenSpikes.add(HiddenSpike(945f, 418f, 48f, 22f, SpikeDir.UP, 910f, 340f, 95f, 100f, 0.02f))
        exit = ExitDoor(1045f, 388f)
      }
      8 -> {
        name = "BOUNCE TRAP"
        width = 1080f
        solids.add(RectBlock(0f, 440f, 285f, 100f))
        bounces.add(BouncePad(220f, 422f, 46f, 18f, 840f))
        solids.add(RectBlock(180f, 125f, 130f, 32f))
        spikes.add(SpikeTrap(190f, 157f, 108f, 22f, SpikeDir.DOWN))
        solids.add(RectBlock(375f, 310f, 125f, 24f))
        enemies.add(EnemySpawn(425f, 282f, 380f, 495f, EnemyKind.STALKER, 125f))
        crumbles.add(CrumblePlatform(565f, 310f, 88f, 22f, 0.15f, 1.9f))
        solids.add(RectBlock(730f, 440f, 350f, 100f))
        hiddenSpikes.add(HiddenSpike(815f, 418f, 52f, 22f, SpikeDir.UP, 780f, 340f, 105f, 100f, 0.02f))
        fakeExits.add(FakeExit(985f, 388f, mode = FakeExitMode.FLEE))
        solids.add(RectBlock(880f, 346f, 125f, 24f))
        exit = ExitDoor(925f, 294f)
      }
      9 -> {
        name = "SLAM THWOMP"
        width = 1200f
        solids.add(RectBlock(0f, 440f, 510f, 100f))
        crushers.add(SlamCrusher(295f, 165f, 76f, 54f, 220f, 990f, 275f, 215f, 120f, 225f))
        hiddenSpikes.add(HiddenSpike(410f, 418f, 46f, 22f, SpikeDir.UP, 380f, 340f, 95f, 100f, 0.02f))
        solids.add(RectBlock(605f, 400f, 130f, 140f))
        checkpoint = Point2f(645f, 356f)
        saws.add(SawObstacle(815f, 350f, 22f, 135f, 0f, 235f))
        solids.add(RectBlock(785f, 440f, 415f, 100f))
        fakeExits.add(FakeExit(920f, 388f, mode = FakeExitMode.DROP))
        crushers.add(SlamCrusher(1000f, 165f, 68f, 50f, 224f, 1020f, 985f, 215f, 105f, 225f))
        exit = ExitDoor(1115f, 388f)
      }
      10 -> {
        name = "ORANGE GATE"
        width = 1400f
        solids.add(RectBlock(0f, 440f, 230f, 100f))
        crumbles.add(CrumblePlatform(270f, 400f, 82f, 22f, 0.15f, 1.9f))
        solids.add(RectBlock(400f, 360f, 170f, 180f))
        fakeCheckpoints.add(Point2f(435f, 316f))
        checkpoint = Point2f(525f, 316f)
        movingPlatforms.add(MovingPlatform(625f, 360f, 96f, 22f, 135f, 0f, 165f, MoveTriggerMode.ALWAYS))
        saws.add(SawObstacle(765f, 295f, 22f, 0f, 105f, 195f))
        solids.add(RectBlock(890f, 440f, 510f, 100f))
        crushers.add(SlamCrusher(955f, 165f, 70f, 50f, 224f, 1010f, 935f, 215f, 115f, 225f))
        fakeExits.add(FakeExit(1165f, 388f, mode = FakeExitMode.SPIKES))
        fakeExits.add(FakeExit(1290f, 388f, mode = FakeExitMode.DROP))
        solids.add(RectBlock(1185f, 305f, 165f, 24f))
        secretWalls.add(RectBlock(1365f, 340f, 35f, 100f))
        secretGems.add(SecretGem(1320f, 405f, unlocksSecretLevelId = 217))
        exit = ExitDoor(1275f, 253f)
      }
      11 -> {
        id = 19
        world = 2
        name = "GLASS STEPS"
        width = 1060f
        solids.add(RectBlock(0f, 440f, 180f, 100f))
        for (i in 0 until 5) {
          crumbles.add(CrumblePlatform(225f + i * 120f, 410f - (i % 2) * 38f, 82f, 22f, 0.14f, 1.9f))
        }
        secretGems.add(SecretGem(465f, 340f, isTrap = true))
        solids.add(RectBlock(840f, 440f, 220f, 100f))
        hiddenSpikes.add(HiddenSpike(890f, 418f, 48f, 22f, SpikeDir.UP, 855f, 340f, 95f, 100f, 0.02f))
        exit = ExitDoor(980f, 388f)
      }
      12 -> {
        id = 20
        world = 2
        name = "WALL AMBUSH"
        width = 1140f
        solids.add(RectBlock(0f, 440f, 220f, 100f))
        fallings.add(FallingFloor(220f, 440f, 100f, 100f, 48f, 0.045f, 760f))
        solids.add(RectBlock(375f, 385f, 120f, 155f))
        solids.add(RectBlock(640f, 230f, 40f, 150f))
        hiddenSpikes.add(HiddenSpike(618f, 305f, 22f, 66f, SpikeDir.LEFT, 555f, 275f, 70f, 115f, 0.02f))
        crumbles.add(CrumblePlatform(545f, 385f, 88f, 22f, 0.14f, 1.9f))
        solids.add(RectBlock(750f, 440f, 390f, 100f))
        fakeExits.add(FakeExit(1045f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(870f, 345f, 125f, 24f))
        exit = ExitDoor(915f, 293f)
      }
      13 -> {
        id = 21
        world = 2
        name = "FALSE BRIDGE"
        width = 1160f
        solids.add(RectBlock(0f, 440f, 245f, 100f))
        slidingBlocks.add(SlidingBlock(245f, 440f, 115f, 100f, 0f, 150f, 660f, 215f, 315f, 105f, 125f))
        solids.add(RectBlock(360f, 440f, 160f, 100f))
        fakeCheckpoints.add(Point2f(405f, 396f))
        checkpoint = Point2f(475f, 396f)
        crumbles.add(CrumblePlatform(565f, 400f, 80f, 22f, 0.13f, 1.85f))
        movingPlatforms.add(MovingPlatform(700f, 380f, 90f, 22f, 125f, 0f, 235f, MoveTriggerMode.ON_STEP))
        solids.add(RectBlock(910f, 440f, 250f, 100f))
        hiddenSpikes.add(HiddenSpike(960f, 418f, 48f, 22f, SpikeDir.UP, 925f, 340f, 95f, 100f, 0.02f))
        exit = ExitDoor(1070f, 388f)
      }
      14 -> {
        id = 22
        world = 2
        name = "LASER HALL"
        width = 1160f
        solids.add(RectBlock(0f, 440f, 1160f, 100f))
        lasers.add(LaserBeam(295f, 120f, 295f, 440f, 1.9f, 0.85f, 0f))
        lasers.add(LaserBeam(515f, 120f, 515f, 440f, 1.9f, 0.85f, 0.95f))
        fallings.add(FallingFloor(640f, 440f, 95f, 100f, 44f, 0.045f, 750f))
        hiddenSpikes.add(HiddenSpike(755f, 418f, 50f, 22f, SpikeDir.UP, 720f, 330f, 105f, 110f, 0.02f))
        lasers.add(LaserBeam(900f, 120f, 900f, 440f, 1.7f, 0.78f, 0.4f))
        exit = ExitDoor(1065f, 388f)
      }
      15 -> {
        id = 23
        world = 2
        name = "MIND CURSE"
        width = 1240f
        solids.add(RectBlock(0f, 440f, 315f, 100f))
        reverseOrbs.add(ReverseOrb(260f, 405f, 15f, 3.8f))
        crumbles.add(CrumblePlatform(375f, 405f, 88f, 22f, 0.14f, 1.8f))
        solids.add(RectBlock(520f, 380f, 160f, 160f))
        checkpoint = Point2f(580f, 336f)
        fallings.add(FallingFloor(735f, 390f, 95f, 24f, 48f, 0.045f, 740f))
        solids.add(RectBlock(890f, 440f, 350f, 100f))
        enemies.add(EnemySpawn(960f, 412f, 900f, 1080f, EnemyKind.STALKER, 130f))
        hiddenSpikes.add(HiddenSpike(1040f, 418f, 46f, 22f, SpikeDir.UP, 1010f, 340f, 90f, 100f, 0.02f))
        exit = ExitDoor(1155f, 388f)
      }
      else -> {
        id = 24
        world = 2
        name = "MAGMA SPRINT"
        width = 1280f
        solids.add(RectBlock(0f, 440f, 240f, 100f))
        bounces.add(BouncePad(180f, 422f, 46f, 18f, 860f))
        crumbles.add(CrumblePlatform(300f, 280f, 88f, 22f, 0.14f, 1.8f))
        crumbles.add(CrumblePlatform(455f, 250f, 88f, 22f, 0.14f, 1.8f))
        solids.add(RectBlock(610f, 290f, 140f, 24f))
        checkpoint = Point2f(660f, 246f)
        enemies.add(EnemySpawn(645f, 260f, 615f, 735f, EnemyKind.JUMPER, 120f))
        lasers.add(LaserBeam(790f, 100f, 790f, 430f, 1.9f, 0.85f, 0f))
        fallings.add(FallingFloor(830f, 360f, 92f, 24f, 48f, 0.045f, 750f))
        solids.add(RectBlock(980f, 440f, 300f, 100f))
        fakeExits.add(FakeExit(1195f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(1035f, 346f, 125f, 24f))
        exit = ExitDoor(1080f, 294f)
      }
    }

    addBounds(width, solids)
    return LevelDef(
      id = id,
      world = world,
      name = name,
      width = width,
      spawn = Point2f(52f, 400f),
      checkpoint = checkpoint,
      fakeCheckpoints = fakeCheckpoints,
      exit = exit,
      fakeExits = fakeExits,
      solids = solids,
      secretWalls = secretWalls,
      crumbles = crumbles,
      fallings = fallings,
      spikes = spikes,
      hiddenSpikes = hiddenSpikes,
      movingPlatforms = movingPlatforms,
      saws = saws,
      slidingBlocks = slidingBlocks,
      bounces = bounces,
      crushers = crushers,
      lasers = lasers,
      reverseOrbs = reverseOrbs,
      enemies = enemies,
      secretGems = secretGems,
      risingLava = if (world == 2 && id == 24) RisingLavaConfig(532f, 438f, 11f) else null,
      parTimeSec = 18f + slot,
    )
  }

  private val LEVEL_NAMES =
    listOf(
      "SHARP WELCOME", "BROKEN PROMISE", "BLADE CORRIDOR", "MIND THE GAP", "CEILING SNARE",
      "SLIPPERY SLOPE", "DOUBLE CROSS", "PISTON PANIC", "SPRING LOADED", "DEVIL'S GATE",
      "THE LONG DROP", "DECOY ESCAPE", "CRUMBLE DANCE", "LASER TIMING", "SHADOW BITE",
      "TRIPLE BLUFF", "SKY BREAKER", "TRAPDOOR ALLEY", "SAW SYMPHONY", "OMEGA TRIAL",
    )

  private val BOSS_NAMES =
    listOf(
      "ORANGE TYRANT", "MAGMA WARDEN", "FROST PHANTOM", "VOID WATCHER",
      "SYNTH OVERLORD", "BRIAR FIEND", "DREAD SPECTRE", "CLOCKWORK TITAN",
      "NEBULA ARCHON", "ABYSS WYRM", "ECLIPSE DEMON", "OMEGA DEVIL KING",
    )

  private fun buildExpandedLevel(id: Int): LevelDef {
    val world = worldForLevel(id)
    val stageInWorld = ((id - 1) % 18) + 1
    val isBoss = stageInWorld == 18
    val rng = Random((id * 1103515245L + 12345L))
    val difficulty = ((id - 10).coerceAtLeast(1) / 180f).coerceIn(0.24f, 1.0f)

    // Secret level unlocks hidden inside Worlds 2, 5, 6, 10
    val secretUnlockId =
      when (id) {
        30 -> 217
        82 -> 218
        101 -> 219
        174 -> 220
        else -> null
      }

    val name =
      if (isBoss) "BOSS: ${BOSS_NAMES[world - 1]}"
      else LEVEL_NAMES[(id * 7 + stageInWorld) % LEVEL_NAMES.size]

    return buildProceduralBody(id, world, name, rng, difficulty, isBoss, secretUnlockId)
  }

  private fun buildProceduralBody(
    id: Int,
    world: Int,
    name: String,
    rng: Random,
    difficulty: Float,
    isBoss: Boolean,
    secretUnlockId: Int?,
  ): LevelDef {
    val solids = mutableListOf<RectBlock>()
    val secretWalls = mutableListOf<RectBlock>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val fallings = mutableListOf<FallingFloor>()
    val spikes = mutableListOf<SpikeTrap>()
    val hiddenSpikes = mutableListOf<HiddenSpike>()
    val movingPlatforms = mutableListOf<MovingPlatform>()
    val saws = mutableListOf<SawObstacle>()
    val slidingBlocks = mutableListOf<SlidingBlock>()
    val bounces = mutableListOf<BouncePad>()
    val crushers = mutableListOf<SlamCrusher>()
    val lasers = mutableListOf<LaserBeam>()
    val reverseOrbs = mutableListOf<ReverseOrb>()
    val gravityZones = mutableListOf<GravityZone>()
    val teleporters = mutableListOf<TeleportPair>()
    val fakeExits = mutableListOf<FakeExit>()
    val fakeCheckpoints = mutableListOf<Point2f>()
    val enemies = mutableListOf<EnemySpawn>()
    val secretGems = mutableListOf<SecretGem>()

    val isIceWorld = world == 3
    val hasGravityFlip = (world == 9 || world == 12) && (id % 3 == 0) && !isBoss
    if (hasGravityFlip) {
      return buildGravityFlipStage(id, world, name, rng, difficulty)
    }

    val segments = if (isBoss) 6 else 7 + (id % 3)
    val startPadW = 165f
    solids.add(RectBlock(0f, 440f, startPadW, 100f, isIce = isIceWorld))

    var cursorX = startPadW
    var cursorY = 440f
    var prevY: Float
    var checkpoint: Point2f? = null
    var placedCheckpoint = false

    for (s in 0 until segments) {
      val gap = (82f + rng.nextFloat() * 44f).roundToInt().toFloat()
      val segW = (92f + rng.nextFloat() * 48f).roundToInt().toFloat()
      prevY = cursorY
      val deltaY = ((rng.nextFloat() - 0.5f) * 92f).roundToInt().toFloat()
      cursorY = max(240f, min(435f, cursorY + deltaY))
      cursorX += gap

      if (!placedCheckpoint && s >= segments / 2) {
        solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
        checkpoint = Point2f(cursorX + segW * 0.45f, cursorY - 44f)
        placedCheckpoint = true
        // Ambush right past the checkpoint so relaxing kills you
        hiddenSpikes.add(
          HiddenSpike(
            cursorX + segW - 42f, cursorY - 22f, 40f, 22f, SpikeDir.UP,
            cursorX + segW - 72f, cursorY - 105f, 84f, 105f, 0.02f,
          )
        )
        cursorX += segW
        continue
      }

      val roll = (s + id + world * 3) % 10
      when (roll) {
        0 -> {
          crumbles.add(CrumblePlatform(cursorX, cursorY, min(92f, segW), 22f, max(0.10f, 0.16f - difficulty * 0.05f), 1.75f))
          if (rng.nextFloat() < 0.55f) {
            saws.add(SawObstacle(cursorX + segW * 0.5f, cursorY - 82f, 20f, 0f, 55f, 170f + difficulty * 110f))
          }
        }
        1 -> {
          fallings.add(FallingFloor(cursorX, cursorY, min(98f, segW), 26f, 48f, max(0.03f, 0.055f - difficulty * 0.02f), 740f + difficulty * 180f))
          if (rng.nextFloat() < 0.55f) {
            secretGems.add(SecretGem(cursorX + segW * 0.5f, cursorY - 46f, isTrap = true))
          }
        }
        2 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          hiddenSpikes.add(HiddenSpike(cursorX + segW * 0.28f, cursorY - 22f, 44f, 22f, SpikeDir.UP, cursorX + segW * 0.08f, cursorY - 105f, 92f, 105f, 0.02f))
          saws.add(SawObstacle(cursorX + segW * 0.65f, cursorY - 22f, 21f, 0f, -105f, 175f + difficulty * 135f))
        }
        3 -> {
          val mode = if (rng.nextFloat() < 0.4f) MoveTriggerMode.ALWAYS else MoveTriggerMode.ON_APPROACH
          movingPlatforms.add(MovingPlatform(cursorX, cursorY, min(88f, segW), 22f, if (mode == MoveTriggerMode.ALWAYS) 48f else 78f, if (mode == MoveTriggerMode.ALWAYS) -58f else 0f, 165f + difficulty * 115f, mode, 92f))
        }
        4 -> {
          val trapW = min(74f, segW * 0.72f)
          slidingBlocks.add(SlidingBlock(cursorX, cursorY, trapW, 540f - cursorY, 0f, 155f, 640f + difficulty * 165f, cursorX - 32f, cursorY - 120f, 82f, 125f))
          solids.add(RectBlock(cursorX + trapW, cursorY, segW - trapW, 540f - cursorY, isIce = isIceWorld))
          if (rng.nextFloat() < 0.5f) {
            hiddenSpikes.add(HiddenSpike(cursorX + trapW + 4f, cursorY - 22f, max(28f, segW - trapW - 8f), 22f, SpikeDir.UP, cursorX + trapW - 18f, cursorY - 95f, 70f, 95f, 0.02f))
          }
        }
        5 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val ceilY = max(80f, min(prevY, cursorY) - 145f)
          solids.add(RectBlock(cursorX - 10f, ceilY, segW + 20f, 28f))
          hiddenSpikes.add(HiddenSpike(cursorX + 10f, ceilY + 28f, max(48f, segW - 20f), 22f, SpikeDir.DOWN, cursorX - 6f, ceilY + 28f, segW + 12f, 130f, 0.02f))
          if (rng.nextFloat() < 0.45f) {
            fakeCheckpoints.add(Point2f(cursorX + segW * 0.45f, cursorY - 44f))
          }
        }
        6 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val crY = max(72f, cursorY - 220f)
          crushers.add(SlamCrusher(cursorX + segW * 0.5f - 32f, crY, 64f, 48f, cursorY - crY - 50f, 960f + difficulty * 210f, cursorX + segW * 0.5f - 54f, crY + 45f, 108f, cursorY - crY))
        }
        7 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          lasers.add(LaserBeam(cursorX + segW * 0.35f, 85f, cursorX + segW * 0.35f, cursorY, max(1.5f, 2.2f - difficulty * 0.5f), 0.85f, (s * 0.6f) % 1.8f))
          if (difficulty > 0.4f) {
            lasers.add(LaserBeam(cursorX + segW * 0.75f, 85f, cursorX + segW * 0.75f, cursorY, max(1.5f, 2.2f - difficulty * 0.5f), 0.80f, ((s + 1) * 0.9f) % 1.8f))
          }
        }
        8 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val enemyKind =
            when {
              world == 7 || world == 11 || world == 12 -> EnemyKind.STALKER
              world == 6 || world == 9 || s % 2 == 0 -> EnemyKind.JUMPER
              else -> EnemyKind.STALKER
            }
          enemies.add(EnemySpawn(cursorX + segW * 0.5f, cursorY - 28f, cursorX + 8f, cursorX + segW - 8f, enemyKind, 120f + difficulty * 85f))
        }
        else -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          if (world >= 2 && rng.nextFloat() < 0.55f) {
            reverseOrbs.add(ReverseOrb(cursorX + segW * 0.5f, cursorY - 36f, 15f, 3.6f))
            if (rng.nextFloat() < 0.6f) {
              hiddenSpikes.add(HiddenSpike(cursorX + segW - 42f, cursorY - 22f, 40f, 22f, SpikeDir.UP, cursorX + segW - 72f, cursorY - 95f, 80f, 95f, 0.02f))
            }
          } else if (world >= 4 && rng.nextFloat() < 0.5f) {
            teleporters.add(TeleportPair(cursorX + 24f, cursorY - 26f, cursorX + segW - 24f, cursorY - 26f))
          } else {
            bounces.add(BouncePad(cursorX + segW * 0.5f - 22f, cursorY - 18f, 44f, 18f, 860f))
          }
        }
      }

      if (secretUnlockId != null && s == 2) {
        secretGems.add(SecretGem(cursorX + segW * 0.5f, cursorY - 72f, unlocksSecretLevelId = secretUnlockId))
      } else if (rng.nextFloat() < 0.30f) {
        // 50% of stray gems are deadly mimic baits!
        secretGems.add(SecretGem(cursorX + segW * 0.5f, cursorY - 62f, unlocksSecretLevelId = null, isTrap = rng.nextFloat() < 0.50f))
      }

      cursorX += segW
    }

    // End / Boss Arena with Deceptive Door Placement
    val endX = cursorX + 95f
    val endY = if (isBoss) 420f else max(265f, min(435f, cursorY + 20f))
    val endW = if (isBoss) 540f else 285f
    val totalWidth = endX + endW
    solids.add(RectBlock(endX, endY, endW, 540f - endY, isIce = isIceWorld))

    val boss =
      if (isBoss) {
        BossConfig(
          name = BOSS_NAMES[world - 1],
          x = endX + 320f,
          y = endY - 76f,
          hp = 4 + (world / 3),
          arenaLeft = endX + 40f,
          arenaRight = totalWidth - 70f,
        )
      } else null

    val exit: ExitDoor
    if (!isBoss) {
      val modes = FakeExitMode.entries
      if (id % 2 == 0) {
        // Put Fake Exit at the obvious far-right corner, and hide Real Exit up on a high ledge!
        fakeExits.add(FakeExit(totalWidth - 74f, endY - 52f, mode = modes[id % modes.size]))
        solids.add(RectBlock(endX + 42f, endY - 94f, 125f, 22f))
        hiddenSpikes.add(HiddenSpike(endX + 185f, endY - 22f, 44f, 22f, SpikeDir.UP, endX + 160f, endY - 95f, 80f, 95f, 0.02f))
        exit = ExitDoor(endX + 86f, endY - 146f)
      } else {
        // Decoy door + fake checkpoint right before a guarded real exit
        fakeExits.add(FakeExit(endX + 42f, endY - 52f, mode = modes[(id + 1) % modes.size]))
        if (rng.nextFloat() < 0.7f) {
          fakeCheckpoints.add(Point2f(endX + 118f, endY - 44f))
        }
        hiddenSpikes.add(HiddenSpike(totalWidth - 135f, endY - 22f, 44f, 22f, SpikeDir.UP, totalWidth - 165f, endY - 105f, 82f, 105f, 0.02f))
        exit = ExitDoor(totalWidth - 74f, endY - 52f)
      }
    } else {
      exit = ExitDoor(totalWidth - 74f, endY - 52f)
    }

    addBounds(totalWidth, solids)

    val darkness =
      if (world == 4 || world == 11 || (world == 12 && id % 2 == 0)) {
        max(138f, 200f - difficulty * 55f)
      } else null

    val risingLava =
      if ((world == 2 || world == 12) && (id % 3 == 0) && !isBoss) {
        RisingLavaConfig(532f, 415f, 11f + difficulty * 8f)
      } else null

    val chaseWall =
      if ((world == 11 || world == 12 || world == 8) && (id % 4 == 1) && !isBoss) {
        ChaseWallConfig(-65f, totalWidth - 260f, 85f + difficulty * 45f)
      } else null

    return LevelDef(
      id = id,
      world = world,
      name = name,
      width = totalWidth,
      spawn = Point2f(52f, 400f),
      checkpoint = checkpoint,
      fakeCheckpoints = fakeCheckpoints,
      exit = exit,
      fakeExits = fakeExits,
      solids = solids,
      secretWalls = secretWalls,
      crumbles = crumbles,
      fallings = fallings,
      spikes = spikes,
      hiddenSpikes = hiddenSpikes,
      movingPlatforms = movingPlatforms,
      saws = saws,
      slidingBlocks = slidingBlocks,
      bounces = bounces,
      crushers = crushers,
      lasers = lasers,
      reverseOrbs = reverseOrbs,
      gravityZones = gravityZones,
      teleporters = teleporters,
      enemies = enemies,
      boss = boss,
      secretGems = secretGems,
      risingLava = risingLava,
      chaseWall = chaseWall,
      darknessRadius = darkness,
      parTimeSec = if (isBoss) 42f else 22f + difficulty * 14f,
    )
  }

  private fun buildGravityFlipStage(
    id: Int,
    world: Int,
    name: String,
    rng: Random,
    difficulty: Float,
  ): LevelDef {
    val solids = mutableListOf<RectBlock>()
    val gravityZones = mutableListOf<GravityZone>()
    val hiddenSpikes = mutableListOf<HiddenSpike>()
    val fallings = mutableListOf<FallingFloor>()
    val saws = mutableListOf<SawObstacle>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val fakeExits = mutableListOf<FakeExit>()
    val secretGems = mutableListOf<SecretGem>()

    solids.add(RectBlock(0f, 440f, 270f, 100f))
    gravityZones.add(GravityZone(205f, 280f, 54f, 160f, -1))
    solids.add(RectBlock(195f, 60f, 285f, 32f))
    hiddenSpikes.add(HiddenSpike(340f, 92f, 52f, 22f, SpikeDir.DOWN, 310f, 92f, 100f, 115f, 0.02f))
    solids.add(RectBlock(565f, 60f, 260f, 32f))
    saws.add(SawObstacle(695f, 104f, 21f, 0f, 100f, 185f + difficulty * 95f))
    gravityZones.add(GravityZone(775f, 92f, 54f, 180f, 1))
    solids.add(RectBlock(760f, 440f, 155f, 100f))
    fallings.add(FallingFloor(915f, 440f, 80f, 100f, 44f, 0.045f, 760f))
    secretGems.add(SecretGem(955f, 392f, isTrap = true))
    crumbles.add(CrumblePlatform(1045f, 410f, 82f, 22f, 0.14f, 1.85f))
    solids.add(RectBlock(1175f, 440f, 235f, 100f))
    fakeExits.add(FakeExit(1325f, 388f, mode = FakeExitMode.SPIKES))
    solids.add(RectBlock(1190f, 346f, 110f, 24f))

    val width = 1410f
    addBounds(width, solids)

    return LevelDef(
      id = id,
      world = world,
      name = name,
      width = width,
      spawn = Point2f(52f, 400f),
      checkpoint = Point2f(830f, 396f),
      exit = ExitDoor(1225f, 294f),
      fakeExits = fakeExits,
      solids = solids,
      crumbles = crumbles,
      fallings = fallings,
      hiddenSpikes = hiddenSpikes,
      saws = saws,
      gravityZones = gravityZones,
      secretGems = secretGems,
      parTimeSec = 24f,
    )
  }

  private fun buildSecretLevel(id: Int): LevelDef {
    val solids = mutableListOf<RectBlock>()
    val teleporters = mutableListOf<TeleportPair>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val fallings = mutableListOf<FallingFloor>()
    val hiddenSpikes = mutableListOf<HiddenSpike>()
    val fakeExits = mutableListOf<FakeExit>()
    val lasers = mutableListOf<LaserBeam>()
    val reverseOrbs = mutableListOf<ReverseOrb>()
    val secretGems = mutableListOf<SecretGem>()

    val idx = id - MAIN_LEVEL_COUNT
    val width = 1280f
    solids.add(RectBlock(0f, 440f, 235f, 100f))
    teleporters.add(TeleportPair(185f, 412f, 325f, 300f))
    solids.add(RectBlock(285f, 330f, 195f, 24f))
    lasers.add(LaserBeam(415f, 95f, 415f, 330f, 1.75f, 0.72f, 0f))
    crumbles.add(CrumblePlatform(535f, 330f, 84f, 22f, 0.14f, 1.8f))
    solids.add(RectBlock(685f, 370f, 180f, 170f))
    reverseOrbs.add(ReverseOrb(775f, 334f, 15f, 3.4f))
    fallings.add(FallingFloor(865f, 440f, 85f, 100f, 44f, 0.045f, 760f))
    solids.add(RectBlock(950f, 440f, 330f, 100f))
    hiddenSpikes.add(HiddenSpike(1085f, 418f, 46f, 22f, SpikeDir.UP, 1055f, 340f, 90f, 100f, 0.02f))
    fakeExits.add(FakeExit(1195f, 388f, mode = FakeExitMode.FLEE))
    solids.add(RectBlock(1010f, 346f, 120f, 24f))
    secretGems.add(SecretGem(1040f, 400f))
    addBounds(width, solids)

    return LevelDef(
      id = id,
      world = 12,
      name = "SECRET VAULT #$idx",
      width = width,
      spawn = Point2f(52f, 400f),
      checkpoint = Point2f(725f, 326f),
      exit = ExitDoor(1050f, 294f),
      fakeExits = fakeExits,
      solids = solids,
      crumbles = crumbles,
      fallings = fallings,
      hiddenSpikes = hiddenSpikes,
      lasers = lasers,
      reverseOrbs = reverseOrbs,
      teleporters = teleporters,
      secretGems = secretGems,
      isSecretLevel = true,
      parTimeSec = 22f,
    )
  }
}
