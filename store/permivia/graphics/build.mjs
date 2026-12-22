// Builds every Play graphic for Permivia: icon, feature graphic and phone screenshots in both languages.
// First: ./gradlew :apps:permivia:testDebugUnitTest --tests '*StoreScreens'   Then: node store/permivia/graphics/build.mjs
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const app = join(here, '../../../apps/permivia');
const { chromium } = createRequire(import.meta.url)('playwright');
const b64 = p => readFileSync(p).toString('base64');
const YELLOW = '#FFCB05', BLACK = '#1A1E22', ASPHALT = '#2A3036';
const css = `@font-face{font-family:O;font-weight:100 900;src:url(data:font/ttf;base64,${b64(join(app, 'src/main/res/font/overpass.ttf'))})}
*{box-sizing:border-box;margin:0}body{overflow:hidden;font-family:O;font-weight:760}`;
// The same drawing as ic_launcher_foreground.xml.
const sign = `<path fill="${YELLOW}" d="M50.5,23.5a5,5 0 0 1 7,0l27,27a5,5 0 0 1 0,7l-27,27a5,5 0 0 1 -7,0l-27,-27a5,5 0 0 1 0,-7z"/>
<g fill="none" stroke="${BLACK}" stroke-linejoin="round" stroke-linecap="round"><path stroke-width="2.6" d="M54,29.5L78.5,54L54,78.5L29.5,54z"/><path stroke-width="5.6" d="M45,54.5l6.5,6.5l12,-13"/></g>`;

const browser = await chromium.launch();
async function render(file, width, height, html) {
  const page = await browser.newPage({ viewport: { width, height } });
  await page.setContent(`<!doctype html><meta charset="utf-8"><style>${css}</style>${html}`);
  await page.evaluate(() => Promise.all([document.fonts.ready, ...[...document.images].map(i => i.decode())]));
  mkdirSync(dirname(join(here, file)), { recursive: true });
  await page.screenshot({ path: join(here, file) });
  await page.close();
}

await render('icon-512.png', 512, 512, `<body style="background:${ASPHALT}"><svg width="512" height="512" viewBox="18 18 72 72">${sign}</svg>`);

const slogans = { 'en-US': ['Practice for your<br>permit test.', 'California. English or Spanish.'], 'es-US': ['Practique para su<br>examen de permiso.', 'California. En español o inglés.'] };
for (const [locale, [title, line]] of Object.entries(slogans)) {
  await render(`${locale}/feature-graphic-1024x500.png`, 1024, 500, `<body style="background:${ASPHALT};color:#fff">
<style>i{position:absolute;bottom:52px;height:14px;width:96px;background:${YELLOW}}</style>
<svg style="position:absolute;right:-6px;top:22px" width="380" height="380" viewBox="18 18 72 72">${sign}</svg>
<h1 style="position:absolute;left:72px;top:${locale === 'en-US' ? 104 : 108}px;font-size:${locale === 'en-US' ? 66 : 58}px;line-height:1.02;font-weight:800;letter-spacing:-.01em">${title}</h1>
<p style="position:absolute;left:74px;top:${locale === 'en-US' ? 262 : 250}px;font-size:32px;font-weight:600">${line}</p>
${Array.from({ length: 7 }, (_, n) => `<i style="left:${-24 + n * 160}px"></i>`).join('')}`);
}

const shots = {
  'en-US': ['en', { question: 'See why, right after you answer', practice: 'Know what you still have to learn', mock: 'Take a full mock test', signs: 'Learn the road signs' }],
  'es-US': ['es', { question: 'Vea el porqué al responder', practice: 'Sepa qué le falta aprender', mock: 'Haga un simulacro completo', signs: 'Aprenda las señales' }],
};
for (const [locale, [language, captions]] of Object.entries(shots)) {
  for (const [i, [screen, caption]] of Object.entries(captions).entries()) {
    const [ground, text] = i % 2 ? [ASPHALT, '#fff'] : [YELLOW, BLACK];
    await render(`${locale}/${i + 1}-${screen}.png`, 1080, 1920, `<body style="background:${ground};display:flex;flex-direction:column;align-items:center">
<h1 style="flex:none;height:370px;padding:20px 80px 0;display:flex;align-items:center;text-align:center;text-wrap:balance;font-size:88px;line-height:1.05;letter-spacing:-.01em;color:${text}">${caption}</h1>
<div style="width:880px;flex:none;padding:14px 14px 0;border-radius:64px 64px 0 0;background:#0B0D0F"><img style="display:block;width:100%;border-radius:50px 50px 0 0" src="data:image/png;base64,${b64(join(app, `build/store/${language}/${screen}.png`))}"></div>`);
  }
}
await browser.close();
