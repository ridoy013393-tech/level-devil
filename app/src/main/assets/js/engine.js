/**
 * LEVEL DEVIL PRO - Upgraded HTML5 Canvas 2D Physics & Dangerous Trap Engine
 */
window.GameEngine = (function () {
  const VIEW_W = 960;
  const VIEW_H = 540;
  const FIXED_DT = 1 / 120;

  const PLAYER_W = 26;
  const PLAYER_H = 30;
  const GRAVITY = 1720;
  const MAX_FALL = 980;
  const MOVE_SPEED = 290;
  const GROUND_ACCEL = 2600;
  const AIR_ACCEL = 1950;
  const GROUND_FRICTION = 2500;
  const JUMP_VEL = -635;
  const COYOTE_TIME = 0.095;
  const JUMP_BUFFER_TIME = 0.11;

  const DEATH_TAUNTS = [
    "TRUST NOTHING! 😈",
    "NICE TRY! 💀",
    "DID YOU BLINK?",
    "TOO SLOW! 💨",
    "DEVIL LAUGHS AT YOU!",
    "WATCH YOUR STEP!",
    "SKILL ISSUE? 😈"
  ];

  let canvas = null;
  let ctx = null;
  let dpr = 1;
  let rafId = null;
  let lastTime = 0;
  let accumulator = 0;

  let levelTemplate = null;
  let state = null;
  let input = { left: false, right: false, jumpHeld: false, jumpQueued: false };
  let paused = false;
  let perfMode = false;
  let hapticsEnabled = true;
  let nightmareMode = false;

  let callbacks = {
    onDeath: null,
    onWin: null,
    onCheckpoint: null,
    onTrollMsg: null,
    onStatusChange: null
  };

  const bgParticles = [];
  for (let i = 0; i < 36; i++) {
    bgParticles.push({
      x: Math.random() * VIEW_W,
      y: Math.random() * VIEW_H,
      r: 1 + Math.random() * 2.2,
      speed: 10 + Math.random() * 24,
      alpha: 0.15 + Math.random() * 0.35
    });
  }

  function init(canvasEl, cb) {
    canvas = canvasEl;
    ctx = canvas.getContext("2d", { alpha: false });
    callbacks = Object.assign(callbacks, cb || {});
    if (typeof ResizeObserver !== "undefined" && canvas.parentElement) {
      const ro = new ResizeObserver(() => resize());
      ro.observe(canvas.parentElement);
    }
    resize();
  }

  function setOptions(opts) {
    if (!opts) return;
    perfMode = !!opts.performanceMode;
    hapticsEnabled = opts.haptics !== false;
    nightmareMode = !!opts.nightmareMode;
  }

  function resize() {
    if (!canvas) return;
    const rect = canvas.parentElement
      ? canvas.parentElement.getBoundingClientRect()
      : { width: window.innerWidth, height: window.innerHeight };
    if (rect.width < 10 || rect.height < 10) return;
    dpr = Math.min(window.devicePixelRatio || 1, perfMode ? 1.5 : 2);
    canvas.width = Math.floor(rect.width * dpr);
    canvas.height = Math.floor(rect.height * dpr);
  }

  function loadLevel(lvl, keepDeaths, keepCheckpoint) {
    levelTemplate = JSON.parse(JSON.stringify(lvl));
    const prevDeaths = keepDeaths && state ? state.deaths : 0;
    const prevTime = keepDeaths && state ? state.elapsed : 0;
    const prevCpReached = keepCheckpoint && state ? state.checkpointReached : false;

    const spawnX = prevCpReached && lvl.checkpoint ? lvl.checkpoint.x : lvl.spawn.x;
    const spawnY = prevCpReached && lvl.checkpoint ? lvl.checkpoint.y : lvl.spawn.y;

    state = {
      level: JSON.parse(JSON.stringify(lvl)),
      worldTheme: window.GameLevels.getWorld(lvl.world),
      deaths: prevDeaths,
      elapsed: prevTime,
      checkpointReached: prevCpReached,
      cameraX: 0,
      shake: 0,
      flashAlpha: 0,
      deadTimer: 0,
      won: false,
      animTime: 0,
      spawnPop: 0.25,
      curseTimer: 0,
      particles: [],
      player: {
        x: spawnX,
        y: spawnY,
        w: PLAYER_W,
        h: PLAYER_H,
        vx: 0,
        vy: 0,
        facing: 1,
        gravityDir: 1,
        onGround: false,
        coyoteTimer: 0,
        jumpBuffer: 0,
        jumpConsumed: false,
        jumpCutApplied: false,
        squashX: 1,
        squashY: 1,
        blinkTimer: 2.5,
        scaredTimer: 0,
        dead: false
      }
    };

    initTrapRuntime(state.level);
    snapCamera();
    notifyStatus();
  }

  function initTrapRuntime(lvl) {
    lvl.crumbles = lvl.crumbles || [];
    lvl.fallings = lvl.fallings || [];
    lvl.spikes = lvl.spikes || [];
    lvl.hiddenSpikes = lvl.hiddenSpikes || [];
    lvl.movingPlatforms = lvl.movingPlatforms || [];
    lvl.saws = lvl.saws || [];
    lvl.slidingBlocks = lvl.slidingBlocks || [];
    lvl.bounces = lvl.bounces || [];
    lvl.fakeExits = lvl.fakeExits || [];
    lvl.crushers = lvl.crushers || [];
    lvl.lasers = lvl.lasers || [];
    lvl.reverseOrbs = lvl.reverseOrbs || [];
    lvl.gravityZones = lvl.gravityZones || [];
    lvl.fakeCheckpoints = lvl.fakeCheckpoints || [];

    lvl.crumbles.forEach(c => {
      c.triggered = false;
      c.timer = 0;
      c.gone = false;
      c.respawnTimer = 0;
      c.shakeX = 0;
    });
    lvl.fallings.forEach(f => {
      f.origY = f.y;
      f.triggered = false;
      f.delayTimer = f.delay || 0.08;
      f.falling = false;
      f.vy = 0;
    });
    lvl.hiddenSpikes.forEach(hs => {
      hs.triggered = false;
      hs.delayTimer = hs.delay || 0.03;
      hs.active = false;
      hs.extend = 0;
    });
    lvl.movingPlatforms.forEach(mp => {
      mp.origX = mp.x;
      mp.origY = mp.y;
      mp.prevX = mp.x;
      mp.prevY = mp.y;
      mp.progress = 0;
      mp.dir = 1;
      mp.awake = mp.triggerMode === "always";
    });
    lvl.saws.forEach(s => {
      s.origX = s.cx;
      s.origY = s.cy;
      s.progress = 0;
      s.dir = 1;
      s.angle = 0;
    });
    lvl.slidingBlocks.forEach(sb => {
      sb.origX = sb.x;
      sb.origY = sb.y;
      sb.triggered = false;
      sb.progress = 0;
    });
    lvl.fakeExits.forEach(fe => {
      fe.origX = fe.x;
      fe.origY = fe.y;
      fe.triggered = false;
      fe.spikeActive = false;
      fe.gone = false;
      fe.fleeTimer = 0;
    });
    lvl.bounces.forEach(b => {
      b.compress = 0;
    });
    lvl.crushers.forEach(cr => {
      cr.origY = cr.y;
      cr.state = "idle"; // idle | slamming | paused | retracting
      cr.waitTimer = 0;
    });
    lvl.lasers.forEach(ls => {
      ls.phase = ls.offset || 0;
      ls.active = false;
      ls.warning = false;
    });
    lvl.reverseOrbs.forEach(ro => {
      ro.cooldown = 0;
    });
    lvl.fakeCheckpoints.forEach(fc => {
      fc.triggered = false;
    });
    if (lvl.risingLava) {
      lvl.risingLava.curY = lvl.risingLava.startY;
    }
    if (lvl.chaseWall) {
      lvl.chaseWall.curX = lvl.chaseWall.startX;
    }
  }

  function notifyStatus() {
    if (callbacks.onStatusChange && state) {
      callbacks.onStatusChange({
        cursed: state.curseTimer > 0,
        gravityFlipped: state.player.gravityDir === -1
      });
    }
  }

  function resetForRespawn() {
    if (!levelTemplate) return;
    loadLevel(levelTemplate, true, true);
  }

  function fullRestart() {
    if (!levelTemplate) return;
    state = null;
    loadLevel(levelTemplate, false, false);
  }

  function setInput(key, isDown) {
    if (key === "left") input.left = isDown;
    if (key === "right") input.right = isDown;
    if (key === "jump") {
      if (isDown && !input.jumpHeld) {
        input.jumpQueued = true;
      }
      input.jumpHeld = isDown;
    }
  }

  function clearInput() {
    input.left = false;
    input.right = false;
    input.jumpHeld = false;
    input.jumpQueued = false;
  }

  function setPaused(p) {
    paused = !!p;
    if (!paused) {
      lastTime = performance.now();
    }
  }

  function startLoop() {
    stopLoop();
    lastTime = performance.now();
    function tick(now) {
      rafId = requestAnimationFrame(tick);
      if (paused || !state) return;
      const rawDt = Math.min((now - lastTime) / 1000, 0.05);
      lastTime = now;
      accumulator += rawDt;
      while (accumulator >= FIXED_DT) {
        step(FIXED_DT);
        accumulator -= FIXED_DT;
      }
      render();
    }
    rafId = requestAnimationFrame(tick);
  }

  function stopLoop() {
    if (rafId !== null) {
      cancelAnimationFrame(rafId);
      rafId = null;
    }
  }

  function rectsOverlap(ax, ay, aw, ah, bx, by, bw, bh) {
    return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
  }

  function spawnParticles(x, y, count, color, speed, upBias) {
    if (!state) return;
    const actualCount = perfMode ? Math.max(3, Math.floor(count * 0.45)) : count;
    for (let i = 0; i < actualCount; i++) {
      const ang = Math.random() * Math.PI * 2;
      const spd = (0.3 + Math.random() * 0.7) * speed;
      state.particles.push({
        x,
        y,
        vx: Math.cos(ang) * spd,
        vy: Math.sin(ang) * spd - (upBias || 0),
        size: 3 + Math.random() * 4.5,
        life: 0.35 + Math.random() * 0.4,
        color,
        gravity: 580
      });
    }
  }

  function triggerDeath(reason) {
    const p = state.player;
    if (p.dead || state.won) return;
    p.dead = true;
    state.deadTimer = 0.56;
    state.shake = 14;
    state.flashAlpha = 0.48;
    state.deaths += 1;
    state.curseTimer = 0;
    notifyStatus();

    spawnParticles(p.x + p.w / 2, p.y + p.h / 2, 24, "#ff2a54", 320, 140);
    spawnParticles(p.x + p.w / 2, p.y + p.h / 2, 10, "#ffb703", 220, 110);
    window.GameAudio.playDeath();
    if (state.deaths % 3 === 0) {
      window.GameAudio.playDevilLaugh();
    }
    if (hapticsEnabled && navigator.vibrate) {
      try { navigator.vibrate(45); } catch (_) {}
    }
    if (callbacks.onTrollMsg && reason !== "pit") {
      const taunt = DEATH_TAUNTS[state.deaths % DEATH_TAUNTS.length];
      callbacks.onTrollMsg(taunt);
    }
    if (callbacks.onDeath) callbacks.onDeath(state.deaths, reason);
  }

  function triggerWin() {
    if (state.won || state.player.dead) return;
    state.won = true;
    const ex = state.level.exit;
    spawnParticles(ex.x + ex.w / 2, ex.y + ex.h / 2, 32, "#2ee59d", 280, 130);
    spawnParticles(ex.x + ex.w / 2, ex.y + ex.h / 2, 16, "#ffb703", 220, 150);
    window.GameAudio.playWin();
    if (hapticsEnabled && navigator.vibrate) {
      try { navigator.vibrate([25, 35, 45]); } catch (_) {}
    }
    if (callbacks.onWin) {
      callbacks.onWin({
        levelId: state.level.id,
        deaths: state.deaths,
        time: state.elapsed
      });
    }
  }

  function collectActiveSolids() {
    const lvl = state.level;
    const list = [];
    for (let i = 0; i < lvl.solids.length; i++) list.push(lvl.solids[i]);
    for (let i = 0; i < lvl.crumbles.length; i++) {
      if (!lvl.crumbles[i].gone) list.push(lvl.crumbles[i]);
    }
    for (let i = 0; i < lvl.fallings.length; i++) {
      if (lvl.fallings[i].y < VIEW_H + 60) list.push(lvl.fallings[i]);
    }
    for (let i = 0; i < lvl.slidingBlocks.length; i++) list.push(lvl.slidingBlocks[i]);
    for (let i = 0; i < lvl.movingPlatforms.length; i++) list.push(lvl.movingPlatforms[i]);
    for (let i = 0; i < lvl.crushers.length; i++) list.push(lvl.crushers[i]);
    return list;
  }

  function updateTraps(dt) {
    const lvl = state.level;
    const p = state.player;
    const px = p.x + p.w / 2;
    const py = p.y + p.h / 2;
    const speedMul = nightmareMode ? 1.18 : 1.0;

    // 1. Moving platforms
    for (const mp of lvl.movingPlatforms) {
      mp.prevX = mp.x;
      mp.prevY = mp.y;

      if (!mp.awake) {
        const cx = mp.x + mp.w / 2;
        const cy = mp.y + mp.h / 2;
        const dist = Math.hypot(px - cx, py - cy);
        if (mp.triggerMode === "onApproach" && dist < (mp.triggerDist || 90)) {
          mp.awake = true;
          p.scaredTimer = 0.4;
          window.GameAudio.playTrapTrigger();
        } else if (
          mp.triggerMode === "onStep" &&
          p.onGround &&
          Math.abs((p.y + p.h) - mp.y) <= 4 &&
          p.x + p.w > mp.x &&
          p.x < mp.x + mp.w
        ) {
          mp.awake = true;
          window.GameAudio.playTrapTrigger();
        }
      }

      if (mp.awake) {
        const totalDist = Math.hypot(mp.dx, mp.dy);
        if (totalDist > 0) {
          const stepProg = ((mp.speed * speedMul) / totalDist) * dt * mp.dir;
          mp.progress += stepProg;
          if (mp.progress >= 1) {
            mp.progress = 1;
            mp.dir = -1;
          } else if (mp.progress <= 0) {
            mp.progress = 0;
            mp.dir = 1;
          }
          mp.x = mp.origX + mp.dx * mp.progress;
          mp.y = mp.origY + mp.dy * mp.progress;
        }
      }
    }

    // 2. Crumbling platforms
    for (const c of lvl.crumbles) {
      if (c.gone) {
        c.respawnTimer -= dt;
        if (c.respawnTimer <= 0) {
          c.gone = false;
          c.triggered = false;
          c.timer = 0;
          c.shakeX = 0;
        }
      } else if (c.triggered) {
        c.timer -= dt * speedMul;
        c.shakeX = (Math.random() - 0.5) * 4;
        if (c.timer <= 0) {
          c.gone = true;
          c.respawnTimer = c.respawn || 2.0;
          c.shakeX = 0;
          spawnParticles(c.x + c.w / 2, c.y + c.h / 2, 10, "#9c95b8", 130, 30);
          window.GameAudio.playTrapTrigger();
        }
      }
    }

    // 3. Falling floors
    for (const f of lvl.fallings) {
      if (!f.triggered) {
        const cx = f.x + f.w / 2;
        const stoodOn = p.onGround && Math.abs((p.y + p.h) - f.y) <= 4 && p.x + p.w > f.x && p.x < f.x + f.w;
        const closeX = Math.abs(px - cx) < f.w / 2 + (f.triggerDist || 40);
        const closeY = py < f.y && f.y - py < 90;
        if (stoodOn || (closeX && closeY && p.x + p.w > f.x - 16)) {
          f.triggered = true;
          p.scaredTimer = 0.35;
          window.GameAudio.playTrapTrigger();
        }
      } else if (!f.falling) {
        f.delayTimer -= dt * speedMul;
        if (f.delayTimer <= 0) {
          f.falling = true;
        }
      } else {
        f.vy = Math.min((f.speed || 640) * speedMul, f.vy + 1900 * dt);
        f.y += f.vy * dt;
      }
    }

    // 4. Sliding blocks
    for (const sb of lvl.slidingBlocks) {
      if (!sb.triggered && rectsOverlap(p.x, p.y, p.w, p.h, sb.triggerX, sb.triggerY, sb.triggerW, sb.triggerH)) {
        sb.triggered = true;
        p.scaredTimer = 0.45;
        state.shake = Math.max(state.shake, 4);
        window.GameAudio.playTrapTrigger();
      }
      if (sb.triggered && sb.progress < 1) {
        const total = Math.hypot(sb.dx, sb.dy);
        if (total > 0) {
          sb.progress = Math.min(1, sb.progress + ((sb.speed * speedMul) / total) * dt);
          sb.x = sb.origX + sb.dx * sb.progress;
          sb.y = sb.origY + sb.dy * sb.progress;
        }
      }
    }

    // 5. Hidden spikes
    for (const hs of lvl.hiddenSpikes) {
      if (!hs.triggered && rectsOverlap(p.x, p.y, p.w, p.h, hs.triggerX, hs.triggerY, hs.triggerW, hs.triggerH)) {
        hs.triggered = true;
        p.scaredTimer = 0.45;
        window.GameAudio.playTrapTrigger();
      }
      if (hs.triggered && !hs.active) {
        hs.delayTimer -= dt * speedMul;
        if (hs.delayTimer <= 0) hs.active = true;
      }
      if (hs.active && hs.extend < 1) {
        hs.extend = Math.min(1, hs.extend + dt * 16);
      }
    }

    // 6. Saws
    for (const s of lvl.saws) {
      s.angle += dt * 10 * speedMul;
      const total = Math.hypot(s.dx, s.dy);
      if (total > 0) {
        s.progress += ((s.speed * speedMul) / total) * dt * s.dir;
        if (s.progress >= 1) {
          s.progress = 1;
          s.dir = -1;
        } else if (s.progress <= 0) {
          s.progress = 0;
          s.dir = 1;
        }
        s.cx = s.origX + s.dx * s.progress;
        s.cy = s.origY + s.dy * s.progress;
      }
    }

    // 7. Ceiling Slam Crushers (Thwomp pistons)
    for (const cr of lvl.crushers) {
      if (cr.state === "idle") {
        if (rectsOverlap(p.x, p.y, p.w, p.h, cr.triggerX, cr.triggerY, cr.triggerW, cr.triggerH)) {
          cr.state = "slamming";
          p.scaredTimer = 0.5;
          window.GameAudio.playTrapTrigger();
        }
      } else if (cr.state === "slamming") {
        cr.y += (cr.speed || 860) * speedMul * dt;
        // Crush player if underneath
        if (rectsOverlap(p.x + 2, p.y + 2, p.w - 4, p.h - 4, cr.x + 2, cr.y + 2, cr.w - 4, cr.h)) {
          triggerDeath("crusher");
          return;
        }
        if (cr.y >= cr.origY + cr.dropDist) {
          cr.y = cr.origY + cr.dropDist;
          cr.state = "paused";
          cr.waitTimer = 0.48;
          state.shake = Math.max(state.shake, 7);
          spawnParticles(cr.x + cr.w / 2, cr.y + cr.h, 12, "#ff7b00", 170, 50);
          window.GameAudio.playCrusherSlam();
        }
      } else if (cr.state === "paused") {
        cr.waitTimer -= dt;
        if (cr.waitTimer <= 0) cr.state = "retracting";
      } else if (cr.state === "retracting") {
        cr.y -= 155 * speedMul * dt;
        if (cr.y <= cr.origY) {
          cr.y = cr.origY;
          cr.state = "idle";
        }
      }
    }

    // 8. Timed Laser Beams
    for (const ls of lvl.lasers) {
      const cycle = (ls.cycle || 2.6) / speedMul;
      const onDur = (ls.onDuration || 0.9) / speedMul;
      const warnDur = 0.65 / speedMul;
      ls.phase = (ls.phase + dt) % cycle;
      const wasActive = ls.active;
      ls.active = ls.phase >= cycle - onDur;
      ls.warning = !ls.active && ls.phase >= cycle - onDur - warnDur;
      if (ls.active && !wasActive) {
        window.GameAudio.playLaser();
      }
    }

    // 9. Reverse Controls Orbs
    for (const ro of lvl.reverseOrbs) {
      if (ro.cooldown > 0) ro.cooldown -= dt;
      else if (Math.hypot(px - ro.x, py - ro.y) < (ro.r || 16) + 14) {
        ro.cooldown = 1.6;
        state.curseTimer = ro.duration || 3.5;
        p.scaredTimer = 0.6;
        spawnParticles(ro.x, ro.y, 16, "#c77dff", 200, 30);
        window.GameAudio.playCurse();
        notifyStatus();
        if (callbacks.onTrollMsg) callbacks.onTrollMsg("CONTROLS CURSED! ⇄");
      }
    }

    // 10. Gravity Flip Zones
    for (const gz of lvl.gravityZones) {
      if (rectsOverlap(p.x, p.y, p.w, p.h, gz.x, gz.y, gz.w, gz.h)) {
        const targetDir = gz.dir === -1 ? -1 : 1;
        if (p.gravityDir !== targetDir) {
          p.gravityDir = targetDir;
          p.onGround = false;
          p.coyoteTimer = 0;
          p.vy *= 0.35;
          spawnParticles(px, py, 14, "#00e5ff", 170, 0);
          window.GameAudio.playGravityFlip();
          notifyStatus();
          if (callbacks.onTrollMsg) callbacks.onTrollMsg(targetDir === -1 ? "GRAVITY FLIPPED! ⇅" : "GRAVITY RESTORED!");
        }
      }
    }

    // 11. Fake Exits
    for (const fe of lvl.fakeExits) {
      if (fe.gone) continue;
      const dist = Math.hypot(px - (fe.x + fe.w / 2), py - (fe.y + fe.h / 2));
      if (!fe.triggered && dist < 74) {
        fe.triggered = true;
        p.scaredTimer = 0.5;
        window.GameAudio.playFakeTroll();
        if (fe.mode === "spikes") {
          fe.spikeActive = true;
          spawnParticles(fe.x + fe.w / 2, fe.y + fe.h / 2, 14, "#ff2a54", 190, 60);
          if (callbacks.onTrollMsg) callbacks.onTrollMsg("FAKE EXIT! 😈");
        } else if (fe.mode === "flee") {
          fe.fleeTimer = 0.35;
          if (callbacks.onTrollMsg) callbacks.onTrollMsg("TOO SLOW! 💨");
        } else if (fe.mode === "drop") {
          fe.gone = true;
          spawnParticles(fe.x + fe.w / 2, fe.y + fe.h / 2, 16, "#c77dff", 200, 50);
          if (callbacks.onTrollMsg) callbacks.onTrollMsg("MIRAGE DOOR! 👻");
        }
      }
      if (fe.triggered && fe.mode === "flee" && fe.fleeTimer > 0) {
        fe.fleeTimer -= dt;
        fe.x += 260 * dt;
        fe.y -= 130 * dt;
        if (fe.fleeTimer <= 0) {
          fe.gone = true;
          spawnParticles(fe.x + fe.w / 2, fe.y + fe.h / 2, 12, "#ffb703", 180, 40);
        }
      }
    }

    // 12. Fake Checkpoints
    for (const fc of lvl.fakeCheckpoints) {
      if (!fc.triggered && rectsOverlap(p.x, p.y, p.w, p.h, fc.x - 10, fc.y - 6, 36, 52)) {
        fc.triggered = true;
        window.GameAudio.playFakeTroll();
        spawnParticles(fc.x + 10, fc.y + 20, 18, "#ff2a54", 220, 80);
        if (callbacks.onTrollMsg) callbacks.onTrollMsg("FAKE CHECKPOINT! 💀");
        triggerDeath("fake_checkpoint");
        return;
      }
    }

    // 13. Rising Lava
    if (lvl.risingLava) {
      const rl = lvl.risingLava;
      rl.curY = Math.max(rl.minY, rl.curY - rl.speed * speedMul * dt);
    }

    // 14. Chasing Saw Wall
    if (lvl.chaseWall) {
      const cw = lvl.chaseWall;
      cw.curX = Math.min(cw.maxX, cw.curX + cw.speed * speedMul * dt);
    }

    // 15. Bounce pads
    for (const b of lvl.bounces) {
      if (b.compress > 0) b.compress = Math.max(0, b.compress - dt * 5);
    }
  }

  function step(dt) {
    state.animTime += dt;
    if (state.shake > 0) state.shake = Math.max(0, state.shake - dt * 36);
    if (state.flashAlpha > 0) state.flashAlpha = Math.max(0, state.flashAlpha - dt * 2.2);
    if (state.spawnPop > 0) state.spawnPop = Math.max(0, state.spawnPop - dt);

    if (state.curseTimer > 0) {
      state.curseTimer = Math.max(0, state.curseTimer - dt);
      if (state.curseTimer === 0) notifyStatus();
    }

    const bgLimit = perfMode ? 14 : bgParticles.length;
    for (let i = 0; i < bgLimit; i++) {
      const bp = bgParticles[i];
      bp.y -= bp.speed * dt;
      if (bp.y < -5) {
        bp.y = VIEW_H + 5;
        bp.x = Math.random() * VIEW_W;
      }
    }

    for (let i = state.particles.length - 1; i >= 0; i--) {
      const pt = state.particles[i];
      pt.life -= dt;
      if (pt.life <= 0) {
        state.particles.splice(i, 1);
        continue;
      }
      pt.vy += pt.gravity * dt;
      pt.x += pt.vx * dt;
      pt.y += pt.vy * dt;
    }

    const p = state.player;
    if (p.dead) {
      state.deadTimer -= dt;
      if (state.deadTimer <= 0) resetForRespawn();
      return;
    }
    if (state.won) return;

    state.elapsed += dt;
    p.blinkTimer -= dt;
    if (p.blinkTimer <= -0.14) p.blinkTimer = 2.4 + Math.random() * 2.5;
    if (p.scaredTimer > 0) p.scaredTimer -= dt;

    p.squashX += (1 - p.squashX) * Math.min(1, dt * 16);
    p.squashY += (1 - p.squashY) * Math.min(1, dt * 16);

    updateTraps(dt);
    if (p.dead) return;

    // Carry player on moving platform
    for (const mp of state.level.movingPlatforms) {
      const standing =
        p.gravityDir === 1
          ? Math.abs((p.y + p.h) - mp.prevY) <= 3
          : Math.abs(p.y - (mp.prevY + mp.h)) <= 3;
      if (p.onGround && standing && p.x + p.w > mp.prevX + 1 && p.x < mp.prevX + mp.w - 1) {
        p.x += mp.x - mp.prevX;
        p.y += mp.y - mp.prevY;
        break;
      }
    }

    // Horizontal movement (supports Reverse Control Curse!)
    let rawDir = (input.right ? 1 : 0) - (input.left ? 1 : 0);
    if (state.curseTimer > 0) rawDir = -rawDir;

    if (rawDir !== 0) {
      p.facing = rawDir;
      const accel = p.onGround ? GROUND_ACCEL : AIR_ACCEL;
      p.vx += rawDir * accel * dt;
      if (p.vx > MOVE_SPEED) p.vx = MOVE_SPEED;
      if (p.vx < -MOVE_SPEED) p.vx = -MOVE_SPEED;
    } else {
      const decel = p.onGround ? GROUND_FRICTION : AIR_ACCEL * 0.55;
      if (Math.abs(p.vx) <= decel * dt) p.vx = 0;
      else p.vx -= Math.sign(p.vx) * decel * dt;
    }

    // Jump buffering & strict anti-double-jump
    if (input.jumpQueued) {
      p.jumpBuffer = JUMP_BUFFER_TIME;
      input.jumpQueued = false;
    } else if (p.jumpBuffer > 0) {
      p.jumpBuffer = Math.max(0, p.jumpBuffer - dt);
    }

    if (p.onGround) {
      p.coyoteTimer = COYOTE_TIME;
      p.jumpConsumed = false;
      p.jumpCutApplied = false;
    } else {
      p.coyoteTimer = Math.max(0, p.coyoteTimer - dt);
    }

    if (p.jumpBuffer > 0 && p.coyoteTimer > 0 && !p.jumpConsumed) {
      p.vy = JUMP_VEL * p.gravityDir;
      p.onGround = false;
      p.coyoteTimer = 0;
      p.jumpBuffer = 0;
      p.jumpConsumed = true;
      p.jumpCutApplied = false;
      p.squashX = 0.78;
      p.squashY = 1.24;
      const dustY = p.gravityDir === 1 ? p.y + p.h : p.y;
      spawnParticles(p.x + p.w / 2, dustY, 6, "#d9d4f0", 90, 40 * p.gravityDir);
      window.GameAudio.playJump();
    }

    // FIXED: Apply variable jump-cut ONCE when jump button is released early
    if (!input.jumpHeld && !p.jumpCutApplied) {
      if ((p.gravityDir === 1 && p.vy < -210) || (p.gravityDir === -1 && p.vy > 210)) {
        p.vy *= 0.54;
        p.jumpCutApplied = true;
      }
    }

    // Gravity (supports inverted gravity)
    p.vy += GRAVITY * p.gravityDir * dt;
    if (p.gravityDir === 1 && p.vy > MAX_FALL) p.vy = MAX_FALL;
    if (p.gravityDir === -1 && p.vy < -MAX_FALL) p.vy = -MAX_FALL;

    const solids = collectActiveSolids();

    // Move X
    p.x += p.vx * dt;
    for (let i = 0; i < solids.length; i++) {
      const s = solids[i];
      if (rectsOverlap(p.x, p.y, p.w, p.h, s.x, s.y, s.w, s.h)) {
        if (p.vx > 0) {
          p.x = s.x - p.w;
          p.vx = 0;
        } else if (p.vx < 0) {
          p.x = s.x + s.w;
          p.vx = 0;
        }
      }
    }

    // Move Y
    const wasOnGround = p.onGround;
    p.onGround = false;
    p.y += p.vy * dt;

    for (let i = 0; i < solids.length; i++) {
      const s = solids[i];
      if (rectsOverlap(p.x, p.y, p.w, p.h, s.x, s.y, s.w, s.h)) {
        if (p.vy > 0) {
          p.y = s.y - p.h;
          if (p.gravityDir === 1) {
            if (!wasOnGround && p.vy > 180) {
              p.squashX = 1.22;
              p.squashY = 0.8;
              spawnParticles(p.x + p.w / 2, p.y + p.h, 4, "#9c95b8", 65, 25);
            }
            p.onGround = true;
            if (s.respawn !== undefined && !s.triggered) {
              s.triggered = true;
              s.timer = s.delay || 0.22;
            }
          }
          p.vy = 0;
        } else if (p.vy < 0) {
          p.y = s.y + s.h;
          if (p.gravityDir === -1) {
            if (!wasOnGround && p.vy < -180) {
              p.squashX = 1.22;
              p.squashY = 0.8;
            }
            p.onGround = true;
          }
          p.vy = 0;
        }
      }
    }

    // Bounce pads
    for (const b of state.level.bounces) {
      if (rectsOverlap(p.x, p.y, p.w, p.h, b.x, b.y, b.w, b.h)) {
        p.vy = -(b.power || 850) * p.gravityDir;
        p.onGround = false;
        p.coyoteTimer = 0;
        p.jumpConsumed = true;
        p.jumpCutApplied = true;
        p.squashX = 0.72;
        p.squashY = 1.32;
        b.compress = 1;
        spawnParticles(b.x + b.w / 2, b.y, 8, "#00e5ff", 140, 80);
        window.GameAudio.playBounce();
      }
    }

    // Checkpoint
    const cp = state.level.checkpoint;
    if (cp && !state.checkpointReached) {
      if (rectsOverlap(p.x, p.y, p.w, p.h, cp.x - 10, cp.y - 6, 36, 52)) {
        state.checkpointReached = true;
        spawnParticles(cp.x + 8, cp.y + 16, 18, "#00e5ff", 190, 90);
        window.GameAudio.playCheckpoint();
        if (hapticsEnabled && navigator.vibrate) {
          try { navigator.vibrate(25); } catch (_) {}
        }
        if (callbacks.onCheckpoint) callbacks.onCheckpoint();
      }
    }

    // Pit / ceiling out-of-bounds death
    if (p.y > VIEW_H + 40 || p.y + p.h < -55) {
      triggerDeath("pit");
      return;
    }

    // Rising Lava check
    if (state.level.risingLava && p.y + p.h > state.level.risingLava.curY + 6) {
      triggerDeath("lava");
      return;
    }

    // Chasing Saw Wall check
    if (state.level.chaseWall && p.x < state.level.chaseWall.curX + 18) {
      triggerDeath("chase_wall");
      return;
    }

    // Static spikes
    for (const sp of state.level.spikes) {
      if (rectsOverlap(p.x + 3, p.y + 3, p.w - 6, p.h - 6, sp.x + 3, sp.y + 3, sp.w - 6, sp.h - 6)) {
        triggerDeath("spike");
        return;
      }
    }

    // Hidden spikes
    for (const hs of state.level.hiddenSpikes) {
      if (hs.active && hs.extend > 0.35) {
        if (rectsOverlap(p.x + 3, p.y + 3, p.w - 6, p.h - 6, hs.x + 3, hs.y + 3, hs.w - 6, hs.h - 6)) {
          triggerDeath("hidden_spike");
          return;
        }
      }
    }

    // Fake exit spikes
    for (const fe of state.level.fakeExits) {
      if (fe.spikeActive && rectsOverlap(p.x + 3, p.y + 3, p.w - 6, p.h - 6, fe.x + 4, fe.y + 8, fe.w - 8, fe.h - 10)) {
        triggerDeath("fake_exit");
        return;
      }
    }

    // Active Laser Beams
    for (const ls of state.level.lasers) {
      if (!ls.active) continue;
      const minX = Math.min(ls.x1, ls.x2) - 4;
      const maxX = Math.max(ls.x1, ls.x2) + 4;
      const minY = Math.min(ls.y1, ls.y2) - 4;
      const maxY = Math.max(ls.y1, ls.y2) + 4;
      if (rectsOverlap(p.x + 3, p.y + 3, p.w - 6, p.h - 6, minX, minY, maxX - minX, maxY - minY)) {
        triggerDeath("laser");
        return;
      }
    }

    // FIXED: Accurate Sawblade Circle-vs-AABB collision using saw center (s.cx, s.cy)
    for (const s of state.level.saws) {
      const closestX = Math.max(p.x, Math.min(s.cx, p.x + p.w));
      const closestY = Math.max(p.y, Math.min(s.cy, p.y + p.h));
      const dist = Math.hypot(s.cx - closestX, s.cy - closestY);
      if (dist < s.r * 0.82) {
        triggerDeath("saw");
        return;
      }
    }

    // Real Exit
    const ex = state.level.exit;
    if (rectsOverlap(p.x, p.y, p.w, p.h, ex.x + 4, ex.y + 4, ex.w - 8, ex.h - 6)) {
      triggerWin();
      return;
    }

    // Smooth camera
    const targetCam = Math.max(0, Math.min(state.level.width - VIEW_W, p.x + p.w / 2 - VIEW_W * 0.38));
    state.cameraX += (targetCam - state.cameraX) * Math.min(1, dt * 8.5);
  }

  function snapCamera() {
    if (!state) return;
    const p = state.player;
    state.cameraX = Math.max(0, Math.min(state.level.width - VIEW_W, p.x + p.w / 2 - VIEW_W * 0.38));
  }

  // ==================== RENDERING ====================
  function drawSpikes(x, y, w, h, dir, extend) {
    ctx.fillStyle = "#ff2a54";
    ctx.strokeStyle = "#ffd6de";
    ctx.lineWidth = 1.2;

    if (dir === "up" || dir === "down") {
      const count = Math.max(2, Math.floor(w / 14));
      const sw = w / count;
      for (let i = 0; i < count; i++) {
        ctx.beginPath();
        if (dir === "up") {
          const tipY = y + h - h * extend;
          ctx.moveTo(x + i * sw + 1, y + h);
          ctx.lineTo(x + (i + 0.5) * sw, tipY);
          ctx.lineTo(x + (i + 1) * sw - 1, y + h);
        } else {
          const tipY = y + h * extend;
          ctx.moveTo(x + i * sw + 1, y);
          ctx.lineTo(x + (i + 0.5) * sw, tipY);
          ctx.lineTo(x + (i + 1) * sw - 1, y);
        }
        ctx.closePath();
        ctx.fill();
        ctx.stroke();
      }
    } else {
      // Sideways wall spikes ("left" or "right")
      const count = Math.max(2, Math.floor(h / 14));
      const sh = h / count;
      for (let i = 0; i < count; i++) {
        ctx.beginPath();
        if (dir === "left") {
          const tipX = x + w - w * extend;
          ctx.moveTo(x + w, y + i * sh + 1);
          ctx.lineTo(tipX, y + (i + 0.5) * sh);
          ctx.lineTo(x + w, y + (i + 1) * sh - 1);
        } else {
          const tipX = x + w * extend;
          ctx.moveTo(x, y + i * sh + 1);
          ctx.lineTo(tipX, y + (i + 0.5) * sh);
          ctx.lineTo(x, y + (i + 1) * sh - 1);
        }
        ctx.closePath();
        ctx.fill();
        ctx.stroke();
      }
    }
  }

  function drawDoor(d, isFake, fakeObj) {
    const cx = d.x + d.w / 2;
    const cy = d.y + d.h / 2;
    const pulse = 0.85 + Math.sin(state.animTime * 4) * 0.15;

    if (isFake && fakeObj && fakeObj.spikeActive) {
      drawSpikes(d.x, d.y + 18, d.w, d.h - 18, "up", 1);
      return;
    }

    ctx.fillStyle = "#221a3b";
    ctx.strokeStyle = "#2ee59d";
    ctx.lineWidth = 2.5;
    roundRect(ctx, d.x, d.y, d.w, d.h, 8);
    ctx.fill();
    ctx.stroke();

    const grad = ctx.createRadialGradient(cx, cy, 2, cx, cy, d.w * 0.7);
    grad.addColorStop(0, "#ffffff");
    grad.addColorStop(0.45, "#2ee59d");
    grad.addColorStop(1, "rgba(46, 229, 157, 0.08)");
    ctx.save();
    ctx.globalAlpha = pulse;
    ctx.fillStyle = grad;
    roundRect(ctx, d.x + 5, d.y + 6, d.w - 10, d.h - 10, 5);
    ctx.fill();
    ctx.restore();

    if (isFake && Math.sin(state.animTime * 2.5) > 0.92) {
      ctx.fillStyle = "#ff2a54";
      ctx.fillRect(cx - 2, d.y + 10, 4, 4);
    }
  }

  function roundRect(c, x, y, w, h, r) {
    c.beginPath();
    c.moveTo(x + r, y);
    c.lineTo(x + w - r, y);
    c.quadraticCurveTo(x + w, y, x + w, y + r);
    c.lineTo(x + w, y + h - r);
    c.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    c.lineTo(x + r, y + h);
    c.quadraticCurveTo(x, y + h, x, y + h - r);
    c.lineTo(x, y + r);
    c.quadraticCurveTo(x, y, x + r, y);
    c.closePath();
  }

  function render() {
    if (!ctx || !state) return;
    const cw = canvas.width;
    const ch = canvas.height;
    const theme = state.worldTheme;

    ctx.fillStyle = "#06040d";
    ctx.fillRect(0, 0, cw, ch);

    const scale = Math.min(cw / VIEW_W, ch / VIEW_H);
    const offsetX = (cw - VIEW_W * scale) / 2;
    const offsetY = (ch - VIEW_H * scale) / 2;

    ctx.save();
    ctx.translate(offsetX, offsetY);
    ctx.scale(scale, scale);

    ctx.beginPath();
    ctx.rect(0, 0, VIEW_W, VIEW_H);
    ctx.clip();

    // Sky
    const sky = ctx.createLinearGradient(0, 0, 0, VIEW_H);
    sky.addColorStop(0, theme.bgTop);
    sky.addColorStop(1, theme.bgBot);
    ctx.fillStyle = sky;
    ctx.fillRect(0, 0, VIEW_W, VIEW_H);

    const gridOffset = -(state.cameraX * 0.25) % 48;
    ctx.strokeStyle = "rgba(255,255,255,0.035)";
    ctx.lineWidth = 1;
    for (let gx = gridOffset; gx < VIEW_W; gx += 48) {
      ctx.beginPath();
      ctx.moveTo(gx, 0);
      ctx.lineTo(gx, VIEW_H);
      ctx.stroke();
    }
    for (let gy = 0; gy < VIEW_H; gy += 48) {
      ctx.beginPath();
      ctx.moveTo(0, gy);
      ctx.lineTo(VIEW_W, gy);
      ctx.stroke();
    }

    const bgLimit = perfMode ? 14 : bgParticles.length;
    ctx.fillStyle = theme.accent;
    for (let i = 0; i < bgLimit; i++) {
      const bp = bgParticles[i];
      ctx.globalAlpha = bp.alpha;
      ctx.beginPath();
      ctx.arc(bp.x, bp.y, bp.r, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;

    const shakeX = state.shake > 0 ? (Math.random() - 0.5) * state.shake : 0;
    const shakeY = state.shake > 0 ? (Math.random() - 0.5) * state.shake : 0;
    ctx.save();
    ctx.translate(-state.cameraX + shakeX, shakeY);

    const lvl = state.level;

    // Gravity Flip Zones (behind platforms)
    for (const gz of lvl.gravityZones) {
      ctx.fillStyle = gz.dir === -1 ? "rgba(0, 229, 255, 0.14)" : "rgba(46, 229, 157, 0.14)";
      ctx.fillRect(gz.x, gz.y, gz.w, gz.h);
      ctx.strokeStyle = gz.dir === -1 ? "#00e5ff" : "#2ee59d";
      ctx.setLineDash([6, 6]);
      ctx.strokeRect(gz.x, gz.y, gz.w, gz.h);
      ctx.setLineDash([]);
    }

    // Solids
    for (const s of lvl.solids) {
      if (s.w <= 0 || s.h <= 0) continue;
      ctx.fillStyle = "#1c1733";
      ctx.fillRect(s.x, s.y, s.w, s.h);
      ctx.fillStyle = theme.accent;
      ctx.fillRect(s.x, s.y, s.w, 4);
      ctx.strokeStyle = "rgba(255,255,255,0.08)";
      ctx.lineWidth = 1;
      ctx.strokeRect(s.x + 0.5, s.y + 0.5, s.w - 1, s.h - 1);
    }

    // Sliding blocks
    for (const sb of lvl.slidingBlocks) {
      ctx.fillStyle = "#1f1938";
      ctx.fillRect(sb.x, sb.y, sb.w, sb.h);
      ctx.fillStyle = theme.accent;
      ctx.fillRect(sb.x, sb.y, sb.w, 4);
    }

    // Falling floors
    for (const f of lvl.fallings) {
      const jitter = f.triggered && !f.falling ? (Math.random() - 0.5) * 4 : 0;
      ctx.fillStyle = "#261d42";
      ctx.fillRect(f.x + jitter, f.y, f.w, f.h);
      ctx.fillStyle = "#ffb703";
      ctx.fillRect(f.x + jitter, f.y, f.w, 3);
    }

    // Crumbling platforms
    for (const c of lvl.crumbles) {
      if (c.gone) {
        ctx.strokeStyle = "rgba(255,255,255,0.12)";
        ctx.setLineDash([5, 5]);
        ctx.strokeRect(c.x, c.y, c.w, c.h);
        ctx.setLineDash([]);
      } else {
        const cx = c.x + (c.shakeX || 0);
        ctx.fillStyle = c.triggered ? "#4a2538" : "#2f274d";
        roundRect(ctx, cx, c.y, c.w, c.h, 5);
        ctx.fill();
        ctx.strokeStyle = c.triggered ? "#ff6b86" : "#7c72a6";
        ctx.lineWidth = 1.5;
        ctx.stroke();
      }
    }

    // Moving platforms
    for (const mp of lvl.movingPlatforms) {
      ctx.fillStyle = "#163547";
      roundRect(ctx, mp.x, mp.y, mp.w, mp.h, 6);
      ctx.fill();
      ctx.fillStyle = "#00e5ff";
      ctx.fillRect(mp.x + 4, mp.y, mp.w - 8, 4);
    }

    // Ceiling Slam Crushers
    for (const cr of lvl.crushers) {
      ctx.fillStyle = "#331426";
      roundRect(ctx, cr.x, cr.y, cr.w, cr.h, 6);
      ctx.fill();
      ctx.strokeStyle = "#ff4d6d";
      ctx.lineWidth = 2;
      ctx.stroke();
      // Angry eyes on crusher
      ctx.fillStyle = "#ffb703";
      ctx.fillRect(cr.x + cr.w * 0.22, cr.y + cr.h * 0.38, 8, 6);
      ctx.fillRect(cr.x + cr.w * 0.78 - 8, cr.y + cr.h * 0.38, 8, 6);
      // Spikes along bottom
      drawSpikes(cr.x + 2, cr.y + cr.h - 2, cr.w - 4, 12, "down", 1);
    }

    // Bounce pads
    for (const b of lvl.bounces) {
      const comp = b.compress * 6;
      ctx.fillStyle = "#1c1733";
      ctx.fillRect(b.x + 4, b.y + 8 + comp, b.w - 8, b.h - 8 - comp);
      ctx.fillStyle = "#00e5ff";
      roundRect(ctx, b.x, b.y + comp, b.w, 8, 4);
      ctx.fill();
    }

    // Spikes & Hidden Spikes
    for (const sp of lvl.spikes) {
      drawSpikes(sp.x, sp.y, sp.w, sp.h, sp.dir, 1);
    }
    for (const hs of lvl.hiddenSpikes) {
      if (hs.active && hs.extend > 0) {
        drawSpikes(hs.x, hs.y, hs.w, hs.h, hs.dir, hs.extend);
      } else {
        ctx.fillStyle = "rgba(255, 42, 84, 0.25)";
        if (hs.dir === "up" || hs.dir === "down") {
          const seamY = hs.dir === "up" ? hs.y + hs.h - 2 : hs.y;
          ctx.fillRect(hs.x + 4, seamY, hs.w - 8, 2);
        } else {
          const seamX = hs.dir === "left" ? hs.x + hs.w - 2 : hs.x;
          ctx.fillRect(seamX, hs.y + 4, 2, hs.h - 8);
        }
      }
    }

    // Timed Lasers
    for (const ls of lvl.lasers) {
      ctx.fillStyle = "#483d6b";
      ctx.beginPath();
      ctx.arc(ls.x1, ls.y1, 7, 0, Math.PI * 2);
      ctx.arc(ls.x2, ls.y2, 7, 0, Math.PI * 2);
      ctx.fill();

      if (ls.warning) {
        ctx.strokeStyle = Math.sin(state.animTime * 28) > 0 ? "rgba(255, 42, 84, 0.75)" : "rgba(255, 42, 84, 0.2)";
        ctx.lineWidth = 2;
        ctx.setLineDash([6, 6]);
        ctx.beginPath();
        ctx.moveTo(ls.x1, ls.y1);
        ctx.lineTo(ls.x2, ls.y2);
        ctx.stroke();
        ctx.setLineDash([]);
      } else if (ls.active) {
        ctx.strokeStyle = "rgba(255, 42, 84, 0.35)";
        ctx.lineWidth = 16;
        ctx.beginPath();
        ctx.moveTo(ls.x1, ls.y1);
        ctx.lineTo(ls.x2, ls.y2);
        ctx.stroke();

        ctx.strokeStyle = "#ffffff";
        ctx.lineWidth = 5;
        ctx.beginPath();
        ctx.moveTo(ls.x1, ls.y1);
        ctx.lineTo(ls.x2, ls.y2);
        ctx.stroke();
      }
    }

    // Reverse Control Orbs
    for (const ro of lvl.reverseOrbs) {
      const pulse = 1 + Math.sin(state.animTime * 6) * 0.12;
      ctx.save();
      ctx.translate(ro.x, ro.y);
      ctx.scale(pulse, pulse);
      ctx.fillStyle = ro.cooldown > 0 ? "rgba(199,125,255,0.25)" : "rgba(199,125,255,0.85)";
      ctx.beginPath();
      ctx.arc(0, 0, ro.r || 15, 0, Math.PI * 2);
      ctx.fill();
      ctx.strokeStyle = "#ffffff";
      ctx.lineWidth = 2;
      ctx.stroke();
      ctx.fillStyle = "#140b1c";
      ctx.font = "bold 13px sans-serif";
      ctx.textAlign = "center";
      ctx.textBaseline = "middle";
      ctx.fillText("⇄", 0, 1);
      ctx.restore();
    }

    // Saws
    for (const s of lvl.saws) {
      ctx.save();
      ctx.translate(s.cx, s.cy);
      ctx.rotate(s.angle);
      ctx.fillStyle = "#e61942";
      const teeth = 10;
      ctx.beginPath();
      for (let t = 0; t < teeth * 2; t++) {
        const rad = t % 2 === 0 ? s.r : s.r * 0.72;
        const a = (t * Math.PI) / teeth;
        const tx = Math.cos(a) * rad;
        const ty = Math.sin(a) * rad;
        if (t === 0) ctx.moveTo(tx, ty);
        else ctx.lineTo(tx, ty);
      }
      ctx.closePath();
      ctx.fill();
      ctx.strokeStyle = "#ffd6de";
      ctx.lineWidth = 1.5;
      ctx.stroke();

      ctx.fillStyle = "#140b1c";
      ctx.beginPath();
      ctx.arc(0, 0, s.r * 0.34, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }

    // Real & Fake Checkpoints
    const drawFlag = (cp, active) => {
      ctx.fillStyle = "#8a82ab";
      ctx.fillRect(cp.x + 6, cp.y, 4, 44);
      ctx.fillStyle = active ? "#00e5ff" : "#554c78";
      ctx.beginPath();
      ctx.moveTo(cp.x + 10, cp.y + 2);
      ctx.lineTo(cp.x + 32, cp.y + 11);
      ctx.lineTo(cp.x + 10, cp.y + 20);
      ctx.closePath();
      ctx.fill();
      if (active) {
        ctx.fillStyle = "rgba(0, 229, 255, 0.28)";
        ctx.beginPath();
        ctx.arc(cp.x + 8, cp.y + 12, 18 + Math.sin(state.animTime * 5) * 3, 0, Math.PI * 2);
        ctx.fill();
      }
    };
    if (lvl.checkpoint) drawFlag(lvl.checkpoint, state.checkpointReached);
    for (const fc of lvl.fakeCheckpoints) {
      if (!fc.triggered) drawFlag(fc, false);
      else drawSpikes(fc.x - 4, fc.y + 22, 32, 22, "up", 1);
    }

    // Doors
    for (const fe of lvl.fakeExits) {
      if (!fe.gone) drawDoor(fe, true, fe);
    }
    drawDoor(lvl.exit, false, null);

    // Player character (supports Gravity Flip upside down!)
    const p = state.player;
    if (!p.dead) {
      ctx.save();
      const pivotX = p.x + p.w / 2;
      const pivotY = p.gravityDir === 1 ? p.y + p.h : p.y;
      ctx.translate(pivotX, pivotY);
      const popScale = state.spawnPop > 0 ? 1 + state.spawnPop * 0.8 : 1;
      ctx.scale(p.squashX * popScale, p.squashY * popScale * p.gravityDir);

      const hw = p.w / 2;
      const hh = p.h;

      // Horns
      ctx.fillStyle = "#ffb703";
      ctx.beginPath();
      ctx.moveTo(-hw + 3, -hh + 3);
      ctx.lineTo(-hw + 1, -hh - 8);
      ctx.lineTo(-hw + 9, -hh + 1);
      ctx.closePath();
      ctx.fill();

      ctx.beginPath();
      ctx.moveTo(hw - 3, -hh + 3);
      ctx.lineTo(hw - 1, -hh - 8);
      ctx.lineTo(hw - 9, -hh + 1);
      ctx.closePath();
      ctx.fill();

      const bodyGrad = ctx.createLinearGradient(0, -hh, 0, 0);
      bodyGrad.addColorStop(0, state.curseTimer > 0 ? "#c77dff" : "#ff4d73");
      bodyGrad.addColorStop(1, state.curseTimer > 0 ? "#6a1b9a" : "#c90f3c");
      ctx.fillStyle = bodyGrad;
      roundRect(ctx, -hw, -hh, p.w, p.h, 6);
      ctx.fill();
      ctx.strokeStyle = state.curseTimer > 0 ? "#f3d9ff" : "#ff99af";
      ctx.lineWidth = 1.6;
      ctx.stroke();

      const blinking = p.blinkTimer < 0;
      const scared = p.scaredTimer > 0;
      const lookOffset = p.facing * 2;

      ctx.fillStyle = "#ffffff";
      if (blinking) {
        ctx.fillRect(-8 + lookOffset, -hh + 12, 5, 2);
        ctx.fillRect(3 + lookOffset, -hh + 12, 5, 2);
      } else if (scared) {
        ctx.beginPath();
        ctx.arc(-5 + lookOffset, -hh + 12, 4.2, 0, Math.PI * 2);
        ctx.arc(5 + lookOffset, -hh + 12, 4.2, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = "#140b1c";
        ctx.beginPath();
        ctx.arc(-5 + lookOffset, -hh + 12, 1.5, 0, Math.PI * 2);
        ctx.arc(5 + lookOffset, -hh + 12, 1.5, 0, Math.PI * 2);
        ctx.fill();
      } else {
        roundRect(ctx, -8 + lookOffset, -hh + 9, 5, 6, 1.5);
        ctx.fill();
        roundRect(ctx, 3 + lookOffset, -hh + 9, 5, 6, 1.5);
        ctx.fill();
        ctx.fillStyle = "#140b1c";
        ctx.fillRect(-6 + lookOffset + p.facing, -hh + 11, 2.2, 3);
        ctx.fillRect(5 + lookOffset + p.facing, -hh + 11, 2.2, 3);
      }

      ctx.restore();
    }

    // Rising Lava
    if (lvl.risingLava) {
      const ly = lvl.risingLava.curY;
      const lavaGrad = ctx.createLinearGradient(0, ly, 0, VIEW_H + 20);
      lavaGrad.addColorStop(0, "#ff7b00");
      lavaGrad.addColorStop(0.25, "#ff2a54");
      lavaGrad.addColorStop(1, "#700018");
      ctx.fillStyle = lavaGrad;
      ctx.fillRect(state.cameraX - 20, ly, VIEW_W + 40, VIEW_H - ly + 40);
    }

    // Chasing Saw Wall
    if (lvl.chaseWall) {
      const wx = lvl.chaseWall.curX;
      ctx.fillStyle = "#1f0812";
      ctx.fillRect(wx - 80, 0, 80, VIEW_H);
      for (let sy = 30; sy < VIEW_H; sy += 60) {
        ctx.save();
        ctx.translate(wx, sy);
        ctx.rotate(state.animTime * 10);
        ctx.fillStyle = "#ff2a54";
        ctx.beginPath();
        for (let t = 0; t < 16; t++) {
          const r = t % 2 === 0 ? 28 : 19;
          const a = (t * Math.PI) / 8;
          if (t === 0) ctx.moveTo(Math.cos(a) * r, Math.sin(a) * r);
          else ctx.lineTo(Math.cos(a) * r, Math.sin(a) * r);
        }
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      }
    }

    // Particles
    for (const pt of state.particles) {
      ctx.globalAlpha = Math.max(0, Math.min(1, pt.life / 0.35));
      ctx.fillStyle = pt.color;
      ctx.fillRect(pt.x - pt.size / 2, pt.y - pt.size / 2, pt.size, pt.size);
    }
    ctx.globalAlpha = 1;

    ctx.restore(); // end camera transform

    // Shadow Blackout Spotlight Mask (in stage coordinates)
    if (lvl.darkness) {
      const pxScreen = p.x + p.w / 2 - state.cameraX;
      const pyScreen = p.y + p.h / 2;
      const rad = lvl.darkness.radius || 175;
      const darkGrad = ctx.createRadialGradient(pxScreen, pyScreen, rad * 0.42, pxScreen, pyScreen, rad);
      darkGrad.addColorStop(0, "rgba(4, 2, 10, 0)");
      darkGrad.addColorStop(0.75, "rgba(4, 2, 10, 0.82)");
      darkGrad.addColorStop(1, "rgba(4, 2, 10, 0.97)");
      ctx.fillStyle = darkGrad;
      ctx.fillRect(0, 0, VIEW_W, VIEW_H);

      // Faint glowing beacon over exit door in darkness so player knows where to go
      const exScreen = lvl.exit.x + lvl.exit.w / 2 - state.cameraX;
      const eyScreen = lvl.exit.y + lvl.exit.h / 2;
      ctx.fillStyle = "rgba(46, 229, 157, 0.35)";
      ctx.beginPath();
      ctx.arc(exScreen, eyScreen, 10 + Math.sin(state.animTime * 4) * 3, 0, Math.PI * 2);
      ctx.fill();
    }

    if (state.flashAlpha > 0) {
      ctx.fillStyle = `rgba(255, 42, 84, ${state.flashAlpha})`;
      ctx.fillRect(0, 0, VIEW_W, VIEW_H);
    }

    ctx.restore();
  }

  return {
    init,
    setOptions,
    resize,
    loadLevel,
    fullRestart,
    setInput,
    clearInput,
    setPaused,
    startLoop,
    stopLoop
  };
})();
