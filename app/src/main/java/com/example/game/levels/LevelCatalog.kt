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
        solids.add(RectBlock(0f, 440f, 380f, 100f))
        slidingBlocks.add(SlidingBlock(380f, 440f, 120f, 100f, 0f, 140f, 540f, 315f, 320f, 110f, 130f))
        solids.add(RectBlock(500f, 440f, 460f, 100f))
        hiddenSpikes.add(HiddenSpike(680f, 418f, 48f, 22f, SpikeDir.UP, 640f, 340f, 110f, 100f, 0.03f))
      }
      2 -> {
        name = "FAKE DOOR"
        solids.add(RectBlock(0f, 440f, 960f, 100f))
        solids.add(RectBlock(320f, 380f, 90f, 60f))
        hiddenSpikes.add(HiddenSpike(450f, 418f, 54f, 22f, SpikeDir.UP, 415f, 340f, 100f, 105f))
        fakeExits.add(FakeExit(860f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(590f, 365f, 110f, 22f))
        solids.add(RectBlock(745f, 295f, 170f, 24f))
        exit = ExitDoor(845f, 243f)
      }
      3 -> {
        name = "FALLING APART"
        solids.add(RectBlock(0f, 440f, 230f, 100f))
        fallings.add(FallingFloor(230f, 440f, 115f, 100f, 45f, 0.09f, 620f))
        solids.add(RectBlock(345f, 440f, 145f, 100f))
        fallings.add(FallingFloor(490f, 440f, 115f, 100f, 45f, 0.07f, 660f))
        solids.add(RectBlock(605f, 440f, 355f, 100f))
        hiddenSpikes.add(HiddenSpike(740f, 418f, 48f, 22f, SpikeDir.UP, 705f, 330f, 100f, 110f))
      }
      4 -> {
        name = "CEILING CRUSH"
        solids.add(RectBlock(0f, 440f, 410f, 100f))
        solids.add(RectBlock(510f, 440f, 450f, 100f))
        solids.add(RectBlock(340f, 170f, 260f, 36f))
        hiddenSpikes.add(HiddenSpike(420f, 206f, 90f, 24f, SpikeDir.DOWN, 375f, 210f, 160f, 230f))
        spikes.add(SpikeTrap(640f, 418f, 46f, 22f, SpikeDir.UP))
      }
      5 -> {
        name = "RUNAWAY EXIT"
        width = 1040f
        solids.add(RectBlock(0f, 440f, 320f, 100f))
        solids.add(RectBlock(420f, 440f, 160f, 100f))
        solids.add(RectBlock(680f, 440f, 360f, 100f))
        spikes.add(SpikeTrap(475f, 418f, 44f, 22f, SpikeDir.UP))
        fakeExits.add(FakeExit(760f, 388f, mode = FakeExitMode.FLEE))
        hiddenSpikes.add(HiddenSpike(840f, 418f, 48f, 22f, SpikeDir.UP, 805f, 340f, 100f, 100f))
        exit = ExitDoor(965f, 388f)
      }
      6 -> {
        name = "SHY PLATFORM"
        width = 1000f
        solids.add(RectBlock(0f, 440f, 220f, 100f))
        movingPlatforms.add(MovingPlatform(265f, 400f, 105f, 22f, 110f, 0f, 240f, MoveTriggerMode.ON_APPROACH, 85f))
        solids.add(RectBlock(485f, 390f, 120f, 150f))
        crumbles.add(CrumblePlatform(645f, 360f, 95f, 22f, 0.24f, 2.2f))
        solids.add(RectBlock(785f, 440f, 215f, 100f))
        exit = ExitDoor(910f, 388f)
      }
      7 -> {
        name = "DOUBLE BLUFF"
        width = 1120f
        solids.add(RectBlock(0f, 440f, 270f, 100f))
        hiddenSpikes.add(HiddenSpike(195f, 418f, 48f, 22f, SpikeDir.UP, 165f, 350f, 90f, 90f))
        solids.add(RectBlock(365f, 385f, 110f, 24f))
        fallings.add(FallingFloor(520f, 385f, 95f, 24f, 38f, 0.1f, 580f))
        solids.add(RectBlock(675f, 440f, 445f, 100f))
        checkpoint = Point2f(705f, 396f)
        slidingBlocks.add(SlidingBlock(825f, 440f, 100f, 100f, 0f, 140f, 540f, 785f, 330f, 110f, 110f))
        exit = ExitDoor(1030f, 388f)
      }
      8 -> {
        name = "BOUNCE TRAP"
        width = 1040f
        solids.add(RectBlock(0f, 440f, 290f, 100f))
        bounces.add(BouncePad(225f, 422f, 46f, 18f, 830f))
        solids.add(RectBlock(190f, 125f, 115f, 32f))
        spikes.add(SpikeTrap(202f, 157f, 90f, 22f, SpikeDir.DOWN))
        solids.add(RectBlock(375f, 310f, 140f, 24f))
        crumbles.add(CrumblePlatform(575f, 310f, 95f, 22f, 0.25f, 2.0f))
        solids.add(RectBlock(745f, 440f, 295f, 100f))
        hiddenSpikes.add(HiddenSpike(835f, 418f, 48f, 22f, SpikeDir.UP, 800f, 340f, 100f, 100f))
        exit = ExitDoor(955f, 388f)
      }
      9 -> {
        name = "SLAM THWOMP"
        width = 1180f
        solids.add(RectBlock(0f, 440f, 510f, 100f))
        crushers.add(SlamCrusher(310f, 170f, 72f, 52f, 215f, 860f, 290f, 220f, 115f, 220f))
        solids.add(RectBlock(605f, 400f, 130f, 140f))
        checkpoint = Point2f(645f, 356f)
        saws.add(SawObstacle(815f, 350f, 22f, 120f, 0f, 195f))
        solids.add(RectBlock(785f, 440f, 395f, 100f))
        fakeExits.add(FakeExit(920f, 388f, mode = FakeExitMode.DROP))
        exit = ExitDoor(1095f, 388f)
      }
      10 -> {
        name = "ORANGE GATE"
        width = 1380f
        solids.add(RectBlock(0f, 440f, 230f, 100f))
        crumbles.add(CrumblePlatform(270f, 400f, 85f, 22f, 0.24f, 2.0f))
        solids.add(RectBlock(400f, 360f, 170f, 180f))
        fakeCheckpoints.add(Point2f(435f, 316f))
        checkpoint = Point2f(525f, 316f)
        movingPlatforms.add(MovingPlatform(625f, 360f, 100f, 22f, 130f, 0f, 135f, MoveTriggerMode.ALWAYS))
        saws.add(SawObstacle(765f, 295f, 22f, 0f, 95f, 155f))
        solids.add(RectBlock(890f, 440f, 490f, 100f))
        crushers.add(SlamCrusher(960f, 170f, 70f, 50f, 218f, 880f, 940f, 220f, 110f, 220f))
        fakeExits.add(FakeExit(1165f, 388f, mode = FakeExitMode.SPIKES))
        solids.add(RectBlock(1185f, 310f, 165f, 24f))
        secretWalls.add(RectBlock(1350f, 340f, 30f, 100f))
        secretGems.add(SecretGem(1320f, 405f, unlocksSecretLevelId = 217))
        exit = ExitDoor(1280f, 258f)
      }
      11 -> {
        id = 19
        world = 2
        name = "GLASS STEPS"
        width = 1040f
        solids.add(RectBlock(0f, 440f, 180f, 100f))
        for (i in 0 until 5) {
          crumbles.add(CrumblePlatform(225f + i * 120f, 410f - (i % 2) * 35f, 86f, 22f, 0.23f, 2.1f))
        }
        solids.add(RectBlock(840f, 440f, 200f, 100f))
        hiddenSpikes.add(HiddenSpike(890f, 418f, 44f, 22f, SpikeDir.UP, 855f, 340f, 90f, 100f))
        exit = ExitDoor(965f, 388f)
      }
      12 -> {
        id = 20
        world = 2
        name = "WALL AMBUSH"
        width = 1120f
        solids.add(RectBlock(0f, 440f, 230f, 100f))
        fallings.add(FallingFloor(230f, 440f, 95f, 100f, 45f, 0.09f, 620f))
        solids.add(RectBlock(375f, 385f, 120f, 155f))
        solids.add(RectBlock(640f, 230f, 40f, 150f))
        hiddenSpikes.add(HiddenSpike(618f, 315f, 22f, 56f, SpikeDir.LEFT, 560f, 280f, 65f, 110f))
        crumbles.add(CrumblePlatform(545f, 385f, 90f, 22f, 0.22f, 2.0f))
        solids.add(RectBlock(750f, 440f, 370f, 100f))
        exit = ExitDoor(1030f, 388f)
      }
      13 -> {
        id = 21
        world = 2
        name = "FALSE BRIDGE"
        width = 1140f
        solids.add(RectBlock(0f, 440f, 250f, 100f))
        slidingBlocks.add(SlidingBlock(250f, 440f, 110f, 100f, 0f, 140f, 560f, 220f, 320f, 100f, 120f))
        solids.add(RectBlock(360f, 440f, 160f, 100f))
        checkpoint = Point2f(430f, 396f)
        crumbles.add(CrumblePlatform(565f, 400f, 85f, 22f, 0.19f, 2.0f))
        movingPlatforms.add(MovingPlatform(700f, 380f, 95f, 22f, 115f, 0f, 190f, MoveTriggerMode.ON_STEP))
        solids.add(RectBlock(910f, 440f, 230f, 100f))
        exit = ExitDoor(1055f, 388f)
      }
      14 -> {
        id = 22
        world = 2
        name = "LASER HALL"
        width = 1140f
        solids.add(RectBlock(0f, 440f, 1140f, 100f))
        lasers.add(LaserBeam(310f, 120f, 310f, 440f, 2.5f, 0.85f, 0f))
        lasers.add(LaserBeam(540f, 120f, 540f, 440f, 2.5f, 0.85f, 1.25f))
        hiddenSpikes.add(HiddenSpike(720f, 418f, 48f, 22f, SpikeDir.UP, 685f, 330f, 100f, 110f))
        lasers.add(LaserBeam(880f, 120f, 880f, 440f, 2.2f, 0.8f, 0.5f))
        exit = ExitDoor(1040f, 388f)
      }
      15 -> {
        id = 23
        world = 2
        name = "MIND CURSE"
        width = 1220f
        solids.add(RectBlock(0f, 440f, 320f, 100f))
        reverseOrbs.add(ReverseOrb(265f, 405f, 15f, 3.4f))
        crumbles.add(CrumblePlatform(375f, 405f, 95f, 22f, 0.23f, 1.9f))
        solids.add(RectBlock(520f, 380f, 160f, 160f))
        checkpoint = Point2f(580f, 336f)
        fallings.add(FallingFloor(735f, 390f, 95f, 24f, 45f, 0.08f, 620f))
        solids.add(RectBlock(890f, 440f, 330f, 100f))
        hiddenSpikes.add(HiddenSpike(1020f, 418f, 46f, 22f, SpikeDir.UP, 990f, 340f, 90f, 100f))
        exit = ExitDoor(1135f, 388f)
      }
      else -> {
        id = 24
        world = 2
        name = "MAGMA SPRINT"
        width = 1260f
        solids.add(RectBlock(0f, 440f, 240f, 100f))
        bounces.add(BouncePad(180f, 422f, 46f, 18f, 860f))
        crumbles.add(CrumblePlatform(300f, 280f, 95f, 22f, 0.22f, 1.9f))
        crumbles.add(CrumblePlatform(455f, 250f, 95f, 22f, 0.22f, 1.9f))
        solids.add(RectBlock(610f, 290f, 140f, 24f))
        checkpoint = Point2f(660f, 246f)
        enemies.add(EnemySpawn(645f, 260f, 615f, 735f, EnemyKind.PATROL, 95f))
        lasers.add(LaserBeam(790f, 100f, 790f, 430f, 2.4f, 0.85f, 0f))
        fallings.add(FallingFloor(830f, 360f, 95f, 24f, 45f, 0.08f, 650f))
        solids.add(RectBlock(980f, 440f, 280f, 100f))
        exit = ExitDoor(1185f, 388f)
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
      risingLava = if (world == 2 && id == 24) RisingLavaConfig(532f, 442f, 8f) else null,
      parTimeSec = 20f + slot,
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
    val difficulty = ((id - 10).coerceAtLeast(1) / 206f).coerceIn(0.05f, 1.0f)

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

    val segments = if (isBoss) 5 else 6 + (id % 3)
    val startPadW = 195f
    solids.add(RectBlock(0f, 440f, startPadW, 100f, isIce = isIceWorld))

    var cursorX = startPadW
    var cursorY = 440f
    var prevY: Float
    var checkpoint: Point2f? = null
    var placedCheckpoint = false

    for (s in 0 until segments) {
      val gap = (72f + rng.nextFloat() * 48f).roundToInt().toFloat()
      val segW = (110f + rng.nextFloat() * 55f).roundToInt().toFloat()
      prevY = cursorY
      val deltaY = ((rng.nextFloat() - 0.5f) * 86f).roundToInt().toFloat()
      cursorY = max(250f, min(435f, cursorY + deltaY))
      cursorX += gap

      if (!placedCheckpoint && s >= segments / 2) {
        solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
        checkpoint = Point2f(cursorX + segW * 0.45f, cursorY - 44f)
        placedCheckpoint = true
        if (rng.nextFloat() < 0.45f + difficulty * 0.25f) {
          hiddenSpikes.add(
            HiddenSpike(
              cursorX + segW - 44f, cursorY - 22f, 40f, 22f, SpikeDir.UP,
              cursorX + segW - 75f, cursorY - 105f, 85f, 105f, 0.04f,
            )
          )
        }
        cursorX += segW
        continue
      }

      val roll = (s + id + world * 2) % 10
      when (roll) {
        0 -> {
          crumbles.add(CrumblePlatform(cursorX, cursorY, min(105f, segW), 22f, max(0.14f, 0.24f - difficulty * 0.08f), 1.85f))
        }
        1 -> {
          fallings.add(FallingFloor(cursorX, cursorY, min(108f, segW), 26f, 44f, max(0.05f, 0.09f - difficulty * 0.03f), 600f + difficulty * 160f))
        }
        2 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          if (rng.nextFloat() < 0.5f) {
            hiddenSpikes.add(HiddenSpike(cursorX + segW * 0.35f, cursorY - 22f, 44f, 22f, SpikeDir.UP, cursorX + segW * 0.15f, cursorY - 100f, 90f, 100f))
          } else {
            saws.add(SawObstacle(cursorX + segW * 0.5f, cursorY - 20f, 21f, 0f, -95f, 145f + difficulty * 125f))
          }
        }
        3 -> {
          val mode = if (rng.nextFloat() < 0.5f) MoveTriggerMode.ALWAYS else MoveTriggerMode.ON_APPROACH
          movingPlatforms.add(MovingPlatform(cursorX, cursorY, min(96f, segW), 22f, if (mode == MoveTriggerMode.ALWAYS) 40f else 66f, if (mode == MoveTriggerMode.ALWAYS) -50f else 0f, 120f + difficulty * 95f, mode, 85f))
        }
        4 -> {
          val trapW = min(86f, segW)
          slidingBlocks.add(SlidingBlock(cursorX, cursorY, trapW, 540f - cursorY, 0f, 145f, 540f + difficulty * 140f, cursorX - 34f, cursorY - 115f, 80f, 120f))
          if (segW > trapW) solids.add(RectBlock(cursorX + trapW, cursorY, segW - trapW, 540f - cursorY, isIce = isIceWorld))
        }
        5 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val ceilY = max(85f, min(prevY, cursorY) - 150f)
          solids.add(RectBlock(cursorX - 10f, ceilY, segW + 20f, 28f))
          hiddenSpikes.add(HiddenSpike(cursorX + 16f, ceilY + 28f, max(44f, segW - 32f), 22f, SpikeDir.DOWN, cursorX, ceilY + 28f, segW, 125f, 0.04f))
        }
        6 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val crY = max(75f, cursorY - 220f)
          crushers.add(SlamCrusher(cursorX + segW * 0.5f - 32f, crY, 64f, 48f, cursorY - crY - 50f, 830f + difficulty * 170f, cursorX + segW * 0.5f - 52f, crY + 45f, 104f, cursorY - crY))
        }
        7 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          lasers.add(LaserBeam(cursorX + segW * 0.5f, 90f, cursorX + segW * 0.5f, cursorY, max(1.8f, 2.6f - difficulty * 0.6f), 0.85f, (s * 0.7f) % 2f))
        }
        8 -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          val enemyKind =
            when {
              world == 7 || world == 11 -> EnemyKind.STALKER
              world == 6 || world == 9 -> EnemyKind.JUMPER
              else -> EnemyKind.PATROL
            }
          enemies.add(EnemySpawn(cursorX + segW * 0.5f, cursorY - 28f, cursorX + 10f, cursorX + segW - 10f, enemyKind, 95f + difficulty * 65f))
        }
        else -> {
          solids.add(RectBlock(cursorX, cursorY, segW, 540f - cursorY, isIce = isIceWorld))
          if (world >= 4 && rng.nextFloat() < 0.5f) {
            reverseOrbs.add(ReverseOrb(cursorX + segW * 0.5f, cursorY - 36f, 15f, 3.0f))
          } else if (world >= 5 && rng.nextFloat() < 0.5f) {
            // Short teleporter hop across ledge
            teleporters.add(TeleportPair(cursorX + 24f, cursorY - 26f, cursorX + segW - 24f, cursorY - 26f))
          } else {
            bounces.add(BouncePad(cursorX + segW * 0.5f - 22f, cursorY - 18f, 44f, 18f, 840f))
          }
        }
      }

      if (secretUnlockId != null && s == 2) {
        secretGems.add(SecretGem(cursorX + segW * 0.5f, cursorY - 72f, unlocksSecretLevelId = secretUnlockId))
      } else if (rng.nextFloat() < 0.25f) {
        secretGems.add(SecretGem(cursorX + segW * 0.5f, cursorY - 64f, unlocksSecretLevelId = null))
      }

      cursorX += segW
    }

    // End / Boss Arena
    val endX = cursorX + 95f
    val endY = if (isBoss) 420f else max(250f, min(435f, cursorY + 20f))
    val endW = if (isBoss) 520f else 250f
    val totalWidth = endX + endW
    solids.add(RectBlock(endX, endY, endW, 540f - endY, isIce = isIceWorld))

    val boss =
      if (isBoss) {
        BossConfig(
          name = BOSS_NAMES[world - 1],
          x = endX + 310f,
          y = endY - 76f,
          hp = 3 + (world / 4),
          arenaLeft = endX + 40f,
          arenaRight = totalWidth - 70f,
        )
      } else null

    if (!isBoss) {
      if (id % 3 == 0 || id % 5 == 0) {
        val modes = FakeExitMode.entries
        fakeExits.add(FakeExit(endX + 42f, endY - 52f, mode = modes[id % modes.size]))
      } else if (rng.nextFloat() < 0.55f) {
        fakeCheckpoints.add(Point2f(endX + 46f, endY - 44f))
      }
    }

    val exit = ExitDoor(totalWidth - 74f, endY - 52f)
    addBounds(totalWidth, solids)

    val darkness =
      if (world == 4 || world == 11 || (world == 12 && id % 2 == 0)) {
        max(165f, 225f - difficulty * 45f)
      } else null

    val risingLava =
      if ((world == 2 || world == 12) && (id % 4 == 0) && !isBoss) {
        RisingLavaConfig(532f, 425f, 8f + difficulty * 6f)
      } else null

    val chaseWall =
      if ((world == 11 || world == 12) && (id % 4 == 1) && !isBoss) {
        ChaseWallConfig(-65f, totalWidth - 260f, 68f + difficulty * 32f)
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
      parTimeSec = if (isBoss) 45f else 26f + difficulty * 14f,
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
    val saws = mutableListOf<SawObstacle>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val fakeExits = mutableListOf<FakeExit>()

    solids.add(RectBlock(0f, 440f, 280f, 100f))
    gravityZones.add(GravityZone(210f, 280f, 54f, 160f, -1))
    solids.add(RectBlock(200f, 60f, 280f, 32f))
    hiddenSpikes.add(HiddenSpike(350f, 92f, 48f, 22f, SpikeDir.DOWN, 320f, 92f, 95f, 110f, 0.03f))
    solids.add(RectBlock(565f, 60f, 260f, 32f))
    if (rng.nextFloat() < 0.65f) {
      saws.add(SawObstacle(695f, 104f, 21f, 0f, 90f, 150f + difficulty * 80f))
    }
    gravityZones.add(GravityZone(775f, 92f, 54f, 180f, 1))
    solids.add(RectBlock(760f, 440f, 230f, 100f))
    crumbles.add(CrumblePlatform(1040f, 410f, 85f, 22f, 0.19f, 1.9f))
    solids.add(RectBlock(1175f, 440f, 215f, 100f))
    fakeExits.add(FakeExit(1205f, 388f, mode = FakeExitMode.SPIKES))

    val width = 1390f
    addBounds(width, solids)

    return LevelDef(
      id = id,
      world = world,
      name = name,
      width = width,
      spawn = Point2f(52f, 400f),
      checkpoint = Point2f(850f, 396f),
      exit = ExitDoor(1315f, 388f),
      fakeExits = fakeExits,
      solids = solids,
      crumbles = crumbles,
      hiddenSpikes = hiddenSpikes,
      saws = saws,
      gravityZones = gravityZones,
      parTimeSec = 28f,
    )
  }

  private fun buildSecretLevel(id: Int): LevelDef {
    val solids = mutableListOf<RectBlock>()
    val teleporters = mutableListOf<TeleportPair>()
    val crumbles = mutableListOf<CrumblePlatform>()
    val lasers = mutableListOf<LaserBeam>()
    val reverseOrbs = mutableListOf<ReverseOrb>()
    val secretGems = mutableListOf<SecretGem>()

    val idx = id - MAIN_LEVEL_COUNT
    val width = 1240f
    solids.add(RectBlock(0f, 440f, 240f, 100f))
    teleporters.add(TeleportPair(190f, 412f, 330f, 300f))
    solids.add(RectBlock(290f, 330f, 190f, 24f))
    lasers.add(LaserBeam(420f, 100f, 420f, 330f, 2.0f, 0.7f, 0f))
    crumbles.add(CrumblePlatform(535f, 330f, 95f, 22f, 0.2f, 1.8f))
    solids.add(RectBlock(690f, 370f, 180f, 170f))
    if (idx % 2 == 0) reverseOrbs.add(ReverseOrb(775f, 334f, 15f, 3.0f))
    solids.add(RectBlock(940f, 440f, 300f, 100f))
    secretGems.add(SecretGem(1040f, 400f))
    addBounds(width, solids)

    return LevelDef(
      id = id,
      world = 12,
      name = "SECRET VAULT #$idx",
      width = width,
      spawn = Point2f(52f, 400f),
      checkpoint = Point2f(730f, 326f),
      exit = ExitDoor(1160f, 388f),
      solids = solids,
      crumbles = crumbles,
      lasers = lasers,
      reverseOrbs = reverseOrbs,
      teleporters = teleporters,
      secretGems = secretGems,
      isSecretLevel = true,
      parTimeSec = 24f,
    )
  }
}
