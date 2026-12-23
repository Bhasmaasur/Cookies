// Media that plays (PageScripts), in jsdom: what's playing and its controls, background play keeping
// a page "in sight" while it plays with sound, the floating window's layout, and the sources a player
// plays from, found by what the server says they are.
// Usage: node media-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const withBg = fs.readFileSync(process.argv[2], 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

function page(script, { responses = {}, visual = false } = {}) {
  const dom = new JSDOM('<!doctype html><html><head><title>Song — Artist</title></head><body><div id="player"><video id="v" poster="/poster.jpg"></video></div></body></html>',
    { runScripts: 'outside-only', url: 'https://videos.example/watch?id=1', pretendToBeVisual: visual });
  const w = dom.window;
  const posted = [], listeners = [];
  w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: (t, fn) => { if (t === 'message') listeners.push(fn); } };
  // jsdom plays nothing: the media element's state is played by hand.
  const P = w.HTMLMediaElement.prototype;
  const st = new WeakMap();
  const s = (el) => { if (!st.has(el)) st.set(el, { paused: true, t: 0, muted: false, vol: 1, keys: null }); return st.get(el); };
  Object.defineProperty(P, 'paused', { get() { return s(this).paused; }, configurable: true });
  Object.defineProperty(P, 'ended', { get() { return false; }, configurable: true });
  Object.defineProperty(P, 'muted', { get() { return s(this).muted; }, set(v) { s(this).muted = v; }, configurable: true });
  Object.defineProperty(P, 'volume', { get() { return s(this).vol; }, configurable: true });
  Object.defineProperty(P, 'duration', { get() { return 200; }, configurable: true });
  Object.defineProperty(P, 'currentTime', { get() { return s(this).t; }, set(v) { s(this).t = v; }, configurable: true });
  Object.defineProperty(P, 'currentSrc', { get() { return 'https://cdn.example/media/abc'; }, configurable: true });
  Object.defineProperty(P, 'mediaKeys', { get() { return s(this).keys; }, configurable: true });
  Object.defineProperty(w.HTMLVideoElement.prototype, 'videoWidth', { get() { return 1280; }, configurable: true });
  Object.defineProperty(w.HTMLVideoElement.prototype, 'videoHeight', { get() { return 720; }, configurable: true });
  P.play = function () { s(this).paused = false; this.dispatchEvent(new w.Event('play')); this.dispatchEvent(new w.Event('playing')); return Promise.resolve(); };
  P.pause = function () { s(this).paused = true; this.dispatchEvent(new w.Event('pause')); };
  // A site's Media Session, which jsdom lacks.
  w.MediaSession = function () {};
  w.MediaSession.prototype.setActionHandler = function () {};
  const ms = new w.MediaSession();
  ms.metadata = { title: 'Song', artist: 'Artist', artwork: [{ src: '/small.jpg' }, { src: '/big.jpg' }] };
  Object.defineProperty(w.navigator, 'mediaSession', { value: ms, configurable: true });
  // A page that has been tapped (so sound may play).
  Object.defineProperty(w.navigator, 'userActivation', { value: { hasBeenActive: true }, configurable: true });
  // The network: fetch() and XMLHttpRequest answer from [responses].
  w.fetch = (u) => {
    const r = responses[u] || { type: 'text/html', body: '' };
    const res = { url: u, type: 'basic', headers: { get: (k) => (k.toLowerCase() === 'content-type' ? r.type : k.toLowerCase() === 'content-length' ? String((r.body || '').length) : null) },
      clone() { return { text: () => Promise.resolve(r.body || '') }; } };
    return Promise.resolve(res);
  };
  function FakeXHR() { this.readyState = 0; this.ls = []; this.responseType = ''; }
  FakeXHR.prototype.open = function (m, u) { this.u = u; };
  FakeXHR.prototype.addEventListener = function (t, fn) { if (t === 'readystatechange') this.ls.push(fn); };
  FakeXHR.prototype.getResponseHeader = function (k) { return k.toLowerCase() === 'content-type' ? (responses[this.u] || {}).type : null; };
  FakeXHR.prototype.send = function () {
    const self = this;
    setTimeout(() => {
      self.responseURL = self.u; self.readyState = 2; self.ls.forEach((f) => f());
      self.responseText = (responses[self.u] || {}).body || ''; self.readyState = 4; self.ls.forEach((f) => f());
    }, 5);
  };
  w.XMLHttpRequest = FakeXHR;
  w.scrollTo = () => {};
  w.HTMLElement.prototype.scrollIntoView = function () {};
  const origFetch = w.fetch;
  // jsdom implements the getter in Node. Read it from the page in both measurements.
  const hiddenText = () => w.Function.prototype.toString.call(Object.getOwnPropertyDescriptor(w.Document.prototype, 'hidden').get);
  const originalHidden = hiddenText();
  w.eval(script);
  return { w, posted, origFetch, hiddenText, originalHidden, tell: (m) => listeners.forEach((fn) => fn({ data: m })), v: w.document.getElementById('v'), last: (t) => posted.filter((m) => m.t === t).pop() };
}

