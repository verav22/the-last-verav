// SOOT — character rig + charcoal renderer.
// Runs in a browser Canvas2D (headless Chromium via render.mjs).
// One fixed SHAPE seed = one creature. Every frame redraws the same fur, the same
// hatching and the same eyes from that seed; only the pose and a small "boil"
// jitter (the wobble of hand-drawn lines between frames) change.

const TAU = Math.PI * 2;
const SEED = 1907;

function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const lerp = (a, b, k) => a + (b - a) * k;
const clamp01 = (x) => Math.max(0, Math.min(1, x));
const smooth = (x) => { x = clamp01(x); return x * x * (3 - 2 * x); };
const win = (t, a, b, rise, fall) => smooth((t - a) / rise) * (1 - smooth((t - b) / fall));

// Irregular silhouette: a fixed sum of low harmonics. Same lumps in every frame.
const HARM = (() => {
  const r = rng(SEED);
  const hs = [];
  for (let k = 2; k <= 7; k++) hs.push([k, (0.055 / (1 + (k - 2) * 0.55)) * (0.6 + r() * 0.8), r() * TAU]);
  return hs;
})();
function outline(th) {
  let s = 1;
  for (const [k, a, p] of HARM) s += a * Math.sin(k * th + p);
  return s;
}

function pose(over = {}) {
  return Object.assign({
    x: 0, y: 0, squash: 1, tilt: 0,
    lidL: 0.42, lidR: 0.46, slantL: 0, slantR: 0,
    gLx: 0, gLy: 0.1, gRx: 0, gRy: 0.1,
    pupilL: 1, pupilR: 1, eyeL: 1, eyeR: 1,
    cig: 0, cigLift: 0, ember: 0, smoke: 0, smokeT: 0, exhale: 0,
    zzz: 0, zT: 0, sway: 0,
    mouth: 0, mouthOpen: 0, hide: 0, window: 0, notes: 0, nT: 0, ring: 0,
    mug: 0, mugLift: 0, steam: 0, sT: 0,
    can: 0, canY: 0, canAng: 0, spray: 0, spT: 0,
    sponge: 0, spA: 0, foam: 0,
  }, over);
}

// ---------- grain (charcoal tooth) ----------
let GRAIN = null;
function grain(size) {
  if (GRAIN && GRAIN.width === size * 2) return GRAIN;
  const c = document.createElement('canvas');
  c.width = c.height = size * 2;
  const g = c.getContext('2d');
  const img = g.createImageData(c.width, c.height);
  const r = rng(SEED + 11);
  for (let i = 0; i < img.data.length; i += 4) {
    const u = r();
    if (u < 0.08) { img.data[i] = img.data[i + 1] = img.data[i + 2] = 0; img.data[i + 3] = 45 + r() * 70; }
    else if (u < 0.15) { img.data[i] = 225; img.data[i + 1] = 220; img.data[i + 2] = 210; img.data[i + 3] = 18 + r() * 30; }
  }
  g.putImageData(img, 0, 0);
  GRAIN = c;
  return c;
}

// ---------- drawing helpers ----------
function stroke(ctx, color, w, x0, y0, cx, cy, x1, y1) {
  ctx.beginPath();
  ctx.moveTo(x0, y0);
  ctx.quadraticCurveTo(cx, cy, x1, y1);
  ctx.strokeStyle = color;
  ctx.lineWidth = w;
  ctx.stroke();
}

function wobblyLoop(ctx, cx, cy, rx, ry, n, S, J, amtS, amtJ) {
  ctx.beginPath();
  for (let i = 0; i < n; i++) {
    const a = (TAU * i) / n;
    const w = 1 + (S() - 0.5) * amtS + (J() - 0.5) * amtJ;
    const x = cx + Math.cos(a) * rx * w, y = cy + Math.sin(a) * ry * w;
    i ? ctx.lineTo(x, y) : ctx.moveTo(x, y);
  }
  ctx.closePath();
}

// ---------- body ----------
function drawBody(ctx, r, P, S, J) {
  // soft charcoal dust around the mass
  ctx.beginPath();
  for (let i = 0; i < 90; i++) {
    const a = (TAU * i) / 90, rr = r * 0.98 * outline(a) + (J() - 0.5) * r * 0.03;
    i ? ctx.lineTo(Math.cos(a) * rr, Math.sin(a) * rr) : ctx.moveTo(Math.cos(a) * rr, Math.sin(a) * rr);
  }
  ctx.closePath();
  ctx.fillStyle = 'rgba(18,18,17,0.30)';
  ctx.fill();

  // dense core
  ctx.beginPath();
  for (let i = 0; i < 90; i++) {
    const a = (TAU * i) / 90, rr = r * 0.88 * outline(a) + (J() - 0.5) * r * 0.012;
    i ? ctx.lineTo(Math.cos(a) * rr, Math.sin(a) * rr) : ctx.moveTo(Math.cos(a) * rr, Math.sin(a) * rr);
  }
  ctx.closePath();
  ctx.fillStyle = '#0f0f0e';
  ctx.fill();

  ctx.lineCap = 'round';
  // interior hatching: mostly one diagonal direction, like a hand with a charcoal stick
  for (let i = 0; i < 1400; i++) {
    const a = S() * TAU, d = Math.sqrt(S()) * 0.86 * r * outline(a);
    let x = Math.cos(a) * d, y = Math.sin(a) * d;
    const hatch = S() < 0.72;
    const ang = hatch ? -0.85 + (S() - 0.5) * 0.5 : S() * TAU;
    const len = r * (0.04 + S() * 0.11);
    const bend = (S() - 0.5) * len * 0.35;
    const lit = x * 0.7 + y * 0.7 < -0.28 * r;
    const u = S();
    x += (J() - 0.5) * r * 0.012; y += (J() - 0.5) * r * 0.012;
    const dx = Math.cos(ang) * len, dy = Math.sin(ang) * len;
    let col, w;
    if (lit && u < 0.55) { col = 'rgba(92,89,84,0.42)'; w = r * 0.007; }
    else if (u < 0.6) { col = 'rgba(32,31,30,0.70)'; w = r * 0.013; }
    else { col = 'rgba(4,4,4,0.88)'; w = r * 0.009; }
    stroke(ctx, col, w, x - dx / 2, y - dy / 2, x - dy / len * bend, y + dx / len * bend, x + dx / 2, y + dy / 2);
  }

  // fur: radial hairs breaking the silhouette
  for (let i = 0; i < 950; i++) {
    const th = S() * TAU;
    const edge = r * 0.9 * outline(th);
    const start = edge * (0.76 + S() * 0.2);
    const long = S() < 0.07;
    const len = r * (long ? 0.26 + S() * 0.24 : 0.07 + S() * 0.18);
    const sway = 0.12 * Math.sin(P.sway + th * 3) * (len / r) * 2.5;
    const dir = th + (S() - 0.5) * 0.75 + sway + (J() - 0.5) * 0.14;
    const bend = (S() - 0.5) * 0.9;
    const u = S();
    const x0 = Math.cos(th) * start, y0 = Math.sin(th) * start;
    const x1 = x0 + Math.cos(dir) * len * 0.55, y1 = y0 + Math.sin(dir) * len * 0.55;
    const x2 = x1 + Math.cos(dir + bend) * len * 0.45, y2 = y1 + Math.sin(dir + bend) * len * 0.45;
    let col, w;
    if (u < 0.35) { col = 'rgba(5,5,5,0.95)'; w = r * 0.017; }
    else if (u < 0.65) { col = 'rgba(10,10,10,0.85)'; w = r * 0.011; }
    else if (u < 0.88) { col = 'rgba(14,14,14,0.80)'; w = r * 0.006; }
    else { col = 'rgba(96,93,88,0.55)'; w = r * 0.005; }
    stroke(ctx, col, w, x0, y0, x1, y1, x2, y2);
  }

  // pencil underdrawing: two broken scribbled contour passes
  for (let pass = 0; pass < 2; pass++) {
    const n = 52;
    for (let i = 0; i < n; i++) {
      const skip = S() < 0.2;
      const a0 = (TAU * i) / n + pass * 0.07, a1 = a0 + (TAU / n) * 1.2;
      const k0 = 0.92 + (J() - 0.5) * 0.04, k1 = 0.92 + (J() - 0.5) * 0.04;
      if (skip) continue;
      ctx.beginPath();
      ctx.moveTo(Math.cos(a0) * r * k0 * outline(a0), Math.sin(a0) * r * k0 * outline(a0));
      ctx.lineTo(Math.cos(a1) * r * k1 * outline(a1), Math.sin(a1) * r * k1 * outline(a1));
      ctx.strokeStyle = 'rgba(70,68,64,0.35)';
      ctx.lineWidth = r * 0.006;
      ctx.stroke();
    }
  }
}

