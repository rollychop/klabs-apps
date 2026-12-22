// Builds every HourTally store graphic and the adaptive icon XML from one definition.
// Needs: playwright (Chromium) and, for the feature graphic fonts,
//   npm i --prefix <dir> @fontsource/barlow-semi-condensed @fontsource/martian-mono
// Run:   FONTS=<dir>/node_modules/@fontsource node build.mjs
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const { chromium } = createRequire(import.meta.url)('playwright');
const INK = '#1B2559', MANILA = '#F4DDA0', VERMILION = '#FF5B35';

// ---- Icon geometry, on the 108 x 108 adaptive icon grid ----
const n = v => String(Math.round(v * 100) / 100);
const bar = { x: 30.75, step: 13, w: 7.5, top: 33, bottom: 75, r: 2 };
const strike = { x1: 27.5, y1: 66.5, x2: 80.5, y2: 41.5, w: 7.5, gap: 2.5 };
const slope = (strike.y2 - strike.y1) / (strike.x2 - strike.x1);
const clear = (strike.w / 2 + strike.gap) * Math.hypot(1, slope); // vertical distance from strike centre to bar edge
const strikeY = x => strike.y1 + slope * (x - strike.x1);
const barPath = i => {
  const l = bar.x + i * bar.step, r = l + bar.w, { top: t, bottom: b, r: c } = bar;
  return `M${n(l)},${n(strikeY(l) - clear)}V${n(t + c)}Q${n(l)},${n(t)} ${n(l + c)},${n(t)}H${n(r - c)}Q${n(r)},${n(t)} ${n(r)},${n(t + c)}V${n(strikeY(r) - clear)}Z` +
    `M${n(l)},${n(strikeY(l) + clear)}V${n(b - c)}Q${n(l)},${n(b)} ${n(l + c)},${n(b)}H${n(r - c)}Q${n(r)},${n(b)} ${n(r)},${n(b - c)}V${n(strikeY(r) + clear)}Z`;
};
const bars = [0, 1, 2, 3].map(barPath).join('');
const strikePath = `M${strike.x1},${strike.y1}L${strike.x2},${strike.y2}`;
const mark = (a, b) => `<path d="${bars}" fill="${a}"/><path d="${strikePath}" stroke="${b}" stroke-width="${strike.w}" stroke-linecap="round" fill="none"/>`;
const svg = (body, box = '0 0 108 108') => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${box}">${body}</svg>`;

const vector = (a, b) => `<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="${a}"
        android:pathData="${bars}" />
    <path
        android:strokeColor="${b}"
        android:strokeWidth="${strike.w}"
        android:strokeLineCap="round"
        android:pathData="${strikePath}" />
</vector>
`;
const out = (p, s) => { mkdirSync(dirname(join(here, p)), { recursive: true }); writeFileSync(join(here, p), s); };
out('android-res/drawable/ic_launcher_foreground.xml', vector(MANILA, VERMILION));
out('android-res/drawable/ic_launcher_monochrome.xml', vector('#FFFFFF', '#FFFFFF'));
out('android-res/values/ic_launcher_background.xml', `<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">${INK}</color>
</resources>
`);
const adaptive = `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
`;
out('android-res/mipmap-anydpi/ic_launcher.xml', adaptive);
out('android-res/mipmap-anydpi/ic_launcher_round.xml', adaptive);

// Play shows the full square with its own mask, so crop to the 72-unit visible area.
const iconSvg = svg(`<rect width="108" height="108" fill="${INK}"/>${mark(MANILA, VERMILION)}`, '18 18 72 72');
out('icon.svg', iconSvg);

