// YouTube with Shields up, in a simulated page (jsdom): the scriptlets uBO's lists run on YouTube
// (as Cookies builds them from the bundled lists), Chrome's autoplay rule, and the fingerprint guard.
// Usage: node youtube-test.js ../../app/build   (after ./gradlew testDebugUnitTest)
const fs = require('fs');
const path = require('path');
const { JSDOM } = require('jsdom');
const build = process.argv[2];
const pageScript = fs.readFileSync(path.join(build, 'cookies-page-script.js'), 'utf8');
const ytM = fs.readFileSync(path.join(build, 'cookies-scriptlets-m.youtube.com.js'), 'utf8');
const ytWww = fs.readFileSync(path.join(build, 'cookies-scriptlets-www.youtube.com.js'), 'utf8');

function page(url, { prepare } = {}) {
  const dom = new JSDOM('<!doctype html><html><head></head><body></body></html>',
    { runScripts: 'outside-only', pretendToBeVisual: true, url });
  const w = dom.window;
  require('./like-chrome.js')(w);
  if (prepare) prepare(w);
  return w;
}
const results = {};
const fetched = [];
function mockFetch(w) {
  w.Response = Response;
  w.fetch = (input, init) => {
    const u = typeof input === 'string' ? input : input.url;
    const r = /videoplayback/.test(u)
      ? new Response(new Uint8Array([0, 0, 0, 24, 102, 116, 121, 112]), { headers: { 'content-type': 'application/vnd.yt-ump' } })
      : new Response(JSON.stringify({ playerResponse: { adPlacements: [1], streamingData: { formats: [1] } } }), { headers: { 'content-type': 'application/json' } });
    fetched.push(r);
    return Promise.resolve(r);
  };
}