// ---------- eyes ----------
function drawEye(ctx, r, ex, ey, rx, ry, E, S, J) {
  // E: { lid, slant, gx, gy, pupil, outerLeft }
  // socket shadow
  ctx.beginPath();
  ctx.ellipse(ex, ey + ry * 0.04, rx * 1.16, ry * 1.14, 0, 0, TAU);
  ctx.fillStyle = 'rgba(0,0,0,0.85)';
  ctx.fill();

  wobblyLoop(ctx, ex, ey, rx, ry, 32, S, J, 0.035, 0.025);
  const scl = new Path2D();
  // rebuild same shape as a Path2D for clipping (same random sequence is not needed: use current path)
  ctx.save();
  ctx.fillStyle = '#d6d2c7';
  ctx.fill();
  ctx.clip();

  // dirty shading: lower crescent and the shadow the lid casts
  let g = ctx.createRadialGradient(ex - rx * 0.25, ey - ry * 0.35, ry * 0.2, ex, ey, ry * 1.15);
  g.addColorStop(0, 'rgba(0,0,0,0)');
  g.addColorStop(0.7, 'rgba(60,57,52,0.25)');
  g.addColorStop(1, 'rgba(25,24,22,0.75)');
  ctx.fillStyle = g;
  ctx.fillRect(ex - rx * 1.5, ey - ry * 1.5, rx * 3, ry * 3);

  ctx.lineCap = 'round';
  for (let i = 0; i < 14; i++) {
    const hx = ex + (S() - 0.5) * rx * 1.9, hy = ey + (S() - 0.1) * ry * 1.1, l = rx * (0.1 + S() * 0.18);
    stroke(ctx, 'rgba(90,86,79,0.30)', r * 0.006, hx, hy, hx + l * 0.3, hy - l * 0.4, hx + l * 0.7, hy - l * 0.7);
  }
  // veins: tired eyes
  for (let v = 0; v < 4; v++) {
    const a = S() * TAU;
    let vx = ex + Math.cos(a) * rx, vy = ey + Math.sin(a) * ry;
    for (let s = 0; s < 4; s++) {
      const nx = vx + (ex - vx) * 0.16 + (S() - 0.5) * rx * 0.14, ny = vy + (ey - vy) * 0.16 + (S() - 0.5) * ry * 0.14;
      stroke(ctx, 'rgba(110,98,92,0.45)', r * 0.0045, vx, vy, (vx + nx) / 2, (vy + ny) / 2, nx, ny);
      vx = nx; vy = ny;
    }
  }

  // pupil (small, unfocused) with a scribbled grey iris ring
  const px = ex + E.gx * rx * 0.46, py = ey + E.gy * ry * 0.42 + ry * 0.05;
  ctx.beginPath(); ctx.arc(px, py, r * 0.112 * E.pupil, 0, TAU); ctx.fillStyle = '#2b2a28'; ctx.fill();
  for (let i = 0; i < 10; i++) {
    const a = S() * TAU, rr = r * 0.112 * E.pupil;
    stroke(ctx, 'rgba(10,10,10,0.6)', r * 0.006, px + Math.cos(a) * rr * 0.4, py + Math.sin(a) * rr * 0.4,
      px + Math.cos(a + 0.2) * rr * 0.7, py + Math.sin(a + 0.2) * rr * 0.7, px + Math.cos(a) * rr * (1 + (J() - 0.5) * 0.15), py + Math.sin(a) * rr);
  }
  ctx.beginPath(); ctx.arc(px + (J() - 0.5) * 0.6, py, r * 0.068 * E.pupil, 0, TAU); ctx.fillStyle = '#050505'; ctx.fill();
  ctx.beginPath(); ctx.arc(px - r * 0.03, py - r * 0.032, r * 0.017, 0, TAU); ctx.fillStyle = 'rgba(170,165,156,0.8)'; ctx.fill();
  if (E.window > 0) { // a pale window reflected in the eye
    const s = r * 0.05;
    ctx.fillStyle = `rgba(200,196,186,${0.55 * E.window})`;
    ctx.fillRect(px + r * 0.01, py - r * 0.06, s * 0.45, s * 0.6);
    ctx.fillRect(px + r * 0.01 + s * 0.55, py - r * 0.06, s * 0.45, s * 0.6);
  }

  // heavy upper lid
  if (E.lid > 0.01) {
    const top = ey - ry * 1.3;
    const ly = ey - ry + E.lid * ry * 2.1;
    const droop = ry * 0.16 * (0.4 + E.lid);
    let lY = E.outerLeft ? ly + droop : ly - ry * 0.04;
    let rY = E.outerLeft ? ly - ry * 0.04 : ly + droop;
    // slant > 0 : inner corner lower (annoyed / skeptical)
    const innerDelta = E.slant * ry * 0.45;
    if (E.outerLeft) { rY += innerDelta; lY -= innerDelta * 0.4; } else { lY += innerDelta; rY -= innerDelta * 0.4; }
    const midY = (lY + rY) / 2 + ry * 0.22;
    ctx.beginPath();
    ctx.moveTo(ex - rx * 1.3, top);
    ctx.lineTo(ex - rx * 1.3, lY);
    ctx.quadraticCurveTo(ex, midY, ex + rx * 1.3, rY);
    ctx.lineTo(ex + rx * 1.3, top);
    ctx.closePath();
    ctx.fillStyle = '#121211';
    ctx.fill();
    for (let k = 0; k < 3; k++) {
      const o = (J() - 0.5) * ry * 0.04;
      stroke(ctx, k ? 'rgba(0,0,0,0.6)' : '#000', r * (k ? 0.012 : 0.03), ex - rx * 1.3, lY + o, ex, midY + o, ex + rx * 1.3, rY + o);
    }
    // a tired crease above the lid line
    if (E.lid < 0.9) stroke(ctx, 'rgba(84,81,76,0.55)', r * 0.008, ex - rx * 0.8, lY - ry * 0.2, ex, midY - ry * 0.28, ex + rx * 0.8, rY - ry * 0.2);
  }
  ctx.restore();

  // sketchy outline, two passes
  ctx.lineCap = 'round';
  for (let pass = 0; pass < 2; pass++) {
    for (let i = 0; i < 24; i++) {
      const a0 = (TAU * i) / 24 + pass * 0.13, a1 = a0 + (TAU / 24) * 1.15;
      const k0 = 1 + (J() - 0.5) * 0.04, k1 = 1 + (J() - 0.5) * 0.04;
      ctx.beginPath();
      ctx.moveTo(ex + Math.cos(a0) * rx * k0, ey + Math.sin(a0) * ry * k0);
      ctx.lineTo(ex + Math.cos(a1) * rx * k1, ey + Math.sin(a1) * ry * k1);
      ctx.strokeStyle = pass ? 'rgba(8,8,8,0.6)' : '#080808';
      ctx.lineWidth = r * (pass ? 0.008 : 0.014);
      ctx.stroke();
    }
  }
  // bags under the eyes
  ctx.beginPath(); ctx.ellipse(ex, ey + ry * 0.95, rx * 0.86, ry * 0.42, 0, 0.15 * Math.PI, 0.85 * Math.PI);
  ctx.strokeStyle = 'rgba(88,85,80,0.75)'; ctx.lineWidth = r * 0.012; ctx.stroke();
  ctx.beginPath(); ctx.ellipse(ex + rx * 0.03, ey + ry * 1.15, rx * 0.72, ry * 0.42, 0, 0.2 * Math.PI, 0.8 * Math.PI);
  ctx.strokeStyle = 'rgba(70,68,64,0.5)'; ctx.lineWidth = r * 0.009; ctx.stroke();

  // closed: a sagging line instead of an eye
  if (E.lid > 0.93) {
    stroke(ctx, 'rgba(120,116,108,0.85)', r * 0.014, ex - rx * 0.85, ey + ry * 0.2, ex, ey + ry * 0.62 + (J() - 0.5) * 2, ex + rx * 0.85, ey + ry * 0.2);
  }
}

// ---------- mouth: tiny, barely there ----------
// mouth: -1 sad droop .. 0 flat .. +1 faint smirk; mouthOpen: 0..1 small 'o'
function drawMouth(ctx, r, P, J) {
  const mx = 0.02 * r, my = 0.36 * r, w = 0.075 * r;
  ctx.lineCap = 'round';
  if (P.mouthOpen > 0.05) {
    ctx.beginPath();
    ctx.ellipse(mx, my, w * 0.45 * (0.6 + P.mouthOpen * 0.4), w * 0.55 * P.mouthOpen + 1, 0, 0, TAU);
    ctx.fillStyle = '#000'; ctx.fill();
    ctx.strokeStyle = 'rgba(120,116,108,0.7)'; ctx.lineWidth = r * 0.007; ctx.stroke();
    return;
  }
  for (let pass = 0; pass < 2; pass++) {
    const j = () => (J() - 0.5) * r * 0.008;
    stroke(ctx, pass ? 'rgba(80,77,72,0.5)' : 'rgba(128,124,116,0.75)', r * (pass ? 0.006 : 0.009),
      mx - w + j(), my + P.mouth * -w * 0.25 + j(), mx + w * 0.1, my + P.mouth * w * 0.25 + j() + w * 0.08 * Math.sin(1 + pass),
      mx + w * 0.9 + j(), my - P.mouth * w * 0.3 + j() - w * 0.1);
  }
}

// ---------- morning coffee ----------
// A chunky, slightly wonky ceramic mug held by his fur, lower left. A sip lifts and tips it to his mouth.
function mugGeom(r, P) {
  const k = P.mugLift;
  return { cx: lerp(-0.58 * r, -0.2 * r, k), cy: lerp(0.74 * r, 0.5 * r, k), ang: (lerp(-4, 32, k) * Math.PI) / 180,
    w: 0.52 * r, h: 0.54 * r };
}

function drawMug(ctx, r, P, S, J) {
  const G = mugGeom(r, P);
  const w = G.w, h = G.h;
  ctx.save();
  ctx.translate(G.cx, G.cy);
  ctx.rotate(G.ang);
  ctx.globalAlpha = P.mug;
  const R = rng(SEED + 333);
  // handle (outer side)
  ctx.lineCap = 'round';
  ctx.beginPath();
  ctx.ellipse(-w / 2 - w * 0.12, h * 0.02, w * 0.17, h * 0.24, 0, Math.PI * 0.5, Math.PI * 1.5);
  ctx.strokeStyle = '#b9b2a6'; ctx.lineWidth = w * 0.1; ctx.stroke();
  ctx.strokeStyle = 'rgba(20,19,18,0.8)'; ctx.lineWidth = w * 0.025; ctx.stroke();
  // body: a little wider at the bottom, wobbly sides
  const body = new Path2D();
  const n = 8;
  body.moveTo(-w / 2, -h / 2);
  for (let i = 1; i <= n; i++) { const t = i / n; body.lineTo(-w / 2 - w * 0.04 * t + (R() - 0.5) * w * 0.02, -h / 2 + h * t); }
  body.quadraticCurveTo(0, h / 2 + h * 0.06, w / 2 + w * 0.04, h / 2);
  for (let i = n - 1; i >= 0; i--) { const t = i / n; body.lineTo(w / 2 + w * 0.04 * t + (R() - 0.5) * w * 0.02, -h / 2 + h * t); }
  body.closePath();
  const g = ctx.createLinearGradient(-w / 2, 0, w / 2, 0);
  g.addColorStop(0, '#8f897f'); g.addColorStop(0.35, '#d4cdc0'); g.addColorStop(0.7, '#c4bdb0'); g.addColorStop(1, '#7c776e');
  ctx.fillStyle = g; ctx.fill(body);
  // charcoal hatching for shading, clipped to the mug
  ctx.save(); ctx.clip(body);
  for (let i = 0; i < 40; i++) {
    const x = -w / 2 + R() * w * 0.45, y = -h / 2 + R() * h;
    stroke(ctx, `rgba(30,28,26,${0.12 + R() * 0.18})`, w * 0.012, x, y, x + w * 0.05, y + h * 0.06, x + w * 0.1, y + h * 0.12);
  }
  for (let i = 0; i < 14; i++) {
    const x = w * 0.2 + R() * w * 0.3, y = -h / 2 + R() * h;
    stroke(ctx, `rgba(30,28,26,${0.1 + R() * 0.14})`, w * 0.01, x, y, x + w * 0.04, y + h * 0.05, x + w * 0.08, y + h * 0.1);
  }
  // a little chip and a doodled stripe
  ctx.strokeStyle = 'rgba(40,38,35,0.45)'; ctx.lineWidth = w * 0.02;
  ctx.beginPath(); ctx.moveTo(-w / 2, h * 0.08);
  for (let i = 0; i <= 10; i++) ctx.lineTo(-w / 2 + (w * i) / 10, h * 0.08 + Math.sin(i * 1.7) * h * 0.02 + (J() - 0.5));
  ctx.stroke();
  ctx.restore();
  // outline
  ctx.strokeStyle = 'rgba(18,17,16,0.85)'; ctx.lineWidth = w * 0.03; ctx.stroke(body);
  // rim and coffee
  ctx.beginPath(); ctx.ellipse(0, -h / 2, w / 2, h * 0.09, 0, 0, TAU);
  ctx.fillStyle = '#2a1d14'; ctx.fill();
  ctx.beginPath(); ctx.ellipse(0, -h / 2 + h * 0.01, w * 0.42, h * 0.06, 0, 0, TAU);
  const cg = ctx.createRadialGradient(-w * 0.1, -h / 2, 0, 0, -h / 2, w * 0.42);
  cg.addColorStop(0, '#5a3a22'); cg.addColorStop(1, '#2a1a10');
  ctx.fillStyle = cg; ctx.fill();
  ctx.strokeStyle = '#ddd6c9'; ctx.lineWidth = w * 0.035;
  ctx.beginPath(); ctx.ellipse(0, -h / 2, w / 2, h * 0.09, 0, 0, TAU); ctx.stroke();
  ctx.strokeStyle = 'rgba(18,17,16,0.7)'; ctx.lineWidth = w * 0.012; ctx.stroke();
  ctx.restore();
}

function drawSteam(ctx, r, x, y, P, J) {
  const a0 = P.steam * (1 - 0.8 * P.mugLift);
  if (a0 <= 0.02) return;
  ctx.lineCap = 'round';
  for (let k = 0; k < 3; k++) {
    for (let seg = 0; seg < 3; seg++) {
      const ph = (P.sT + seg / 3 + k * 0.13) % 1;
      const bx = x + (k - 1) * r * 0.1 - ph * r * 0.35; // drifts out to the side, away from his eyes
      const yy = y - ph * r * 0.45;
      const a = a0 * Math.min(1, ph * 5) * (1 - ph) * 0.8;
      const wv = Math.sin(ph * 9 + k * 2) * r * 0.05;
      ctx.beginPath();
      ctx.moveTo(bx + wv, yy);
      ctx.bezierCurveTo(bx + wv + r * 0.05, yy - r * 0.05, bx - wv - r * 0.05, yy - r * 0.1, bx - wv * 0.5, yy - r * 0.16);
      ctx.strokeStyle = `rgba(214,210,202,${a})`;
      ctx.lineWidth = r * (0.012 + 0.012 * (1 - ph));
      ctx.stroke();
    }
  }
}

// ---------- spray can (graffiti) ----------
// Held out on his left side by the fur, nozzle pointing left at the wall.
function canGeom(r, P) {
  return { cx: -0.72 * r, cy: (0.2 + P.canY) * r, ang: ((-72 + P.canAng) * Math.PI) / 180, w: 0.27 * r, h: 0.54 * r };
}

