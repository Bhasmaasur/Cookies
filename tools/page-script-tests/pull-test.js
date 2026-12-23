// Pull to refresh: the page tells the app when a touch starts in a box it scrolls that isn't at its
// top, and when it keeps pulls at its top for itself (CSS overscroll-behavior), as maps and chats do.
// Usage: node pull-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');

function page(html, css) {
  const dom = new JSDOM(`<!doctype html><html><head><style>${css || ''}</style></head><body>${html}</body></html>`,
    { runScripts: 'outside-only', url: 'https://app.example/' });
  const w = dom.window;
  const posted = [];
  w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: () => {} };
  w.eval(script);
  const touch = (el) => el.dispatchEvent(new w.Event('touchstart', { bubbles: true }));
  return { w, d: w.document, posted, touch, tu: () => posted.filter((m) => m.t === 'tu') };
}

const results = {};

// An ordinary page: nothing kept, nothing scrolled.
{
  const p = page('<p id="x">Hello</p>');
  p.touch(p.d.getElementById('x'));
  const tu = p.tu();
  results.ordinaryPageAllowsPull = tu.length === 1 && tu[0].v === 0 && tu[0].o === 0;
  p.touch(p.d.getElementById('x'));
  results.onlyWhenSomethingChanges = p.tu().length === 1;
}

// A page that keeps pulls for itself.
{
  const p = page('<p id="x">Map</p>', 'html { overscroll-behavior-y: none; }');
  p.touch(p.d.getElementById('x'));
  const tu = p.tu();
  results.overscrollNoneKeepsThePull = tu.length === 1 && tu[0].o === 1;
}
{
  const p = page('<p id="x">Chat</p>', 'body { overscroll-behavior: contain; }');
  p.touch(p.d.getElementById('x'));
  results.containOnBodyToo = p.tu().length === 1 && p.tu()[0].o === 1;
}

// A box the page scrolls by itself, scrolled down.
{
  const p = page('<div id="box" style="overflow-y:auto;height:100px"><div id="in" style="height:1000px">x</div></div>');
  const box = p.d.getElementById('box');
  Object.defineProperty(box, 'scrollHeight', { value: 1000 });
  Object.defineProperty(box, 'clientHeight', { value: 100 });
  box.scrollTop = 300;
  p.touch(p.d.getElementById('in'));
  const tu = p.tu();
  results.scrolledInnerBoxKeepsThePull = tu.length === 1 && tu[0].v === 1 && tu[0].o === 0;
}

let failed = 0;
for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
process.exit(failed ? 1 : 0);
