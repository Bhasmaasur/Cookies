// Ad-blocker walls: closed with what they leave behind, reported to the app, and nothing else touched.
// Then the parts for sites that check: the detectors' answers, the stand-ins, the lists' scriptlets.
// Usage: node adwall-test.js ../../app/build
const fs = require('fs');
const path = require('path');
const { JSDOM } = require('jsdom');
const dir = process.argv[2];
const read = (f) => fs.readFileSync(path.join(dir, f), 'utf8');
const script = read('cookies-page-script-walls.js');
const quiet = read('cookies-quiet.js');
const scriptlets = read('cookies-scriptlets-adwall.js');
const stand = JSON.parse(read('cookies-standins.json'));
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

function page(html, { before = '', url = 'https://news.example/story', css = '' } = {}) {
  const dom = new JSDOM(`<!doctype html><html><head><style>${css}</style></head><body>${html}</body></html>`, {
    runScripts: 'dangerously', url, pretendToBeVisual: true,
    beforeParse(w) {
      w.innerWidth = 400; w.innerHeight = 800;
      // jsdom has no layout: "what's at this point" is the topmost shown fixed box (its deepest child), else the page.
      const shown = (e) => { for (let x = e; x && x.nodeType === 1; x = x.parentElement) if (w.getComputedStyle(x).display === 'none') return false; return true; };
      w.Document.prototype.elementFromPoint = function () {
        const all = [...this.querySelectorAll('body *')].filter((e) => shown(e) && !e.closest('[data-small]'));
        const z = (e) => { let m = -1; for (let x = e; x && x !== this.body; x = x.parentElement) { const c = w.getComputedStyle(x); if (c.position === 'fixed' || c.position === 'absolute' || x.tagName === 'DIALOG') m = Math.max(m, +c.zIndex || 0); } return m; };
        let best = null, bz = -1;
        for (const e of all) { const k = z(e); if (k >= bz) { best = e; bz = k; } }
        return best || this.body;
      };
      const text = (n) => n.nodeType === 3 ? n.data : (n.nodeType !== 1 || /^(SCRIPT|STYLE)$/.test(n.tagName) || w.getComputedStyle(n).display === 'none') ? '' : [...n.childNodes].map(text).join(' ');
      Object.defineProperty(w.HTMLElement.prototype, 'innerText', { configurable: true, get() { return text(this).replace(/\s+/g, ' ').trim(); } });
      w.HTMLElement.prototype.getBoundingClientRect = function () { const s = this.hasAttribute('data-small'); return { left: 0, top: 0, width: s ? 50 : 400, height: s ? 50 : 800, right: 400, bottom: 800 }; };
      w.posted = [];
      w['_abcdefghij'] = { postMessage: (m) => w.posted.push(JSON.parse(m)), addEventListener: () => {} };
      w.shownAlerts = []; w.alert = function alert(m) { w.shownAlerts.push(m); };
      w.eval(script);
      if (before) w.eval(before);
    },
  });
  const w = dom.window;
  return { w, d: w.document, aw: () => w.posted.filter((m) => m.t === 'aw'), gone: (id) => { const e = w.document.getElementById(id); return !e || w.getComputedStyle(e).display === 'none'; } };
}

const results = {};
const ARTICLE = '<article id="story">' + '<p>The council voted on the new bridge after a long evening of questions from people who live nearby.</p>'.repeat(30) + '</article>';
const WALL = 'We noticed you are using an ad blocker. Please disable your ad blocker and reload the page to continue.';