(async () => {
  // ---------------------------------------------------------------- m.youtube.com's scriptlets
  let w = page('https://m.youtube.com/watch?v=abc', { prepare: mockFetch });
  w.eval(ytM);
  results.pageCountsAsVisible = w.document.visibilityState === 'visible';
  w.eval('var ytInitialPlayerResponse = {videoDetails: {videoId: "abc"}, streamingData: {formats: [{itag: 18}]}, adPlacements: [{ad: 1}], playerAds: [1], adSlots: [1]};');
  const ipr = w.eval('ytInitialPlayerResponse');
  results.adsRemovedFromPlayer = ipr.adPlacements === undefined && ipr.playerAds === undefined && ipr.adSlots === undefined;
  results.videoKeptInPlayer = ipr.streamingData && ipr.streamingData.formats[0].itag === 18 && ipr.videoDetails.videoId === 'abc';
  const parsed = w.JSON.parse('{"playerResponse":{"adPlacements":[1],"streamingData":{"formats":[1]}},"adSlots":[2]}');
  results.jsonAdsPruned = parsed.playerResponse.adPlacements === undefined && parsed.adSlots === undefined;
  results.jsonVideoKept = Array.isArray(parsed.playerResponse.streamingData.formats);
  const vp = await w.fetch('https://rr3---sn-x.googlevideo.com/videoplayback?id=1&ump=1', { method: 'POST' });
  results.videoRequestsUntouched = vp === fetched[fetched.length - 1];
  let bg = 0, normal = 0;
  w.document.addEventListener('visibilitychange', function () { /* bgmobile pause */ bg++; });
  w.document.addEventListener('visibilitychange', function () { normal++; });
  w.document.dispatchEvent(new w.Event('visibilitychange'));
  results.backgroundPauseDefused = bg === 0 && normal === 1;

  // ---------------------------------------------------------------- www.youtube.com's scriptlets
  w = page('https://www.youtube.com/watch?v=abc', { prepare: mockFetch });
  w.eval(ytWww);
  w.eval('var ytInitialPlayerResponse = {streamingData: {formats: [1]}, adPlacements: [1]};');
  results.desktopAdsRemoved = w.eval('ytInitialPlayerResponse').adPlacements === undefined && !!w.eval('ytInitialPlayerResponse').streamingData;
  const pr = await w.fetch('https://www.youtube.com/youtubei/v1/player?prettyPrint=false', { method: 'POST' });
  const pj = await pr.json();
  results.desktopPlayerFetchPruned = pj.playerResponse.adPlacements === undefined && !!pj.playerResponse.streamingData;
  const vp2 = await w.fetch('https://rr1---sn-x.googlevideo.com/videoplayback?id=2', { method: 'POST' });
  results.desktopVideoRequestsUntouched = vp2 === fetched[fetched.length - 1];
  results.desktopVisibilityUntouched = w.document.visibilityState === 'visible';

  // ---------------------------------------------------------------- autoplay as Chrome allows it
  const media = (w) => {
    const ua = { hasBeenActive: false, isActive: false };
    Object.defineProperty(w.navigator, 'userActivation', { value: ua, configurable: true });
    // Made inside the page, so they belong to its JavaScript world, as a browser's own functions do.
    w.eval(`HTMLMediaElement.prototype.play = function play() { this.__played = true; return Promise.resolve(); };
      HTMLMediaElement.prototype.pause = function pause() { this.__paused = true; };
      window.AudioContext = class AudioContext { constructor() { this.state = 'running'; } suspend() { this.state = 'suspended'; return Promise.resolve(); } };`);
    w.__ua = ua;
  };
  w = page('https://m.youtube.com/watch?v=abc', { prepare: media });
  w.eval(pageScript);
  const v = w.document.createElement('video');
  w.document.body.appendChild(v);
  v.muted = true;
  await v.play();
  results.mutedAutoplayAllowed = v.__played === true;
  const loud = w.document.createElement('video');
  w.document.body.appendChild(loud);
  let rejected = null;
  try { await loud.play(); } catch (e) { rejected = e; }
  results.soundWaitsForATap = !loud.__played && rejected && rejected.name === 'NotAllowedError';
  Object.defineProperty(loud, 'paused', { value: false, configurable: true });
  loud.dispatchEvent(new w.Event('play'));
  results.autoplayWithSoundStopped = loud.__paused === true;
  results.audioContextWaits = new w.AudioContext().state === 'suspended';
  w.__ua.hasBeenActive = true;
  const after = w.document.createElement('video');
  w.document.body.appendChild(after);
  await after.play();
  results.soundAfterTapAllowed = after.__played === true && new w.AudioContext().state === 'running';
  results.playLooksNative = w.Function.prototype.toString.call(w.HTMLMediaElement.prototype.play) === 'function play() { this.__played = true; return Promise.resolve(); }' &&
    w.HTMLMediaElement.prototype.play.name === 'play' && w.HTMLMediaElement.prototype.play.toString() === w.Function.prototype.toString.call(w.HTMLMediaElement.prototype.play);
  results.toStringLooksNative = w.Function.prototype.toString.toString() === 'function toString() { [native code] }' &&
    w.Function.prototype.toString.name === 'toString';
  let threw = false;
  try { w.Function.prototype.toString.call({}); } catch (e) { threw = e instanceof w.TypeError || e.name === 'TypeError'; }
  results.toStringStillThrowsOnNonFunctions = threw;

  // ---------------------------------------------------------------- fingerprint guard
  const canvas = (w) => {
    w.eval(`window.CanvasRenderingContext2D = function CanvasRenderingContext2D() {};
      CanvasRenderingContext2D.prototype.getImageData = Math.max; // any built-in function`);
    w.__orig = w.CanvasRenderingContext2D.prototype.getImageData;
    w.__origHc = Object.getOwnPropertyDescriptor(w.Navigator.prototype, 'hardwareConcurrency').get;
  };
  w = page('https://news.example.com/', { prepare: canvas });
  w.eval(pageScript);
  const g = w.CanvasRenderingContext2D.prototype.getImageData;
  results.guardOnElsewhere = g !== w.__orig && w.navigator.hardwareConcurrency === 8;
  results.guardLooksNative = w.Function.prototype.toString.call(g) === w.Function.prototype.toString.call(w.__orig) &&
    g.name === w.__orig.name && g.length === w.__orig.length &&
    w.Function.prototype.toString.call(Object.getOwnPropertyDescriptor(w.Navigator.prototype, 'hardwareConcurrency').get) ===
      w.Function.prototype.toString.call(w.__origHc) && w.eval('getImageData => 0') !== null &&
    w.eval('CanvasRenderingContext2D.prototype.getImageData.toString()') === 'function max() { [native code] }';
  w = page('https://m.youtube.com/watch?v=abc', { prepare: canvas });
  w.eval(pageScript);
  results.guardOffOnYouTube = w.CanvasRenderingContext2D.prototype.getImageData === w.__orig;

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(2); });
