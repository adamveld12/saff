// Frames raw/*.png into Play Store screenshots and renders the feature graphic.
const { chromium } = require('playwright'); const path = require('path');
const dir = __dirname; const url = f => 'file://' + path.join(dir, f);
const shots = [
  ['1-home', 'Your apps, in drawers', 'A calm home screen you arrange your way'],
  ['2-drawer', 'Open what you need', 'Tap a drawer to reveal its apps'],
  ['3-customize', 'Make it yours', 'Rows or columns, labels, pinning and widgets'],
  ['4-assistant', 'Just ask', 'On-device help that sets things up'],
  ['5-search', 'Find anything fast', 'Search apps and actions as you type'],
];
(async () => {
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1080, height: 1920 } });
  await p.goto(url('frame.html'));
  for (const [f, h, s] of shots) {
    await p.evaluate(([src, h, s]) => { document.body.innerHTML = `<div class="shot"><h1>${h}</h1><p>${s}</p><div class="phone"><img src="${src}"></div></div>`; }, [url(`raw/${f}.png`), h, s]);
    await p.waitForFunction(() => document.images[0].complete);
    await p.locator('.shot').screenshot({ path: path.join(dir, `${f}.png`) });
  }
  await p.evaluate(src => { document.body.innerHTML = `<div class="feature"><img src="${src}"><div><h1>Saffron</h1><p>A launcher built around drawers<br>and an on-device assistant</p></div></div>`; }, url('../icon/play-store-icon-512.png'));
  await p.waitForFunction(() => document.images[0].complete);
  await p.locator('.feature').screenshot({ path: path.join(dir, 'feature-graphic.png') });
  await b.close();
})();
