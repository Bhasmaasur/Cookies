// A protected site (banking): Cookies' page script changes nothing on it, hides nothing and reports nothing of it,
// except to the password manager. And everywhere: forms with a password, card or code are never copied.
// Usage: node banking-test.js ../../app/build
const fs = require('fs');
const path = require('path');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(path.join(process.argv[2], 'cookies-page-script-bank.js'), 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const results = {};
const FNS = ['fetch', 'AudioContext'];

function page(url, html) {
  const posted = [];
  let own;
  const dom = new JSDOM(`<!doctype html><html><body>${html}</body></html>`, {
    runScripts: 'dangerously', url, pretendToBeVisual: true,
    beforeParse(w) {
      w.fetch = function fetch() { return Promise.resolve(); };
      w.AudioContext = function AudioContext() {};
      w.HTMLFormElement.prototype.submit = function submit() {};
      own = { fetch: w.fetch, AudioContext: w.AudioContext, submit: w.HTMLFormElement.prototype.submit, play: w.HTMLMediaElement.prototype.play, toString: w.Function.prototype.toString };
      w['_abcdefghij'] = { postMessage: (m) => posted.push(JSON.parse(m)), addEventListener: () => {} };
      w.eval(script);
    },
  });
  const w = dom.window;
  const same = () => w.fetch === own.fetch && w.AudioContext === own.AudioContext && w.HTMLFormElement.prototype.submit === own.submit &&
    w.HTMLMediaElement.prototype.play === own.play && w.Function.prototype.toString === own.toString && !w.navigator.globalPrivacyControl;
  const send = (f) => f.dispatchEvent(new w.Event('submit', { bubbles: true, cancelable: true }));
  return { w, d: w.document, posted, same, send };
}
const SIGNIN = '<form id="f" method="post" action="/login"><input name="user" value="me"><input type="password" name="pw" value="hunter2"></form>';

(async () => {
  {
    const p = page('https://netbanking.bank.example/login', SIGNIN + '<form id="g" method="post" action="/transfer"><input name="to" value="alex"><input name="amount" value="900"></form><video src="https://netbanking.bank.example/a.mp4"></video><div class="ad-banner sponsor">x</div>');
    await wait(900);
    results.nothingChanged = p.same();
    p.send(p.d.getElementById('g'));
    await wait(50);
    results.transferNotCopied = !p.posted.some((m) => m.t === 'form');
    results.nothingReported = !p.posted.some((m) => ['form', 'media', 'mp', 'g', 'css', 'aw', 'view'].includes(m.t));
    p.send(p.d.getElementById('f'));
    await wait(50);
    results.passwordManagerStillWorks = p.posted.some((m) => m.t === 'pws' && m.u === 'me' && m.p === 'hunter2');
    results.passwordOnlyToTheManager = p.posted.filter((m) => JSON.stringify(m).includes('hunter2')).every((m) => m.t === 'pws');
    if (!results.nothingReported) console.log(p.posted);
  }
  {
    const p = page('https://shop.example/', SIGNIN +
      '<form id="card" method="post" action="/pay"><input autocomplete="cc-number" name="n" value="4111111111111111"></form>' +
      '<form id="cvv" method="post" action="/pay"><input name="card_cvv" value="123"></form>' +
      '<form id="otp" method="post" action="/otp"><input autocomplete="one-time-code" name="c" value="998877"></form>' +
      '<form id="dl" method="post" action="/get"><input name="file" value="7"></form>');
    for (const id of ['f', 'card', 'cvv', 'otp', 'dl']) p.send(p.d.getElementById(id));
    await wait(50);
    const forms = p.posted.filter((m) => m.t === 'form');
    results.downloadFormsStillWork = forms.length === 1 && forms[0].b === 'file=7';
    results.noCardOrCodeCopied = !/4111|123|998877/.test(JSON.stringify(p.posted.filter((m) => m.t !== 'pws')));
    results.passwordNotInAForm = !JSON.stringify(forms).includes('hunter2');
    results.elsewhereThePartsAreOn = !p.same();
  }
  let ok = 0;
  for (const [k, v] of Object.entries(results)) { console.log(v ? 'PASS' : 'FAIL', k); if (v) ok++; }
  console.log(`${ok}/${Object.keys(results).length} passed`);
  process.exit(ok === Object.keys(results).length ? 0 : 1);
})();
