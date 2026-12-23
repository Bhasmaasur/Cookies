// Loads Cookies' start-of-page script into a DOM, with a stand-in for the app's message bridge,
// and checks that the page reports its classes/ids once each and applies CSS the app sends back.
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');
const dom = new JSDOM(`<!doctype html><html><head></head><body><div id="sponsor" class="ad-banner card"><span class="card">x</span></div></body></html>`,
  { runScripts: 'outside-only', pretendToBeVisual: true, url: 'https://news.example.com/a' });
const w = dom.window;
const posted = [];
const listeners = [];
const listener = (m) => listeners.forEach((fn) => fn(m));
w['_abcdefghij'] = {
  postMessage: (m) => posted.push(JSON.parse(m)),
  addEventListener: (t, fn) => { if (t === 'message') listeners.push(fn); },
};
// jsdom lacks adoptedStyleSheets/CSSStyleSheet.replaceSync: the script falls back to a <style>.
w.eval(script);
setTimeout(() => {
  const css = posted.find(m => m.t === 'css');
  const g = posted.filter(m => m.t === 'g');
  const classes = g.flatMap(m => m.c), ids = g.flatMap(m => m.i);
  const ok1 = !!css && css.h === 'news.example.com';
  const ok2 = classes.includes('ad-banner') && classes.includes('card') && ids.includes('sponsor');
  const ok3 = classes.filter(c => c === 'card').length === 1; // each once
  // The app answers with CSS for what matched.
  listener({ data: 'css:.ad-banner{display:none!important}\n' });
  const hidden = w.getComputedStyle(w.document.getElementById('sponsor')).display === 'none';
  // New nodes added later are reported too, and old ones aren't sent again.
  const before = posted.length;
  const el = w.document.createElement('div'); el.className = 'late-ad card'; el.id = 'late';
  w.document.body.appendChild(el);
  setTimeout(() => {
    const more = posted.slice(before).filter(m => m.t === 'g');
    const lc = more.flatMap(m => m.c), li = more.flatMap(m => m.i);
    const ok4 = lc.includes('late-ad') && !lc.includes('card') && li.includes('late');
    // Class changes on existing elements are reported.
    const b2 = posted.length;
    w.document.querySelector('span').className = 'card switched';
    setTimeout(() => {
      const ok5 = posted.slice(b2).filter(m => m.t === 'g').flatMap(m => m.c).includes('switched');
      const results = { cssRequest: ok1, reportsClassesAndIds: ok2, eachOnce: ok3, appliesReturnedCss: hidden, reportsAddedNodes: ok4, reportsClassChanges: ok5 };
      console.log(JSON.stringify(results));
      process.exit(Object.values(results).every(Boolean) ? 0 : 1);
    }, 120);
  }, 120);
}, 120);
