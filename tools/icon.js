/* Worldly's icon: its widgets, white tiles on the silk's plum, one see-through and one turned in sienna.
 *
 *     node tools/icon.js [<file.png>]      writes the app's icons, or one 512 px picture of it (needs Playwright and its Chromium)
 *
 * Its units are 512 across what launchers show, about the middle 72 dp of the adaptive icon's 108. It stands where the eye puts its
 * middle, by what each part weighs, not where its box does. The drawing is Budgetwise's way: white that fades to a tint of the ground, one part in the accent,
 * see-through parts behind and a soft shade.
 */
'use strict';
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '..'), RES = path.join(ROOT, 'app/src/main/res');
const PARTS = [ // back to front; turn: degrees and what it turns about
  { fill: 'clear', much: 0.46, d: 'M140 268H202Q244 268 244 310V372Q244 414 202 414H140Q98 414 98 372V310Q98 268 140 268Z' },
  { fill: 'white', d: 'M140 98H202Q244 98 244 140V202Q244 244 202 244H140Q98 244 98 202V140Q98 98 140 98Z' },
  { fill: 'white', d: 'M310 268H372Q414 268 414 310V372Q414 414 372 414H310Q268 414 268 372V310Q268 268 310 268Z' },
  { fill: 'accent', turn: [45, 341, 171], d: 'M311 105H371Q407 105 407 141V201Q407 237 371 237H311Q275 237 275 201V141Q275 105 311 105Z' },
];
const CENTRE = [258.6, 249.1], SIZE = 1; // the mark's middle, and how large it stands
const CLEAR = '#EFB9DC';

const blend = (id, [x1, y1, x2, y2], stops) => `<linearGradient id="${id}" gradientUnits="userSpaceOnUse" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}">${stops.map(([at, c]) => `<stop offset="${at}" stop-color="${c}"/>`).join('')}</linearGradient>`;
const DEFS = `<defs>${blend('ground', [0, 0, 0, 512], [[0, '#4A2A44'], [1, '#0E070B']])}
  ${blend('white', [0, 90, 0, 420], [[0, '#FFFFFF'], [.35, '#FEFDFD'], [.6, '#F9F3F6'], [.82, '#F2E2EA'], [1, '#EBD3DF']])}
  ${blend('accent', [275, 105, 407, 237], [[0, '#FFBE80'], [1, '#D4612B']])}
  <filter id="shade" filterUnits="userSpaceOnUse" x="-60" y="-60" width="640" height="640" color-interpolation-filters="sRGB"><feDropShadow dx="0" dy="13" stdDeviation="13" flood-color="#000" flood-opacity=".4"/></filter></defs>`;
const GROUP = {}; // parts of one light share their shade, so none falls on its neighbour
for (const p of PARTS) (GROUP[p.fill] ||= []).push(p);
const about = ({ turn, size = 1 }) => (turn ? ` transform="rotate(${turn.join(' ')})"` : size !== 1 ? ` transform="translate(256 256) scale(${size}) translate(-256 -256)"` : '');
const MARK = `<g transform="translate(256 256) scale(${SIZE}) translate(${-CENTRE[0]} ${-CENTRE[1]})">${Object.entries(GROUP).map(([fill, parts]) => fill === 'clear'
  ? parts.map((p) => `<path d="${p.d}" fill="${CLEAR}" fill-opacity="${p.much}" fill-rule="evenodd"${about(p)}/>`).join('')
  : `<g${fill === 'lamps' ? '' : ' filter="url(#shade)"'}>${parts.map((p) => `<path d="${p.d}" fill="url(#${fill === 'white' ? 'white' : 'accent'})"${about(p)}/>`).join('')}</g>`).join('')}</g>`;
const GROUND = '<rect x="-128" y="-128" width="768" height="768" fill="url(#ground)"/>';
const SHOWN = [0, 512], WHOLE = [-128, 768];

/** The silhouette for themed icons, on the 108 grid: the see-through parts see-through, as in the icon. */
function silhouette() {
  const k = 72 / 512, two = (n) => +n.toFixed(5);
  const path = ({ fill, much, turn, size = 1, d }) => {
    const p = `<path android:fillColor="#FFFFFFFF"${fill === 'clear' ? ` android:fillAlpha="${Math.max(.3, much)}" android:fillType="evenOdd"` : ''} android:pathData="${d}" />`;
    if (turn) return `<group android:rotation="${turn[0]}" android:pivotX="${turn[1]}" android:pivotY="${turn[2]}">${p}</group>`;
    return size !== 1 ? `<group android:scaleX="${size}" android:scaleY="${size}" android:pivotX="256" android:pivotY="256">${p}</group>` : p;
  };
  const parts = PARTS;
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- The themed icon's silhouette: the widgets, drawn by tools/icon.js -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <group android:translateX="${two(54 - CENTRE[0] * SIZE * k)}" android:translateY="${two(54 - CENTRE[1] * SIZE * k)}" android:scaleX="${two(SIZE * k)}" android:scaleY="${two(SIZE * k)}">
${parts.map((p) => '        ' + path(p)).join('\n')}
    </group>
</vector>
`;
}

(async () => {
  const browser = await chromium.launch(), page = await browser.newPage();
  const shoot = async (file, w, h, inner) => {
    await page.setViewportSize({ width: w, height: h });
    await page.setContent(`<style>html,body{margin:0;background:none}svg{display:block}</style>${inner}`);
    await page.screenshot({ path: file, omitBackground: true });
  };
  const draw = (file, px, { view = SHOWN, mark = true, back = true, round = 0 }) => shoot(file, px, px,
    `<svg width="${px}" height="${px}" viewBox="${view[0]} ${view[0]} ${view[1]} ${view[1]}" style="border-radius:${round * 100}%">${DEFS}${back ? GROUND : ''}${mark ? MARK : ''}</svg>`);
  if (process.argv[2]) await draw(process.argv[2], 512, { round: .22 });
  else {
    for (const [dpi, k] of [['mdpi', 1], ['hdpi', 1.5], ['xhdpi', 2], ['xxhdpi', 3], ['xxxhdpi', 4]]) {
      const to = (name) => path.join(RES, `mipmap-${dpi}`, name + '.png');
      await draw(to('ic_launcher_foreground'), 108 * k, { view: WHOLE, back: false });
      await draw(to('ic_launcher_background'), 108 * k, { view: WHOLE, mark: false });
      await draw(to('ic_launcher'), 48 * k, { round: .22 });
      await draw(to('ic_launcher_round'), 48 * k, { round: .5 });
    }
    await draw(path.join(ROOT, 'assets/icon.png'), 1024, { view: WHOLE });
    fs.writeFileSync(path.join(RES, 'drawable/ic_launcher_monochrome.xml'), silhouette());
  }
  await browser.close();
})();