function drawCan(ctx, r, P, S, J) {
  const G = canGeom(r, P);
  const w = G.w, h = G.h;
  ctx.save();
  ctx.translate(G.cx, G.cy);
  ctx.rotate(G.ang);
  ctx.globalAlpha = Math.min(1, P.can);
  // body
  const g = ctx.createLinearGradient(-w / 2, 0, w / 2, 0);
  g.addColorStop(0, '#26241f'); g.addColorStop(0.4, '#5d5a54'); g.addColorStop(0.65, '#45423d'); g.addColorStop(1, '#1d1b18');
  ctx.fillStyle = g;
  ctx.beginPath(); ctx.roundRect(-w / 2, -h / 2, w, h, w * 0.12); ctx.fill();
  // white label band with a scribbled tag on it
  ctx.fillStyle = '#e4e0d8';
  ctx.fillRect(-w / 2, -h * 0.12, w, h * 0.26);
  ctx.strokeStyle = 'rgba(30,28,26,0.75)'; ctx.lineWidth = w * 0.06; ctx.lineCap = 'round';
  ctx.beginPath(); ctx.moveTo(-w * 0.3, h * 0.05);
  ctx.bezierCurveTo(-w * 0.1, -h * 0.1, w * 0.05, h * 0.12, w * 0.3, -h * 0.04); ctx.stroke();
  // shoulder, cap, nozzle
  ctx.fillStyle = '#8d8981';
  ctx.beginPath(); ctx.ellipse(0, -h / 2, w / 2, w * 0.2, 0, Math.PI, TAU); ctx.fill();
  ctx.fillStyle = '#f0ede6';
  ctx.fillRect(-w * 0.14, -h / 2 - w * 0.36, w * 0.28, w * 0.26);
  ctx.fillStyle = '#121110';
  ctx.beginPath(); ctx.arc(0, -h / 2 - w * 0.26, w * 0.05, 0, TAU); ctx.fill();
  // charcoal outline and a few hatch marks
  ctx.strokeStyle = 'rgba(12,11,10,0.9)'; ctx.lineWidth = w * 0.05;
  ctx.beginPath(); ctx.roundRect(-w / 2, -h / 2, w, h, w * 0.12); ctx.stroke();
  for (let i = 0; i < 8; i++) {
    const y = -h / 2 + S() * h;
    stroke(ctx, `rgba(10,10,9,${0.2 + 0.2 * S()})`, w * 0.04, -w / 2, y, -w * 0.3, y + h * 0.03, -w * 0.15, y + h * 0.07);
  }
  ctx.restore();
}

// The empty can he threw on the floor: lying on its side, a dent, a white splat by the nozzle. 256 x 128.
function renderFloorCan(canvas) {
  canvas.width = 256; canvas.height = 128;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 256, 128);
  // soft shadow
  const sg = ctx.createRadialGradient(0, 0, 0, 0, 0, 1);
  sg.addColorStop(0, 'rgba(0,0,0,0.45)'); sg.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.save(); ctx.translate(124, 98); ctx.scale(92, 14); ctx.fillStyle = sg; ctx.beginPath(); ctx.arc(0, 0, 1, 0, TAU); ctx.fill(); ctx.restore();
  // a little white paint splat where the last drops came out
  const R = rng(SEED + 4242);
  ctx.fillStyle = 'rgba(236,233,226,0.85)';
  ctx.beginPath(); ctx.ellipse(222, 96, 16, 5, 0, 0, TAU); ctx.fill();
  for (let i = 0; i < 9; i++) { ctx.beginPath(); ctx.arc(205 + R() * 46, 90 + R() * 14, 1 + R() * 2.5, 0, TAU); ctx.fill(); }
  const r = 260, P = pose({ can: 1, canY: 0, canAng: 162 });
  const G = canGeom(r, P);
  ctx.save();
  ctx.translate(120 - G.cx, 70 - G.cy);
  drawCan(ctx, r, P, rng(SEED + 31), rng(SEED + 32));
  ctx.restore();
  // a dent
  ctx.strokeStyle = 'rgba(10,10,9,0.7)'; ctx.lineWidth = 3; ctx.lineCap = 'round';
  ctx.beginPath(); ctx.moveTo(88, 48); ctx.quadraticCurveTo(96, 58, 90, 70); ctx.stroke();
  ctx.strokeStyle = 'rgba(200,196,188,0.35)'; ctx.lineWidth = 2;
  ctx.beginPath(); ctx.moveTo(92, 49); ctx.quadraticCurveTo(99, 58, 94, 69); ctx.stroke();
}

function drawSprayMist(ctx, r, x, y, P, J) {
  if (P.spray <= 0.02) return;
  const R = rng(SEED + 900 + Math.floor(P.spT * 997));
  // a cone of white mist puffing out to the left
  for (let i = 0; i < 70; i++) {
    const d = R() * r * 0.42, spread = (R() - 0.5) * d * 0.6;
    const a = P.spray * (1 - d / (r * 0.45)) * (0.4 + R() * 0.6);
    ctx.fillStyle = `rgba(240,238,232,${a})`;
    ctx.beginPath(); ctx.arc(x - d, y + spread, r * (0.006 + R() * 0.014), 0, TAU); ctx.fill();
  }
  const g = ctx.createRadialGradient(x - r * 0.2, y, 0, x - r * 0.2, y, r * 0.22);
  g.addColorStop(0, `rgba(235,233,228,${0.3 * P.spray})`); g.addColorStop(1, 'rgba(235,233,228,0)');
  ctx.fillStyle = g; ctx.beginPath(); ctx.arc(x - r * 0.2, y, r * 0.22, 0, TAU); ctx.fill();
}

// ---------- sponge (cleaning the graffiti off) ----------
// A soapy kitchen sponge held out on his left, scrubbing in circles against the wall.
function spongeGeom(r, P) {
  return { cx: (-0.86 + 0.11 * Math.cos(P.spA)) * r, cy: (0.12 + 0.1 * Math.sin(P.spA)) * r, ang: (8 * Math.sin(P.spA) * Math.PI) / 180,
    w: 0.52 * r, h: 0.34 * r };
}

function drawSponge(ctx, r, P, S, J) {
  const G = spongeGeom(r, P);
  const w = G.w, h = G.h;
  ctx.save();
  ctx.translate(G.cx, G.cy);
  ctx.rotate(G.ang);
  ctx.globalAlpha = Math.min(1, P.sponge);
  // green scouring layer on the wall side, yellow sponge, holes, charcoal outline
  ctx.fillStyle = '#4f5a3c';
  ctx.beginPath(); ctx.roundRect(-w / 2, -h / 2, w * 0.22, h, h * 0.15); ctx.fill();
  const g = ctx.createLinearGradient(0, -h / 2, 0, h / 2);
  g.addColorStop(0, '#d8c27a'); g.addColorStop(1, '#a88f45');
  ctx.fillStyle = g;
  ctx.beginPath(); ctx.roundRect(-w / 2 + w * 0.2, -h / 2, w * 0.8, h, h * 0.2); ctx.fill();
  const R = rng(SEED + 515);
  ctx.fillStyle = 'rgba(90,72,30,0.55)';
  for (let i = 0; i < 22; i++) { ctx.beginPath(); ctx.ellipse(-w * 0.25 + R() * w * 0.7, -h * 0.4 + R() * h * 0.8, 1 + R() * w * 0.025, 1 + R() * h * 0.05, R() * 3, 0, TAU); ctx.fill(); }
  ctx.strokeStyle = 'rgba(14,13,12,0.85)'; ctx.lineWidth = w * 0.03;
  ctx.beginPath(); ctx.roundRect(-w / 2, -h / 2, w, h, h * 0.18); ctx.stroke();
  for (let i = 0; i < 6; i++) {
    const y = -h / 2 + S() * h;
    stroke(ctx, `rgba(20,18,14,${0.2 + 0.2 * S()})`, w * 0.02, -w * 0.2 + S() * w * 0.5, y, w * 0.1, y + h * 0.1, w * 0.3, y + h * 0.15);
  }
  ctx.restore();
}

function drawFoam(ctx, r, x, y, P, J) {
  if (P.foam <= 0.02) return;
  const R = rng(SEED + 1300 + Math.floor(P.spA * 50));
  for (let i = 0; i < 26; i++) {
    const a = R() * TAU, d = r * (0.12 + R() * 0.28);
    const bx = x + Math.cos(a) * d * 1.2 - r * 0.12, by = y + Math.sin(a) * d * 0.8;
    const br = r * (0.015 + R() * 0.045);
    ctx.fillStyle = `rgba(236,236,232,${0.25 * P.foam})`;
    ctx.beginPath(); ctx.arc(bx, by, br, 0, TAU); ctx.fill();
    ctx.strokeStyle = `rgba(250,250,246,${0.75 * P.foam})`; ctx.lineWidth = Math.max(1, br * 0.18);
    ctx.stroke();
    ctx.fillStyle = `rgba(255,255,255,${0.8 * P.foam})`;
    ctx.beginPath(); ctx.arc(bx - br * 0.35, by - br * 0.35, br * 0.22, 0, TAU); ctx.fill();
  }
}

// ---------- cigarette ----------
function cigGeom(r, P) {
  // Hangs down-right from where a mouth would be. A drag only lifts it a little: it never points up.
  const ax = 0.18 * r, ay = (0.46 - 0.04 * P.cigLift) * r;
  const ang = ((lerp(30, 14, P.cigLift)) * Math.PI) / 180;
  const len = 0.7 * r, droop = 0.07 * r * (1 - 0.6 * P.cigLift);
  return {
    ax, ay, ang, len, droop,
    tx: ax + Math.cos(ang) * (len + 0.02 * r) - Math.sin(ang) * droop,
    ty: ay + Math.sin(ang) * (len + 0.02 * r) + Math.cos(ang) * droop,
  };
}

function drawCigarette(ctx, r, P, S, J) {
  const G = cigGeom(r, P);
  const h = 0.09 * r;
  ctx.save();
  ctx.translate(G.ax, G.ay);
  ctx.rotate(G.ang);
  const y = (x) => (x / G.len) ** 2 * G.droop;
  // loosely rolled paper: wavy edges, fatter in the middle, twisted at the back
  const n = 9, top = [], bot = [];
  for (let i = 0; i <= n; i++) {
    const x = -0.08 * r + ((G.len + 0.08 * r) * i) / n;
    const fat = 1 + 0.22 * Math.sin((i / n) * Math.PI) + (S() - 0.5) * 0.18;
    top.push([x, y(x) - (h / 2) * fat + (J() - 0.5) * 0.8]);
    bot.push([x, y(x) + (h / 2) * fat + (J() - 0.5) * 0.8]);
  }
  const body = new Path2D();
  body.moveTo(top[0][0], top[0][1]);
  for (const p of top) body.lineTo(p[0], p[1]);
  for (let i = bot.length - 1; i >= 0; i--) body.lineTo(bot[i][0], bot[i][1]);
  body.closePath();
  ctx.fillStyle = '#d8d3c8';
  ctx.fill(body);
  // orange cork filter at his end: speckled, with a thin band where it meets the paper
  const fEnd = 0.17 * r;
  ctx.save();
  ctx.clip(body);
  const fg = ctx.createLinearGradient(0, -h, 0, h);
  fg.addColorStop(0, '#c58a52'); fg.addColorStop(0.5, '#b8773f'); fg.addColorStop(1, '#8a5530');
  ctx.fillStyle = fg;
  ctx.fillRect(-0.12 * r, -h * 2, fEnd + 0.12 * r, h * 4);
  for (let i = 0; i < 40; i++) {
    const x = -0.1 * r + S() * (fEnd + 0.1 * r), yy = y(x) + (S() - 0.5) * h;
    ctx.beginPath(); ctx.arc(x, yy, h * (0.04 + S() * 0.05), 0, TAU);
    ctx.fillStyle = S() < 0.5 ? 'rgba(110,62,30,0.8)' : 'rgba(225,180,130,0.6)'; ctx.fill();
  }
  ctx.fillStyle = 'rgba(200,170,110,0.9)';
  ctx.fillRect(fEnd - h * 0.06, -h * 2, h * 0.12, h * 4);
  // paper shading along the underside
  const pg = ctx.createLinearGradient(0, -h * 0.5, 0, h * 0.6);
  pg.addColorStop(0, 'rgba(255,255,255,0.12)'); pg.addColorStop(1, 'rgba(60,56,50,0.35)');
  ctx.fillStyle = pg; ctx.fillRect(fEnd, -h * 2, G.len, h * 4);
  ctx.restore();
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  ctx.strokeStyle = '#26241f';
  ctx.lineWidth = r * 0.01;
  ctx.stroke(body);
  // creases of a badly rolled paper
  for (let i = 0; i < 6; i++) {
    const x = 0.2 * r + S() * (G.len - 0.3 * r);
    stroke(ctx, 'rgba(110,104,95,0.6)', r * 0.005, x, y(x) - h * 0.4, x + h * 0.3, y(x), x + h * 0.1, y(x) + h * 0.45);
  }
  // ash + ember at the tip
  const tipX = G.len, tipY = y(G.len);
  ctx.beginPath(); ctx.ellipse(tipX - h * 0.25, tipY, h * 0.42, h * 0.62, 0, 0, TAU); ctx.fillStyle = '#6f6b64'; ctx.fill();
  // the ember: a dull warm glow that swells on every drag
  const gr = h * (3.5 + 3 * P.ember);
  const glow = ctx.createRadialGradient(tipX, tipY, 0, tipX, tipY, gr);
  glow.addColorStop(0, `rgba(170,104,72,${0.25 + 0.45 * P.ember})`);
  glow.addColorStop(0.35, `rgba(150,90,62,${0.12 + 0.2 * P.ember})`);
  glow.addColorStop(1, 'rgba(150,90,62,0)');
  ctx.fillStyle = glow; ctx.fillRect(tipX - gr, tipY - gr, gr * 2, gr * 2);
  ctx.beginPath(); ctx.arc(tipX + h * 0.05, tipY, h * 0.5, 0, TAU); ctx.fillStyle = `rgba(126,72,50,${0.55 + 0.45 * P.ember})`; ctx.fill();
  ctx.beginPath(); ctx.arc(tipX + h * 0.08, tipY, h * 0.28, 0, TAU); ctx.fillStyle = `rgba(226,196,160,${clamp01(P.ember * 1.4 - 0.35)})`; ctx.fill();
  // flecks of ash and tiny sparks when he pulls hard
  for (let i = 0; i < 5; i++) {
    const a2 = -Math.PI / 2 + (J() - 0.5) * 1.6, d = h * (0.7 + J() * 1.2 * P.ember);
    ctx.beginPath(); ctx.arc(tipX + Math.cos(a2) * d, tipY + Math.sin(a2) * d, h * 0.07, 0, TAU);
    ctx.fillStyle = `rgba(214,180,140,${0.6 * clamp01(P.ember - 0.5)})`; ctx.fill();
  }
  ctx.restore();

}

