// The filter lists' rules that go by text and by what's around an element: they hide what they mean, and nothing around it.
// Usage: node hiding-test.js ../../app/build/cookies-page-script-guard.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const assert = require('node:assert/strict');
const script = fs.readFileSync(process.argv[2], 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
/** What's hidden (by id) of a page with [html] once [rules] have been sent to it. */
async function hidden(html, rules) {
  const heard = [];
  const dom = new JSDOM(`<!doctype html><html><body>${html}</body></html>`, { runScripts: 'dangerously', url: 'https://news.example/', pretendToBeVisual: true, beforeParse(w) {
    const name = /var BRIDGE = "([^"]+)"/.exec(script)[1];
    w[name] = { postMessage: () => {}, addEventListener: (t, f) => heard.push(f) };
    w.eval(script);
  } });
  heard.forEach((f) => { try { f({ data: 'proc:' + JSON.stringify(rules) }); } catch (e) {} });
  await wait(200);
  const out = [...dom.window.document.querySelectorAll('[id]')].filter((e) => e.style.display === 'none').map((e) => e.id);
  dom.window.close();
  return out;
}
const NEWS = `<div class="app" id="app"><div id="wrap">
  <div class="list" id="list"><h2 id="h">Top stories</h2><p id="p1">Adani and the court</p><p id="p2">Rain</p>
    <div class="slot" id="slot"><div id="div-gpt-ad-1">x</div></div></div>
  <div class="box" id="box"><span id="s">Tired of too many ads?</span></div>
  <h2 id="pr">Promoted</h2><div id="after">Buy this</div><div id="fine">News</div>
  <section id="sec"><b id="b">Advertisement</b></section></div></div>`;
(async () => {
  // Read as ".app > div div[class]" and "one up", this one took the whole front page of The Times of India away.
  assert.deepEqual(await hidden(NEWS, ['.app > div div[class]:not([id="no"]) > div[id^="div-gpt-ad"]:upward(1)']), ['slot']);
  assert.deepEqual(await hidden(NEWS, ['h2:has-text(/Promoted/) + div']), ['after']);
  assert.deepEqual(await hidden(NEWS, ['h2:has-text(/Promoted/)']), ['pr']);
  assert.deepEqual(await hidden(NEWS, ['div[id]:has(> span:has-text(Tired of too many ads?))']), ['box']);
  assert.deepEqual(await hidden(NEWS, ['#sec > :has-text(/^Advertisement$/)']), ['b']);
  assert.deepEqual(await hidden(NEWS, ['.list > p:not(:has-text(Rain))']), ['p1']);
  assert.deepEqual(await hidden(NEWS, ['b:has-text(/^Advert/):upward(section)']), ['sec']);
  assert.deepEqual(await hidden(NEWS, [':matches-path(/^\\/$/) #fine']), ['fine']);
  assert.deepEqual(await hidden(NEWS, [':matches-path(/shop/) #fine']), []);
  assert.deepEqual(await hidden(NEWS, ['p:has-text(/Rain \\(/)', 'p[title=")("]:has-text(x)', 'p:has(']), []);
  console.log('PASS hidesWhatItMeans');
  process.exit(0);
})().catch((e) => { console.error('FAIL', e); process.exit(1); });