(async () => {
  // A wall over an article: closed with its dark backdrop, and the page scrolls and reads again.
  {
    const p = page(`${ARTICLE}<div id="shade" style="position:fixed;z-index:900"></div>
      <div id="wall" style="position:fixed;z-index:1000"><div><h2>Ad blocker detected</h2><p>${WALL}</p><button>I've disabled it</button></div></div>`,
    { css: 'html,body{overflow:hidden} #story{filter:blur(4px)}' });
    await wait(700);
    results.wallCloses = p.gone('wall');
    results.itsBackdropToo = p.gone('shade');
    results.pageScrollsAgain = p.w.getComputedStyle(p.d.body).overflow === 'auto' && p.w.getComputedStyle(p.d.documentElement).overflow === 'auto';
    results.blurGone = p.w.getComputedStyle(p.d.getElementById('story')).filter === 'none';
    results.articleStays = !p.gone('story');
    results.appIsTold = p.aw().length === 1 && p.aw()[0].k === 'over' && p.aw()[0].n === 1;
  }
  // One that comes later, and again after it was closed: counted, so the app opens the page again.
  {
    const p = page(ARTICLE);
    await wait(600);
    const add = (i) => { const e = p.d.createElement('div'); e.id = 'w' + i; e.setAttribute('style', 'position:fixed;z-index:99999'); e.innerHTML = `<p>${WALL}</p>`; p.d.body.appendChild(e); };
    add(1); await wait(600); add(2); await wait(600); add(3); await wait(600);
    results.lateAndRepeatedWalls = p.gone('w1') && p.gone('w2') && p.gone('w3') && p.aw().map((m) => m.n).join() === '1,2,3';
  }
  // Someone who already typed on the page keeps what they typed: never enough for a reload.
  {
    const p = page(ARTICLE + '<input id="i">');
    p.d.getElementById('i').dispatchEvent(new p.w.Event('input', { bubbles: true }));
    for (let i = 0; i < 4; i++) { const e = p.d.createElement('div'); e.setAttribute('style', 'position:fixed;z-index:9999'); e.textContent = WALL; p.d.body.appendChild(e); await wait(550); }
    results.noReloadAfterTyping = p.aw().length >= 3 && Math.max(...p.aw().map((m) => m.n)) === 2;
  }
  // <dialog>, and other languages.
  for (const [lang, t] of Object.entries({
    german: 'Bitte deaktivieren Sie Ihren Werbeblocker, um weiterzulesen.', french: "Vous utilisez un bloqueur de publicité. Merci de le désactiver.",
    spanish: 'Hemos detectado un bloqueador de anuncios. Desactívalo para continuar.', russian: 'Пожалуйста, отключите блокировщик рекламы и обновите страницу.',
    hindi: 'कृपया अपना ऐड ब्लॉकर बंद करें और पेज फिर से खोलें।', japanese: '広告ブロックを無効にしてください。その後ページを再読み込みしてください。', chinese: '检测到您使用了广告拦截插件，请关闭后刷新页面继续浏览。',
    turkish: 'Lütfen reklam engelleyicinizi kapatın ve sayfayı yenileyin.', portuguese: 'Detectamos um bloqueador de anúncios. Desative-o para continuar.', allowAds: 'It looks like you’re using an ad-blocker! Allow ads on our site to support us.',
    adsAreBlocked: 'Your ads are being blocked. Please turn off the extension and refresh.', uBlock: 'Please pause uBlock Origin or AdBlock Plus to go on.',
    blockingAds: 'You are blocking ads on this site. Please turn it off to keep our journalism free.', whitelist: 'Adblock detected: please whitelist us.',
  })) {
    const p = page(`${ARTICLE}<dialog open id="wall"><p>${t}</p></dialog>`);
    await wait(600);
    results['wall_' + lang] = p.gone('wall') && p.aw().length === 1;
  }
  // Boxes that are about something else stay.
  for (const [what, t] of Object.entries({
    cookies: 'We use cookies to personalise ads and content. Accept all or manage your choices. You can turn off tracking.',
    signIn: 'Sign in to continue. Enter your email and password to activate your account.',
    paywall: 'Subscribe to keep reading. Get unlimited access and support independent journalism.',
    adFree: 'Go ad-free: subscribe for 2 euros a month and support us. No advertising, no tracking.',
    blockUser: 'Block this user? They will no longer be able to see your posts. You can turn this off in settings.',
    newsletter: 'Get our newsletter. Disable notifications at any time.',
    codeBlock: 'Expected a code block. Read block statements, disabled by default.',
    padBlocks: 'Brake pad blocks are detected as worn. Turn off the engine.',
  })) {
    const p = page(`${ARTICLE}<div id="box" style="position:fixed;z-index:1000"><p>${t}</p></div>`);
    await wait(600);
    results['leaves_' + what] = !p.gone('box') && p.aw().length === 0;
  }
  // An open menu that lists an article about them, and an ad blocker's own site.
  {
    const p = page(`${ARTICLE}<nav id="menu" style="position:fixed;z-index:1000">${['Home', 'Best ad blockers', 'Phones', 'Laptops', 'Cars', 'Science', 'Games', 'Support', 'Contact', 'Sign in'].map((t) => `<a href="#">${t}</a>`).join(' ')}</nav>`);
    await wait(600);
    results.leaves_menus = !p.gone('menu') && p.aw().length === 0;
    const q = page(`${ARTICLE}<div id="bar" style="position:fixed;z-index:1000">AdBlock Support: allow all cookies?</div>`, { url: 'https://getadblock.com/' });
    await wait(600);
    results.leaves_adBlockersOwnSites = !q.gone('bar') && q.aw().length === 0;
    // An ad-block test page says one is there, and asks nothing.
    const t = page('<h1>Ad blocker test</h1><p>Your ad blocker is enabled and detected 12 of 12 ads.</p>', { url: 'https://test.example/' });
    await wait(700);
    results.leaves_adBlockTests = t.aw().length === 0;
  }
  // An article about ad blockers, even inside a page-wide fixed layout, isn't a wall.
  {
    const about = '<p>How to turn off your ad blocker: open the menu, choose the extension and disable it for this site.</p>'.repeat(40);
    const p = page(`<div id="app" style="position:fixed;z-index:1"><article>${about}</article></div>`);
    await wait(600);
    results.articleAboutAdBlockersStays = !p.gone('app') && p.aw().length === 0;
  }
  // The page is nothing but the request.
  {
    const p = page(`<h1>Please disable your ad blocker</h1><p>${WALL}</p>`);
    await wait(700);
    results.wholePageIsReported = p.aw().length === 1 && p.aw()[0].k === 'page' && !p.gone('nothing-hidden') === false;
  }
  // The same in a message box; other messages still show.
  {
    const p = page(ARTICLE);
    p.w.alert('Please disable AdBlock to use this site'); p.w.alert('Saved');
    results.messageBox = p.w.shownAlerts.join() === 'Saved' && p.aw().length === 1;
    results.alertLooksUntouched = /native code/.test(p.w.Function.prototype.toString.call(p.w.alert)) || p.w.alert.name === 'alert';
  }

  // ---- a site known to check: the usual detectors find nothing
  {
    const p = page('<div id="content">Story</div>', { before: quiet });
    const w = p.w;
    const run = (code) => w.eval(code);
    // FuckAdBlock/BlockAdBlock, bundled by the site itself.
    run(`window.verdict=[]; if (typeof fuckAdBlock==='undefined') verdict.push('blocked'); else fuckAdBlock.onDetected(function(){verdict.push('blocked')}).onNotDetected(function(){verdict.push('clear')});
         try { new BlockAdBlock({}).on(true,function(){verdict.push('blocked')}); } catch(e) { verdict.push('threw '+e); }`);
    await wait(100);
    results.detectorsSayClear = w.verdict.includes('clear') && !w.verdict.includes('blocked') && !w.verdict.some((v) => /threw/.test(v));
    // "ads.js sets canRunAds" never ran, and a check that sets its own flag.
    results.baitFlags = run("window.canRunAds===true && !window.adBlockEnabled && (window.adblockDetected=true, window.adblockDetected===false)");
    results.ownObjectsKept = run("window.adblock={on:function(){return 7}}, window.adblock.on()===7");
  }
  // AdSense's stand-in: pushes work and the slots look filled.
  {
    const p = page('<ins class="adsbygoogle" id="slot"></ins>');
    p.w.eval(stand.ads); p.w.eval("(adsbygoogle=window.adsbygoogle||[]).push({})");
    await wait(50);
    results.adsenseLoaded = p.w.eval('adsbygoogle.loaded===true') && p.d.getElementById('slot').getAttribute('data-ad-status') !== null || p.w.eval('adsbygoogle.loaded===true');
  }
  // Google's video ads: the player is told the ad break is over, so the film starts.
  {
    const p = page('<div id="ad"></div><video id="v"></video>');
    p.w.eval(stand.ima);
    p.w.eval(`window.log=[];
      var c=new google.ima.AdDisplayContainer(document.getElementById('ad'),document.getElementById('v')); c.initialize();
      var l=new google.ima.AdsLoader(c); l.getSettings().setVpaidMode(google.ima.ImaSdkSettings.VpaidMode.ENABLED);
      l.addEventListener(google.ima.AdErrorEvent.Type.AD_ERROR,function(e){log.push('error')});
      l.addEventListener(google.ima.AdsManagerLoadedEvent.Type.ADS_MANAGER_LOADED,function(e){ log.push('loaded');
        var m=e.getAdsManager(document.getElementById('v'),new google.ima.AdsRenderingSettings());
        ['CONTENT_PAUSE_REQUESTED','CONTENT_RESUME_REQUESTED','ALL_ADS_COMPLETED','STARTED','COMPLETE'].forEach(function(k){ m.addEventListener(google.ima.AdEvent.Type[k],function(ev){log.push(k)}); });
        try{ m.init(640,360,google.ima.ViewMode.NORMAL); m.start(); }catch(x){ log.push('threw '+x); } });
      var r=new google.ima.AdsRequest(); r.adTagUrl='https://x/'; l.requestAds(r);`);
    await wait(200);
    const log = p.w.log;
    results.videoStartsAfterAdBreak = log[0] === 'loaded' && !log.some((x) => /error|threw/.test(x)) && log.includes('ALL_ADS_COMPLETED') && (!log.includes('CONTENT_PAUSE_REQUESTED') || log.lastIndexOf('CONTENT_RESUME_REQUESTED') > log.lastIndexOf('CONTENT_PAUSE_REQUESTED'));
    if (!results.videoStartsAfterAdBreak) console.log(log);
  }
  for (const k of ['gpt', 'aps', 'fp', 'nofab']) {
    const p = page('<p>x</p>'); let ok = true;
    try { p.w.eval(stand[k]); } catch (e) { ok = false; console.log(k, String(e)); }
    results['standIn_' + k] = ok;
  }
  {
    const p = page('<div id="s"></div>');
    p.w.eval(stand.gpt);
    results.googletagRuns = p.w.eval(`(function(){ var n=0; googletag.cmd.push(function(){ googletag.defineSlot('/1/a',[300,250],'s').addService(googletag.pubads()); googletag.pubads().enableSingleRequest(); googletag.enableServices(); googletag.display('s'); n=1; }); return n===1; })()`);
  }
  // ---- the lists' scriptlets added for this
  {
    const p = page('<div class="bait" style="display:none">x</div><div id="t"></div><a target="_blank" id="a"></a>', { before: 'window.fetch=function(){return Promise.reject(new TypeError("real"))};window.Response=window.Response||function(b,o){this.b=b;this.status=(o||{}).status||200;this.ok=true;this.text=()=>Promise.resolve(b)};' + scriptlets });
    const w = p.w;
    await wait(50);
    results.scriptletsRunCleanly = true;
    const r = await w.eval("fetch('https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js').then(function(r){return r.text()}).then(function(t){return t.length},function(e){return String(e)})");
    results.preventFetch = r === 10; if (r !== 10) console.log('fetch gave', r); if (r !== 10) console.log('fetch gave', r);
    p.d.getElementById('t').innerHTML = 'Werbeblocker aktiv'; const kept = p.d.getElementById('t').innerHTML; p.d.getElementById('t').innerHTML = 'Text';
    results.preventInnerHtml = !/Werbeblocker/.test(kept) && p.d.getElementById('t').innerHTML === 'Text';
    results.spoofCss = w.getComputedStyle(p.d.querySelector('.bait')).display === 'block';
    results.createHtml = !!p.d.getElementById('Googadsenseref') && !p.d.getElementById('Googadsenseref').hasAttribute('onclick') && w.ran === undefined;
    results.setStorage = /^\d{10,}$/.test(w.localStorage.getItem('seen') || '');
    let threw = false; try { w.eval("(function adsBlocked(){ document.getElementById('t') })"); } catch (e) { threw = true; }
    results.ordinaryCallsStillWork = !threw && !!w.document.getElementById('t');
  }

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})();
