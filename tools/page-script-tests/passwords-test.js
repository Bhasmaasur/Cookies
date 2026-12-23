// Runs Cookies' page script (with the password manager's part on) in jsdom and checks what it
// reports and fills on sign-in, sign-up, change-password and two-step forms.
// Usage: node passwords-test.js ../../app/build/cookies-page-script-passwords.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');

function page(html, { url = 'https://shop.example.com/login', hidden = [] } = {}) {
  const dom = new JSDOM(`<!doctype html><html><head></head><body>${html}</body></html>`,
    { runScripts: 'outside-only', pretendToBeVisual: true, url });
  const w = dom.window, d = w.document;
  const posted = [];
  const listeners = [];
  w['_abcdefghij'] = {
    postMessage: (m) => { const o = JSON.parse(m); if (String(o.t).startsWith('pw')) posted.push(o); },
    addEventListener: (type, fn) => { if (type === 'message') listeners.push(fn); },
  };
  // jsdom has no layout: everything is 200x40 unless listed as hidden.
  w.HTMLElement.prototype.getBoundingClientRect = function () {
    const off = hidden.includes(this.id) || !this.isConnected;
    return { left: 0, top: 0, width: off ? 0 : 200, height: off ? 0 : 40, right: off ? 0 : 200, bottom: off ? 0 : 40 };
  };
  w.eval(script);
  const $ = (id) => d.getElementById(id);
  const focus = (id) => { $(id).focus(); $(id).dispatchEvent(new w.FocusEvent('focusin', { bubbles: true, composed: true })); };
  const blur = (id) => { $(id).dispatchEvent(new w.FocusEvent('focusout', { bubbles: true, composed: true })); };
  const send = (msg) => listeners.forEach((fn) => fn({ data: msg }));
  const type = (id, v) => { $(id).value = v; $(id).dispatchEvent(new w.Event('input', { bubbles: true })); };
  const submit = (id) => $(id).dispatchEvent(new w.Event('submit', { bubbles: true, cancelable: true }));
  const click = (id) => $(id).dispatchEvent(new w.MouseEvent('click', { bubbles: true, cancelable: true }));
  return { w, d, $, posted, focus, blur, send, type, submit, click, last: () => posted[posted.length - 1] };
}
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const results = {};
const SIGN_IN = `<form id="f" action="/session" method="post">
  <input id="email" type="email" name="email" autocomplete="username">
  <input id="pw" type="password" name="password" autocomplete="current-password">
  <button id="show" type="button" aria-label="Show password">👁</button>
  <button id="go" type="submit">Sign in</button></form>`;