// ---- Feature graphic: a real week. 9:00 + 9:00 + 9:30 + 8:30 + 10:00 = 46:00, so 6:00 is overtime. ----
const week = [
  ['Mon', '6:58a', '3:58p', 540], ['Tue', '7:01a', '4:01p', 540], ['Wed', '7:00a', '4:30p', 570],
  ['Thu', '6:57a', '3:27p', 510], ['Fri', '7:00a', '5:00p', 600],
];
const hm = m => `${Math.floor(m / 60)}:${String(m % 60).padStart(2, '0')}`;
let sum = 0;
const rows = week.map(([d, a, b, m]) => {
  const reg = Math.max(0, Math.min(m, 2400 - sum)), ot = m - reg; sum += m;
  return `<div class="r"><b>${d}</b><i>${a}</i><i class="${ot ? 'ot' : ''}">${b}</i><span><u style="width:${reg / 6}%"></u>${ot ? `<u class="v" style="width:${ot / 6}%"></u>` : ''}</span></div>`;
}).join('');
const font = (family, pkg, weight) => {
  const f = readFileSync(join(process.env.FONTS, pkg, 'files', `${pkg}-latin-${weight}-normal.woff2`)).toString('base64');
  return `@font-face{font-family:"${family}";font-weight:${weight};src:url(data:font/woff2;base64,${f})}`;
};
const feature = `<!doctype html><meta charset="utf-8"><style>
${font('Barlow SC', 'barlow-semi-condensed', 600)}${font('Barlow SC', 'barlow-semi-condensed', 700)}${font('Martian', 'martian-mono', 500)}
*{box-sizing:border-box;margin:0}body{width:1024px;height:500px;background:${INK};overflow:hidden;position:relative;font-family:"Barlow SC"}
h1{position:absolute;left:72px;top:122px;width:380px;color:${MANILA};font-weight:700;font-size:66px;line-height:1.02;letter-spacing:-.01em}
p{position:absolute;left:74px;top:352px;color:#fff;font-weight:600;font-size:28px}
.shadow,.card{position:absolute;left:478px;top:-46px;width:474px;height:502px;transform:rotate(3deg);clip-path:polygon(0 0,100% 0,100% 100%,34px 100%,0 calc(100% - 34px))}
.shadow{background:#0E1433;margin:14px 0 0 -14px}.card{background:${MANILA};padding:92px 30px 0;color:${INK}}
.r{display:grid;grid-template-columns:52px 86px 86px 1fr;gap:10px;align-items:center;height:56px;border-top:2px solid #d9bd77}
b{font-weight:700;font-size:26px}i{font:500 19px Martian;letter-spacing:-.04em}.ot{color:#b32a0a}
span{display:flex;gap:3px;height:26px}u{background:${INK};border-radius:2px}.v{background:${VERMILION}}
.t{display:flex;justify-content:space-between;align-items:baseline;border-top:4px solid ${INK};padding:14px 0 0 14px;font-weight:700;font-size:27px}
.t em{font-style:normal;font-size:42px;margin-left:8px}
</style><body><h1>Clock in. See your hours and overtime.</h1><p>HourTally</p>
<div class="shadow"></div><div class="card">${rows}<div class="t"><div>Week<em>${hm(sum)}</em></div><div class="ot">Overtime<em>${hm(sum - 2400)}</em></div></div></div>`;

const browser = await chromium.launch();
const shot = async (html, width, height, file) => {
  const page = await browser.newPage({ viewport: { width, height } });
  await page.setContent(html); await page.evaluate(() => document.fonts.ready);
  // Play wants the icon as 32-bit PNG, and the feature graphic as 24-bit without alpha.
  if (file === 'icon-512.png') await page.evaluate(() => new Promise(done => {
    const s = document.querySelector('svg'), img = new Image();
    img.onload = () => { const c = document.createElement('canvas'); c.width = c.height = 512; c.getContext('2d').drawImage(img, 0, 0, 512, 512); window.png = c.toDataURL('image/png'); done(); };
    s.setAttribute('width', 512); s.setAttribute('height', 512);
    img.src = 'data:image/svg+xml,' + encodeURIComponent(s.outerHTML);
  }));
  const png = await page.evaluate(() => window.png);
  if (png) writeFileSync(join(here, file), Buffer.from(png.split(',')[1], 'base64'));
  else await page.screenshot({ path: join(here, file) });
  await page.close();
};
await shot(`<style>body{margin:0}svg{display:block;width:512px;height:512px}</style>${iconSvg}`, 512, 512, 'icon-512.png');
await shot(feature, 1024, 500, 'feature-graphic-1024x500.png');
const cell = (s, z, r) => `<div style="width:${z}px;height:${z}px;border-radius:${r};overflow:hidden">${s}</div>`;
const themed = svg(`<rect width="108" height="108" fill="#d9e2ff"/>${mark('#22315f', '#22315f')}`, '18 18 72 72');
await shot(`<style>body{margin:0;background:#fff}div.g{display:flex;gap:24px;align-items:center;padding:24px}</style><div class="g">${[[iconSvg, 160, '30%'], [iconSvg, 160, '50%'], [themed, 160, '50%'], [iconSvg, 48, '50%'], [iconSvg, 24, '50%']].map(a => cell(...a)).join('')}</div>`, 700, 208, 'icon-preview.png');
await browser.close();
