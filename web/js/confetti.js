// Port of ui/components/Confetti.kt: one burst from the top centre, fanning upward, falling under
// gravity, fading over the last 30 % of the run. Skipped entirely under reduced motion.
import { TEAM_COLORS } from './engine.js';

const COUNT = 120;
const DURATION = 3000;
const GRAVITY = 1800; // px/s², CSS px ≈ dp
const FADE_START = 0.7;

const rand = (a, b) => a + Math.random() * (b - a);

export function burst(host) {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const canvas = document.createElement('canvas');
  canvas.className = 'confetti';
  canvas.setAttribute('aria-hidden', 'true');
  host.appendChild(canvas);
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  const resize = () => {
    canvas.width = host.clientWidth * dpr;
    canvas.height = host.clientHeight * dpr;
  };
  resize();
  const g = canvas.getContext('2d');
  const parts = Array.from({ length: COUNT }, () => {
    const angle = (rand(-158, -22) * Math.PI) / 180;
    const speed = rand(700, 1500);
    return {
      color: TEAM_COLORS[Math.floor(Math.random() * TEAM_COLORS.length)],
      w: rand(6, 12),
      h: rand(6, 12),
      x: 0,
      y: 0,
      vx: Math.cos(angle) * speed,
      vy: Math.sin(angle) * speed,
      rot: Math.random() * 360,
      vr: rand(-540, 540),
      sf: rand(1.5, 4.5),
      sa: rand(10, 45),
      age: 0,
    };
  });
  let start = null;
  let prev = null;
  function frame(now) {
    if (!canvas.isConnected) return;
    if (start == null) start = prev = now;
    const dt = Math.min(0.05, (now - prev) / 1000);
    prev = now;
    const progress = (now - start) / DURATION;
    if (progress >= 1) {
      canvas.remove();
      return;
    }
    const W = canvas.width / dpr;
    const H = canvas.height / dpr;
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    g.clearRect(0, 0, W, H);
    g.globalAlpha = progress > FADE_START ? Math.max(0, (1 - progress) / (1 - FADE_START)) : 1;
    for (const p of parts) {
      p.age += dt;
      p.vy += GRAVITY * dt;
      p.vx -= p.vx * 0.9 * dt;
      p.x += (p.vx + Math.sin(p.age * p.sf) * p.sa) * dt;
      p.y += p.vy * dt;
      p.rot += p.vr * dt;
      const cx = W / 2 + p.x;
      if (p.y - p.h > H || cx + p.w < 0 || cx - p.w > W) continue;
      g.save();
      g.translate(cx, p.y);
      g.rotate((p.rot * Math.PI) / 180);
      g.fillStyle = p.color;
      g.fillRect(-p.w / 2, -p.h / 2, p.w, p.h);
      g.restore();
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
}
