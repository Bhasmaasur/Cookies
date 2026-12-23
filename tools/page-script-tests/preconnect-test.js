// Touching a link to another site tells the app (to open that site's connection during the tap).
// Usage: node preconnect-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');
const dom = new JSDOM(`<!doctype html><html><body>
  <a id="out" href="https://other.example/article?id=1"><span id="inner">Read more</span></a>
  <a id="same" href="/next">Next</a>
  <a id="js" href="javascript:void(0)">Menu</a>
  <a id="mail" href="mailto:a@b.c">Mail</a>
  <p id="text">Not a link</p>
</body></html>`, { runScripts: 'outside-only', url: 'https://search.example/?q=x' });
const w = dom.window;
const posted = [];
w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: () => {} };
w.eval(script);
const down = (id) => w.document.getElementById(id).dispatchEvent(new w.MouseEvent('pointerdown', { bubbles: true, composed: true }));
const pcs = () => posted.filter((m) => m.t === 'pc');
const results = {};
down('inner');
results.linkToAnotherSite = pcs().length === 1 && pcs()[0].u === 'https://other.example';
results.onlyTheOrigin = !/article|id=1/.test(JSON.stringify(pcs()));
down('same'); down('js'); down('mail'); down('text');
results.nothingElse = pcs().length === 1;
let failed = 0;
for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
process.exit(failed ? 1 : 0);
