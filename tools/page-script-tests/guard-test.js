// The phone's own network is closed to pages, what identifies a phone is blurred, and the app hears of what a page keeps at the bottom.
// Usage: node guard-test.js ../../app/build/cookies-page-script-guard.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const assert = require('node:assert/strict');
const script = fs.readFileSync(process.argv[2], 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
function page(url, html = '<p>x</p>', before = () => {}) {
  const posted = [], sockets = [];
  const dom = new JSDOM(`<!doctype html><html><body>${html}</body></html>`, { runScripts: 'dangerously', url, pretendToBeVisual: true, beforeParse(w) {
    w.WebSocket = class WebSocket { constructor(u, p) { this.url = u; sockets.push([String(u), p]); } }; w.WebSocket.OPEN = 1;
    w.WebGLRenderingContext = class WebGLRenderingContext { getParameter(p) { return p === 37446 ? 'ANGLE (Qualcomm, Adreno (TM) 740, OpenGL ES 3.2)' : p === 37445 ? 'Qualcomm' : 7; } readPixels(x, y, a, b, f, t, d) { d.fill(100); } };
    Object.defineProperty(w.Navigator.prototype, 'connection', { get() { return {}; }, configurable: true, enumerable: true });
    w.Navigator.prototype.getBattery = function getBattery() {};
    before(w);
    const name = /var BRIDGE = "([^"]+)"/.exec(script)[1];
    w[name] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: () => {} };
    w.eval(script);
  } });
  return { w: dom.window, posted, sockets };
}
(async () => {
  {
    const p = page('https://news.example/');
    new p.w.WebSocket('ws://127.0.0.1:9222/x'); new p.w.WebSocket('wss://192.168.1.1/'); new p.w.WebSocket('ws://[::1]:80/'); new p.w.WebSocket('ws://router.lan/');
    new p.w.WebSocket('wss://live.news.example/feed', 'chat'); new (p.w.WebSocket.prototype.constructor)('ws://localhost/');
    assert.deepEqual(p.sockets.map((s) => s[0]), ['wss://home.invalid/', 'wss://home.invalid/', 'wss://home.invalid/', 'wss://home.invalid/', 'wss://live.news.example/feed', 'wss://home.invalid/']);
    assert.equal(p.sockets[4][1], 'chat');
    assert.equal(p.w.WebSocket.OPEN, 1);
    assert.equal('connection' in p.w.navigator, false);
    assert.equal('getBattery' in p.w.navigator, false);
    const gl = new p.w.WebGLRenderingContext();
    assert.equal(gl.getParameter(37446), 'ANGLE (Qualcomm, Adreno (TM) 650, OpenGL ES 3.2)');
    assert.equal(gl.getParameter(37445), 'Qualcomm'); assert.equal(gl.getParameter(1), 7);
    const big = new p.w.Uint8Array(40000), one = new p.w.Uint8Array(4);
    gl.readPixels(0, 0, 100, 100, 0, 0, big); gl.readPixels(0, 0, 1, 1, 0, 0, one);
    assert.ok(big.some((v) => v !== 100), 'a picture is blurred'); assert.ok(one.every((v) => v === 100), 'a single pixel is exact');
    console.log('PASS homeAndPhone');
  }
  {
    const p = page('http://192.168.1.1/admin'); new p.w.WebSocket('ws://192.168.1.1/live');
    assert.equal(p.sockets[0][0], 'ws://192.168.1.1/live');
    const m = page('https://www.google.com/maps/@1,2'); const g = new m.w.WebGLRenderingContext(), d = new m.w.Uint8Array(40000); g.readPixels(0, 0, 100, 100, 0, 0, d);
    assert.ok(d.every((v) => v === 100), 'maps stay exact');
    console.log('PASS exceptions');
  }
  // What lies at the bottom of the screen.
  const bottom = async (style, inner, tall = 5000) => {
    const p = page('https://news.example/a', `<div id="x" style="${style}">${inner}</div>`, (w) => {
      Object.defineProperty(w.HTMLElement.prototype, 'scrollHeight', { get() { return tall; }, configurable: true });
      Object.defineProperty(w.Element.prototype, 'scrollHeight', { get() { return tall; }, configurable: true });
      w.Document.prototype.elementFromPoint = function () { return this.getElementById('x'); };
      w.Element.prototype.getBoundingClientRect = function () { const h = /height:(\d+)/.exec(this.getAttribute('style') || ''); const v = h ? +h[1] : 50; return { height: v, width: 400, top: w.innerHeight - v, bottom: w.innerHeight, left: 0, right: 400 }; };
    });
    Object.defineProperty(p.w.document, 'scrollingElement', { value: p.w.document.documentElement });
    await wait(2600);
    const said = p.posted.filter((m) => m.t === 'bb'); p.w.close();
    return said.length ? said[said.length - 1].v : null;
  };
  const got = await Promise.all([
    bottom('position:static', 'text'), bottom('position:fixed;height:56px', '<button>Home</button>'), bottom('position:fixed;height:760px', 'background'),
    bottom('position:sticky;bottom:0;height:60px', 'Buy'), bottom('position:sticky;top:0;height:60px', 'Heading'), bottom('position:static', 'short page', 700),
  ]);
  assert.deepEqual(got, [0, 1, 0, 1, 0, 1]);
  // A page that's built after it opened is short at first: once it's long, it runs on under the bar.
  {
    let tall = 700;
    const p = page('https://app.example/a', '<div id="x">text</div>', (w) => {
      Object.defineProperty(w.Element.prototype, 'scrollHeight', { get() { return tall; }, configurable: true });
      w.Document.prototype.elementFromPoint = function () { return this.getElementById('x'); };
    });
    Object.defineProperty(p.w.document, 'scrollingElement', { value: p.w.document.documentElement });
    await wait(2500);
    const said = () => p.posted.filter((m) => m.t === 'bb').map((m) => m.v);
    assert.deepEqual(said(), [1]);
    tall = 850; p.w.document.body.appendChild(p.w.document.createElement('p')); await wait(900);
    assert.deepEqual(said(), [1], 'hardly longer than the screen');
    tall = 5000; p.w.document.body.appendChild(p.w.document.createElement('p')); await wait(900);
    assert.deepEqual(said(), [1], 'not before it stays that way');
    await wait(1400);
    assert.deepEqual(said(), [1, 0]);
    p.w.close();
  }
  // YouTube: its lists have a row of buttons at the bottom, its videos don't. The page doesn't load anew in between.
  {
    const p = page('https://m.youtube.com/', '<div id="x" style="position:fixed;height:52px"><a href="/">Home</a></div><div id="y">text</div>', (w) => {
      Object.defineProperty(w.Element.prototype, 'scrollHeight', { get() { return 5000; }, configurable: true });
      w.Document.prototype.elementFromPoint = function () { return this.getElementById('x') || this.getElementById('y'); };
      w.Element.prototype.getBoundingClientRect = function () { return { height: 52, width: w.innerWidth, top: w.innerHeight - 52, bottom: w.innerHeight, left: 0, right: w.innerWidth }; };
    });
    Object.defineProperty(p.w.document, 'scrollingElement', { value: p.w.document.documentElement });
    const said = () => p.posted.filter((m) => m.t === 'bb').map((m) => m.v);
    await wait(1200);
    assert.deepEqual(said(), [1]);
    p.w.history.pushState({}, '', '/watch?v=1'); const row = p.w.document.getElementById('x'); row.remove(); await wait(2300);
    assert.deepEqual(said(), [1, 0], 'the video runs to the edge of the screen');
    p.w.history.pushState({}, '', '/'); p.w.document.body.appendChild(row); await wait(1100);
    assert.deepEqual(said(), [1, 0, 1], 'and the buttons can be reached');
    p.w.close();
  }
  console.log('PASS theBottomOfThePage');
  process.exit(0);
})().catch((e) => { console.error('FAIL', e); process.exit(1); });
