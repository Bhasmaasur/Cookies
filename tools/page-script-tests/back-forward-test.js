// Back and Forward (PageScripts), in jsdom: the page reports where you are, says hello again when
// Back brings it back as it was, and returns you to your place when Back had to rebuild it.
// Usage: node back-forward-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

function page({ manual = false } = {}) {
  const dom = new JSDOM('<!doctype html><html><body></body></html>', { runScripts: 'outside-only', url: 'https://news.example/list', pretendToBeVisual: true });
  const w = dom.window;
  const posted = [], listeners = [];
  w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: (t, fn) => { if (t === 'message') listeners.push(fn); } };
  let y = 0, height = 1000;
  Object.defineProperty(w, 'scrollY', { get: () => y, configurable: true });
  Object.defineProperty(w, 'pageYOffset', { get: () => y, configurable: true });
  Object.defineProperty(w, 'innerHeight', { get: () => 800, configurable: true });
  Object.defineProperty(w.document.documentElement, 'scrollHeight', { get: () => height, configurable: true });
  w.scrollTo = (x, ny) => { y = Math.min(ny, Math.max(0, height - 800)); w.dispatchEvent(new w.Event('scroll')); };
  if (manual) w.history.scrollRestoration = 'manual';
  w.eval(script);
  return {
    w, posted, tell: (m) => listeners.forEach((fn) => fn({ data: m })),
    scroll(ny) { y = ny; w.dispatchEvent(new w.Event('scroll')); },
    grow(h) { height = h; }, at: () => y,
  };
}
const results = {};
(async () => {
  let p = page();
  results.helloWithAddress = p.posted.some((m) => m.t === 'hi' && m.u === 'https://news.example/list' && !m.r);
  p.grow(10000);
  p.scroll(500); p.scroll(1500); p.scroll(3000);
  await wait(450);
  const reports = p.posted.filter((m) => m.t === 'sy');
  results.reportsWhereYouAre = reports.length === 1 && reports[0].y === 3000 && reports[0].u === 'https://news.example/list';
  p.scroll(3010);
  await wait(450);
  results.smallMovesNotReported = p.posted.filter((m) => m.t === 'sy').length === 1;
  p.scroll(4200);
  p.w.dispatchEvent(new p.w.Event('pagehide'));
  results.reportsWhenLeaving = p.posted.filter((m) => m.t === 'sy').pop().y === 4200;
  const shown = new p.w.Event('pageshow'); shown.persisted = true;
  p.w.dispatchEvent(shown);
  results.helloAgainWhenKept = p.posted.filter((m) => m.t === 'hi').pop().r === 1;

  // Back had to rebuild the page: it starts short and grows as the site loads its list.
  p = page();
  p.tell('scrollto:4200');
  await wait(400);
  results.waitsForThePageToGrow = p.at() === 0;
  p.grow(3000); await wait(300);
  results.notHalfway = p.at() === 0;
  p.grow(12000); await wait(300);
  results.backToYourPlace = p.at() === 4200;
  // Pictures loading above push the place down: it's kept.
  p.scroll(4500); await wait(300);
  results.keptWhileSettling = p.at() === 4200;
  await wait(1700);
  p.scroll(100); await wait(300);
  results.thenLeftToYou = p.at() === 100;

  // You start scrolling before the page is ready: you win.
  p = page();
  p.tell('scrollto:4200');
  p.w.dispatchEvent(new p.w.Event('touchstart'));
  p.grow(12000); await wait(400);
  results.yourScrollWins = p.at() === 0;

  // A site that keeps its own places (scrollRestoration "manual") and puts you back is left to it.
  p = page({ manual: true });
  p.grow(12000);
  p.tell('scrollto:4200');
  p.scroll(3000); await wait(400);
  results.siteDoesItItself = p.at() === 3000;
  // The same kind of site, rebuilt by Back, that doesn't (YouTube after a reload): you're taken back.
  p = page({ manual: true });
  p.grow(12000);
  p.tell('scrollto:4200'); await wait(400);
  results.manualSiteThatForgets = p.at() === 4200;

  // A web app: tapping a video changes the address without a new page; Back draws the list again
  // at the top. You're returned to where you tapped.
  p = page({ manual: true });
  p.grow(20000);
  p.scroll(6400);
  p.w.dispatchEvent(new p.w.Event('pointerdown'));
  p.scroll(0); // the site jumps to the top before it changes the address
  p.w.history.pushState({}, '', '/watch?v=abc');
  p.scroll(900); // down the video page a little
  p.w.history.back(); await wait(30);
  results.webAppBackKnowsTheAddress = p.w.location.href === 'https://news.example/list';
  p.grow(1200); p.scroll(0); // the site draws the list again, short at first
  await wait(300);
  results.webAppWaitsForTheList = p.at() === 0;
  p.grow(20000); await wait(400);
  results.webAppBackToWhereYouTapped = p.at() === 6400;
  // Forward again: the video page's own place.
  await wait(1700);
  p.w.history.forward(); await wait(30);
  p.scroll(0); await wait(400);
  results.webAppForwardToo = p.at() === 900;
  // Only the #part changing (a jump link) is the browser's business.
  p = page();
  p.grow(20000);
  p.scroll(5000);
  p.w.history.pushState({}, '', '/list#comments');
  p.scroll(8000);
  p.w.history.back(); await wait(400);
  results.hashChangesLeftAlone = p.at() === 8000;
  // pushState's text still reads as the browser's own.
  results.pushStateLooksNative = String(p.w.History.prototype.pushState).indexOf('[native code]') > 0;

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(2); });
