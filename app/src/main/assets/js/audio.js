/**
 * Procedural Web Audio API synthesizer for zero-asset offline SFX, devil laughs, and dark-arcade music.
 */
window.GameAudio = (function () {
  let ctx = null;
  let sfxEnabled = true;
  let musicEnabled = true;
  let musicTimer = null;
  let musicStep = 0;
  let musicPlaying = false;

  const BASS_NOTES = [110, 110, 130.81, 146.83, 110, 110, 98.0, 123.47];
  const LEAD_NOTES = [440, 0, 523.25, 493.88, 440, 392, 329.63, 392, 440, 0, 587.33, 523.25, 493.88, 440, 392, 329.63];

  function ensureContext() {
    if (!ctx) {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return null;
      ctx = new AudioCtx();
    }
    if (ctx.state === "suspended") {
      ctx.resume().catch(() => {});
    }
    return ctx;
  }

  function unlock() {
    const c = ensureContext();
    if (c && musicEnabled && !musicPlaying) {
      startMusic();
    }
  }

  function setSettings(sfx, music) {
    sfxEnabled = !!sfx;
    musicEnabled = !!music;
    if (!musicEnabled) {
      stopMusic();
    } else if (ctx && ctx.state === "running") {
      startMusic();
    }
  }

  function playTone(freqStart, freqEnd, duration, type, volume, delay = 0) {
    if (!sfxEnabled) return;
    const c = ensureContext();
    if (!c) return;
    const now = c.currentTime + delay;
    const osc = c.createOscillator();
    const gain = c.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freqStart, now);
    if (freqEnd !== freqStart) {
      osc.frequency.exponentialRampToValueAtTime(Math.max(25, freqEnd), now + duration);
    }
    gain.gain.setValueAtTime(0.0001, now);
    gain.gain.linearRampToValueAtTime(volume, now + 0.01);
    gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
    osc.connect(gain);
    gain.connect(c.destination);
    osc.start(now);
    osc.stop(now + duration + 0.02);
  }

  function playNoise(duration, volume, cutoff = 1100) {
    if (!sfxEnabled) return;
    const c = ensureContext();
    if (!c) return;
    const sampleCount = Math.floor(c.sampleRate * duration);
    const buffer = c.createBuffer(1, sampleCount, c.sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < sampleCount; i++) {
      data[i] = (Math.random() * 2 - 1) * (1 - i / sampleCount);
    }
    const src = c.createBufferSource();
    src.buffer = buffer;
    const filter = c.createBiquadFilter();
    filter.type = "lowpass";
    filter.frequency.value = cutoff;
    const gain = c.createGain();
    gain.gain.setValueAtTime(volume, c.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, c.currentTime + duration);
    src.connect(filter);
    filter.connect(gain);
    gain.connect(c.destination);
    src.start();
  }

  function playJump() {
    playTone(240, 560, 0.13, "square", 0.09);
    playTone(320, 640, 0.11, "triangle", 0.09);
  }

  function playBounce() {
    playTone(180, 780, 0.19, "sine", 0.14);
  }

  function playDeath() {
    playTone(280, 52, 0.34, "sawtooth", 0.16);
    playTone(190, 45, 0.36, "square", 0.11, 0.03);
    playNoise(0.24, 0.22);
  }

  function playDevilLaugh() {
    const pitches = [340, 290, 250, 210];
    pitches.forEach((p, idx) => {
      playTone(p, p * 0.78, 0.09, "sawtooth", 0.08, idx * 0.095);
    });
  }

  function playTrapTrigger() {
    playTone(760, 320, 0.09, "sawtooth", 0.08);
  }

  function playCrusherSlam() {
    playTone(130, 36, 0.22, "sawtooth", 0.18);
    playNoise(0.18, 0.24, 650);
  }

  function playLaser() {
    playTone(980, 260, 0.16, "sawtooth", 0.09);
  }

  function playCurse() {
    playTone(460, 220, 0.14, "square", 0.09);
    playTone(240, 610, 0.18, "triangle", 0.09, 0.08);
  }

  function playGravityFlip() {
    playTone(220, 720, 0.16, "sine", 0.11);
  }

  function playFakeTroll() {
    playTone(540, 250, 0.12, "triangle", 0.12);
    playTone(410, 180, 0.14, "square", 0.08, 0.08);
    playDevilLaugh();
  }

  function playCheckpoint() {
    playTone(523.25, 523.25, 0.12, "triangle", 0.12, 0);
    playTone(659.25, 659.25, 0.14, "triangle", 0.12, 0.09);
    playTone(783.99, 783.99, 0.22, "sine", 0.12, 0.18);
  }

  function playWin() {
    const notes = [523.25, 659.25, 783.99, 1046.5];
    notes.forEach((n, idx) => {
      playTone(n, n * 1.01, 0.18, "triangle", 0.13, idx * 0.085);
    });
  }

  function playClick() {
    playTone(620, 420, 0.05, "sine", 0.07);
  }

  function scheduleMusicTick() {
    if (!musicEnabled || !ctx || ctx.state !== "running") return;
    const step = musicStep % 16;
    const bassFreq = BASS_NOTES[Math.floor(step / 2) % BASS_NOTES.length];
    const leadFreq = LEAD_NOTES[step];

    if (step % 2 === 0) {
      const now = ctx.currentTime;
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = "triangle";
      osc.frequency.setValueAtTime(bassFreq, now);
      gain.gain.setValueAtTime(0.001, now);
      gain.gain.linearRampToValueAtTime(0.045, now + 0.015);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.20);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now);
      osc.stop(now + 0.22);
    }

    if (leadFreq > 0) {
      const now = ctx.currentTime;
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = "sine";
      osc.frequency.setValueAtTime(leadFreq, now);
      gain.gain.setValueAtTime(0.001, now);
      gain.gain.linearRampToValueAtTime(0.026, now + 0.01);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.14);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now);
      osc.stop(now + 0.15);
    }

    musicStep++;
  }

  function startMusic() {
    if (!musicEnabled || musicPlaying) return;
    const c = ensureContext();
    if (!c) return;
    musicPlaying = true;
    musicTimer = setInterval(scheduleMusicTick, 190);
  }

  function stopMusic() {
    musicPlaying = false;
    if (musicTimer) {
      clearInterval(musicTimer);
      musicTimer = null;
    }
  }

  function pauseMusic() {
    if (musicTimer) {
      clearInterval(musicTimer);
      musicTimer = null;
      musicPlaying = false;
    }
  }

  function resumeMusic() {
    if (musicEnabled && ctx) {
      if (ctx.state === "suspended") ctx.resume().catch(() => {});
      startMusic();
    }
  }

  return {
    unlock,
    setSettings,
    playJump,
    playBounce,
    playDeath,
    playDevilLaugh,
    playTrapTrigger,
    playCrusherSlam,
    playLaser,
    playCurse,
    playGravityFlip,
    playFakeTroll,
    playCheckpoint,
    playWin,
    playClick,
    startMusic,
    stopMusic,
    pauseMusic,
    resumeMusic
  };
})();
