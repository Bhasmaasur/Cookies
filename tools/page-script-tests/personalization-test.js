const { JSDOM } = require('jsdom');
const assert = require('node:assert/strict');
const fs = require('fs');
const script = name => fs.readFileSync('../../app/src/main/java/app/cookies/browser/' + name + '.kt','utf8')
  .split('const val SCRIPT = """')[1].split('"""')[0];
const instagram = script('browser/PublicInstagram');
const avatar = script('accounts/ProfilePicture');
function page(url, html) {
  return new JSDOM(html, { url, runScripts: 'outside-only', pretendToBeVisual: true }).window;
}
const grid = '<main><a href="/p/photo/"><img></a></main>';
const banner = '<div id="promo" style="position:fixed">Get the full experience <button>Sign up for Instagram</button></div>';
const ig = 'https://www.instagram.com/indianculture/';
for (const [url, content, hidden] of [
  [ig, grid+banner, true], [ig, banner, false], [ig, grid+'<input type="password">'+banner, false],
  [ig, grid+'<div aria-modal="true">'+banner+'</div>', false],
  [ig, grid+banner.replace('Sign up for Instagram','View post'), false],
  ['https://instagram.com/accounts/login/', grid+banner, false],
  ['https://www.instagram.com.example.org/profile/', grid+banner, false]
]) {
  const w = page(url,content);
  const promo = w.document.getElementById('promo');
  promo.getBoundingClientRect = () => ({height:142,width:w.innerWidth,bottom:w.innerHeight});
  w.eval(instagram);
  assert.equal(promo.style.display==='none',hidden);
  if(content.includes(grid)) assert.equal(w.document.querySelector('main a').getAttribute('href'),'/p/photo/');
  w.close();
}
for (const [label, expected, at = 'a/test=s96'] of [
  ['Google Account (Test@Example.org)', 'test@example.org'],
  ['Google Account (Test@Example.org)', 'test@example.org', 'ogw/test=s64-c-mo'],
  ['Google Account', undefined], ['Google Account (a@example.org b@example.org)', undefined],
]) {
  const w = page('https://myaccount.google.com/', '<button aria-label="'+label+'"><img src="https://lh3.googleusercontent.com/'+at+'"></button>');
  const img = w.document.querySelector('img');
  Object.defineProperties(img,{ complete:{value:true},naturalWidth:{value:96},naturalHeight:{value:96} });
  img.getClientRects = () => [{}];
  w.HTMLCanvasElement.prototype.getContext = () => { throw Error('cross-origin'); };
  const profile = w.eval(avatar);
  assert.equal(profile?.email,expected);
  if (expected) assert.equal(profile.picture,img.src);
  w.document.body.insertAdjacentHTML('beforeend','<input type=password>');
  assert.equal(w.eval(avatar), null);
  w.close();
}
console.log('Instagram and provider photo page tests passed');
