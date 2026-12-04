/**
 * LEVEL DEVIL PRO - 100 Brutal & Playable Troll Levels across 10 Worlds.
 * Includes: Hidden Spikes (4-way), Crumbling Bridges, Falling Floors, Sliding Trapdoors,
 * Moving Platforms, Spinning Saws, Ceiling Slam Crushers, Timed Lasers, Reverse Control Orbs,
 * Fake Checkpoints, Fake Exits, Gravity Flip Zones, Rising Lava, Chasing Saw Walls & Darkness.
 */
window.GameLevels = (function () {
  const WORLDS = [
    { id: 1, name: "WORLD 1: CRIMSON TRIALS", desc: "Hidden spikes, crushers & sudden drops", bgTop: "#1a0b1e", bgBot: "#090612", accent: "#ff2a54" },
    { id: 2, name: "WORLD 2: PHANTOM FLOORS", desc: "Crumbling bridges, lasers & shadow bosses", bgTop: "#12132e", bgBot: "#070714", accent: "#00e5ff" },
    { id: 3, name: "WORLD 3: SAWBLADE CITADEL", desc: "Patrolling blades & slamming pistons", bgTop: "#241114", bgBot: "#0a0508", accent: "#ff7b00" },
    { id: 4, name: "WORLD 4: MIRAGE CHAMBERS", desc: "Fake exits, fake flags & reverse curses", bgTop: "#1e0d2e", bgBot: "#090412", accent: "#c77dff" },
    { id: 5, name: "WORLD 5: CLOCKWORK HELL", desc: "Moving platforms & timed plasma lasers", bgTop: "#101f26", bgBot: "#050b0f", accent: "#2ee59d" },
    { id: 6, name: "WORLD 6: SHADOW GAUNTLET", desc: "Blackout darkness & wall-dart ambushes", bgTop: "#191528", bgBot: "#07050f", accent: "#ffb703" },
    { id: 7, name: "WORLD 7: INFERNO FORGE", desc: "Rising molten lava & crumble sprints", bgTop: "#2b0d0d", bgBot: "#0f0404", accent: "#ff4d4d" },
    { id: 8, name: "WORLD 8: VOID LABYRINTH", desc: "Gravity flip ceilings & aerial traps", bgTop: "#0c192b", bgBot: "#040812", accent: "#38bdf8" },
    { id: 9, name: "WORLD 9: DEVIL'S WORKSHOP", desc: "Chasing saw walls & reverse curse gauntlets", bgTop: "#290d22", bgBot: "#0c040b", accent: "#f43f5e" },
    { id: 10, name: "WORLD 10: OMEGA CITADEL", desc: "Every lethal trap combined — pure mastery", bgTop: "#241608", bgBot: "#090603", accent: "#ffd166" }
  ];

  function makeRng(seed) {
    let s = (seed * 2654435761) >>> 0;
    return function () {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  function baseLevel(id, world, name, width, spawnY) {
    return {
      id,
      world,
      name,
      width: width || 960,
      height: 540,
      spawn: { x: 52, y: spawnY || 400 },
      checkpoint: null,
      fakeCheckpoints: [],
      exit: { x: (width || 960) - 86, y: 388, w: 38, h: 52 },
      fakeExits: [],
      solids: [],
      crumbles: [],
      fallings: [],
      spikes: [],
      hiddenSpikes: [],
      movingPlatforms: [],
      saws: [],
      slidingBlocks: [],
      bounces: [],
      crushers: [],
      lasers: [],
      reverseOrbs: [],
      gravityZones: [],
      risingLava: null,
      chaseWall: null,
      darkness: null
    };
  }

  function addBounds(lvl) {
    lvl.solids.push({ x: -30, y: 0, w: 30, h: 540 });
    lvl.solids.push({ x: lvl.width, y: 0, w: 30, h: 540 });
    lvl.solids.push({ x: 0, y: -30, w: lvl.width, h: 30 });
    return lvl;
  }

  // Handcrafted flagship levels 1..20 showcasing every trap safely & cinematically
  function buildHandcrafted(id) {
    let lvl;
    switch (id) {
      case 1: {
        lvl = baseLevel(1, 1, "TRUST ISSUES", 960);
        lvl.solids.push({ x: 0, y: 440, w: 380, h: 100 });
        lvl.slidingBlocks.push({
          x: 380, y: 440, w: 120, h: 100,
          dx: 0, dy: 140, speed: 540,
          triggerX: 315, triggerY: 320, triggerW: 110, triggerH: 130
        });
        lvl.solids.push({ x: 500, y: 440, w: 460, h: 100 });
        lvl.hiddenSpikes.push({
          x: 680, y: 418, w: 48, h: 22, dir: "up",
          triggerX: 640, triggerY: 340, triggerW: 110, triggerH: 100, delay: 0.03
        });
        return addBounds(lvl);
      }
      case 2: {
        lvl = baseLevel(2, 1, "FAKE DOOR", 960);
        lvl.solids.push({ x: 0, y: 440, w: 960, h: 100 });
        lvl.solids.push({ x: 320, y: 380, w: 90, h: 60 });
        lvl.hiddenSpikes.push({
          x: 450, y: 418, w: 54, h: 22, dir: "up",
          triggerX: 415, triggerY: 340, triggerW: 100, triggerH: 105
        });
        lvl.fakeExits.push({ x: 860, y: 388, w: 38, h: 52, mode: "spikes" });
        lvl.solids.push({ x: 590, y: 365, w: 110, h: 22 });
        lvl.solids.push({ x: 745, y: 295, w: 170, h: 24 });
        lvl.exit = { x: 845, y: 243, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 3: {
        lvl = baseLevel(3, 1, "FALLING APART", 960);
        lvl.solids.push({ x: 0, y: 440, w: 230, h: 100 });
        lvl.fallings.push({ x: 230, y: 440, w: 115, h: 100, triggerDist: 45, delay: 0.09, speed: 620 });
        lvl.solids.push({ x: 345, y: 440, w: 145, h: 100 });
        lvl.fallings.push({ x: 490, y: 440, w: 115, h: 100, triggerDist: 45, delay: 0.07, speed: 660 });
        lvl.solids.push({ x: 605, y: 440, w: 355, h: 100 });
        lvl.hiddenSpikes.push({
          x: 740, y: 418, w: 48, h: 22, dir: "up",
          triggerX: 705, triggerY: 330, triggerW: 100, triggerH: 110
        });
        return addBounds(lvl);
      }
      case 4: {
        lvl = baseLevel(4, 1, "CEILING CRUSH", 960);
        lvl.solids.push({ x: 0, y: 440, w: 410, h: 100 });
        lvl.solids.push({ x: 510, y: 440, w: 450, h: 100 });
        lvl.solids.push({ x: 340, y: 170, w: 260, h: 36 });
        lvl.hiddenSpikes.push({
          x: 420, y: 206, w: 90, h: 24, dir: "down",
          triggerX: 375, triggerY: 210, triggerW: 160, triggerH: 230
        });
        lvl.spikes.push({ x: 640, y: 418, w: 46, h: 22, dir: "up" });
        return addBounds(lvl);
      }
      case 5: {
        lvl = baseLevel(5, 1, "RUNAWAY EXIT", 1040);
        lvl.solids.push({ x: 0, y: 440, w: 320, h: 100 });
        lvl.solids.push({ x: 420, y: 440, w: 160, h: 100 });
        lvl.solids.push({ x: 680, y: 440, w: 360, h: 100 });
        lvl.spikes.push({ x: 475, y: 418, w: 44, h: 22, dir: "up" });
        lvl.fakeExits.push({ x: 760, y: 388, w: 38, h: 52, mode: "flee" });
        lvl.hiddenSpikes.push({
          x: 840, y: 418, w: 48, h: 22, dir: "up",
          triggerX: 805, triggerY: 340, triggerW: 100, triggerH: 100
        });
        lvl.exit = { x: 965, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 6: {
        lvl = baseLevel(6, 1, "SHY PLATFORM", 1000);
        lvl.solids.push({ x: 0, y: 440, w: 220, h: 100 });
        lvl.movingPlatforms.push({
          x: 265, y: 400, w: 105, h: 22, dx: 110, dy: 0, speed: 240, triggerMode: "onApproach", triggerDist: 85
        });
        lvl.solids.push({ x: 485, y: 390, w: 120, h: 150 });
        lvl.crumbles.push({ x: 645, y: 360, w: 95, h: 22, delay: 0.24, respawn: 2.2 });
        lvl.solids.push({ x: 785, y: 440, w: 215, h: 100 });
        lvl.exit = { x: 910, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 7: {
        lvl = baseLevel(7, 1, "DOUBLE BLUFF", 1120);
        lvl.solids.push({ x: 0, y: 440, w: 270, h: 100 });
        lvl.hiddenSpikes.push({
          x: 195, y: 418, w: 48, h: 22, dir: "up",
          triggerX: 165, triggerY: 350, triggerW: 90, triggerH: 90
        });
        lvl.solids.push({ x: 365, y: 385, w: 110, h: 24 });
        lvl.fallings.push({ x: 520, y: 385, w: 95, h: 24, triggerDist: 38, delay: 0.1, speed: 580 });
        lvl.solids.push({ x: 675, y: 440, w: 445, h: 100 });
        lvl.checkpoint = { x: 705, y: 396 };
        lvl.slidingBlocks.push({
          x: 825, y: 440, w: 100, h: 100,
          dx: 0, dy: 140, speed: 540,
          triggerX: 785, triggerY: 330, triggerW: 110, triggerH: 110
        });
        lvl.exit = { x: 1030, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 8: {
        lvl = baseLevel(8, 1, "BOUNCE TRAP", 1040);
        lvl.solids.push({ x: 0, y: 440, w: 290, h: 100 });
        lvl.bounces.push({ x: 225, y: 422, w: 46, h: 18, power: 830 });
        lvl.solids.push({ x: 190, y: 125, w: 115, h: 32 });
        lvl.spikes.push({ x: 202, y: 157, w: 90, h: 22, dir: "down" });
        lvl.solids.push({ x: 375, y: 310, w: 140, h: 24 });
        lvl.crumbles.push({ x: 575, y: 310, w: 95, h: 22, delay: 0.25, respawn: 2.0 });
        lvl.solids.push({ x: 745, y: 440, w: 295, h: 100 });
        lvl.hiddenSpikes.push({
          x: 835, y: 418, w: 48, h: 22, dir: "up",
          triggerX: 800, triggerY: 340, triggerW: 100, triggerH: 100
        });
        lvl.exit = { x: 955, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 9: {
        lvl = baseLevel(9, 1, "SLAM THWOMP", 1180);
        lvl.solids.push({ x: 0, y: 440, w: 510, h: 100 });
        lvl.crushers.push({
          x: 310, y: 170, w: 72, h: 52, dropDist: 215, speed: 860,
          triggerX: 290, triggerY: 220, triggerW: 115, triggerH: 220
        });
        lvl.solids.push({ x: 605, y: 400, w: 130, h: 140 });
        lvl.checkpoint = { x: 645, y: 356 };
        lvl.saws.push({ cx: 815, cy: 350, r: 22, dx: 120, dy: 0, speed: 195 });
        lvl.solids.push({ x: 785, y: 440, w: 395, h: 100 });
        lvl.fakeExits.push({ x: 920, y: 388, w: 38, h: 52, mode: "drop" });
        lvl.exit = { x: 1095, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 10: {
        lvl = baseLevel(10, 1, "BOSS: CRIMSON GATE", 1380);
        lvl.solids.push({ x: 0, y: 440, w: 230, h: 100 });
        lvl.crumbles.push({ x: 270, y: 400, w: 85, h: 22, delay: 0.24, respawn: 2.0 });
        lvl.solids.push({ x: 400, y: 360, w: 170, h: 180 });
        lvl.fakeCheckpoints.push({ x: 435, y: 316 });
        lvl.checkpoint = { x: 525, y: 316 };
        lvl.movingPlatforms.push({
          x: 625, y: 360, w: 100, h: 22, dx: 130, dy: 0, speed: 135, triggerMode: "always"
        });
        lvl.saws.push({ cx: 765, cy: 295, r: 22, dx: 0, dy: 95, speed: 155 });
        lvl.solids.push({ x: 890, y: 440, w: 490, h: 100 });
        lvl.crushers.push({
          x: 960, y: 170, w: 70, h: 50, dropDist: 218, speed: 880,
          triggerX: 940, triggerY: 220, triggerW: 110, triggerH: 220
        });
        lvl.fakeExits.push({ x: 1165, y: 388, w: 38, h: 52, mode: "spikes" });
        lvl.solids.push({ x: 1185, y: 310, w: 165, h: 24 });
        lvl.exit = { x: 1280, y: 258, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 11: {
        lvl = baseLevel(11, 2, "GLASS STEPS", 1040);
        lvl.solids.push({ x: 0, y: 440, w: 180, h: 100 });
        for (let i = 0; i < 5; i++) {
          lvl.crumbles.push({ x: 225 + i * 120, y: 410 - (i % 2) * 35, w: 86, h: 22, delay: 0.23, respawn: 2.1 });
        }
        lvl.solids.push({ x: 840, y: 440, w: 200, h: 100 });
        lvl.hiddenSpikes.push({ x: 890, y: 418, w: 44, h: 22, dir: "up", triggerX: 855, triggerY: 340, triggerW: 90, triggerH: 100 });
        lvl.exit = { x: 965, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 12: {
        lvl = baseLevel(12, 2, "WALL AMBUSH", 1120);
        lvl.solids.push({ x: 0, y: 440, w: 230, h: 100 });
        lvl.fallings.push({ x: 230, y: 440, w: 95, h: 100, triggerDist: 45, delay: 0.09, speed: 620 });
        lvl.solids.push({ x: 375, y: 385, w: 120, h: 155 });
        // Sideways hidden wall spikes popping from pillar!
        lvl.solids.push({ x: 640, y: 230, w: 40, h: 150 });
        lvl.hiddenSpikes.push({ x: 618, y: 315, w: 22, h: 56, dir: "left", triggerX: 560, triggerY: 280, triggerW: 65, triggerH: 110 });
        lvl.crumbles.push({ x: 545, y: 385, w: 90, h: 22, delay: 0.22, respawn: 2.0 });
        lvl.solids.push({ x: 750, y: 440, w: 370, h: 100 });
        lvl.exit = { x: 1030, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 13: {
        lvl = baseLevel(13, 2, "FALSE BRIDGE", 1140);
        lvl.solids.push({ x: 0, y: 440, w: 250, h: 100 });
        lvl.slidingBlocks.push({ x: 250, y: 440, w: 110, h: 100, dx: 0, dy: 140, speed: 560, triggerX: 220, triggerY: 320, triggerW: 100, triggerH: 120 });
        lvl.solids.push({ x: 360, y: 440, w: 160, h: 100 });
        lvl.checkpoint = { x: 430, y: 396 };
        lvl.crumbles.push({ x: 565, y: 400, w: 85, h: 22, delay: 0.19, respawn: 2.0 });
        lvl.movingPlatforms.push({ x: 700, y: 380, w: 95, h: 22, dx: 115, dy: 0, speed: 190, triggerMode: "onStep", triggerDist: 55 });
        lvl.solids.push({ x: 910, y: 440, w: 230, h: 100 });
        lvl.exit = { x: 1055, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 14: {
        lvl = baseLevel(14, 2, "LASER HALL", 1140);
        lvl.solids.push({ x: 0, y: 440, w: 1140, h: 100 });
        lvl.lasers.push({ x1: 310, y1: 120, x2: 310, y2: 440, cycle: 2.5, onDuration: 0.85, offset: 0 });
        lvl.lasers.push({ x1: 540, y1: 120, x2: 540, y2: 440, cycle: 2.5, onDuration: 0.85, offset: 1.25 });
        lvl.hiddenSpikes.push({ x: 720, y: 418, w: 48, h: 22, dir: "up", triggerX: 685, triggerY: 330, triggerW: 100, triggerH: 110 });
        lvl.lasers.push({ x1: 880, y1: 120, x2: 880, y2: 440, cycle: 2.2, onDuration: 0.8, offset: 0.5 });
        lvl.exit = { x: 1040, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 15: {
        lvl = baseLevel(15, 2, "CRUMBLE RUSH", 1240);
        lvl.solids.push({ x: 0, y: 440, w: 210, h: 100 });
        lvl.crumbles.push({ x: 255, y: 410, w: 80, h: 22, delay: 0.18, respawn: 1.9 });
        lvl.crumbles.push({ x: 385, y: 375, w: 80, h: 22, delay: 0.18, respawn: 1.9 });
        lvl.solids.push({ x: 520, y: 365, w: 150, h: 175 });
        lvl.checkpoint = { x: 575, y: 321 };
        lvl.saws.push({ cx: 745, cy: 335, r: 22, dx: 0, dy: -90, speed: 150 });
        lvl.crumbles.push({ x: 730, y: 390, w: 90, h: 22, delay: 0.2, respawn: 1.9 });
        lvl.fallings.push({ x: 875, y: 410, w: 95, h: 24, triggerDist: 40, delay: 0.07, speed: 660 });
        lvl.solids.push({ x: 1030, y: 440, w: 210, h: 100 });
        lvl.exit = { x: 1155, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 16: {
        lvl = baseLevel(16, 2, "TWIN PORTALS", 1180);
        lvl.solids.push({ x: 0, y: 440, w: 460, h: 100 });
        lvl.spikes.push({ x: 245, y: 418, w: 48, h: 22, dir: "up" });
        lvl.movingPlatforms.push({ x: 505, y: 410, w: 95, h: 22, dx: 0, dy: -110, speed: 115, triggerMode: "always" });
        lvl.solids.push({ x: 660, y: 320, w: 160, h: 24 });
        lvl.solids.push({ x: 660, y: 440, w: 520, h: 100 });
        lvl.fakeExits.push({ x: 760, y: 268, w: 38, h: 52, mode: "spikes" });
        lvl.slidingBlocks.push({ x: 870, y: 440, w: 95, h: 100, dx: 0, dy: 140, speed: 600, triggerX: 830, triggerY: 320, triggerW: 110, triggerH: 120 });
        lvl.exit = { x: 1090, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 17: {
        lvl = baseLevel(17, 2, "MIND CURSE", 1220);
        lvl.solids.push({ x: 0, y: 440, w: 320, h: 100 });
        lvl.reverseOrbs.push({ x: 265, y: 405, r: 15, duration: 3.4 });
        lvl.crumbles.push({ x: 375, y: 405, w: 95, h: 22, delay: 0.23, respawn: 1.9 });
        lvl.solids.push({ x: 520, y: 380, w: 160, h: 160 });
        lvl.checkpoint = { x: 580, y: 336 };
        lvl.fallings.push({ x: 735, y: 390, w: 95, h: 24, triggerDist: 45, delay: 0.08, speed: 620 });
        lvl.solids.push({ x: 890, y: 440, w: 330, h: 100 });
        lvl.hiddenSpikes.push({ x: 1020, y: 418, w: 46, h: 22, dir: "up", triggerX: 990, triggerY: 340, triggerW: 90, triggerH: 100 });
        lvl.exit = { x: 1135, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 18: {
        lvl = baseLevel(18, 2, "CRUSH CORRIDOR", 1200);
        lvl.solids.push({ x: 0, y: 440, w: 460, h: 100 });
        lvl.crushers.push({ x: 230, y: 170, w: 68, h: 50, dropDist: 215, speed: 840, triggerX: 210, triggerY: 220, triggerW: 105, triggerH: 220 });
        lvl.crushers.push({ x: 370, y: 170, w: 68, h: 50, dropDist: 215, speed: 890, triggerX: 350, triggerY: 220, triggerW: 105, triggerH: 220 });
        lvl.crumbles.push({ x: 510, y: 415, w: 90, h: 22, delay: 0.2, respawn: 2.0 });
        lvl.solids.push({ x: 655, y: 440, w: 545, h: 100 });
        lvl.saws.push({ cx: 810, cy: 425, r: 24, dx: 120, dy: 0, speed: 185 });
        lvl.fakeExits.push({ x: 970, y: 388, w: 38, h: 52, mode: "flee" });
        lvl.exit = { x: 1120, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 19: {
        lvl = baseLevel(19, 2, "BOUNCE & LASER", 1260);
        lvl.solids.push({ x: 0, y: 440, w: 240, h: 100 });
        lvl.bounces.push({ x: 180, y: 422, w: 46, h: 18, power: 860 });
        lvl.crumbles.push({ x: 300, y: 280, w: 95, h: 22, delay: 0.22, respawn: 1.9 });
        lvl.crumbles.push({ x: 455, y: 250, w: 95, h: 22, delay: 0.22, respawn: 1.9 });
        lvl.solids.push({ x: 610, y: 290, w: 140, h: 24 });
        lvl.checkpoint = { x: 660, y: 246 };
        lvl.lasers.push({ x1: 790, y1: 100, x2: 790, y2: 430, cycle: 2.4, onDuration: 0.85, offset: 0 });
        lvl.fallings.push({ x: 830, y: 360, w: 95, h: 24, triggerDist: 45, delay: 0.08, speed: 650 });
        lvl.solids.push({ x: 980, y: 440, w: 280, h: 100 });
        lvl.exit = { x: 1185, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      case 20: {
        lvl = baseLevel(20, 2, "BOSS: SHADOW FINALE", 1420);
        lvl.darkness = { radius: 205 };
        lvl.solids.push({ x: 0, y: 440, w: 220, h: 100 });
        lvl.slidingBlocks.push({ x: 220, y: 440, w: 95, h: 100, dx: 0, dy: 140, speed: 600, triggerX: 190, triggerY: 320, triggerW: 100, triggerH: 120 });
        lvl.crumbles.push({ x: 365, y: 400, w: 85, h: 22, delay: 0.18, respawn: 1.8 });
        lvl.solids.push({ x: 505, y: 370, w: 155, h: 170 });
        lvl.checkpoint = { x: 570, y: 326 };
        lvl.movingPlatforms.push({ x: 705, y: 370, w: 95, h: 22, dx: 110, dy: 0, speed: 170, triggerMode: "always" });
        lvl.saws.push({ cx: 825, cy: 315, r: 22, dx: 0, dy: 80, speed: 165 });
        lvl.fallings.push({ x: 955, y: 390, w: 95, h: 24, triggerDist: 42, delay: 0.07, speed: 670 });
        lvl.solids.push({ x: 1105, y: 440, w: 315, h: 100 });
        lvl.fakeExits.push({ x: 1205, y: 388, w: 38, h: 52, mode: "drop" });
        lvl.hiddenSpikes.push({ x: 1275, y: 418, w: 46, h: 22, dir: "up", triggerX: 1245, triggerY: 340, triggerW: 95, triggerH: 100 });
        lvl.exit = { x: 1345, y: 388, w: 38, h: 52 };
        return addBounds(lvl);
      }
      default:
        return null;
    }
  }

  // Dedicated Gravity-Flip Level Builder for World 8 & World 10
  function buildGravityLevel(id, world, name, rng, difficulty) {
    const lvl = baseLevel(id, world, name, 1340);
    // Start floor
    lvl.solids.push({ x: 0, y: 440, w: 280, h: 100 });
    // Gravity flip up gate
    lvl.gravityZones.push({ x: 210, y: 280, w: 54, h: 160, dir: -1 });
    // Ceiling walkway (y=60..92) with gaps & traps!
    lvl.solids.push({ x: 200, y: 60, w: 280, h: 32 });
    lvl.hiddenSpikes.push({
      x: 350, y: 92, w: 48, h: 22, dir: "down",
      triggerX: 320, triggerY: 92, triggerW: 95, triggerH: 110, delay: 0.03
    });
    lvl.solids.push({ x: 565, y: 60, w: 260, h: 32 });
    if (rng() < 0.65) {
      lvl.saws.push({ cx: 695, cy: 104, r: 21, dx: 0, dy: 90, speed: 150 + Math.round(difficulty * 80) });
    }
    // Gravity restore gate back down to floor
    lvl.gravityZones.push({ x: 775, y: 92, w: 54, h: 180, dir: 1 });
    lvl.solids.push({ x: 760, y: 440, w: 230, h: 100 });
    lvl.checkpoint = { x: 850, y: 396 };
    lvl.crumbles.push({ x: 1040, y: 410, w: 85, h: 22, delay: 0.19, respawn: 1.9 });
    lvl.solids.push({ x: 1175, y: 440, w: 215, h: 100 });
    lvl.fakeExits.push({ x: 1205, y: 388, w: 38, h: 52, mode: "spikes" });
    lvl.exit = { x: 1315, y: 388, w: 38, h: 52 };
    lvl.width = 1390;
    return addBounds(lvl);
  }

  const LEVEL_NAMES = [
    "SHARP WELCOME", "BROKEN PROMISE", "BLADE CORRIDOR", "MIND THE GAP", "CEILING SNARE",
    "SLIPPERY SLOPE", "DOUBLE CROSS", "PISTON PANIC", "SPRING LOADED", "DEVIL'S GATE",
    "THE LONG DROP", "DECOY ESCAPE", "CRUMBLE DANCE", "LASER TIMING", "SHADOW BITE",
    "TRIPLE BLUFF", "SKY BREAKER", "TRAPDOOR ALLEY", "SAW SYMPHONY", "OMEGA TRIAL"
  ];

  function buildProceduralLevel(id) {
    const world = Math.ceil(id / 10);
    const stageInWorld = ((id - 1) % 10) + 1;
    const rng = makeRng(id * 97 + 13);
    const difficulty = Math.min(1, (id - 15) / 85);
    const titlePrefix = id % 10 === 0 ? "BOSS: " : "";
    const name = (titlePrefix + LEVEL_NAMES[(id * 7 + stageInWorld) % LEVEL_NAMES.length]).trim();

    // Dedicated Gravity Flip stages in World 8 & World 10
    if (id === 72 || id === 75 || id === 78 || id === 80 || id === 94) {
      return buildGravityLevel(id, world, name, rng, difficulty);
    }

    const width = id % 10 === 0 ? 1560 : 1180 + (stageInWorld % 4) * 100;
    const lvl = baseLevel(id, world, name, width);

    // World 6 Darkness & Boss Darkness
    if (world === 6 && (stageInWorld % 2 === 0 || stageInWorld === 9)) {
      lvl.darkness = { radius: 210 - Math.round(difficulty * 25) };
    }
    if (id === 98) lvl.darkness = { radius: 185 };

    // World 7 Rising Lava
    if (id === 63 || id === 66 || id === 69 || id === 70 || id === 96) {
      lvl.risingLava = { startY: 530, minY: 428, speed: 9 + Math.round(difficulty * 6) };
    }

    // World 9 & 100 Chasing Saw Wall
    if (id === 83 || id === 86 || id === 89 || id === 90 || id === 100) {
      lvl.chaseWall = { startX: -60, maxX: width - 270, speed: 68 + Math.round(difficulty * 28) };
    }

    lvl.solids.push({ x: 0, y: 440, w: 195, h: 100 });

    let cursorX = 195;
    let cursorY = 440;
    let prevY = 440;
    let placedCheckpoint = false;

    const segments = id % 10 === 0 ? 8 : 6;
    const segSpan = (width - 390) / segments;

    for (let s = 0; s < segments; s++) {
      const gap = Math.round(70 + rng() * 52);
      const segW = Math.max(96, Math.round(segSpan - gap));
      prevY = cursorY;
      const deltaY = Math.round((rng() - 0.5) * 90);
      cursorY = Math.max(245, Math.min(435, cursorY + deltaY));
      cursorX += gap;

      // Checkpoint (with occasional Fake Checkpoint before or nearby in World 4/9/10!)
      if (!placedCheckpoint && s >= Math.floor(segments / 2)) {
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        lvl.checkpoint = { x: cursorX + Math.round(segW * 0.45), y: cursorY - 44 };
        placedCheckpoint = true;
        if (rng() < 0.5 + difficulty * 0.25) {
          lvl.hiddenSpikes.push({
            x: cursorX + segW - 44, y: cursorY - 22, w: 40, h: 22, dir: "up",
            triggerX: cursorX + segW - 75, triggerY: cursorY - 105, triggerW: 85, triggerH: 105, delay: 0.04
          });
        }
        cursorX += segW;
        continue;
      }

      const roll = (s + id * 3) % 9;

      if (roll === 0) {
        lvl.crumbles.push({
          x: cursorX, y: cursorY, w: Math.min(102, segW), h: 22,
          delay: Math.max(0.14, 0.24 - difficulty * 0.08), respawn: 1.85
        });
      } else if (roll === 1) {
        lvl.fallings.push({
          x: cursorX, y: cursorY, w: Math.min(108, segW), h: 26,
          triggerDist: 44, delay: Math.max(0.05, 0.09 - difficulty * 0.03),
          speed: 600 + Math.round(difficulty * 150)
        });
      } else if (roll === 2) {
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        if (rng() < 0.5) {
          lvl.hiddenSpikes.push({
            x: cursorX + Math.round(segW * 0.38), y: cursorY - 22, w: 44, h: 22, dir: "up",
            triggerX: cursorX + Math.round(segW * 0.18), triggerY: cursorY - 100, triggerW: 90, triggerH: 100, delay: 0.03
          });
        } else {
          lvl.saws.push({
            cx: cursorX + Math.round(segW * 0.5), cy: cursorY - 20, r: 21, dx: 0, dy: -95,
            speed: 145 + Math.round(difficulty * 120)
          });
        }
      } else if (roll === 3) {
        const moveMode = rng() < 0.5 ? "always" : "onApproach";
        lvl.movingPlatforms.push({
          x: cursorX, y: cursorY, w: Math.min(96, segW), h: 22,
          dx: moveMode === "always" ? 42 : 68, dy: moveMode === "always" ? -52 : 0,
          speed: 115 + Math.round(difficulty * 95), triggerMode: moveMode, triggerDist: 85
        });
      } else if (roll === 4) {
        const trapW = Math.min(86, segW);
        lvl.slidingBlocks.push({
          x: cursorX, y: cursorY, w: trapW, h: 540 - cursorY,
          dx: 0, dy: 145, speed: 540 + Math.round(difficulty * 140),
          triggerX: cursorX - 34, triggerY: cursorY - 115, triggerW: 80, triggerH: 120
        });
        if (segW > trapW) {
          lvl.solids.push({ x: cursorX + trapW, y: cursorY, w: segW - trapW, h: 540 - cursorY });
        }
      } else if (roll === 5) {
        // Safe low-ceiling with downward spikes (never blocks previous ledge jump)
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        const ceilY = Math.max(85, Math.min(prevY, cursorY) - 150);
        lvl.solids.push({ x: cursorX - 10, y: ceilY, w: segW + 20, h: 28 });
        lvl.hiddenSpikes.push({
          x: cursorX + 16, y: ceilY + 28, w: Math.max(44, segW - 32), h: 22, dir: "down",
          triggerX: cursorX, triggerY: ceilY + 28, triggerW: segW, triggerH: 125, delay: 0.04
        });
      } else if (roll === 6) {
        // Ceiling Slam Crusher (World 3+ or hard levels)
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        const crY = Math.max(75, cursorY - 220);
        lvl.crushers.push({
          x: cursorX + Math.round(segW * 0.5) - 32, y: crY, w: 64, h: 48,
          dropDist: cursorY - crY - 50, speed: 830 + Math.round(difficulty * 160),
          triggerX: cursorX + Math.round(segW * 0.5) - 52, triggerY: crY + 45,
          triggerW: 104, triggerH: cursorY - crY
        });
      } else if (roll === 7) {
        // Timed Laser Beam across solid ledge
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        lvl.lasers.push({
          x1: cursorX + Math.round(segW * 0.5), y1: 90,
          x2: cursorX + Math.round(segW * 0.5), y2: cursorY,
          cycle: Math.max(1.8, 2.6 - difficulty * 0.6),
          onDuration: 0.85,
          offset: (s * 0.7) % 2.0
        });
      } else {
        // Reverse Control Orb / Fake Checkpoint bait + Bounce
        lvl.solids.push({ x: cursorX, y: cursorY, w: segW, h: 540 - cursorY });
        if (world >= 4 && rng() < 0.55) {
          lvl.reverseOrbs.push({ x: cursorX + Math.round(segW * 0.5), y: cursorY - 36, r: 15, duration: 3.0 });
        } else if (world >= 4 && rng() < 0.5) {
          lvl.fakeCheckpoints.push({ x: cursorX + Math.round(segW * 0.5) - 10, y: cursorY - 44 });
        } else {
          lvl.bounces.push({ x: cursorX + Math.round(segW * 0.5) - 22, y: cursorY - 18, w: 44, h: 18, power: 840 });
        }
      }

      cursorX += segW;
    }

    const endX = cursorX + 95;
    const endY = Math.max(250, Math.min(435, cursorY + 20));
    lvl.width = endX + 240;
    lvl.solids.push({ x: endX, y: endY, w: 240, h: 540 - endY });

    if (id % 3 === 0 || id % 5 === 0) {
      const modes = ["spikes", "flee", "drop"];
      lvl.fakeExits.push({ x: endX + 42, y: endY - 52, w: 38, h: 52, mode: modes[id % modes.length] });
    } else if (rng() < 0.7) {
      lvl.hiddenSpikes.push({
        x: endX + 58, y: endY - 22, w: 44, h: 22, dir: "up",
        triggerX: endX + 26, triggerY: endY - 105, triggerW: 90, triggerH: 105, delay: 0.03
      });
    }

    if (id % 10 === 0) {
      lvl.saws.push({
        cx: endX + 110, cy: endY - 68, r: 22, dx: 0, dy: -75,
        speed: 145 + Math.round(difficulty * 70)
      });
    }

    lvl.exit = { x: endX + 168, y: endY - 52, w: 38, h: 52 };
    return addBounds(lvl);
  }

  const ALL_LEVELS = [];
  for (let i = 1; i <= 100; i++) {
    ALL_LEVELS.push(i <= 20 ? buildHandcrafted(i) : buildProceduralLevel(i));
  }

  function getLevel(id) {
    const idx = Math.max(1, Math.min(100, Number(id) || 1)) - 1;
    return JSON.parse(JSON.stringify(ALL_LEVELS[idx]));
  }

  function getWorld(worldId) {
    return WORLDS[Math.max(0, Math.min(WORLDS.length - 1, worldId - 1))];
  }

  return {
    TOTAL_LEVELS: 100,
    WORLDS,
    getLevel,
    getWorld
  };
})();