// ---------- world-space effects ----------
function toWorld(lx, ly, ox, oy, r, P) {
  const sx = 1 / Math.sqrt(P.squash), sy = P.squash;
  const x1 = lx * sx, y1 = ly * sy + r * (1 - sy) * 0.9;
  const a = (P.tilt * Math.PI) / 180;
  return [ox + x1 * Math.cos(a) - y1 * Math.sin(a), oy + x1 * Math.sin(a) + y1 * Math.cos(a)];
}

function drawSmokeRibbon(ctx, r, x, y, P, J) {
  // a thin rising thread that curls and spreads into haze
  ctx.lineCap = 'round';
  const rise = r * 2.0;
  const F = [5.3, 7.9, 4.1], A = [0.13, 0.07, 0.1], D = [0.1, 0.26, -0.04], PH = [0, 2.4, 4.4];
  for (let s = 0; s < 3; s++) {
    const seg = 40;
    let px = x, py = y;
    for (let i = 1; i <= seg; i++) {
      const t = i / seg;
      // each strand drifts on its own: different curl speed, size and lean, so they never braid
      const curl = (Math.sin(t * F[s] + PH[s] - P.smokeT * TAU) + 0.5 * Math.sin(t * F[s] * 2.3 + PH[s] * 1.7 + P.smokeT * TAU))
        * r * A[s] * Math.min(1, t * 2.5) * (1 + 1.4 * t);
      const nx = x + curl + t * r * D[s] + (J() - 0.5) * 1.5;
      const ny = y - t * rise * (1 - 0.12 * s);
      const a = P.smoke * (s ? 0.6 : 0.85) * (1 - t) ** 1.1 * Math.min(1, t * 12);
      ctx.beginPath(); ctx.moveTo(px, py); ctx.lineTo(nx, ny);
      ctx.strokeStyle = `rgba(196,192,184,${a})`;
      ctx.lineWidth = r * (0.01 + 0.03 * t);
      ctx.stroke();
      px = nx; py = ny;
    }
  }
  // soft haze where the thread breaks up
  for (let k = 0; k < 4; k++) {
    const t = ((P.smokeT + k / 4) % 1) * 0.8 + 0.2;
    const hx = x + Math.sin(t * 8 - P.smokeT * TAU) * r * 0.15 + t * r * 0.25, hy = y - t * rise;
    const hr = r * (0.12 + 0.3 * t);
    const g = ctx.createRadialGradient(hx, hy, 0, hx, hy, hr);
    g.addColorStop(0, `rgba(180,176,168,${P.smoke * 0.16 * (1 - t)})`);
    g.addColorStop(1, 'rgba(180,176,168,0)');
    ctx.fillStyle = g; ctx.beginPath(); ctx.arc(hx, hy, hr, 0, TAU); ctx.fill();
  }
}

function drawExhale(ctx, r, x, y, P) {
  const prog = P.exhale;
  if (prog <= 0) return;
  // A long, heavy exhale: a stream of billowing puffs pushed out of the mouth,
  // drifting up and to the right, swelling and thinning out as they go.
  const N = 9, LIFE = 0.62;
  ctx.lineCap = 'round';
  for (let k = N - 1; k >= 0; k--) {
    const born = k * 0.045;
    const a = (prog - born) / LIFE;
    if (a <= 0 || a >= 1) continue;
    const R = rng(SEED + 5 + k * 13);
    const wob = Math.sin(a * 5 + k * 1.7) * r * 0.06;
    const cx = x + r * (0.34 + 0.62 * Math.pow(a, 0.6)) + wob;
    const cy = y + r * 0.04 - r * 1.3 * Math.pow(a, 1.5) + wob * 0.5;
    const rad = r * (0.07 + 0.42 * Math.pow(a, 0.7)) * (0.85 + R() * 0.3);
    const alpha = Math.min(1, a * 9) * Math.pow(1 - a, 1.3) * (0.75 + R() * 0.25);
    const g = ctx.createRadialGradient(cx, cy, 0, cx, cy, rad);
    g.addColorStop(0, `rgba(182,178,170,${alpha * 0.5})`);
    g.addColorStop(0.55, `rgba(176,172,164,${alpha * 0.24})`);
    g.addColorStop(1, 'rgba(176,172,164,0)');
    ctx.fillStyle = g; ctx.beginPath(); ctx.arc(cx, cy, rad, 0, TAU); ctx.fill();
    // charcoal curls inside each puff
    for (let i = 0; i < 16; i++) {
      const an = R() * TAU, d = Math.sqrt(R()) * rad * 0.8;
      const cr = rad * (0.18 + R() * 0.35);
      const st = R() * TAU + a * 3;
      ctx.beginPath();
      ctx.arc(cx + Math.cos(an) * d, cy + Math.sin(an) * d, cr, st, st + Math.PI * (0.8 + R()));
      ctx.strokeStyle = `rgba(206,202,194,${alpha * (0.35 + R() * 0.5)})`;
      ctx.lineWidth = r * (0.009 + R() * 0.013);
      ctx.stroke();
    }
  }
  // the jet leaving the mouth while he's still pushing it out
  if (prog < 0.5) {
    const k = Math.min(1, prog * 10) * (1 - prog / 0.5);
    for (let s = 0; s < 6; s++) {
      stroke(ctx, `rgba(204,200,192,${0.65 * k})`, r * 0.018, x, y - s * r * 0.012,
        x + r * 0.2, y - r * 0.04 - s * r * 0.02, x + r * 0.42, y - r * 0.16 - s * r * 0.03);
    }
  }
}

function drawRing(ctx, r, x, y, P, J) {
  const prog = P.ring;
  if (prog <= 0) return;
  const cx = x + r * 0.5 + r * 0.35 * prog, cy = y - r * 0.05 - r * 1.2 * prog;
  const rx = r * (0.07 + 0.26 * prog), ry = rx * 0.5;
  const alpha = 0.9 * (1 - prog) ** 1.2 * Math.min(1, prog * 10);
  ctx.lineCap = 'round';
  for (let k = 0; k < 4; k++) {
    ctx.beginPath();
    ctx.ellipse(cx + (J() - 0.5) * r * 0.01, cy + (J() - 0.5) * r * 0.01, rx * (1 + k * 0.05), ry * (1 + k * 0.08), -0.15, 0, TAU);
    ctx.strokeStyle = `rgba(204,200,192,${alpha * (k ? 0.35 : 0.85)})`;
    ctx.lineWidth = r * (k ? 0.012 : 0.03) * (1 - prog * 0.4);
    ctx.stroke();
  }
}

// ---------- the window (background object for the live wallpaper) ----------
// 512 x 640. Glass panes are left transparent; the app draws rain behind them.
// Pane rects (px): [40,40,245,309] [267,40,472,309] [40,331,245,600] [267,331,472,600]
function renderWindowFrame(canvas) {
  const ctx = canvas.getContext('2d');
  canvas.width = 512; canvas.height = 640;
  ctx.clearRect(0, 0, 512, 640);
  const S = rng(SEED + 77), J = rng(SEED + 78);
  const wood = new Path2D();
  wood.rect(0, 0, 512, 620);
  const panes = [[40, 40, 245, 309], [267, 40, 472, 309], [40, 331, 245, 600], [267, 331, 472, 600]];
  ctx.save();
  ctx.beginPath(); ctx.rect(0, 0, 512, 620);
  for (const [x0, y0, x1, y1] of panes) ctx.rect(x0, y0, x1 - x0, y1 - y0); // holes (even-odd)
  ctx.fillStyle = '#1c1b19';
  ctx.fill('evenodd');
  ctx.clip('evenodd');
  // charcoal hatching on the wood
  ctx.lineCap = 'round';
  for (let i = 0; i < 2600; i++) {
    const x = S() * 512, y = S() * 620, l = 6 + S() * 18, a = -0.9 + (S() - 0.5) * 0.4;
    const u = S();
    stroke(ctx, u < 0.5 ? 'rgba(60,58,54,0.5)' : (u < 0.85 ? 'rgba(8,8,8,0.7)' : 'rgba(110,106,98,0.35)'), 1 + S() * 2,
      x, y, x + Math.cos(a) * l * 0.5, y + Math.sin(a) * l * 0.5 + 1, x + Math.cos(a) * l, y + Math.sin(a) * l);
  }
  ctx.restore();
  // sketchy edges: outer frame, panes, sill
  const box = (x0, y0, x1, y1, col, w, passes) => {
    for (let p = 0; p < passes; p++) {
      const j = () => (J() - 0.5) * 4;
      ctx.beginPath();
      ctx.moveTo(x0 + j(), y0 + j()); ctx.lineTo(x1 + j(), y0 + j()); ctx.lineTo(x1 + j(), y1 + j());
      ctx.lineTo(x0 + j(), y1 + j()); ctx.closePath();
      ctx.strokeStyle = col; ctx.lineWidth = w; ctx.stroke();
    }
  };
  box(2, 2, 510, 618, 'rgba(0,0,0,0.9)', 4, 2);
  for (const [x0, y0, x1, y1] of panes) { box(x0, y0, x1, y1, 'rgba(150,146,138,0.55)', 2, 2); box(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 'rgba(0,0,0,0.8)', 3, 1); }
  // the sill
  ctx.fillStyle = '#23221f'; ctx.fillRect(0, 606, 512, 34);
  for (let i = 0; i < 300; i++) { const x = S() * 512, y = 606 + S() * 34; stroke(ctx, 'rgba(8,8,8,0.6)', 1.5, x, y, x + 8, y + 1, x + 16, y); }
  box(0, 606, 512, 638, 'rgba(0,0,0,0.9)', 3, 2);
  stroke(ctx, 'rgba(150,146,138,0.5)', 2, 4, 608, 256, 607, 508, 609);
  const gr = grain(320);
  ctx.save(); ctx.globalCompositeOperation = 'source-atop'; ctx.drawImage(gr, 0, 0); ctx.restore();
}