(async () => {
  // 1. Sign-in form: which field has focus, and when it loses it.
  let p = page(SIGN_IN);
  p.focus('email');
  results.focusUserReported = p.last().t === 'pwf' && p.last().k === 'user';
  p.focus('pw');
  results.focusPasswordReported = p.last().t === 'pwf' && p.last().k === 'pass';
  p.blur('pw');
  results.blurReported = p.last().t === 'pwb';

  // 2. Filling a saved password fills both fields, the way frameworks notice (React keeps its own
  // value setter on the element; the page must still get the value and the input event).
  p = page(SIGN_IN);
  const events = [];
  let reactSaw = null;
  Object.defineProperty(p.$('email'), 'value', {
    configurable: true,
    get() { return p.w.HTMLInputElement.prototype.__lookupGetter__('value').call(this); },
    set(v) { reactSaw = v; p.w.HTMLInputElement.prototype.__lookupSetter__('value').call(this, v); },
  });
  p.$('email').addEventListener('input', () => events.push('email:input'));
  p.$('email').addEventListener('change', () => events.push('email:change'));
  p.$('pw').addEventListener('input', () => events.push('pw:input'));
  p.focus('email');
  p.send('pwfill:' + JSON.stringify({ u: 'ana@example.com', p: 'hunter2!' }));
  results.fillsUserAndPassword = p.$('email').value === 'ana@example.com' && p.$('pw').value === 'hunter2!';
  results.fillFiresInputAndChange = events.includes('email:input') && events.includes('email:change') && events.includes('pw:input');
  results.fillBypassesPageSetter = reactSaw === null; // the native setter was used, as React needs

  // 3. Nothing is ever filled without the app asking, and other messages are ignored.
  p = page(SIGN_IN);
  p.focus('pw');
  p.send('pwfill:not json');
  p.send('css:body{}');
  results.noFillWithoutAsking = p.$('email').value === '' && p.$('pw').value === '';

  // 4. Sign-up: the password field is a new one; "Suggest strong password" fills it and the
  // confirmation, never the email.
  p = page(`<form id="f"><input id="email" type="email" name="email">
    <input id="pw" type="password" name="password" autocomplete="new-password">
    <input id="pw2" type="password" name="confirm_password">
    <button id="go" type="submit">Create account</button></form>`);
  p.focus('pw');
  results.signUpIsNew = p.last().k === 'new';
  p.send('pwgen:' + JSON.stringify({ p: 'Gen-erated.Pass9' }));
  results.generatedFillsBoth = p.$('pw').value === 'Gen-erated.Pass9' && p.$('pw2').value === 'Gen-erated.Pass9' && p.$('email').value === '';

  // 5. Change password: the current one isn't new and isn't overwritten by a generated one.
  p = page(`<form id="f"><input id="cur" type="password" name="current_password">
    <input id="n1" type="password" name="new_password"><input id="n2" type="password" name="new_password_confirm">
    <button id="go" type="submit">Save</button></form>`);
  p.focus('cur');
  const curKind = p.last().k;
  p.focus('n1');
  const newKind = p.last().k;
  results.changePasswordKinds = curKind === 'pass' && newKind === 'new';
  p.type('cur', 'old-secret');
  p.send('pwgen:' + JSON.stringify({ p: 'Brand-New.Pass7' }));
  results.changeKeepsCurrent = p.$('cur').value === 'old-secret' && p.$('n1').value === 'Brand-New.Pass7' && p.$('n2').value === 'Brand-New.Pass7';
  p.submit('f');
  results.changeReportsNewPassword = p.last().t === 'pws' && p.last().p === 'Brand-New.Pass7' && p.last().n === 1 && p.last().o === 'old-secret';

  // 6. A search box on a page without passwords is left alone.
  p = page(`<form><input id="q" type="text" name="q" placeholder="Search"></form>`, { url: 'https://news.example.com/' });
  p.focus('q');
  results.searchBoxIgnored = p.posted.length === 0;

  // 7. Sending the form reports it; the form going away means it worked.
  p = page(SIGN_IN);
  p.type('email', 'ana@example.com'); p.type('pw', 'hunter2!');
  p.submit('f');
  const sent = p.last();
  results.submitReported = sent.t === 'pws' && sent.u === 'ana@example.com' && sent.p === 'hunter2!' && sent.n === 0;
  p.$('f').remove();
  await wait(2700);
  results.goneMeansOk = p.last().t === 'pwok';

  // 8. Wrong password: the form stays ("pwstay"), never "pwok"…
  p = page(SIGN_IN);
  p.type('email', 'ana@example.com'); p.type('pw', 'wrong');
  p.submit('f');
  await wait(2700);
  results.wrongPasswordStays = p.last().t === 'pwstay';
  await wait(1500);
  results.noOkWhileStaying = !p.posted.some((m) => m.t === 'pwok');
  // …unless it was just slow: the form goes away a few seconds later.
  p.$('f').remove();
  await wait(1200);
  results.slowSignInOk = p.last().t === 'pwok';

  // 9. Leaving the page while it was being checked says so.
  p = page(SIGN_IN);
  p.type('email', 'a@b.co'); p.type('pw', 'pw-123');
  p.submit('f');
  p.w.dispatchEvent(new p.w.Event('pagehide'));
  results.pagehideWhileChecking = p.last().t === 'pwgo';
  // …but just leaving a half-filled form reports nothing.
  p = page(SIGN_IN);
  p.type('email', 'a@b.co'); p.type('pw', 'pw-123');
  p.w.dispatchEvent(new p.w.Event('pagehide'));
  results.abandonedFormSilent = p.posted.length === 0;

  // 10. Script sign-in without a form: the "Log in" button counts, "Show password" doesn't.
  p = page(`<div id="box"><input id="user" type="text" name="username"><input id="pw" type="password">
    <span id="eye" role="button" aria-label="Show password">👁</span><div id="btn" role="button">Log in</div></div>`);
  p.type('user', 'ben'); p.type('pw', 's3cret');
  p.click('eye');
  results.showPasswordNotASend = !p.posted.some((m) => m.t === 'pws');
  p.click('btn');
  results.scriptSignInReported = p.last().t === 'pws' && p.last().u === 'ben' && p.last().p === 's3cret';

  // 11. The "Show password" button inside a real form isn't a send either.
  p = page(SIGN_IN);
  p.type('email', 'ana@example.com'); p.type('pw', 'hunter2!');
  p.click('show');
  results.eyeButtonInFormNotASend = !p.posted.some((m) => m.t === 'pws');

  // 12. Two-step sign-in (Google, Microsoft): the first step reports the username only.
  p = page(`<div id="step"><input id="id" type="email" name="identifier"><button id="next" type="button">Next</button></div>`,
    { url: 'https://accounts.google.com/v3/signin/identifier' });
  p.focus('id');
  results.twoStepUserFocus = p.last().t === 'pwf' && p.last().k === 'user';
  p.type('id', 'ana@gmail.com');
  p.click('next');
  results.twoStepUsernameReported = p.last().t === 'pwu' && p.last().u === 'ana@gmail.com';
  // Filling on that first step puts the username in.
  p.send('pwfill:' + JSON.stringify({ u: 'ana@gmail.com', p: 'x' }));
  results.twoStepFillUser = p.$('id').value === 'ana@gmail.com';

  // 13. A hidden trap password field (bots fill those) isn't filled.
  p = page(`<form id="f"><input id="email" type="email" name="email"><input id="trap" type="password" name="pw_hp">
    <input id="pw" type="password" name="password"><button type="submit">Sign in</button></form>`, { hidden: ['trap'] });
  p.focus('pw');
  p.send('pwfill:' + JSON.stringify({ u: 'ana@example.com', p: 'hunter2!' }));
  results.hiddenTrapNotFilled = p.$('trap').value === '' && p.$('pw').value === 'hunter2!' && p.$('email').value === 'ana@example.com';

  // 14. The same send twice (the Enter key, then the form's submit) is reported once.
  p = page(SIGN_IN);
  p.type('email', 'ana@example.com'); p.type('pw', 'hunter2!');
  p.$('pw').dispatchEvent(new p.w.KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
  p.submit('f');
  results.reportedOnce = p.posted.filter((m) => m.t === 'pws').length === 1;

  const failed = Object.entries(results).filter(([, ok]) => !ok);
  for (const [k, ok] of Object.entries(results)) console.log((ok ? 'PASS ' : 'FAIL ') + k);
  console.log(`${Object.keys(results).length - failed.length}/${Object.keys(results).length} passed`);
  process.exit(failed.length ? 1 : 0);
})();
