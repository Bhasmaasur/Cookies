// Runs Cookies' page script in a DOM with mocked layout and checks every touch-and-hold case.
const fs = require('fs');
const { JSDOM } = require('jsdom');
const original = fs.readFileSync(process.argv[2], 'utf8');
const trusted = original.replace(/!ev\.isTrusted/g, 'false'); // jsdom can't make trusted events

function page(html, layout, { script = trusted } = {}) {
  const dom = new JSDOM(`<!doctype html><html><head></head><body>${html}</body></html>`,
    { runScripts: 'outside-only', pretendToBeVisual: true, url: 'https://www.britannica.com/place/India' });
  const w = dom.window, d = w.document;
  const posted = [];
  w['_abcdefghij'] = { postMessage: (m) => { const o = JSON.parse(m); if (o.t === 'press') posted.push(o); }, addEventListener: () => {} };
  // layout: id -> [left, top, width, height]; stack: ids top-most first at the press point
  for (const [id, r] of Object.entries(layout.rects)) {
    const el = d.getElementById(id);
    el.getBoundingClientRect = () => ({ left: r[0], top: r[1], width: r[2], height: r[3], right: r[0] + r[2], bottom: r[1] + r[3] });
  }
  d.elementsFromPoint = () => layout.stack.map((id) => d.getElementById(id)).concat([d.body, d.documentElement]);
  w.eval(script);
  const press = (id, prevent) => {
    if (prevent) d.getElementById(id).addEventListener('contextmenu', (e) => e.preventDefault());
    const ev = new w.MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: 150, clientY: 150 });
    d.getElementById(id).dispatchEvent(ev);
    return ev;
  };
  const hold = (id) => {
    const ev = new w.Event('touchstart', { bubbles: true, cancelable: true });
    Object.defineProperty(ev, 'touches', { value: [{ clientX: 150, clientY: 150 }] });
    d.getElementById(id).dispatchEvent(ev);
  };
  return { w, d, posted, press, hold };
}
const IMG = 'https://cdn.britannica.com/42/93542-050/Chariot-Festival-Puri.jpg';
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const results = {};
(async () => {
  // 1. A see-through layer over the photo (typical photo viewer).
  let p = page(`<div id="photo-wrap"><img id="img" src="${IMG}"></div><div id="layer"></div>`,
    { rects: { img: [0, 100, 400, 300], layer: [0, 0, 400, 800], 'photo-wrap': [0, 100, 400, 300] }, stack: ['layer', 'img', 'photo-wrap'] });
  let ev = p.press('layer'); await wait(10);
  results.layerOverPhoto = ev.defaultPrevented && p.posted.length === 1 && p.posted[0].t === 'press' && p.posted[0].s === IMG;

  // 2. Photo drawn as a CSS background.
  p = page(`<div id="bg" style="background-image:url('${IMG}')"></div>`,
    { rects: { bg: [0, 100, 400, 300] }, stack: ['bg'] });
  ev = p.press('bg'); await wait(10);
  results.cssBackground = ev.defaultPrevented && p.posted.length === 1 && p.posted[0].s === IMG;

  // 3. Text over a background picture: text selection must keep working, no menu from us.
  p = page(`<div id="hero" style="background-image:url('${IMG}')"><p id="txt">Daily life in India</p></div>`,
    { rects: { hero: [0, 0, 400, 400], txt: [0, 140, 400, 30] }, stack: ['txt', 'hero'] });
  ev = p.press('txt'); await wait(10);
  results.textStaysSelectable = !ev.defaultPrevented && p.posted.length === 0;

  // 4. Right on the picture, page lets the menu through: the app's own long press handles it.
  p = page(`<img id="img" src="${IMG}">`, { rects: { img: [0, 100, 400, 300] }, stack: ['img'] });
  ev = p.press('img'); await wait(10);
  results.plainImageLeftToApp = !ev.defaultPrevented && p.posted.length === 0;

  // 5. Right on the picture, page blocks the menu: we report it anyway.
  p = page(`<img id="img" src="${IMG}">`, { rects: { img: [0, 100, 400, 300] }, stack: ['img'] });
  p.press('img', true); await wait(10);
  results.blockedMenu = p.posted.length === 1 && p.posted[0].s === IMG;

  // 6. A transparent spacer image laid over the photo.
  p = page(`<img id="img" src="${IMG}"><img id="spacer" src="https://www.britannica.com/img/spacer.gif">`,
    { rects: { img: [0, 100, 400, 300], spacer: [0, 100, 400, 300] }, stack: ['spacer', 'img'] });
  ev = p.press('spacer'); await wait(10);
  results.spacerOverlay = ev.defaultPrevented && p.posted.length === 1 && p.posted[0].s === IMG;

  // 7. pointer-events: none on the photo: it isn't under the finger, so its box is used.
  p = page(`<img id="img" src="${IMG}" style="pointer-events:none"><div id="layer"></div>`,
    { rects: { img: [0, 100, 400, 300], layer: [0, 0, 400, 800] }, stack: ['layer'] });
  ev = p.press('layer'); await wait(10);
  results.pointerEventsNone = ev.defaultPrevented && p.posted.length === 1 && p.posted[0].s === IMG;

  // 8. The page swallows the touch, so no menu ever comes: found after the hold delay.
  p = page(`<img id="img" src="${IMG}"><div id="layer"></div>`,
    { rects: { img: [0, 100, 400, 300], layer: [0, 0, 400, 800] }, stack: ['layer', 'img'] });
  p.hold('layer'); await wait(400);
  const early = p.posted.length;
  await wait(600);
  results.swallowedTouch = early === 0 && p.posted.length === 1 && p.posted[0].s === IMG;

  // 9. A see-through link over a picture card: both the link and the picture.
  p = page(`<div id="card"><img id="img" src="${IMG}"><a id="cover" href="https://www.britannica.com/topic/Rath-Yatra"></a></div>`,
    { rects: { img: [0, 100, 400, 300], cover: [0, 100, 400, 300], card: [0, 100, 400, 300] }, stack: ['cover', 'img', 'card'] });
  p.press('cover'); await wait(10);
  results.linkAndPicture = p.posted.length === 1 && p.posted[0].s === IMG && p.posted[0].h === 'https://www.britannica.com/topic/Rath-Yatra';

  // 10. Page wallpaper (body background) is never offered.
  p = page(`<div id="empty"></div>`, { rects: { empty: [0, 0, 400, 800] }, stack: ['empty'] });
  p.d.body.style.backgroundImage = `url('${IMG}')`;
  ev = p.press('empty'); await wait(10);
  results.noWallpaper = !ev.defaultPrevented && p.posted.length === 0;

  // 11. Events a page makes up itself are ignored.
  p = page(`<img id="img" src="${IMG}"><div id="layer"></div>`,
    { rects: { img: [0, 100, 400, 300], layer: [0, 0, 400, 800] }, stack: ['layer', 'img'] }, { script: original });
  ev = p.press('layer'); await wait(10);
  results.ignoresFakeEvents = !ev.defaultPrevented && p.posted.length === 0;

  console.log(JSON.stringify(results, null, 1));
  process.exit(Object.values(results).every(Boolean) ? 0 : 1);
})();
