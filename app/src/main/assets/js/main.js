/**
 * LEVEL DEVIL PRO - UI Controller, Multi-touch Input & Game Flow
 */
(function () {
  let saveData = window.GameStorage.load();
  let selectedWorld = Math.ceil(saveData.currentLevel / 10);
  let activeLevelId = saveData.currentLevel;
  let activeScreen = "menu";
  let toastTimer = null;

  const screens = {
    menu: document.getElementById("screen-menu"),
    levels: document.getElementById("screen-levels"),
    settings: document.getElementById("screen-settings"),
    game: document.getElementById("screen-game")
  };

  const modals = {
    pause: document.getElementById("modal-pause"),
    win: document.getElementById("modal-win"),
    confirmReset: document.getElementById("modal-confirm-reset")
  };

  const btnPlay = document.getElementById("btn-play");
  const btnPlayLabel = document.getElementById("btn-play-label");
  const btnLevels = document.getElementById("btn-levels");
  const btnSettings = document.getElementById("btn-settings");
  const btnMenuSound = document.getElementById("btn-menu-sound");
  const menuSoundIcon = document.getElementById("menu-sound-icon");
  const menuSoundLabel = document.getElementById("menu-sound-label");
  const menuProgressText = document.getElementById("menu-progress-text");
  const menuClearedCount = document.getElementById("menu-cleared-count");
  const menuDeathCount = document.getElementById("menu-death-count");
  const menuUnlockedCount = document.getElementById("menu-unlocked-count");

  const worldTabs = document.getElementById("world-tabs");
  const worldBannerName = document.getElementById("world-banner-name");
  const worldBannerDesc = document.getElementById("world-banner-desc");
  const levelsGrid = document.getElementById("levels-grid");
  const levelsSummaryText = document.getElementById("levels-summary-text");

  const toggleSfx = document.getElementById("toggle-sfx");
  const toggleMusic = document.getElementById("toggle-music");
  const toggleHaptics = document.getElementById("toggle-haptics");
  const togglePerf = document.getElementById("toggle-perf");
  const toggleNightmare = document.getElementById("toggle-nightmare");

  const hudLevelNum = document.getElementById("hud-level-num");
  const hudLevelName = document.getElementById("hud-level-name");
  const hudDeaths = document.getElementById("hud-deaths");
  const hudSoundBtn = document.getElementById("btn-hud-sound");
  const hudCheckpointPill = document.getElementById("hud-checkpoint-pill");
  const trollToast = document.getElementById("troll-toast");
  const badgeCursed = document.getElementById("badge-cursed");
  const badgeGravity = document.getElementById("badge-gravity");
  const ctrlLeftBtn = document.getElementById("ctrl-left");
  const ctrlRightBtn = document.getElementById("ctrl-right");

  // Block long-press context menus on mobile WebViews
  document.addEventListener("contextmenu", (e) => e.preventDefault());
  document.addEventListener("selectstart", (e) => e.preventDefault());
  window.addEventListener("touchstart", () => window.GameAudio.unlock(), { passive: true });

  function showScreen(name) {
    activeScreen = name;
    Object.keys(screens).forEach(k => {
      screens[k].classList.toggle("active", k === name);
    });
    if (name === "game") {
      window.GameEngine.resize();
      requestAnimationFrame(() => window.GameEngine.resize());
    } else {
      window.GameEngine.setPaused(true);
      window.GameEngine.stopLoop();
      window.GameEngine.clearInput();
    }
    if (name === "menu") refreshMenuUI();
    if (name === "levels") renderLevelsScreen();
    if (name === "settings") refreshSettingsUI();
  }

  function closeAllModals() {
    Object.values(modals).forEach(m => m.classList.add("hidden"));
  }

  function syncAudioAndEngineOptions() {
    window.GameAudio.setSettings(saveData.settings.sfx, saveData.settings.music);
    window.GameEngine.setOptions({
      performanceMode: saveData.settings.performanceMode,
      haptics: saveData.settings.haptics,
      nightmareMode: saveData.settings.nightmareMode
    });
    const anyAudio = saveData.settings.sfx || saveData.settings.music;
    menuSoundIcon.textContent = anyAudio ? "🔊" : "🔇";
    menuSoundLabel.textContent = anyAudio ? "SOUND ON" : "SOUND OFF";
    hudSoundBtn.textContent = anyAudio ? "🔊" : "🔇";
  }

  function refreshMenuUI() {
    const clearedCount = Object.keys(saveData.clearedLevels).length;
    menuProgressText.textContent = `LVL ${saveData.currentLevel}/100`;
    btnPlayLabel.textContent = `PLAY LEVEL ${saveData.currentLevel}`;
    menuClearedCount.textContent = String(clearedCount);
    menuDeathCount.textContent = String(saveData.totalDeaths);
    menuUnlockedCount.textContent = String(saveData.unlockedLevel);
    syncAudioAndEngineOptions();
  }

  function setSwitchState(btn, isOn) {
    btn.classList.toggle("active", isOn);
    btn.setAttribute("aria-checked", isOn ? "true" : "false");
  }

  function refreshSettingsUI() {
    setSwitchState(toggleSfx, saveData.settings.sfx);
    setSwitchState(toggleMusic, saveData.settings.music);
    setSwitchState(toggleHaptics, saveData.settings.haptics);
    setSwitchState(togglePerf, saveData.settings.performanceMode);
    setSwitchState(toggleNightmare, saveData.settings.nightmareMode);
    syncAudioAndEngineOptions();
  }

  function renderLevelsScreen() {
    const clearedCount = Object.keys(saveData.clearedLevels).length;
    levelsSummaryText.textContent = `${clearedCount} / 100 Completed`;

    worldTabs.innerHTML = "";
    window.GameLevels.WORLDS.forEach(w => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "world-tab" + (w.id === selectedWorld ? " active" : "");
      btn.textContent = `W${w.id}`;
      btn.addEventListener("click", () => {
        window.GameAudio.unlock();
        window.GameAudio.playClick();
        selectedWorld = w.id;
        renderLevelsScreen();
      });
      worldTabs.appendChild(btn);
    });

    const wMeta = window.GameLevels.getWorld(selectedWorld);
    worldBannerName.textContent = wMeta.name;
    worldBannerDesc.textContent = wMeta.desc;

    levelsGrid.innerHTML = "";
    const startLvl = (selectedWorld - 1) * 10 + 1;
    for (let id = startLvl; id < startLvl + 10; id++) {
      const isUnlocked = id <= saveData.unlockedLevel;
      const clearInfo = saveData.clearedLevels[String(id)];
      const isCurrent = id === saveData.currentLevel;

      const tile = document.createElement("button");
      tile.type = "button";
      tile.className = "level-tile";
      if (!isUnlocked) tile.classList.add("locked");
      else if (clearInfo) tile.classList.add("cleared");
      else tile.classList.add("unlocked");
      if (isCurrent && isUnlocked) tile.classList.add("current");

      const numSpan = document.createElement("span");
      numSpan.className = "tile-num";
      numSpan.textContent = String(id);

      const statusSpan = document.createElement("span");
      statusSpan.className = "tile-status";
      if (!isUnlocked) {
        statusSpan.textContent = "🔒 LOCKED";
      } else if (clearInfo) {
        statusSpan.textContent = clearInfo.zeroDeath ? "👑 0💀" : `✓ ${clearInfo.bestDeaths}💀`;
      } else if (isCurrent) {
        statusSpan.textContent = "▶ NEXT";
      } else {
        statusSpan.textContent = "PLAY";
      }

      tile.appendChild(numSpan);
      tile.appendChild(statusSpan);

      if (isUnlocked) {
        tile.addEventListener("click", () => {
          window.GameAudio.unlock();
          window.GameAudio.playClick();
          startLevel(id);
        });
      }

      levelsGrid.appendChild(tile);
    }
  }

  function showTrollToast(msg) {
    trollToast.textContent = msg;
    trollToast.classList.add("show");
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      trollToast.classList.remove("show");
    }, 1500);
  }

  function startLevel(levelId) {
    activeLevelId = Math.max(1, Math.min(100, levelId));
    saveData.currentLevel = activeLevelId;
    saveData = window.GameStorage.save(saveData);

    const lvl = window.GameLevels.getLevel(activeLevelId);
    hudLevelNum.textContent = `LVL ${lvl.id}/100`;
    hudLevelName.textContent = lvl.name;
    hudDeaths.textContent = "0";
    hudCheckpointPill.classList.add("hidden");
    badgeCursed.classList.add("hidden");
    badgeGravity.classList.add("hidden");
    ctrlLeftBtn.classList.remove("cursed-swap");
    ctrlRightBtn.classList.remove("cursed-swap");
    trollToast.classList.remove("show");

    closeAllModals();
    showScreen("game");
    window.GameEngine.loadLevel(lvl, false, false);
    window.GameEngine.setPaused(false);
    window.GameEngine.startLoop();
  }

  function openPauseModal() {
    if (activeScreen !== "game" || !modals.win.classList.contains("hidden")) return;
    window.GameEngine.setPaused(true);
    window.GameEngine.clearInput();
    document.getElementById("pause-level-title").textContent = `LEVEL ${activeLevelId}`;
    document.getElementById("pause-deaths").textContent = hudDeaths.textContent;
    document.getElementById("pause-total-deaths").textContent = String(saveData.totalDeaths);
    modals.pause.classList.remove("hidden");
  }

  function resumeFromPause() {
    modals.pause.classList.add("hidden");
    window.GameEngine.setPaused(false);
  }

  window.GameEngine.init(document.getElementById("game-canvas"), {
    onDeath: (lvlDeaths) => {
      hudDeaths.textContent = String(lvlDeaths);
      saveData.totalDeaths += 1;
      saveData = window.GameStorage.save(saveData);
    },
    onCheckpoint: () => {
      hudCheckpointPill.classList.remove("hidden");
      showTrollToast("CHECKPOINT SAVED! ⚑");
    },
    onTrollMsg: (msg) => {
      showTrollToast(msg);
    },
    onStatusChange: ({ cursed, gravityFlipped }) => {
      badgeCursed.classList.toggle("hidden", !cursed);
      badgeGravity.classList.toggle("hidden", !gravityFlipped);
      ctrlLeftBtn.classList.toggle("cursed-swap", !!cursed);
      ctrlRightBtn.classList.toggle("cursed-swap", !!cursed);
    },
    onWin: ({ levelId, deaths, time }) => {
      window.GameEngine.setPaused(true);
      window.GameEngine.clearInput();

      const key = String(levelId);
      const prev = saveData.clearedLevels[key];
      const bestDeaths = prev ? Math.min(prev.bestDeaths, deaths) : deaths;
      const bestTime = prev ? Math.min(prev.bestTime, time) : time;
      const zeroDeath = (prev && prev.zeroDeath) || deaths === 0;
      saveData.clearedLevels[key] = { bestDeaths, bestTime, zeroDeath };

      if (levelId >= saveData.unlockedLevel && levelId < 100) {
        saveData.unlockedLevel = levelId + 1;
      }
      saveData.currentLevel = Math.min(100, levelId + 1);
      saveData = window.GameStorage.save(saveData);

      const isGrandFinale = levelId === 100;
      document.getElementById("win-badge").textContent = isGrandFinale
        ? "👑 ALL 100 LEVELS CONQUERED!"
        : deaths === 0
        ? "👑 FLAWLESS 0-DEATH CLEAR!"
        : "STAGE CLEARED!";
      document.getElementById("win-title").textContent = isGrandFinale ? "ULTIMATE DEVIL MASTER" : "DEVIL OUTSMARTED";
      document.getElementById("win-subtitle").textContent = `Level ${levelId} Complete`;
      document.getElementById("win-deaths").textContent = String(deaths);
      document.getElementById("win-time").textContent = `${time.toFixed(1)}s`;
      document.getElementById("win-best").textContent = zeroDeath ? "👑 0" : String(bestDeaths);

      const nextBtn = document.getElementById("btn-next-level");
      nextBtn.textContent = isGrandFinale ? "PLAY AGAIN (LVL 1)" : `NEXT: LEVEL ${levelId + 1} ▶`;

      modals.win.classList.remove("hidden");
    }
  });

  function bindTap(el, fn) {
    el.addEventListener("click", (e) => {
      e.preventDefault();
      window.GameAudio.unlock();
      window.GameAudio.playClick();
      fn();
    });
  }

  bindTap(btnPlay, () => startLevel(saveData.currentLevel));
  bindTap(btnLevels, () => {
    selectedWorld = Math.ceil(saveData.currentLevel / 10);
    showScreen("levels");
  });
  bindTap(btnSettings, () => showScreen("settings"));
  bindTap(document.getElementById("btn-levels-back"), () => showScreen("menu"));
  bindTap(document.getElementById("btn-settings-back"), () => showScreen("menu"));

  function toggleMasterSound() {
    const anyOn = saveData.settings.sfx || saveData.settings.music;
    saveData.settings.sfx = !anyOn;
    saveData.settings.music = !anyOn;
    saveData = window.GameStorage.save(saveData);
    syncAudioAndEngineOptions();
  }

  bindTap(btnMenuSound, toggleMasterSound);
  bindTap(hudSoundBtn, toggleMasterSound);

  bindTap(toggleSfx, () => {
    saveData.settings.sfx = !saveData.settings.sfx;
    saveData = window.GameStorage.save(saveData);
    refreshSettingsUI();
  });
  bindTap(toggleMusic, () => {
    saveData.settings.music = !saveData.settings.music;
    saveData = window.GameStorage.save(saveData);
    refreshSettingsUI();
  });
  bindTap(toggleHaptics, () => {
    saveData.settings.haptics = !saveData.settings.haptics;
    saveData = window.GameStorage.save(saveData);
    refreshSettingsUI();
  });
  bindTap(togglePerf, () => {
    saveData.settings.performanceMode = !saveData.settings.performanceMode;
    saveData = window.GameStorage.save(saveData);
    refreshSettingsUI();
    window.GameEngine.resize();
  });
  bindTap(toggleNightmare, () => {
    saveData.settings.nightmareMode = !saveData.settings.nightmareMode;
    saveData = window.GameStorage.save(saveData);
    refreshSettingsUI();
  });

  bindTap(document.getElementById("btn-reset-progress"), () => {
    modals.confirmReset.classList.remove("hidden");
  });
  bindTap(document.getElementById("btn-confirm-reset-no"), () => {
    modals.confirmReset.classList.add("hidden");
  });
  bindTap(document.getElementById("btn-confirm-reset-yes"), () => {
    saveData = window.GameStorage.reset();
    modals.confirmReset.classList.add("hidden");
    refreshSettingsUI();
    refreshMenuUI();
  });

  bindTap(document.getElementById("btn-hud-pause"), openPauseModal);
  bindTap(document.getElementById("btn-hud-restart"), () => {
    hudDeaths.textContent = "0";
    hudCheckpointPill.classList.add("hidden");
    window.GameEngine.fullRestart();
  });
  bindTap(document.getElementById("btn-resume"), resumeFromPause);
  bindTap(document.getElementById("btn-pause-restart"), () => {
    closeAllModals();
    startLevel(activeLevelId);
  });
  bindTap(document.getElementById("btn-pause-levels"), () => {
    closeAllModals();
    selectedWorld = Math.ceil(activeLevelId / 10);
    showScreen("levels");
  });
  bindTap(document.getElementById("btn-pause-menu"), () => {
    closeAllModals();
    showScreen("menu");
  });

  bindTap(document.getElementById("btn-next-level"), () => {
    closeAllModals();
    const nextId = activeLevelId >= 100 ? 1 : activeLevelId + 1;
    startLevel(nextId);
  });
  bindTap(document.getElementById("btn-win-replay"), () => {
    closeAllModals();
    startLevel(activeLevelId);
  });
  bindTap(document.getElementById("btn-win-levels"), () => {
    closeAllModals();
    selectedWorld = Math.ceil(activeLevelId / 10);
    showScreen("levels");
  });

  function bindControlButton(btn, actionName) {
    const activePointers = new Set();

    function releasePointer(pid) {
      if (activePointers.has(pid)) {
        activePointers.delete(pid);
        if (activePointers.size === 0) {
          btn.classList.remove("pressed");
          window.GameEngine.setInput(actionName, false);
        }
      }
    }

    btn.addEventListener("pointerdown", (e) => {
      e.preventDefault();
      window.GameAudio.unlock();
      if (btn.setPointerCapture) {
        try { btn.setPointerCapture(e.pointerId); } catch (_) {}
      }
      activePointers.add(e.pointerId);
      btn.classList.add("pressed");
      window.GameEngine.setInput(actionName, true);
    });

    btn.addEventListener("pointerup", (e) => {
      e.preventDefault();
      releasePointer(e.pointerId);
    });
    btn.addEventListener("pointercancel", (e) => releasePointer(e.pointerId));
    btn.addEventListener("lostpointercapture", (e) => releasePointer(e.pointerId));
  }

  bindControlButton(ctrlLeftBtn, "left");
  bindControlButton(ctrlRightBtn, "right");
  bindControlButton(document.getElementById("ctrl-jump"), "jump");

  window.addEventListener("keydown", (e) => {
    window.GameAudio.unlock();
    if (e.repeat) return;
    const k = e.key.toLowerCase();
    if (k === "arrowleft" || k === "a") window.GameEngine.setInput("left", true);
    if (k === "arrowright" || k === "d") window.GameEngine.setInput("right", true);
    if (k === "arrowup" || k === "w" || k === " ") {
      if (activeScreen === "game") e.preventDefault();
      window.GameEngine.setInput("jump", true);
    }
    if (k === "r" && activeScreen === "game" && modals.pause.classList.contains("hidden") && modals.win.classList.contains("hidden")) {
      hudDeaths.textContent = "0";
      hudCheckpointPill.classList.add("hidden");
      window.GameEngine.fullRestart();
    }
    if ((k === "escape" || k === "p") && activeScreen === "game") {
      if (!modals.pause.classList.contains("hidden")) resumeFromPause();
      else openPauseModal();
    }
  });

  window.addEventListener("keyup", (e) => {
    const k = e.key.toLowerCase();
    if (k === "arrowleft" || k === "a") window.GameEngine.setInput("left", false);
    if (k === "arrowright" || k === "d") window.GameEngine.setInput("right", false);
    if (k === "arrowup" || k === "w" || k === " ") window.GameEngine.setInput("jump", false);
  });

  window.addEventListener("resize", () => {
    window.GameEngine.resize();
  });

  document.addEventListener("visibilitychange", () => {
    if (document.hidden) {
      window.GameAudio.pauseMusic();
      window.GameEngine.clearInput();
      if (activeScreen === "game" && modals.win.classList.contains("hidden")) {
        openPauseModal();
      }
    } else {
      window.GameAudio.resumeMusic();
    }
  });

  window.handleAndroidBack = function () {
    if (!modals.confirmReset.classList.contains("hidden")) {
      modals.confirmReset.classList.add("hidden");
      return true;
    }
    if (!modals.pause.classList.contains("hidden")) {
      resumeFromPause();
      return true;
    }
    if (!modals.win.classList.contains("hidden")) {
      closeAllModals();
      showScreen("levels");
      return true;
    }
    if (activeScreen === "game") {
      openPauseModal();
      return true;
    }
    if (activeScreen === "levels" || activeScreen === "settings") {
      showScreen("menu");
      return true;
    }
    return false;
  };

  refreshMenuUI();
})();
