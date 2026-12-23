// Sites that check the browser before letting you in (Reddit, ChatGPT, Claude) and sign-in pages: every function stays the browser's own.
// Elsewhere, what Cookies wraps must still read as the browser's own. And Brave Search's own ad box.
// Usage: node checking-sites-test.js ../../app/build
const fs = require('fs');
const path = require('path');
const { JSDOM } = require('jsdom');
const dir = process.argv[2];
const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const results = {};

function page(url, script, html = '<p>x</p>', css = '') {
  let before, after, posted = [];
  const dom = new JSDOM(`<!doctype html><html><head><style>${css}</style></head><body>${html}</body></html>`, {
    runScripts: 'dangerously', url, pretendToBeVisual: true,
    beforeParse(w) {
      // What jsdom lacks and a phone has.
      w.fetch = function fetch() { return Promise.resolve(); };
      w.AudioContext = function AudioContext() {};
      w.URL.createObjectURL = function createObjectURL() { return 'blob:x'; };
      w.URL.revokeObjectURL = function revokeObjectURL() {};
      w.CanvasRenderingContext2D = function CanvasRenderingContext2D() {};
      w.CanvasRenderingContext2D.prototype.getImageData = function getImageData() {};
      w.AudioBuffer = function AudioBuffer() {};
      w.AudioBuffer.prototype.getChannelData = function getChannelData() { return []; };
      w.MediaSession = function MediaSession() {};
      w.MediaSession.prototype.setActionHandler = function setActionHandler() {};
      Object.defineProperty(w.Navigator.prototype, 'deviceMemory', { get: function deviceMemory() { return 4; }, configurable: true, enumerable: true });
      before = snapshot(w);
      w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: () => {} };
      w.eval(script);
      after = snapshot(w);
    },
  });
  return { w: dom.window, d: dom.window.document, before, after, posted };
}
// Every property of the window and of every built-in, and what it is.
function snapshot(w) {
  const m = new Map();
  const take = (name, o) => { for (const k of Reflect.ownKeys(o)) { let d; try { d = Object.getOwnPropertyDescriptor(o, k); } catch (e) { continue; } m.set(name + '.' + String(k), d); } };
  take('window', w);
  for (const k of Object.getOwnPropertyNames(w)) {
    let v; try { v = Object.getOwnPropertyDescriptor(w, k).value; } catch (e) { continue; }
    if (typeof v === 'function') { take(k, v); if (v.prototype) take(k + '.prototype', v.prototype); }
  }
  return m;
}
const changed = (p) => { const out = []; for (const [k, d] of p.after) { const b = p.before.get(k); if (!b || !Object.is(b.value, d.value) || b.get !== d.get || b.set !== d.set) out.push(k); } for (const k of p.before.keys()) if (!p.after.has(k)) out.push('-' + k); return out; };

(async () => {
  const script = read('cookies-page-script-walls.js');
  for (const url of ['https://www.reddit.com/search/?q=phone', 'https://old.reddit.com/', 'https://challenges.cloudflare.com/x', 'https://www.google.com/recaptcha/api2/anchor',
    'https://claude.ai/login', 'https://chatgpt.com/', 'https://auth.openai.com/log-in', 'https://accounts.google.com/v3/signin/identifier', 'https://appleid.apple.com/auth/authorize']) {
    const c = changed(page(url, script));
    results['untouched ' + url] = c.length === 0;
    if (c.length) console.log(url, c);
  }
  {
    const p = page('https://news.example/', script);
    const c = changed(p).filter((k) => !/^window\._/.test(k));
    results.elsewhereThePartsAreOn = c.includes('HTMLFormElement.prototype.submit') && c.includes('window.fetch') && c.includes('HTMLMediaElement.prototype.play');
    // Seen from the page, each changed function reads exactly as the one it wraps.
    const str = p.w.Function.prototype.toString;
    const odd = c.filter((k) => { const a = p.after.get(k), b = p.before.get(k); const f = (d) => d && (d.value || d.get); return typeof f(a) === 'function' && f(b) && (str.call(f(a)) !== str.call(f(b)) || f(a).name !== f(b).name || f(a).length !== f(b).length); });
    results.wrappedOnesReadAsNative = odd.length === 0;
    if (odd.length) console.log('odd', odd);
    // A form a page sends by itself is still noted for downloads, and still sent.
    p.d.body.innerHTML = '<form method="post" action="/get"><input name="id" value="7"></form>';
    let sent = 0; p.w.addEventListener('error', () => {});
    try { p.d.forms[0].submit(); sent++; } catch (e) { sent++; }
    results.formsStillNoted = sent === 1 && p.posted.some((m) => m.t === 'form' && m.b === 'id=7');
  }

  // Brave Search: the box goes, whatever its classes; results, menus and suggestions stay.
  const brave = read('cookies-scriptlets-brave.js');
  const RESULTS = '<main id="results">' + '<div class="snippet"><a href="https://brave.com/download/"><div>Get Brave Browser</div></a><p>Download the Brave browser for free, for every phone and computer you own.</p></div>'.repeat(6) + '</main>';
  {
    const p = page('https://search.brave.com/search?q=hey', brave, `${RESULTS}
      <div id="wrap" class="svelte-1x"><div id="box" style="position:fixed;bottom:0"><div><img><div><div>Get Brave Browser</div><div>Browse privately with Brave.</div></div><button aria-label="Close"></button></div>
      <a href="https://brave.com/download"><svg></svg><span>Get Brave</span></a></div></div>
      <div id="menu" style="position:absolute"><form><input></form><a href="#">Get Brave</a></div>
      <ul id="sug" role="listbox" style="position:absolute"><li><button>Get Brave</button></li></ul>`);
    await wait(150);
    const gone = (id) => p.w.getComputedStyle(p.d.getElementById(id)).display === 'none';
    results.braveBoxGoes = gone('box');
    results.braveRestStays = !gone('results') && !gone('menu') && !gone('sug') && [...p.d.querySelectorAll('.snippet')].every((e) => p.w.getComputedStyle(e).display !== 'none');
    // One that slides in later.
    const e = p.d.createElement('div'); e.id = 'late'; e.setAttribute('style', 'position:fixed'); e.innerHTML = '<h3>Get Brave Browser</h3><button>Get Brave</button>'; p.d.body.appendChild(e);
    await wait(200);
    results.braveBoxComingLater = gone('late');
  }

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})();
