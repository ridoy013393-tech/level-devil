/**
 * Offline persistence layer using localStorage + optional Android SharedPreferences bridge.
 */
window.GameStorage = (function () {
  const STORAGE_KEY = "level_devil_pro_save_v2";

  const DEFAULT_DATA = {
    unlockedLevel: 1,
    currentLevel: 1,
    totalDeaths: 0,
    clearedLevels: {}, // { [levelId]: { bestDeaths: number, bestTime: number, zeroDeath: boolean } }
    settings: {
      sfx: true,
      music: true,
      haptics: true,
      performanceMode: false,
      nightmareMode: false
    }
  };

  function cloneDefault() {
    return JSON.parse(JSON.stringify(DEFAULT_DATA));
  }

  function sanitize(raw) {
    const base = cloneDefault();
    if (!raw || typeof raw !== "object") return base;
    base.unlockedLevel = Math.max(1, Math.min(100, Number(raw.unlockedLevel) || 1));
    base.currentLevel = Math.max(1, Math.min(base.unlockedLevel, Number(raw.currentLevel) || 1));
    base.totalDeaths = Math.max(0, Number(raw.totalDeaths) || 0);
    if (raw.clearedLevels && typeof raw.clearedLevels === "object") {
      for (const key of Object.keys(raw.clearedLevels)) {
        const entry = raw.clearedLevels[key];
        if (entry && typeof entry === "object") {
          const bd = Math.max(0, Number(entry.bestDeaths) || 0);
          base.clearedLevels[key] = {
            bestDeaths: bd,
            bestTime: Math.max(0, Number(entry.bestTime) || 0),
            zeroDeath: entry.zeroDeath === true || bd === 0
          };
        }
      }
    }
    if (raw.settings && typeof raw.settings === "object") {
      base.settings.sfx = raw.settings.sfx !== false;
      base.settings.music = raw.settings.music !== false;
      base.settings.haptics = raw.settings.haptics !== false;
      base.settings.performanceMode = raw.settings.performanceMode === true;
      base.settings.nightmareMode = raw.settings.nightmareMode === true;
    }
    return base;
  }

  function load() {
    let parsed = null;
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.loadSave === "function") {
        const nativeJson = window.AndroidBridge.loadSave();
        if (nativeJson) parsed = JSON.parse(nativeJson);
      }
    } catch (_) {}

    if (!parsed) {
      try {
        const ls = window.localStorage.getItem(STORAGE_KEY) || window.localStorage.getItem("level_devil_pro_save_v1");
        if (ls) parsed = JSON.parse(ls);
      } catch (_) {}
    }

    return sanitize(parsed);
  }

  function save(data) {
    const clean = sanitize(data);
    const json = JSON.stringify(clean);
    try {
      window.localStorage.setItem(STORAGE_KEY, json);
    } catch (_) {}
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.saveData === "function") {
        window.AndroidBridge.saveData(json);
      }
    } catch (_) {}
    return clean;
  }

  function reset() {
    const clean = cloneDefault();
    save(clean);
    return clean;
  }

  return { load, save, reset };
})();