function drawZ(ctx, r, x, y, s, a, J) {
  ctx.lineCap = 'round'; ctx.lineJoin = 'round';
  for (let pass = 0; pass < 2; pass++) {
    const j = () => (J() - 0.5) * s * 0.18;
    ctx.beginPath();
    ctx.moveTo(x - s + j(), y - s + j());
    ctx.lineTo(x + s + j(), y - s * 0.9 + j());
    ctx.lineTo(x - s * 0.9 + j(), y + s + j());
    ctx.lineTo(x + s + j(), y + s * 0.92 + j());
    ctx.strokeStyle = `rgba(190,185,175,${a * (pass ? 0.4 : 0.9)})`;
    ctx.lineWidth = r * (pass ? 0.008 : 0.016);
    ctx.stroke();
  }
}

// a small scribbled music note: he hums, badly
function drawNote(ctx, r, x, y, s, a, J, kind) {
  ctx.lineCap = 'round';
  const j = () => (J() - 0.5) * s * 0.15;
  ctx.fillStyle = `rgba(190,185,175,${a * 0.9})`;
  ctx.strokeStyle = `rgba(190,185,175,${a * 0.9})`;
  ctx.lineWidth = r * 0.012;
  ctx.beginPath(); ctx.ellipse(x + j(), y + j(), s * 0.55, s * 0.4, -0.4, 0, TAU); ctx.fill();
  ctx.beginPath(); ctx.moveTo(x + s * 0.5, y); ctx.lineTo(x + s * 0.5 + j(), y - s * 2.1);
  if (kind) ctx.quadraticCurveTo(x + s * 1.3, y - s * 1.7, x + s * 1.1 + j(), y - s * 1.1);
  ctx.stroke();
}

// ---------- full frame ----------
function renderFrame(canvas, P, boil) {
  const ctx = canvas.getContext('2d');
  const W = canvas.width;
  ctx.clearRect(0, 0, W, W);
  const r = W * 0.29;
  const ox = W * 0.5 + P.x * r, oy = W * 0.57 + P.y * r;
  const S = rng(SEED);
  const J = rng(SEED * 7919 + boil * 101 + 3);

  // a soft shadow on an invisible floor; it shrinks and fades the higher he floats
  {
    const lift = clamp01(0.5 - P.y * 1.5);
    const sw = r * (0.95 - 0.25 * lift), sh = r * 0.11;
    const g = ctx.createRadialGradient(0, 0, 0, 0, 0, 1);
    g.addColorStop(0, `rgba(0,0,0,${0.55 - 0.25 * lift})`);
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.save();
    ctx.translate(ox, W * 0.93);
    ctx.scale(sw, sh);
    ctx.fillStyle = g;
    ctx.beginPath(); ctx.arc(0, 0, 1, 0, TAU); ctx.fill();
    ctx.restore();
  }

  ctx.save();
  ctx.translate(ox, oy);
  ctx.rotate((P.tilt * Math.PI) / 180);
  ctx.translate(0, r * (1 - P.squash) * 0.9);
  ctx.scale(1 / Math.sqrt(P.squash), P.squash);
  drawBody(ctx, r, P, S, J);
  drawEye(ctx, r, -0.35 * r, -0.125 * r, 0.29 * r * P.eyeL, 0.33 * r * P.eyeL,
    { lid: P.lidL, slant: P.slantL, gx: P.gLx, gy: P.gLy, pupil: P.pupilL, outerLeft: true, window: P.window }, S, J);
  drawEye(ctx, r, 0.335 * r, -0.04 * r, 0.31 * r * P.eyeR, 0.35 * r * P.eyeR,
    { lid: P.lidR, slant: P.slantR, gx: P.gRx, gy: P.gRy, pupil: P.pupilR, outerLeft: false, window: P.window }, S, J);
  drawMouth(ctx, r, P, J);
  if (P.cig > 0.02) drawCigarette(ctx, r, P, S, J);
  if (P.mug > 0.02) drawMug(ctx, r, P, S, J);
  if (P.can > 0.02) drawCan(ctx, r, P, S, J);
  if (P.sponge > 0.02) drawSponge(ctx, r, P, S, J);
  ctx.restore();

  if (P.sponge > 0.02) {
    const G = spongeGeom(r, P);
    const [fx, fy] = toWorld(G.cx - G.w * 0.4, G.cy, ox, oy, r, P);
    drawFoam(ctx, r, fx, fy, P, J);
  }

  if (P.can > 0.02) {
    const G = canGeom(r, P);
    const nl = G.h / 2 + G.w * 0.26; // nozzle, along the can's axis
    const [nx, ny] = toWorld(G.cx + Math.sin(G.ang) * nl, G.cy - Math.cos(G.ang) * nl, ox, oy, r, P);
    drawSprayMist(ctx, r, nx, ny, P, J);
  }

  if (P.mug > 0.02) {
    const G = mugGeom(r, P);
    const [sx, sy] = toWorld(G.cx + Math.sin(G.ang) * G.h * 0.5, G.cy - Math.cos(G.ang) * G.h * 0.55, ox, oy, r, P);
    drawSteam(ctx, r, sx, sy, P, J);
  }

  if (P.cig > 0.02) {
    const G = cigGeom(r, P);
    const [tx, ty] = toWorld(G.tx, G.ty, ox, oy, r, P);
    drawSmokeRibbon(ctx, r, tx, ty, P, J);
    const [mx, my] = toWorld(G.ax + 0.05 * r, G.ay - 0.04 * r, ox, oy, r, P);
    drawExhale(ctx, r, mx, my, P);
    drawRing(ctx, r, mx, my, P, J);
  }
  if (P.zzz > 0) {
    for (let i = 0; i < 3; i++) {
      const ph = (P.zT + i / 3) % 1;
      const [bx, by] = toWorld(0.5 * r, -0.55 * r, ox, oy, r, P);
      const a = P.zzz * (1 - ph) * Math.min(1, ph * 6);
      drawZ(ctx, r, bx + ph * r * 0.45 + Math.sin(ph * 6) * r * 0.06, by - ph * r * 0.6, r * (0.06 + 0.07 * ph), a, J);
    }
  }

  if (P.notes > 0) {
    for (let i = 0; i < 2; i++) {
      const ph = (P.nT + i / 2) % 1;
      const [bx, by] = toWorld(-0.6 * r, -0.6 * r, ox, oy, r, P);
      const a = P.notes * (1 - ph) * Math.min(1, ph * 6);
      drawNote(ctx, r, bx - ph * r * 0.35 + Math.sin(ph * 7 + i) * r * 0.07, by - ph * r * 0.6, r * (0.1 + 0.04 * ph), a, J, i);
    }
  }

  // charcoal tooth on everything that was drawn
  const gr = grain(W);
  ctx.save();
  ctx.globalCompositeOperation = 'source-atop';
  ctx.drawImage(gr, -((boil * 37) % W), -((boil * 53) % W));
  ctx.restore();
}


// ---------- props for the live wallpaper ----------

// A smoked-down cigarette butt lying on the floor, 256 x 128. Orange cork filter, crushed paper, charred end.
function renderButt(canvas, variant) {
  canvas.width = 256; canvas.height = 128;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 256, 128);
  const R = rng(SEED + 300 + variant * 17);
  const bend = (R() - 0.5) * 0.35, paperLen = 60 + R() * 40, h = 26;
  // soft shadow on the floor
  ctx.save(); ctx.translate(120, 76); ctx.scale(1, 0.16); { const g = ctx.createRadialGradient(0, 0, 0, 0, 0, 90); g.addColorStop(0, 'rgba(0,0,0,0.5)'); g.addColorStop(1, 'rgba(0,0,0,0)'); ctx.fillStyle = g; } ctx.beginPath(); ctx.arc(0, 0, 90, 0, TAU); ctx.fill(); ctx.restore();
  ctx.save();
  ctx.translate(40, 64);
  const fLen = 62;
  // filter
  const fg = ctx.createLinearGradient(0, -h / 2, 0, h / 2);
  fg.addColorStop(0, '#d09a62'); fg.addColorStop(0.45, '#b8773f'); fg.addColorStop(1, '#7a4a28');
  ctx.beginPath(); ctx.roundRect(0, -h / 2, fLen, h, 5); ctx.fillStyle = fg; ctx.fill();
  for (let i = 0; i < 70; i++) {
    ctx.beginPath(); ctx.arc(2 + R() * (fLen - 4), (R() - 0.5) * h * 0.9, 0.8 + R() * 1.6, 0, TAU);
    ctx.fillStyle = R() < 0.55 ? 'rgba(105,58,28,0.75)' : 'rgba(232,190,140,0.55)'; ctx.fill();
  }
  ctx.beginPath(); ctx.ellipse(1, 0, 4, h / 2, 0, 0, TAU); ctx.fillStyle = '#e2c49a'; ctx.fill(); // mouth end
  ctx.strokeStyle = 'rgba(60,35,18,0.8)'; ctx.lineWidth = 1.5; ctx.stroke();
  ctx.fillStyle = 'rgba(215,185,120,0.9)'; ctx.fillRect(fLen - 3, -h / 2, 3, h);
  // crushed paper, bent
  ctx.translate(fLen, 0);
  ctx.rotate(bend);
  const top = [], bot = [];
  const n = 8;
  for (let i = 0; i <= n; i++) {
    const x = (paperLen * i) / n;
    const crush = i > n * 0.45 ? 1 - 0.35 * ((i - n * 0.45) / (n * 0.55)) : 1;
    top.push([x, -h / 2 * crush + (R() - 0.5) * 3]);
    bot.push([x, h / 2 * crush + (R() - 0.5) * 3]);
  }
  ctx.beginPath(); ctx.moveTo(0, -h / 2);
  for (const q of top) ctx.lineTo(q[0], q[1]);
  for (let i = bot.length - 1; i >= 0; i--) ctx.lineTo(bot[i][0], bot[i][1]);
  ctx.closePath();
  const pg = ctx.createLinearGradient(0, -h / 2, 0, h / 2);
  pg.addColorStop(0, '#e4e0d6'); pg.addColorStop(1, '#a8a398');
  ctx.fillStyle = pg; ctx.fill();
  ctx.strokeStyle = 'rgba(70,66,60,0.8)'; ctx.lineWidth = 1.4; ctx.stroke();
  for (let i = 0; i < 7; i++) {
    const x = 6 + R() * (paperLen - 12);
    ctx.beginPath(); ctx.moveTo(x, -h / 2 + 3); ctx.lineTo(x + 4 + R() * 5, (R() - 0.5) * 6); ctx.lineTo(x + R() * 4, h / 2 - 3);
    ctx.strokeStyle = 'rgba(120,114,104,0.6)'; ctx.lineWidth = 1; ctx.stroke();
  }
  // charred end: brown scorch fading into black, a crumb of grey ash
  const ex = paperLen;
  const cg = ctx.createLinearGradient(ex - 22, 0, ex + 2, 0);
  cg.addColorStop(0, 'rgba(120,80,40,0)'); cg.addColorStop(0.45, 'rgba(110,70,35,0.8)'); cg.addColorStop(1, 'rgba(20,16,14,1)');
  ctx.fillStyle = cg; ctx.fillRect(ex - 22, -h / 2, 24, h);
  ctx.beginPath(); ctx.moveTo(ex - 2, -h * 0.34);
  for (let i = 0; i <= 6; i++) ctx.lineTo(ex + 2 + R() * 5, -h * 0.34 + (h * 0.68 * i) / 6);
  ctx.lineTo(ex - 2, h * 0.34); ctx.closePath(); ctx.fillStyle = '#141210'; ctx.fill();
  ctx.beginPath(); ctx.ellipse(ex + 6, 1, 6, 8, 0, 0, TAU); ctx.fillStyle = '#8c877e'; ctx.fill();
  for (let i = 0; i < 12; i++) { ctx.beginPath(); ctx.arc(ex + 2 + R() * 9, (R() - 0.5) * 14, 1 + R(), 0, TAU); ctx.fillStyle = R() < 0.5 ? '#b0aaa0' : '#5a5650'; ctx.fill(); }
  ctx.restore();
}

