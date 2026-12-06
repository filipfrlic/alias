// Browser capabilities the round uses: sound (Web Audio, no files), vibration and the screen
// wake lock. Each one degrades to a silent no-op where unsupported.

let ctx = null;

function audio() {
  if (ctx) return ctx;
  const Ctor = window.AudioContext || window.webkitAudioContext;
  if (!Ctor) return null;
  try {
    ctx = new Ctor();
  } catch {
    ctx = null;
  }
  return ctx;
}

/** Must run inside a user gesture (the "Kreni" tap): iOS keeps audio locked until then. */
export function unlockAudio() {
  const ac = audio();
  if (!ac) return;
  if (ac.state === 'suspended') ac.resume().catch(() => {});
  // A silent one-sample buffer is what actually unlocks older iOS Safari.
  try {
    const buffer = ac.createBuffer(1, 1, 22050);
    const src = ac.createBufferSource();
    src.buffer = buffer;
    src.connect(ac.destination);
    src.start(0);
  } catch {
    /* ignore */
  }
}

function tone(freq, start, duration, { type = 'sine', volume = 0.25 } = {}) {
  const ac = audio();
  if (!ac || ac.state !== 'running') return;
  const t0 = ac.currentTime + start;
  const osc = ac.createOscillator();
  const gain = ac.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(freq, t0);
  gain.gain.setValueAtTime(0.0001, t0);
  gain.gain.exponentialRampToValueAtTime(volume, t0 + 0.008);
  gain.gain.setValueAtTime(volume, t0 + Math.max(0.01, duration - 0.04));
  gain.gain.exponentialRampToValueAtTime(0.0001, t0 + duration);
  osc.connect(gain).connect(ac.destination);
  osc.start(t0);
  osc.stop(t0 + duration + 0.02);
}

/** One short beep per closing second. */
export function playTick() {
  tone(1320, 0, 0.09, { type: 'sine', volume: 0.3 });
}

/** The round is over: a two-tone alarm, loud enough for the whole table. */
export function playTimeUp() {
  for (let i = 0; i < 3; i++) {
    tone(880, i * 0.3, 0.15, { type: 'square', volume: 0.16 });
    tone(660, i * 0.3 + 0.15, 0.15, { type: 'square', volume: 0.16 });
  }
}

export function vibrate(pattern) {
  try {
    navigator.vibrate?.(pattern);
  } catch {
    /* ignore */
  }
}

// Screen wake lock: held for the whole game so the phone does not dim while it is passed around.
let sentinel = null;
let wanted = false;

async function request() {
  if (!wanted || sentinel || !('wakeLock' in navigator) || document.visibilityState !== 'visible') return;
  try {
    sentinel = await navigator.wakeLock.request('screen');
    sentinel.addEventListener('release', () => {
      sentinel = null;
    });
    if (!wanted) releaseWakeLock();
  } catch {
    sentinel = null;
  }
}

export function holdWakeLock() {
  wanted = true;
  request();
}

export function releaseWakeLock() {
  wanted = false;
  const s = sentinel;
  sentinel = null;
  s?.release().catch(() => {});
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible') request();
});

export const prefersReducedMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

export function isIos() {
  const ua = navigator.userAgent || '';
  return /iPhone|iPad|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
}

export const isStandalone = () =>
  window.matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
