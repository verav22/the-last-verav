// Renders every clip of the rig into:
//   app/src/main/res/drawable-nodpi/verav_<clip>_<nn>.webp   (frames the app + widget play)
//   app/src/main/java/com/lastverav/anim/ClipLibrary.kt       (generated registry)
//   art-preview/<clip>.png                                    (contact sheets for review)
//   art-preview/frames/<clip>_<nn>.png                        (for GIF previews)
// Usage: node tools/artgen/render.mjs [frameSizePx]
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT_MODULE || 'playwright');
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, '../..');
const SIZE = Number(process.argv[2] || 384);
const resDir = path.join(root, 'app/src/main/res/drawable-nodpi');
const ktFile = path.join(root, 'app/src/main/java/com/lastverav/anim/ClipLibrary.kt');
const prevDir = path.join(root, 'art-preview');
const prevFrames = path.join(prevDir, 'frames');
for (const d of [resDir, path.dirname(ktFile), prevDir, prevFrames]) fs.mkdirSync(d, { recursive: true });
for (const f of fs.readdirSync(resDir)) if (f.startsWith('verav_')) fs.unlinkSync(path.join(resDir, f));

const browser = await chromium.launch();
const page = await browser.newPage();
await page.setContent('<html><body style="margin:0;background:#000"></body></html>');
await page.addScriptTag({ path: path.join(here, 'soot-rig.js') });

const clips = await page.evaluate(() => Object.entries(window.SOOT.CLIPS).map(([k, v]) => ({ name: k, fps: v.fps, frames: v.frames })));
const kt = [];
let total = 0, bytes = 0;
for (const c of clips) {
  const out = await page.evaluate(({ name, size }) => {
    const clip = window.SOOT.CLIPS[name];
    const cv = document.createElement('canvas');
    cv.width = cv.height = size;
    const sheet = document.createElement('canvas');
    const cell = 160;
    sheet.width = cell * clip.frames; sheet.height = cell;
    const sg = sheet.getContext('2d');
    sg.fillStyle = '#121110'; sg.fillRect(0, 0, sheet.width, sheet.height);
    const webp = [], png = [], xf = [];
    for (let i = 0; i < clip.frames; i++) {
      const P = clip.pose(i, i / clip.frames);
      xf.push(+P.x.toFixed(4), +P.y.toFixed(4), +P.tilt.toFixed(2), +P.squash.toFixed(4));
      window.SOOT.renderFrame(cv, P, i);
      webp.push(cv.toDataURL('image/webp', 0.86));
      // preview on dark paper
      const pv = document.createElement('canvas'); pv.width = pv.height = size;
      const pg = pv.getContext('2d'); pg.fillStyle = '#141312'; pg.fillRect(0, 0, size, size); pg.drawImage(cv, 0, 0);
      png.push(pv.toDataURL('image/png'));
      sg.drawImage(cv, i * cell, 0, cell, cell);
    }
    return { webp, png, xf, sheet: sheet.toDataURL('image/png') };
  }, { name: c.name, size: SIZE });

  const ids = [];
  out.webp.forEach((d, i) => {
    const n = `verav_${c.name}_${String(i).padStart(2, '0')}`;
    const buf = Buffer.from(d.split(',')[1], 'base64');
    fs.writeFileSync(path.join(resDir, n + '.webp'), buf);
    bytes += buf.length; total++;
    ids.push(`R.drawable.${n}`);
  });
  out.png.forEach((d, i) => fs.writeFileSync(path.join(prevFrames, `${c.name}_${String(i).padStart(2, '0')}.png`), Buffer.from(d.split(',')[1], 'base64')));
  fs.writeFileSync(path.join(prevDir, `${c.name}.png`), Buffer.from(out.sheet.split(',')[1], 'base64'));
  const xf = out.xf.map((v) => `${v}f`).join(', ');
  kt.push(`        Clip("${c.name}", fps = ${c.fps}, frames = intArrayOf(\n            ${ids.join(',\n            ')},\n        ), xform = floatArrayOf(${xf})),`);
  console.log(`${c.name.padEnd(18)} ${c.frames} frames`);
}
// props: butts, fireplace + fire, headphones
const props = await page.evaluate((size) => {
  const out = {};
  const c = () => document.createElement('canvas');
  for (let v = 0; v < 4; v++) { const k = c(); window.SOOT.renderButt(k, v); out[`verav_butt_${v}`] = k.toDataURL('image/webp', 0.9); }
  { const k = c(); window.SOOT.renderFireplace(k); out.verav_fireplace = k.toDataURL('image/webp', 0.9); }
  for (let i = 0; i < 8; i++) { const k = c(); window.SOOT.renderFire(k, i); out[`verav_fire_${i}`] = k.toDataURL('image/webp', 0.88); }
  { const k = c(); k.width = k.height = size; window.SOOT.renderHeadphones(k); out.verav_headphones = k.toDataURL('image/webp', 0.9); }
  return out;
}, SIZE);
for (const [n, d] of Object.entries(props)) fs.writeFileSync(path.join(resDir, n + '.webp'), Buffer.from(d.split(',')[1], 'base64'));
const propPreview = await page.evaluate(() => {
  const W = 1200, H = 520, k = document.createElement('canvas'); k.width = W; k.height = H;
  const g = k.getContext('2d'); g.fillStyle = '#141312'; g.fillRect(0, 0, W, H);
  const f = document.createElement('canvas'); window.SOOT.renderFireplace(f); g.drawImage(f, 10, 0, 500, 500);
  const fire = document.createElement('canvas'); window.SOOT.renderFire(fire, 3); g.drawImage(fire, 10, 0, 500, 500);
  for (let v = 0; v < 4; v++) { const b = document.createElement('canvas'); window.SOOT.renderButt(b, v); g.drawImage(b, 540 + (v % 2) * 270, 20 + Math.floor(v / 2) * 140); }
  const fr = document.createElement('canvas'); fr.width = fr.height = 384;
  window.SOOT.renderFrame(fr, window.SOOT.CLIPS.vibing.pose(3, 3 / 16), 3); g.drawImage(fr, 560, 300, 220, 220);
  const hp = document.createElement('canvas'); hp.width = hp.height = 384; window.SOOT.renderHeadphones(hp); g.drawImage(hp, 560, 300, 220, 220);
  return k.toDataURL('image/png');
});
fs.writeFileSync(path.join(prevDir, 'props.png'), Buffer.from(propPreview.split(',')[1], 'base64'));

// the window for the live wallpaper background
const win = await page.evaluate(() => { const c = document.createElement('canvas'); window.SOOT.renderWindowFrame(c); return c.toDataURL('image/webp', 0.9); });
fs.writeFileSync(path.join(resDir, 'verav_window_frame.webp'), Buffer.from(win.split(',')[1], 'base64'));
const winPng = await page.evaluate(() => { const c = document.createElement('canvas'); window.SOOT.renderWindowFrame(c); return c.toDataURL('image/png'); });
fs.writeFileSync(path.join(prevDir, 'window_frame.png'), Buffer.from(winPng.split(',')[1], 'base64'));
await browser.close();

fs.writeFileSync(ktFile, `// GENERATED by tools/artgen/render.mjs — do not edit by hand.
package com.lastverav.anim

import com.lastverav.R

object ClipLibrary {
    val all: List<Clip> = listOf(
${kt.join('\n')}
    )
    private val byName = all.associateBy { it.name }
    operator fun get(name: String): Clip = byName.getValue(name)
}
`);
console.log(`\n${total} frames, ${(bytes / 1024 / 1024).toFixed(2)} MB of WebP`);