// A stone fireplace, 512 x 512, firebox open between x 130..382, y 200..470.
function renderFireplace(canvas) {
  canvas.width = 512; canvas.height = 512;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 512, 512);
  const S = rng(SEED + 500), J = rng(SEED + 501);
  // stones
  const stone = (x, y, w, h) => {
    const g = 26 + S() * 22;
    ctx.beginPath(); ctx.roundRect(x + (S() - 0.5) * 3, y + (S() - 0.5) * 3, w, h, 6);
    ctx.fillStyle = `rgb(${g},${g - 1},${g - 3})`; ctx.fill();
    ctx.strokeStyle = 'rgba(0,0,0,0.85)'; ctx.lineWidth = 3; ctx.stroke();
    for (let i = 0; i < w * h / 160; i++) {
      const px = x + S() * w, py = y + S() * h, l = 4 + S() * 9;
      stroke(ctx, S() < 0.3 ? 'rgba(120,116,108,0.35)' : 'rgba(5,5,5,0.5)', 1 + S(), px, py, px + l * 0.4, py - l * 0.3, px + l * 0.7, py - l * 0.7);
    }
    stroke(ctx, 'rgba(150,146,138,0.35)', 1.5, x + 4, y + 3, x + w / 2, y + 2, x + w - 4, y + 3);
  };
  for (let row = 0; row < 7; row++) {
    const y = 120 + row * 52, off = row % 2 ? -30 : 0;
    for (let x = 40 + off; x < 472; x += 64) {
      if (x + 60 > 130 && x < 382 && y + 50 > 200) continue; // leave the firebox open
      stone(Math.max(40, x), y, Math.min(60, 472 - Math.max(40, x)), 48);
    }
  }
  // firebox: dark, deeper at the back
  const fb = new Path2D();
  fb.moveTo(130, 470); fb.lineTo(130, 260); fb.quadraticCurveTo(256, 170, 382, 260); fb.lineTo(382, 470); fb.closePath();
  const ig = ctx.createLinearGradient(0, 200, 0, 470);
  ig.addColorStop(0, '#060505'); ig.addColorStop(1, '#14100d');
  ctx.fillStyle = ig; ctx.fill(fb);
  ctx.save(); ctx.clip(fb);
  for (let i = 0; i < 18; i++) { const y = 230 + i * 14; stroke(ctx, 'rgba(60,40,30,0.25)', 1, 140, y, 256, y + 2, 372, y); }
  ctx.restore();
  ctx.strokeStyle = '#000'; ctx.lineWidth = 6; ctx.stroke(fb);
  // arch stones
  for (let i = 0; i <= 8; i++) {
    const a = Math.PI + (Math.PI * i) / 8;
    const cx = 256 + Math.cos(a) * 140, cy = 262 + Math.sin(a) * 72;
    ctx.save(); ctx.translate(cx, cy); ctx.rotate(a + Math.PI / 2);
    stone(-18, -14, 36, 28); ctx.restore();
  }
  // logs
  const log = (x0, y0, x1, y1, w) => {
    ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x1, y1); ctx.strokeStyle = '#2a1f18'; ctx.lineWidth = w; ctx.lineCap = 'round'; ctx.stroke();
    for (let i = 0; i < 10; i++) { const k = S(); stroke(ctx, 'rgba(10,8,6,0.8)', 2, lerp(x0, x1, k), lerp(y0, y1, k) - w * 0.3, lerp(x0, x1, k) + 8, lerp(y0, y1, k), lerp(x0, x1, k) + 16, lerp(y0, y1, k) - w * 0.25); }
    ctx.beginPath(); ctx.ellipse(x1, y1, w * 0.3, w * 0.5, 0, 0, TAU); ctx.fillStyle = '#4a3828'; ctx.fill();
  };
  log(170, 455, 330, 440, 26); log(190, 438, 345, 458, 24);
  // mantel and hearth
  ctx.fillStyle = '#211f1c'; ctx.beginPath(); ctx.roundRect(8, 78, 496, 44, 6); ctx.fill();
  ctx.strokeStyle = '#000'; ctx.lineWidth = 4; ctx.stroke();
  for (let i = 0; i < 400; i++) { const x = 10 + S() * 490, y = 80 + S() * 40; stroke(ctx, 'rgba(5,5,5,0.5)', 1.3, x, y, x + 8, y + 1, x + 16, y); }
  stroke(ctx, 'rgba(160,156,148,0.45)', 2, 14, 82, 256, 80, 498, 82);
  ctx.fillStyle = '#1d1b19'; ctx.beginPath(); ctx.roundRect(20, 470, 472, 38, 4); ctx.fill(); ctx.stroke();
  for (let i = 0; i < 300; i++) { const x = 24 + S() * 460, y = 472 + S() * 34; stroke(ctx, 'rgba(5,5,5,0.5)', 1.3, x, y, x + 8, y + 1, x + 16, y); }
  // a candle stub and a mug on the mantel, for coziness
  ctx.fillStyle = '#cfc9bd'; ctx.fillRect(70, 50, 16, 30); ctx.fillStyle = '#2a2826'; ctx.fillRect(77, 42, 2, 9);
  ctx.beginPath(); ctx.roundRect(400, 46, 34, 34, 4); ctx.fillStyle = '#3b3936'; ctx.fill(); ctx.strokeStyle = '#000'; ctx.lineWidth = 3; ctx.stroke();
  ctx.beginPath(); ctx.arc(436, 63, 9, -Math.PI / 2, Math.PI / 2); ctx.strokeStyle = '#3b3936'; ctx.lineWidth = 5; ctx.stroke();
  const gr = grain(256);
  ctx.save(); ctx.globalCompositeOperation = 'source-atop'; ctx.drawImage(gr, 0, 0); ctx.restore();
}

// Fire, frame i of 8, drawn in the fireplace's coordinates (512 x 512, transparent elsewhere).
function renderFire(canvas, i) {
  canvas.width = 512; canvas.height = 512;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 512, 512);
  const t = i / 8;
  const R = rng(SEED + 600);
  const tongues = 9;
  for (let k = 0; k < tongues; k++) {
    const bx = 175 + (160 * k) / (tongues - 1) + (R() - 0.5) * 14;
    const ph = R(), base = 70 + R() * 80;
    const hgt = base * (0.65 + 0.35 * Math.sin(TAU * (t * (1 + (k % 3)) + ph)));
    const sway = 14 * Math.sin(TAU * (t * 2 + ph * 1.7));
    const w = 22 + R() * 16;
    const by = 448;
    const g = ctx.createLinearGradient(0, by, 0, by - hgt);
    g.addColorStop(0, 'rgba(190,96,40,0.95)');
    g.addColorStop(0.5, 'rgba(205,128,58,0.8)');
    g.addColorStop(1, 'rgba(225,180,110,0.0)');
    ctx.beginPath();
    ctx.moveTo(bx - w, by);
    ctx.bezierCurveTo(bx - w, by - hgt * 0.5, bx + sway - w * 0.3, by - hgt * 0.75, bx + sway, by - hgt);
    ctx.bezierCurveTo(bx + sway + w * 0.3, by - hgt * 0.75, bx + w, by - hgt * 0.5, bx + w, by);
    ctx.closePath();
    ctx.fillStyle = g; ctx.fill();
    // a lighter inner core
    const c = ctx.createLinearGradient(0, by, 0, by - hgt * 0.6);
    c.addColorStop(0, 'rgba(232,190,120,0.85)'); c.addColorStop(1, 'rgba(232,190,120,0)');
    ctx.beginPath();
    ctx.moveTo(bx - w * 0.4, by);
    ctx.quadraticCurveTo(bx + sway * 0.5, by - hgt * 0.7, bx + w * 0.4, by);
    ctx.fillStyle = c; ctx.fill();
  }
  // embers glowing in the logs
  for (let e = 0; e < 26; e++) {
    const x = 175 + R() * 165, y = 440 + R() * 22, a = 0.4 + 0.5 * Math.abs(Math.sin(TAU * (t + R())));
    ctx.beginPath(); ctx.arc(x, y, 1.5 + R() * 3, 0, TAU); ctx.fillStyle = `rgba(220,120,50,${a})`; ctx.fill();
  }
  // sparks drifting up
  for (let sp = 0; sp < 6; sp++) {
    const ph = (t + R()) % 1, x = 200 + R() * 120 + Math.sin(ph * 9) * 10, y = 430 - ph * 200;
    ctx.beginPath(); ctx.arc(x, y, 1.6, 0, TAU); ctx.fillStyle = `rgba(235,170,90,${(1 - ph) * 0.9})`; ctx.fill();
  }
}

// Headphones in his body space: same canvas size and origin as a frame (origin at 0.5W, 0.57W, r = 0.29W).
function renderHeadphones(canvas) {
  const W = canvas.width;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, W, W);
  const r = W * 0.29;
  const J = rng(SEED + 700);
  ctx.save();
  ctx.translate(W * 0.5, W * 0.57);
  ctx.lineCap = 'round';
  // the band over the top of his fur
  const band = (rad, col, w) => { ctx.beginPath(); ctx.arc(0, 0.02 * r, rad, Math.PI * 1.08, Math.PI * 1.92); ctx.strokeStyle = col; ctx.lineWidth = w; ctx.stroke(); };
  band(r * 1.06, '#0a0a0a', r * 0.11);
  band(r * 1.06, '#3a3835', r * 0.075);
  band(r * 1.09, 'rgba(190,186,176,0.75)', r * 0.012);
  band(r * 1.03, 'rgba(0,0,0,0.6)', r * 0.01);
  // ear cups
  for (const side of [-1, 1]) {
    const cx = side * r * 0.95, cy = -0.02 * r;
    ctx.beginPath(); ctx.ellipse(cx, cy - r * 0.2, r * 0.05, r * 0.12, 0, 0, TAU); ctx.fillStyle = '#2c2a28'; ctx.fill(); // slider
    ctx.beginPath(); ctx.ellipse(cx, cy, r * 0.19, r * 0.27, side * 0.1, 0, TAU);
    ctx.fillStyle = '#0d0d0c'; ctx.fill();
    ctx.beginPath(); ctx.ellipse(cx + side * r * 0.03, cy, r * 0.15, r * 0.23, side * 0.1, 0, TAU);
    const g = ctx.createRadialGradient(cx - r * 0.05, cy - r * 0.08, r * 0.02, cx, cy, r * 0.25);
    g.addColorStop(0, '#5a5752'); g.addColorStop(1, '#262422');
    ctx.fillStyle = g; ctx.fill();
    for (let p = 0; p < 2; p++) {
      ctx.beginPath(); ctx.ellipse(cx + side * r * 0.03 + (J() - 0.5) * 2, cy + (J() - 0.5) * 2, r * 0.15, r * 0.23, side * 0.1, 0, TAU);
      ctx.strokeStyle = p ? 'rgba(0,0,0,0.8)' : 'rgba(200,196,186,0.6)'; ctx.lineWidth = r * (p ? 0.02 : 0.01); ctx.stroke();
    }
    ctx.beginPath(); ctx.arc(cx + side * r * 0.03, cy, r * 0.045, 0, TAU); ctx.fillStyle = 'rgba(180,176,168,0.7)'; ctx.fill();
  }
  // the cord, dangling from the left cup
  ctx.beginPath(); ctx.moveTo(-r * 0.95, r * 0.24);
  ctx.bezierCurveTo(-r * 0.9, r * 0.6, -r * 1.15, r * 0.7, -r * 0.95, r * 1.05);
  ctx.strokeStyle = 'rgba(40,39,37,0.95)'; ctx.lineWidth = r * 0.025; ctx.stroke();
  ctx.restore();
  const gr = grain(W);
  ctx.save(); ctx.globalCompositeOperation = 'source-atop'; ctx.drawImage(gr, 0, 0); ctx.restore();
}

// ---------- the clips ----------
// Each clip: { fps, frames, pose(i, t) } where t = i / frames in [0,1). Every clip loops.
const L = (pairs, t) => { // piecewise-linear keyframes [[t, v], ...]
  for (let i = 1; i < pairs.length; i++) if (t <= pairs[i][0]) {
    const [t0, v0] = pairs[i - 1], [t1, v1] = pairs[i];
    return lerp(v0, v1, smooth((t - t0) / (t1 - t0)));
  }
  return pairs[pairs.length - 1][1];
};

