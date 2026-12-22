// Builds the 1080 x 1920 Play Store phone screenshots from full-size app screens.
// Screens: run the StoreScreens test in apps/hourtally, then point SCREENS at its output.
// Run: FONTS=<dir>/node_modules/@fontsource SCREENS=<dir> node screenshots.mjs   (fonts: see build.mjs)
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const { chromium } = createRequire(import.meta.url)('playwright');
const out = join(dirname(fileURLToPath(import.meta.url)), 'screenshots');
mkdirSync(out, { recursive: true });
const b64 = p => readFileSync(p).toString('base64');
const font = b64(join(process.env.FONTS, 'barlow-semi-condensed/files/barlow-semi-condensed-latin-700-normal.woff2'));
const INK = '#1B2559', MANILA = '#F4DDA0';

const shots = [
  ['01-clock', 'Clock in and out with one tap'],
  ['04-week-cards', 'See which hours are overtime'],
  ['03-pay-period', 'Estimate your gross pay'],
  ['02-history', 'Look back at every pay period'],
  ['05-export', 'Export your time card as PDF or CSV'],
  ['06-deduction', 'Estimate your overtime deduction'],
];

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1080, height: 1920 } });
for (const [i, [file, caption]] of shots.entries()) {
  const [ground, text] = i % 2 ? [MANILA, INK] : [INK, MANILA];
  await page.setContent(`<!doctype html><meta charset="utf-8"><style>
@font-face{font-family:B;font-weight:700;src:url(data:font/woff2;base64,${font})}
*{box-sizing:border-box;margin:0}body{width:1080px;height:1920px;overflow:hidden;background:${ground};display:flex;flex-direction:column;align-items:center}
h1{flex:none;height:370px;padding:10px 90px 0;display:flex;align-items:center;text-align:center;text-wrap:balance;font:700 96px/1.04 B;letter-spacing:-.01em;color:${text}}
div{width:880px;flex:none;padding:14px 14px 0;border-radius:64px;background:#0E1433}img{display:block;width:100%;border-radius:50px}
</style><h1>${caption}</h1><div><img src="data:image/png;base64,${b64(join(process.env.SCREENS, `${file}.png`))}"></div>`);
  await page.evaluate(() => Promise.all([document.fonts.ready, document.images[0].decode()]));
  await page.screenshot({ path: join(out, `${i + 1}-${file.slice(3)}.png`) });
}
await browser.close();
