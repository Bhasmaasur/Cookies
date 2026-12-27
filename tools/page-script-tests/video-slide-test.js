// YouTube's video, slid down: the page says where its player is and whether a finger is on it, and YouTube's own pull gets
// no moves while the app has the video. Usage: node video-slide-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');

function page(url, { rect = { left: 0, top: 48, width: 400, height: 225 }, more = '' } = {}) {
  const dom = new JSDOM(`<!doctype html><body><div id="player-container-id"><div id="movie_player" class="html5-video-player"><video></video></div><button id="b">x</button></div><p id="text">Text</p>${more}</body>`,
    { runScripts: 'outside-only', url });
  const w = dom.window, d = w.document, posted = [], hears = [];
  w.innerWidth = 400; w.innerHeight = 760;
  w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: (k, f) => hears.push(f) };
  w.eval(script);
  d.getElementById('movie_player').getBoundingClientRect = () => ({ ...rect, right: rect.left + rect.width, bottom: rect.top + rect.height });
  const own = [];
  d.body.addEventListener('touchmove', () => own.push(1), true);
  const touch = (k, el, x, y) => { const e = new w.Event(k, { bubbles: true, cancelable: true }); e.touches = k === 'touchend' ? [] : [{ clientX: x, clientY: y }]; el.dispatchEvent(e); };
  const drag = (el, x, y, dx, dy) => { own.length = 0; touch('touchstart', el, x, y); for (let i = 1; i <= 10; i++) touch('touchmove', el, x + dx * i / 10, y + dy * i / 10); touch('touchend', el); return own.length; };
  return { w, d, drag, vs: () => posted.splice(0).filter((m) => m.t === 'vs'), tell: (m) => hears.forEach((f) => f({ data: m })) };
}
const results = {}, WATCH = 'https://m.youtube.com/watch?v=abc';
{
  const p = page(WATCH), player = p.d.getElementById('movie_player');
  const n = p.drag(player, 200, 100, 0, 200), said = p.vs();
  results.theFingerIsOnThePlayer = said.length === 1 && said[0].d === 1 && said[0].y === 48 && said[0].h === 225 && said[0].vw === 400;
  results.itsOwnPullGetsNoMoves = n === 0;
  results.sidewaysIsThePlayers = p.drag(player, 100, 100, 200, 10) === 10;
  results.upIsThePages = p.drag(player, 100, 200, 0, -120) === 10;
  p.vs(); p.tell('vs:1');
  results.upIsTheAppsWhileTheVideoIsAlone = p.drag(player, 100, 200, 0, -120) === 0;
  results.itSaysWhereItIsAgainThen = p.vs().length >= 1;
  p.tell('vs:0');
  p.vs(); results.aTouchElsewhereSaysNothing = p.drag(p.d.getElementById('text'), 200, 500, 0, 100) === 10 && p.vs().length === 0;
  p.w.close();
}
{
  const p = page(WATCH, { more: '<div role="dialog"><i id="in">Share</i></div>' });
  results.aSheetOverIt = p.drag(p.d.getElementById('in'), 200, 100, 0, 100) === 10 && p.vs().every((m) => !m.w);
  p.w.close();
}
for (const [name, url, o] of [['shortsAreLeftAlone', 'https://m.youtube.com/shorts/abc'], ['otherSitesToo', 'https://video.example/watch?v=abc'],
  ['aPlayerInTheMiddleToo', WATCH, { rect: { left: 40, top: 300, width: 300, height: 170 } }]]) {
  const p = page(url, o);
  results[name] = p.drag(p.d.getElementById('movie_player'), 200, (o ? 350 : 100), 0, 200) === 10 && p.vs().every((m) => !m.w);
  p.w.close();
}
let failed = 0;
for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
process.exit(failed ? 1 : 0);