const CLIPS = {
  // --- existence -----------------------------------------------------------
  idle: { fps: 8, frames: 12, pose: (i, t) => pose({
    y: 0.045 * Math.sin(TAU * t), squash: 1 + 0.02 * Math.sin(TAU * t + 1.2), tilt: 3 * Math.sin(TAU * t + 0.4),
    gLx: 0.15 * Math.sin(TAU * t), gRx: 0.15 * Math.sin(TAU * t), sway: TAU * t }) },

  still: { fps: 6, frames: 6, pose: (i, t) => pose({ lidL: 0.5, lidR: 0.54, gLy: 0.15, gRy: 0.15, sway: 0.3 }) },

  drift: { fps: 8, frames: 16, pose: (i, t) => {
    const x = 0.35 * Math.sin(TAU * t);
    return pose({ x, y: 0.06 * Math.sin(TAU * t * 2 + 0.5), tilt: -10 * Math.cos(TAU * t), gLx: 0.5 * Math.cos(TAU * t), gRx: 0.5 * Math.cos(TAU * t),
      lidL: 0.48, lidR: 0.5, sway: TAU * t });
  } },

  offscreen: { fps: 8, frames: 24, pose: (i, t) => {
    // drifts out to the right, the frame stays empty for a while, comes back from the left
    const x = L([[0, 0], [0.3, 3.2], [0.3001, 99], [0.6, 99], [0.6001, -3.2], [1, 0]], t);
    return pose({ x, tilt: t < 0.3 ? -14 * (t / 0.3) : (t > 0.6 ? 10 * (1 - t) / 0.4 : 0), lidL: 0.5, lidR: 0.52,
      gLx: t < 0.3 ? 0.8 : -0.2, gRx: t < 0.3 ? 0.8 : -0.2, y: 0.05 * Math.sin(TAU * t * 3), sway: TAU * t * 2 });
  } },

  // --- eyes ---------------------------------------------------------------
  blink: { fps: 10, frames: 8, pose: (i, t) => {
    const lid = [0.42, 0.42, 0.68, 0.97, 1, 0.82, 0.6, 0.45][i];
    return pose({ lidL: lid, lidR: Math.min(1, lid + 0.04), y: 0.02 * Math.sin(TAU * t), sway: TAU * t });
  } },

  look_around: { fps: 8, frames: 20, pose: (i, t) => {
    const gx = [0, -0.5, -0.9, -0.92, -0.9, -0.9, -0.4, 0.3, 0.9, 0.92, 0.9, 0.9, 0.6, 0.3, 0.3, 0.32, 0.3, 0.1, 0, 0][i];
    const gy = [0.05, 0.05, 0.05, 0.1, 0.05, 0.05, 0, 0, 0.05, 0.05, 0.1, 0.05, -0.3, -0.75, -0.78, -0.75, -0.6, -0.1, 0.05, 0.05][i];
    const blink = i === 18 ? 0.85 : 0;
    return pose({ gLx: gx, gRx: gx, gLy: gy, gRy: gy, tilt: gx * 6, x: gx * 0.03, lidL: Math.max(0.32, blink), lidR: Math.max(0.36, blink),
      y: 0.03 * Math.sin(TAU * t), sway: TAU * t });
  } },

  look_at_user: { fps: 6, frames: 8, pose: (i, t) => pose({
    gLx: 0.08 + 0.02 * Math.sin(i * 2.3), gLy: 0.0, gRx: -0.08 + 0.02 * Math.cos(i * 1.7), gRy: 0.0,
    pupilL: 1.22, pupilR: 1.22, lidL: 0.3, lidR: 0.33, squash: 1.02, y: 0.02 * Math.sin(TAU * t), sway: TAU * t }) },

  eye_roll: { fps: 8, frames: 12, pose: (i, t) => {
    const roll = win(t, 0.15, 0.75, 0.1, 0.15);
    const a = Math.PI * 0.95 + Math.PI * 1.1 * smooth((t - 0.15) / 0.6);
    const gx = lerp(0, Math.cos(a) * 0.85, roll), gy = lerp(0.1, Math.sin(a) * 0.85 - 0.05, roll);
    return pose({ gLx: gx, gRx: gx, gLy: gy, gRy: gy, lidL: 0.55 - 0.25 * roll, lidR: 0.58 - 0.25 * roll, tilt: -5 * roll, mouth: -0.4, sway: TAU * t });
  } },

  stare_void: { fps: 6, frames: 8, pose: (i, t) => pose({
    gLx: 0.02, gRx: 0.02, gLy: 0.32, gRy: 0.32, pupilL: 0.62, pupilR: 0.6, lidL: 0.5, lidR: 0.55,
    squash: 1 + 0.01 * Math.sin(TAU * t), sway: 0.2 + 0.1 * Math.sin(TAU * t) }) },

  window: { fps: 6, frames: 12, pose: (i, t) => pose({
    gLx: -0.72, gRx: -0.72, gLy: -0.45, gRy: -0.45, lidL: 0.4, lidR: 0.44, window: 1, tilt: -7,
    x: 0.03, y: 0.02 * Math.sin(TAU * t), mouth: -0.2, sway: TAU * t }) },

  // --- sleep --------------------------------------------------------------
  falling_asleep: { fps: 6, frames: 14, pose: (i, t) => {
    const k = smooth(t / 0.85);
    const nod = i === 5 ? 0.6 : 0; // one failed attempt to stay awake
    return pose({ lidL: Math.min(1, lerp(0.45, 1, k) - nod * 0.4), lidR: Math.min(1, lerp(0.5, 1, k) - nod * 0.4), y: 0.1 * k, tilt: 9 * k,
      gLy: 0.1 + 0.3 * k, gRy: 0.1 + 0.3 * k, squash: 1 - 0.02 * k, zzz: clamp01((t - 0.7) * 4), zT: t, sway: TAU * t });
  } },

  sleep: { fps: 6, frames: 12, pose: (i, t) => pose({
    lidL: 1, lidR: 1, squash: 1 + 0.045 * Math.sin(TAU * t), y: 0.1 + 0.03 * Math.sin(TAU * t + 1.5),
    tilt: 9 + 2 * Math.sin(TAU * t), zzz: 1, zT: t, mouthOpen: 0.25 + 0.15 * Math.sin(TAU * t), sway: TAU * t }) },

  wake_up: { fps: 10, frames: 12, pose: (i, t) => {
    const lid = [1, 1, 1, 0.05, 0, 0, 0, 0.1, 0.25, 0.35, 0.4, 0.42][i];
    const jolt = [0, 0, 0, -0.12, -0.16, -0.1, -0.06, -0.03, 0, 0, 0, 0][i];
    return pose({ lidL: lid, lidR: lid, y: 0.1 + jolt, tilt: i < 3 ? 9 : 0, pupilL: i > 2 && i < 8 ? 0.5 : 1, pupilR: i > 2 && i < 8 ? 0.48 : 1,
      squash: i > 2 && i < 6 ? 1.1 : 1, eyeL: i > 2 && i < 7 ? 1.1 : 1, eyeR: i > 2 && i < 7 ? 1.12 : 1,
      gLx: i > 7 ? -0.5 : 0, gRx: i > 7 ? -0.5 : 0, gLy: 0, gRy: 0, mouthOpen: i > 2 && i < 6 ? 0.7 : 0, sway: TAU * t });
  } },

  // --- pointless ----------------------------------------------------------
  upside_down: { fps: 8, frames: 16, pose: (i, t) => {
    const tilt = L([[0, 0], [0.25, 180], [0.75, 180], [1, 360]], t) + (t > 0.25 && t < 0.75 ? 4 * Math.sin(TAU * t * 2) : 0);
    const th = (tilt * Math.PI) / 180;
    const gx = -Math.sin(th) * 0.75, gy = -Math.cos(th) * 0.75; // pupils keep pointing at the real sky
    return pose({ tilt, gLx: gx, gLy: gy, gRx: gx, gRy: gy, lidL: 0.36, lidR: 0.4, y: 0.05 * Math.sin(TAU * t * 2), sway: TAU * t });
  } },

  smoke_hold: { fps: 8, frames: 16, pose: (i, t) => pose({
    cig: 1, cigLift: 0.05 + 0.05 * Math.sin(TAU * t), ember: 0.5 + 0.12 * Math.sin(TAU * t * 2), smoke: 1, smokeT: t,
    lidL: 0.5, lidR: 0.54, gLx: 0.35 + 0.1 * Math.sin(TAU * t), gRx: 0.35 + 0.1 * Math.sin(TAU * t), gLy: 0.05, gRy: 0.05,
    y: 0.035 * Math.sin(TAU * t), tilt: 2 * Math.sin(TAU * t), sway: TAU * t }) },

  smoking: { fps: 8, frames: 16, pose: (i, t) => {
    const drag = win(t, 0.1, 0.6, 0.25, 0.25);
    return pose({ cig: 1, cigLift: drag, ember: 0.5 + 0.5 * win(t, 0.15, 0.62, 0.2, 0.3), smoke: 0.85, smokeT: t,
      lidL: 0.5 + 0.4 * drag, lidR: 0.54 + 0.38 * drag, gLx: 0.3 * drag, gRx: 0.3 * drag, gLy: 0.1 + 0.3 * drag, gRy: 0.1 + 0.3 * drag,
      squash: 1 + 0.055 * drag, y: 0.03 * Math.sin(TAU * t), sway: TAU * t });
  } },

  exhaling: { fps: 8, frames: 24, pose: (i, t) => pose({
    cig: 1, ember: 0.75 - 0.25 * t, smoke: 0.8, smokeT: t, exhale: t, mouthOpen: 0.45 * win(t, 0, 0.45, 0.05, 0.15),
    lidL: 0.6, lidR: 0.64, gLx: 0.25, gRx: 0.25, gLy: -0.5, gRy: -0.5,
    squash: 1 - 0.1 * Math.sin(Math.PI * Math.min(1, t * 1.6)), y: 0.02 * Math.sin(TAU * t), sway: TAU * t }) },

  smoke_ring: { fps: 8, frames: 16, pose: (i, t) => pose({
    cig: 1, ember: 0.55, smoke: 0.7, smokeT: t, ring: t, mouthOpen: 0.5 * win(t, 0, 0.2, 0.05, 0.1),
    lidL: 0.42, lidR: 0.46, gLx: 0.3 + 0.2 * t, gRx: 0.3 + 0.2 * t, gLy: -0.2 - 0.5 * t, gRy: -0.2 - 0.5 * t,
    squash: 1 - 0.05 * win(t, 0, 0.2, 0.05, 0.1), y: 0.02 * Math.sin(TAU * t), sway: TAU * t }) },

  window_right: { fps: 6, frames: 12, pose: (i, t) => pose({
    gLx: 0.72, gRx: 0.72, gLy: -0.45, gRy: -0.45, lidL: 0.4, lidR: 0.44, window: 1, tilt: 7,
    x: -0.03, y: 0.02 * Math.sin(TAU * t), mouth: -0.2, sway: TAU * t }) },

  glance_left: { fps: 6, frames: 6, pose: (i, t) => pose({ gLx: -0.85, gRx: -0.85, gLy: 0.05, gRy: 0.05, lidL: 0.34, lidR: 0.38, tilt: -5, sway: TAU * t }) },
  glance_right: { fps: 6, frames: 6, pose: (i, t) => pose({ gLx: 0.85, gRx: 0.85, gLy: 0.05, gRy: 0.05, lidL: 0.34, lidR: 0.38, tilt: 5, sway: TAU * t }) },
  glance_up: { fps: 6, frames: 6, pose: (i, t) => pose({ gLx: 0, gRx: 0, gLy: -0.8, gRy: -0.8, lidL: 0.25, lidR: 0.28, sway: TAU * t }) },
  glance_down: { fps: 6, frames: 6, pose: (i, t) => pose({ gLx: 0, gRx: 0, gLy: 0.7, gRy: 0.7, lidL: 0.5, lidR: 0.54, sway: TAU * t }) },

  unimpressed: { fps: 6, frames: 8, pose: (i, t) => pose({
    gLx: 0.05, gRx: -0.05, gLy: 0, gRy: 0, lidL: 0.6, lidR: 0.56, slantL: 0.3, slantR: 0.3, mouth: -0.8,
    pupilL: 0.9, pupilR: 0.9, y: 0.015 * Math.sin(TAU * t), sway: TAU * t }) },

  // the phone was turned upside down: he flips round to stay upright for you, and is not pleased
  flip_turn: { fps: 10, frames: 10, pose: (i, t) => pose({
    tilt: 180 * smooth(t), eyeL: 1.14, eyeR: 1.18, lidL: 0, lidR: 0, pupilL: 0.6, pupilR: 0.56, gLy: 0, gRy: 0,
    mouthOpen: 0.6, squash: 1.06, sway: TAU * t }) },
  flip_hold: { fps: 6, frames: 8, pose: (i, t) => pose({
    tilt: 180 + 3 * Math.sin(TAU * t), lidL: 0.56, lidR: 0.52, slantL: 0.6, slantR: 0.6, gLx: 0, gRx: 0, gLy: 0, gRy: 0, mouth: -1,
    y: -0.03 * Math.sin(TAU * t), sway: TAU * t }) },
  flip_back: { fps: 10, frames: 10, pose: (i, t) => pose({
    tilt: 180 + 180 * smooth(t), gLx: 0.7 * Math.cos(TAU * t * 1.5), gLy: 0.7 * Math.sin(TAU * t * 1.5),
    gRx: 0.7 * Math.cos(-TAU * t * 1.5 + 1), gRy: 0.7 * Math.sin(-TAU * t * 1.5 + 1), lidL: 0.3, lidR: 0.34, sway: TAU * t }) },

  bored: { fps: 6, frames: 12, pose: (i, t) => {
    const gx = -0.6 + 0.15 * Math.sin(TAU * t), gy = 0.25;
    return pose({ gLx: gx, gRx: gx, gLy: gy, gRy: gy, lidL: 0.64, lidR: 0.68, slantL: -0.2, slantR: -0.25, mouth: -0.6,
      squash: 0.95 + 0.015 * Math.sin(TAU * t), y: 0.08, tilt: -6 + 2 * Math.sin(TAU * t), sway: TAU * t });
  } },

  // --- reactions & weird faces --------------------------------------------
  annoyed: { fps: 8, frames: 8, pose: (i, t) => pose({
    lidL: 0.55, lidR: 0.5, slantL: 0.7, slantR: 0.7, gLx: 0.15, gRx: 0.15, gLy: 0, gRy: 0, pupilL: 0.8, pupilR: 0.8,
    squash: 0.97, tilt: -4 + (i < 2 ? -6 : 0), x: i < 2 ? -0.06 : 0, mouth: -1, sway: TAU * t }) },

  funny_cross_eyed: { fps: 8, frames: 6, pose: (i, t) => pose({
    gLx: 0.7, gRx: -0.7, gLy: 0.25, gRy: 0.25, lidL: 0.28, lidR: 0.3, squash: 1.03, tilt: 4 * Math.sin(TAU * t), mouth: 0.6, sway: TAU * t }) },

  funny_startled: { fps: 8, frames: 6, pose: (i, t) => pose({
    eyeL: 1.16, eyeR: 1.2, lidL: 0, lidR: 0, pupilL: 0.6, pupilR: 0.56, gLy: 0, gRy: 0, mouthOpen: 0.8,
    squash: 1.1 + 0.02 * Math.sin(TAU * t * 2), y: -0.06, sway: TAU * t * 2 }) },

  funny_skeptical: { fps: 6, frames: 6, pose: (i, t) => pose({
    eyeL: 0.84, eyeR: 1.12, lidL: 0.62, slantL: 0.5, lidR: 0.18, gLx: 0.55, gRx: 0.55, gLy: 0.05, gRy: 0.05, mouth: 0.5,
    tilt: -8 + 1.5 * Math.sin(TAU * t), sway: TAU * t }) },

  funny_dizzy: { fps: 8, frames: 8, pose: (i, t) => pose({
    gLx: 0.7 * Math.cos(TAU * t), gLy: 0.7 * Math.sin(TAU * t), gRx: 0.7 * Math.cos(-TAU * t + 1), gRy: 0.7 * Math.sin(-TAU * t + 1),
    lidL: 0.3, lidR: 0.34, tilt: 7 * Math.sin(TAU * t), x: 0.04 * Math.cos(TAU * t), mouth: Math.sin(TAU * t), sway: TAU * t }) },

  funny_squish: { fps: 8, frames: 8, pose: (i, t) => {
    const s = 1 + 0.17 * Math.sin(TAU * t);
    return pose({ squash: s, eyeL: 0.9 + 0.12 * (s - 0.83), eyeR: 0.92 + 0.12 * (s - 0.83), lidL: 0.25 + 0.3 * (1 - s), lidR: 0.25 + 0.3 * (1 - s),
      y: -0.06 * Math.sin(TAU * t), sway: TAU * t });
  } },
  // --- "mildly okay" mood: lifted lids, a barely-there smirk. still not happy. ---
  idle_ok: { fps: 8, frames: 12, pose: (i, t) => pose({
    y: 0.06 * Math.sin(TAU * t), squash: 1 + 0.03 * Math.sin(TAU * t + 1.2), tilt: 5 * Math.sin(TAU * t + 0.4),
    lidL: 0.3, lidR: 0.33, mouth: 0.55, gLx: 0.2 * Math.sin(TAU * t), gRx: 0.2 * Math.sin(TAU * t), gLy: -0.02, gRy: -0.02, sway: TAU * t }) },

  still_ok: { fps: 6, frames: 6, pose: (i, t) => pose({ lidL: 0.34, lidR: 0.37, mouth: 0.45, gLy: 0.05, gRy: 0.05, sway: 0.3 }) },

  look_at_user_ok: { fps: 6, frames: 8, pose: (i, t) => pose({
    gLx: 0.07 + 0.02 * Math.sin(i * 2.3), gLy: 0, gRx: -0.07 + 0.02 * Math.cos(i * 1.7), gRy: 0,
    pupilL: 1.15, pupilR: 1.15, lidL: 0.27, lidR: 0.3, mouth: 0.65, tilt: 6, y: 0.02 * Math.sin(TAU * t), sway: TAU * t }) },

  humming: { fps: 8, frames: 16, pose: (i, t) => pose({
    lidL: 0.96, lidR: 0.97, mouth: 0.7, tilt: 10 * Math.sin(TAU * t), x: 0.04 * Math.sin(TAU * t),
    y: 0.04 * Math.sin(TAU * t * 2), squash: 1 + 0.025 * Math.sin(TAU * t * 2), notes: 1, nT: t, sway: TAU * t }) },

  content_sigh: { fps: 8, frames: 12, pose: (i, t) => {
    const d = win(t, 0.2, 0.6, 0.2, 0.3);
    return pose({ squash: 1 + 0.06 * win(t, 0, 0.2, 0.15, 0.15) - 0.08 * d, lidL: 0.3 + 0.67 * d, lidR: 0.33 + 0.65 * d,
      mouth: 0.4 + 0.4 * d, y: 0.04 * d, gLy: -0.1, gRy: -0.1, sway: TAU * t });
  } },

  // morning coffee
  coffee_hold: { fps: 8, frames: 16, pose: (i, t) => pose({
    mug: 1, mugLift: 0.04 + 0.03 * Math.sin(TAU * t), steam: 1, sT: t,
    lidL: 0.55, lidR: 0.58, gLx: -0.4, gRx: -0.4, gLy: 0.45, gRy: 0.45,
    y: 0.03 * Math.sin(TAU * t), tilt: -2 + 2 * Math.sin(TAU * t), sway: TAU * t }) },

  coffee_sip: { fps: 8, frames: 16, pose: (i, t) => {
    const k = win(t, 0.12, 0.62, 0.22, 0.22);
    return pose({ mug: 1, mugLift: k, steam: 1, sT: t,
      lidL: 0.55 + 0.43 * k, lidR: 0.58 + 0.4 * k, gLx: -0.4 * (1 - k), gRx: -0.4 * (1 - k), gLy: 0.45 * (1 - k), gRy: 0.45 * (1 - k),
      squash: 1 + 0.04 * k, tilt: -5 * k, y: 0.02 * Math.sin(TAU * t), sway: TAU * t });
  } },

  coffee_ahh: { fps: 8, frames: 12, pose: (i, t) => {
    const d = win(t, 0.15, 0.55, 0.15, 0.3);
    return pose({ mug: 1, mugLift: 0.05, steam: 1, sT: t,
      lidL: 0.4 + 0.57 * d, lidR: 0.43 + 0.55 * d, mouth: 0.3 + 0.5 * d, gLy: -0.1, gRy: -0.1,
      squash: 1 + 0.05 * win(t, 0, 0.15, 0.1, 0.1) - 0.06 * d, y: 0.03 * d, sway: TAU * t });
  } },

  // graffiti: shake the can, then spray (he writes whatever you texted him)
  spray_shake: { fps: 10, frames: 10, pose: (i, t) => pose({
    can: 1, canY: 0.1 * Math.sin(TAU * t * 3), canAng: 12 * Math.sin(TAU * t * 3),
    gLx: -0.6, gRx: -0.6, gLy: 0.15, gRy: 0.15, lidL: 0.4, lidR: 0.43, mouth: -0.2,
    squash: 1 + 0.03 * Math.sin(TAU * t * 3), x: 0.02 * Math.sin(TAU * t * 3), sway: TAU * t }) },

  spraying: { fps: 8, frames: 16, pose: (i, t) => pose({
    can: 1, canY: 0.14 * Math.sin(TAU * t * 2), canAng: 6 * Math.sin(TAU * t * 2 + 1),
    spray: 0.75 + 0.25 * Math.sin(TAU * t * 4), spT: i / 16,
    gLx: -0.78, gRx: -0.78, gLy: 0.1 + 0.15 * Math.sin(TAU * t * 2), gRy: 0.1 + 0.15 * Math.sin(TAU * t * 2),
    lidL: 0.33, lidR: 0.36, slantL: 0.2, slantR: 0.2, mouth: -0.3, mouthOpen: 0.15,
    tilt: -5 + 2 * Math.sin(TAU * t * 2), x: -0.03, y: 0.03 * Math.sin(TAU * t * 2), sway: TAU * t }) },

  // done: the empty can goes over his shoulder onto the floor (the wallpaper animates it landing)
  spray_toss: { fps: 10, frames: 12, pose: (i, t) => {
    const wind = win(t, 0, 0.35, 0.2, 0.1), gone = t > 0.5;
    return pose({ can: gone ? 0 : 1, canY: 0.12 * wind - (t > 0.35 ? 0.6 * smooth((t - 0.35) / 0.15) : 0), canAng: -25 * wind + (t > 0.35 ? 90 * (t - 0.35) * 6 : 0),
      gLx: -0.6 + 0.3 * t, gRx: -0.6 + 0.3 * t, gLy: 0.5 * t, gRy: 0.5 * t, lidL: 0.5, lidR: 0.53, mouth: -0.35,
      squash: 1 + 0.04 * wind, tilt: -6 * wind + 4 * (gone ? 1 : 0), sway: TAU * t });
  } },

  // cleaning the graffiti off: scrubbing in circles with a soapy sponge, deeply unimpressed
  scrubbing: { fps: 8, frames: 16, pose: (i, t) => pose({
    sponge: 1, spA: TAU * t * 2, foam: 1,
    gLx: -0.75, gRx: -0.75, gLy: 0.05, gRy: 0.05, lidL: 0.38, lidR: 0.41, slantL: 0.3, slantR: 0.3, mouth: -0.55,
    x: -0.02 + 0.015 * Math.cos(TAU * t * 2), y: 0.015 * Math.sin(TAU * t * 2), tilt: -4 + 3 * Math.sin(TAU * t * 2),
    squash: 1 + 0.02 * Math.sin(TAU * t * 4), sway: TAU * t }) },

  scrub_done: { fps: 8, frames: 12, pose: (i, t) => {
    const d = win(t, 0.2, 0.7, 0.2, 0.25);
    return pose({ sponge: 1 - smooth((t - 0.6) / 0.4), spA: 0, foam: 0.4 * (1 - t),
      lidL: 0.45 + 0.5 * d, lidR: 0.48 + 0.48 * d, mouth: -0.2 + 0.5 * d, squash: 1 - 0.05 * d, y: 0.03 * d,
      gLx: -0.3 * (1 - d), gRx: -0.3 * (1 - d), sway: TAU * t });
  } },

  // headphones on: nodding to the beat, eyes closed, almost smiling
  vibing: { fps: 8, frames: 16, pose: (i, t) => {
    const beat = Math.abs(Math.sin(Math.PI * 2 * t)); // two nods per loop
    return pose({ lidL: 0.96, lidR: 0.97, mouth: 0.75, y: 0.05 * beat - 0.02, squash: 1 - 0.03 * beat,
      tilt: 7 * Math.sin(TAU * t), notes: 1, nT: t, sway: TAU * t * 2 });
  } },

};

window.SOOT = { CLIPS, renderFrame, renderFloorCan, renderWindowFrame, renderButt, renderFireplace, renderFire, renderHeadphones, pose };