const results = {};
(async () => {
  let p = page(withBg);
  await p.v.play();
  let mp = p.last('mp');
  results.reportsPlaying = !!mp && mp.s === 1 && mp.v === 1 && mp.a === 1 && mp.w === 1280 && mp.h === 720;
  results.usesSitesMetadata = mp.ti === 'Song' && mp.ar === 'Artist' && mp.art === 'https://videos.example/big.jpg';
  results.namesItsSource = mp.u === 'https://cdn.example/media/abc' && p.posted.some((m) => m.t === 'media' && m.u === 'https://cdn.example/media/abc');
  p.tell('mc:pause');
  results.pauseFromTheApp = p.v.paused && p.last('mp').s === 0;
  p.tell('mc:play');
  results.playFromTheApp = !p.v.paused && p.last('mp').s === 1;
  p.v.currentTime = 50;
  p.tell('mc:seek:10');
  results.skipsForward = p.v.currentTime === 60;
  p.tell('mc:seek:-100');
  results.notBeforeTheStart = p.v.currentTime === 0;
  p.tell('mc:to:42.5');
  results.seeksTo = p.v.currentTime === 42.5;

  // Previous and next: the site's own buttons, when it has them.
  let nexts = 0;
  p.w.navigator.mediaSession.setActionHandler('nexttrack', () => { nexts++; });
  p.v.dispatchEvent(new p.w.Event('ratechange'));
  results.knowsTheSiteHasNext = p.last('mp').n === 1;
  p.tell('mc:next');
  results.nextGoesToTheSite = nexts === 1;

  // Background play: while it plays with sound, the page is told it's in sight, and isn't told otherwise.
  results.pageThinksItsVisible = p.w.document.hidden === false && p.w.document.visibilityState === 'visible';
  let heard = 0;
  p.w.document.addEventListener('visibilitychange', () => { heard++; });
  p.w.document.dispatchEvent(new p.w.Event('visibilitychange', { bubbles: true }));
  results.leavingIsKeptFromIt = heard === 0;
  p.v.pause();
  await wait(300);
  results.pausedPageSeesTheTruth = p.w.document.hidden === true;
  p.w.document.dispatchEvent(new p.w.Event('visibilitychange', { bubbles: true }));
  results.andHearsIt = heard === 1;
  p.v.muted = true; await p.v.play(); await wait(300);
  results.mutedVideoGetsNoBackgroundPlay = p.w.document.hidden === true;
  results.hiddenGetterRetainsOriginalText = p.hiddenText() === p.originalHidden;

  // Background playback is built in. Silent or idle pages retain normal visibility.
  let q = page(withBg);
  results.idlePageKeepsItsVisibility = q.w.document.hidden === true;
  await q.v.play();
  results.playbackIsBuiltIn = q.w.document.hidden === false && q.last('mp').s === 1;
  q.v.pause();

  // The floating window: the page says where its video is (in CSS pixels), and changes nothing else.
  p = page(withBg);
  p.v.getBoundingClientRect = () => ({ left: 0, top: 48, width: 400, height: 225, right: 400, bottom: 273 });
  await p.v.play();
  p.tell('mc:rect');
  let mr = p.last('mr');
  results.rectOfThePlayingVideo = !!mr && mr.x === 0 && mr.y === 48 && mr.w === 400 && mr.h === 225 && mr.f === 0 && mr.vw > 0;
  results.pageLeftAsItWas = !p.v.hasAttribute('style') && !p.w.document.getElementById('player').hasAttribute('style');
  // Scrolled away: brought into view first.
  let scrolled = false, top = -900;
  p.v.scrollIntoView = () => { scrolled = true; top = 0; };
  p.v.getBoundingClientRect = () => ({ left: 0, top, width: 400, height: 225, right: 400, bottom: top + 225 });
  p.tell('mc:rect');
  results.scrolledIntoViewFirst = scrolled && p.last('mr').y === 0;
  // Nothing playing here (the player is in a frame): the biggest player on the page.
  p = page(withBg);
  const frame = p.w.document.createElement('iframe'); p.w.document.body.appendChild(frame);
  frame.getBoundingClientRect = () => ({ left: 10, top: 100, width: 380, height: 214, right: 390, bottom: 314 });
  p.v.getBoundingClientRect = () => ({ left: 0, top: 0, width: 50, height: 30, right: 50, bottom: 30 });
  p.tell('mc:rect');
  mr = p.last('mr');
  results.biggestPlayerWhenNothingPlaysHere = !!mr && mr.x === 10 && mr.y === 100 && mr.w === 380;

  // Protected (DRM) media: controls yes, sources no.
  p = page(withBg);
  Object.defineProperty(p.v, 'mediaKeys', { get: () => ({}), configurable: true });
  await p.v.play();
  results.protectedReported = p.last('mp').x === 1;
  results.protectedSourceNotOffered = !p.posted.some((m) => m.t === 'media');

  // A player in a shadow root: its events never reach the document; play() is still seen.
  p = page(withBg);
  const host = p.w.document.createElement('div'); p.w.document.body.appendChild(host);
  const root = host.attachShadow({ mode: 'open' });
  const sv = p.w.document.createElement('audio'); root.appendChild(sv);
  const before = p.posted.filter((m) => m.t === 'mp').length;
  await sv.play();
  const after = p.posted.filter((m) => m.t === 'mp');
  results.shadowPlayerSeen = after.length > before && after[after.length - 1].v === 0;

  // Sources by what the server says, whatever the address.
  p = page(withBg, { responses: {
    'https://cdn.example/play?id=7': { type: 'application/vnd.apple.mpegURL', body: '#EXTM3U' },
    'https://cdn.example/manifest': { type: 'application/dash+xml', body: '<MPD>' },
    'https://cdn.example/v.mp4?bytestart=0&byteend=9999&sig=x': { type: 'video/mp4' },
    'https://cdn.example/seg-12.m4s': { type: 'video/mp4' },
    'https://cdn.example/list.txt': { type: 'text/plain', body: '#EXTM3U\n#EXT-X-STREAM-INF' },
    'https://cdn.example/xhr?id=9': { type: 'application/x-mpegurl', body: '#EXTM3U' },
    'https://cdn.example/page.html': { type: 'text/html', body: '<p>' },
  } });
  ['https://cdn.example/play?id=7', 'https://cdn.example/manifest', 'https://cdn.example/v.mp4?bytestart=0&byteend=9999&sig=x',
    'https://cdn.example/seg-12.m4s', 'https://cdn.example/list.txt', 'https://cdn.example/page.html'].forEach((u) => p.w.fetch(u));
  const x = new p.w.XMLHttpRequest(); x.open('GET', 'https://cdn.example/xhr?id=9'); x.send();
  await wait(60);
  const found = p.posted.filter((m) => m.t === 'media');
  const has = (u, k) => found.some((m) => m.u === u && m.k === k && m.s === 1);
  results.hlsWithoutAName = has('https://cdn.example/play?id=7', 'hls');
  results.dashByType = has('https://cdn.example/manifest', 'dash');
  results.wholeFileNotAPiece = has('https://cdn.example/v.mp4?sig=x', 'video');
  results.piecesOfAStreamSkipped = !found.some((m) => m.u.indexOf('seg-12') > 0);
  results.playlistByItsText = has('https://cdn.example/list.txt', 'hls');
  results.xhrToo = has('https://cdn.example/xhr?id=9', 'hls');
  results.pagesIgnored = !found.some((m) => m.u.indexOf('page.html') > 0);
  const fts = p.w.Function.prototype.toString;
  results.fetchWrappedUnseen = p.w.fetch !== p.origFetch && fts.call(p.w.fetch) === fts.call(p.origFetch);

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(2); });
