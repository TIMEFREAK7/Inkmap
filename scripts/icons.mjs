// Renders every app icon and splash image from resources/icon-foreground.svg (run after changing the mark):
//   node scripts/icons.mjs   (needs the playwright package and a Chromium; not an app dependency)
import { chromium } from 'playwright';
import { readFileSync, writeFileSync, mkdirSync, readdirSync } from 'node:fs';
import { dirname } from 'node:path';

// Pass another mark to try it, e.g. node scripts/icons.mjs resources/icon-options/c-ink-drop.svg
const mark = readFileSync(process.argv[2] || 'resources/icon-foreground.svg', 'utf8').replace(/<!--[\s\S]*?-->/g, '');
const BG = '#62E0C6'; // same as values/ic_launcher_background.xml
const RES = 'android/app/src/main/res';
const DENSITIES = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };

const browser = await chromium.launch({ executablePath: process.env.CHROMIUM || undefined });
const page = await browser.newPage();
async function render(file, w, h, { bg = BG, shape = '', markSize = Math.min(w, h) * 1.5 } = {}) {
  await page.setViewportSize({ width: w, height: h });
  // The mark's canvas stands for Android's 108 dp layer, of which 72 dp shows: hence 1.5 and the overflow.
  // A div, not the body: a body background spreads to the whole page and would fill the round icon's corners.
  await page.setContent(`<body style="margin:0"><div style="width:${w}px;height:${h}px;display:flex;align-items:center;justify-content:center;overflow:hidden;
    background:${bg};${shape}">${mark.replace('<svg ', `<svg style="flex:none" width="${markSize}" height="${markSize}" `)}</div></body>`);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, await page.screenshot({ omitBackground: true }));
}
const clear = 'transparent';

for (const [d, k] of Object.entries(DENSITIES)) {
  await render(`${RES}/mipmap-${d}/ic_launcher_foreground.png`, 108 * k, 108 * k, { bg: clear, markSize: 108 * k }); // adaptive icon layer
  await render(`${RES}/mipmap-${d}/ic_launcher.png`, 48 * k, 48 * k, { shape: 'border-radius:22%' }); // Android 7
  await render(`${RES}/mipmap-${d}/ic_launcher_round.png`, 48 * k, 48 * k, { shape: 'border-radius:50%' });
}
// Splash images (Android 7–11 show these; 12+ shows the icon in a mint circle on night blue, set in styles.xml).
for (const dir of readdirSync(RES).filter(d => d.startsWith('drawable'))) {
  const file = `${RES}/${dir}/splash.png`;
  try { readFileSync(file); } catch { continue; }
  const [w, h] = [readFileSync(file).readUInt32BE(16), readFileSync(file).readUInt32BE(20)]; // PNG header size
  await render(file, w, h, { bg: `radial-gradient(circle at center, ${BG} ${Math.min(w, h) * 0.2}px, #08121c ${Math.min(w, h) * 0.2 + 1}px)`, markSize: Math.round(Math.min(w, h) * 0.6) });
}
// Web and PWA, Windows installer.
await render('public/icon-192.png', 192, 192);
await render('public/icon-512.png', 512, 512);
await render('public/icon-maskable-512.png', 512, 512); // maskable: the mark already sits inside the safe circle
await render('public/apple-touch-icon.png', 180, 180);
await render('public/favicon.png', 64, 64, { shape: 'border-radius:22%' });
await render('build/icon.png', 512, 512, { shape: 'border-radius:22%' });
await browser.close();
console.log('icons written');
