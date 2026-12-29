package app.cookies.browser.shields

import org.json.JSONArray
import org.json.JSONObject

/**
 * The script Cookies runs at the very start of every page and frame, before the page's
 * own scripts. It hides ad leftovers, adds Global Privacy Control, blurs fingerprinting
 * surfaces, and reports audio/video it sees to the media grabber.
 */
object PageScripts {

    class Options(
        val bridgeName: String,
        val offHosts: Collection<String>,
        val noGenericHosts: Collection<String>,
        val genericCss: String,
        val cosmetic: Boolean,
        val gpc: Boolean,
        val fingerprintGuard: Boolean,
        val seed: Int,
        /** With Tor on: remove WebRTC, which could reveal the real IP address around the proxy. */
        val blockWebRtc: Boolean = false,
        /** The phone's touch-and-hold delay (ms), so the page's own long-press check waits for the system's. */
        val longPressMs: Int = 500,
        /** The built-in password manager watches sign-in and sign-up forms (see the passwords part). */
        val passwords: Boolean = false,
        /** Close walls that ask to turn off the ad blocker (see the part about walls). */
        val adWalls: Boolean = false,
        /** Sites that may talk to this phone and the network at home (see security/HomeNet). */
        val homeHosts: Collection<String> = emptyList(),
        /** "host/path" beginnings where changed canvas reads break the page (maps, picture editors). */
        val trueCanvas: Collection<String> = emptyList(),
        /** Banking and other protected sites: only the password manager's part runs there. */
        val safeHosts: Collection<String> = emptyList(),
    )

    /**
     * For a site known to check for ad blockers, before its own scripts: the well-known detectors
     * answer "none", and the flags its bait files would have set are as if they had run.
     */
    fun quiet(mark: String): String = "(function(){if(window[\"$mark\"])return;try{Object.defineProperty(window,\"$mark\",{value:1});}catch(e){}\n" + StandIns.NO_DETECTOR + """
function flag(k, v){ var own; try{ Object.defineProperty(window,k,{configurable:true,get:function(){ return own===undefined?v:own; },set:function(n){ if(n&&(typeof n==='object'||typeof n==='function'))own=n; }}); }catch(e){} }
['canRunAds','canShowAds'].forEach(function(k){ flag(k,true); });
['isAdBlockActive','adBlockEnabled','adblockEnabled','adBlockDetected','adblockDetected','adblock','adBlocker'].forEach(function(k){ flag(k,false); });
})();"""

    fun documentStart(o: Options): String {
        val off = JSONArray(o.offHosts.toList()).toString()
        val noGen = JSONArray(o.noGenericHosts.toList()).toString()
        val css = if (o.cosmetic) JSONObject.quote(o.genericCss) else "\"\""
        return """
(function(){
  var MARK = ${JSONObject.quote(o.bridgeName + "_i")}; // random per install, so pages can't spot the browser by it
  if (window[MARK]) return;
  try { Object.defineProperty(window, MARK, {value: true, enumerable: false, configurable: true}); } catch (e) {}
  if (${o.blockWebRtc}) {
    ['RTCPeerConnection', 'webkitRTCPeerConnection', 'RTCDataChannel', 'RTCSessionDescription', 'RTCIceCandidate'].forEach(function (k) {
      try { Object.defineProperty(window, k, {value: undefined, writable: false, configurable: false}); } catch (e) {}
    });
  }
  var BRIDGE = ${JSONObject.quote(o.bridgeName)};
  var bridge = window[BRIDGE];
  try { delete window[BRIDGE]; } catch (e) {}
  var OFF = $off, NOGEN = $noGen;
  function bare(h) { return (h || '').replace(/^www\./, ''); }
  function under(h, list) {
    for (var i = 0; i < list.length; i++) { var d = list[i]; if (h === d || h.slice(-(d.length + 1)) === '.' + d) return true; }
    return false;
  }
  var host = bare(location.hostname), top = host, isTop = (window === window.top);
  try {
    var ao = location.ancestorOrigins;
    if (!isTop && ao && ao.length) top = bare(new URL(ao[ao.length - 1]).hostname);
  } catch (e) {}
  // A protected site (or a frame in it): nothing is hidden, wrapped, reported or added there.
  var SAFE = ${JSONArray(o.safeHosts.toList())}, safe = under(top, SAFE) || under(host, SAFE);
  var shields = !safe && !under(top, OFF);

  // Sites that check the browser before they let you in (Reddit, ChatGPT, Claude), sign-in pages and
  // "are you human?" frames: every function there stays the browser's own. Wrapped ones, however well
  // they answer, can be told apart.
  var SIGNIN = ${JSONArray(app.cookies.browser.browser.UrlUtils.SIGN_IN_HOSTS)};
  var plain = safe || under(host, ${JSONArray(app.cookies.browser.browser.UrlUtils.CHECKING_HOSTS)}) || under(host, SIGNIN) ||
    (/(^|\.)google\.com$/.test(host) && location.pathname.indexOf('/recaptcha/') === 0);
  if (plain) try { delete window[MARK]; } catch (e) {}

  // Functions Cookies wraps (play(), canvas reads) still read as the browser's own: toString()
  // gives the original's text, name and all, so pages and bot checks see nothing changed.
  var masks = new WeakMap();
  if (!plain) try {
    var fts = Function.prototype.toString;
    var ftsMasked = new Proxy(fts, {apply: function (t, th, a) { return Reflect.apply(t, masks.has(th) ? masks.get(th) : th, a); }});
    masks.set(ftsMasked, fts);
    Function.prototype.toString = ftsMasked;
  } catch (e) {}
  function wrapped(orig, handler) { if (plain) return orig; var p = new Proxy(orig, handler); try { masks.set(p, masks.get(orig) || orig); } catch (e) {} return p; }

  // A page may not reach the phone it's on or the network at home (see security/HomeNet). The app stops
  // ordinary requests; a WebSocket only passes by here. It fails as if nobody answered.
  if (shields && !plain) (function () {
    function home(h) {
      h = String(h).toLowerCase().replace(/^\[|\]$/g, '').replace(/\.$/, '');
      return /^(localhost|::1?|0\.0\.0\.0)$|\.(localhost|local|lan|internal|home|home\.arpa)$|^(0|10|127)\.\d+\.\d+\.\d+$|^192\.168\.\d+\.\d+$|^172\.(1[6-9]|2\d|3[01])\.\d+\.\d+$|^169\.254\.\d+\.\d+$|^f[cd][0-9a-f]{2}:|^fe[89ab][0-9a-f]:|^::ffff:/.test(h);
    }
    var WS = window.WebSocket;
    if (!WS || home(location.hostname) || home(top) || under(top, ${JSONArray(o.homeHosts.toList())})) return;
    try {
      var guardedWs = wrapped(WS, {construct: function (t, a, nt) {
        try { if (home(new URL(String(a[0]), location.href).hostname)) a = ['wss://home.invalid/']; } catch (e) {}
        return Reflect.construct(t, a, nt);
      }});
      window.WebSocket = guardedWs;
      Object.defineProperty(WS.prototype, 'constructor', {value: guardedWs, writable: true, enumerable: false, configurable: true});
    } catch (e) {}
  })();

  // Autoplay as Chrome allows it: a muted video may start by itself (YouTube's watch page starts
  // that way, with "Tap to unmute"); sound waits until you've tapped or typed on the page. WebView
  // can only allow all autoplay or none, and with none YouTube's video stayed black.
  (function () {
    try {
      var ua = navigator.userActivation;
      var touched = function () { try { return !ua || ua.hasBeenActive; } catch (e) { return true; } };
      var loud = function (el) { return el instanceof HTMLMediaElement && !el.muted && el.volume > 0 && !touched(); };
      var M = HTMLMediaElement.prototype;
      M.play = wrapped(M.play, {apply: function (t, el, a) {
        if (loud(el)) return Promise.reject(new DOMException("play() failed because the user didn't interact with the document first.", 'NotAllowedError'));
        return Reflect.apply(t, el, a);
      }});
      // <video autoplay> with sound, or unmuting a playing video before any tap: stopped, as in Chrome.
      var stop = function (ev) { var el = ev.target; if (loud(el) && !el.paused) { try { el.pause(); } catch (e) {} } };
      document.addEventListener('play', stop, true);
      document.addEventListener('playing', stop, true);
      document.addEventListener('volumechange', stop, true);
      // Web Audio starts suspended until a tap, and the page resumes it then (as pages do for Chrome).
      ['AudioContext', 'webkitAudioContext'].forEach(function (k) {
        var A = window[k];
        if (!A) return;
        window[k] = wrapped(A, {construct: function (t, a, nt) {
          var ctx = Reflect.construct(t, a, nt);
          if (!touched()) { try { ctx.suspend(); } catch (e) {} }
          return ctx;
        }});
      });
    } catch (e) {}
  })();

  // Downloads through the page (top frame): when a site refuses the app's own request, or the file
  // only exists in the page (a blob: address), the page fetches it, with the browser's own connection,
  // cookies and headers, and hands it to the app in pieces. The app says when one has been saved; a few are on
  // their way at once, so the page needn't wait for that word between two pieces.
  // Files a page builds are kept readable for a minute after it lets go of them, for the download
  // that its own "save" link starts.
  if (bridge && isTop) (function () {
    var blobs = new Map();
    try {
      URL.createObjectURL = wrapped(URL.createObjectURL, {apply: function (t, th, a) {
        var u = Reflect.apply(t, th, a);
        try { if (a[0] instanceof Blob) blobs.set(u, a[0]); } catch (e) {}
        return u;
      }});
      URL.revokeObjectURL = wrapped(URL.revokeObjectURL, {apply: function (t, th, a) {
        var u = String(a[0]);
        if (blobs.has(u)) { setTimeout(function () { blobs.delete(u); try { Reflect.apply(t, th, a); } catch (e) {} }, 60000); return; }
        return Reflect.apply(t, th, a);
      }});
    } catch (e) {}
    var acks = {};
    function send(o) { try { bridge.postMessage(JSON.stringify(o)); } catch (e) {} }
    function b64(u8) {
      var s = '';
      for (var i = 0; i < u8.length; i += 0x8000) s += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000));
      return btoa(s);
    }
    var AHEAD = 4, going = {}, readers = {}, stopped = {};
    function acked(id) { return new Promise(function (r) { acks[id] = r; }); }
    function join(parts, size) {
      var out = new Uint8Array(size), at = 0;
      parts.forEach(function (p) { out.set(p, at); at += p.length; });
      return out;
    }
    var PIECE = 262144;
    function run(q) {
      var id = q.id, blob = blobs.get(q.u);
      var start = blob ? Promise.resolve({blob: blob}) : fetch(q.u, {
        method: q.m || 'GET', credentials: 'include', redirect: 'follow', cache: 'no-store',
        body: q.b || undefined, headers: q.b ? {'Content-Type': 'application/x-www-form-urlencoded'} : undefined,
      }).then(function (r) { return {resp: r}; });
      return start.then(function (got) {
        var reader;
        if (got.blob) {
          send({t: 'dlh', id: id, ty: got.blob.type || '', l: got.blob.size, cd: '', u: q.u});
          reader = got.blob.stream().getReader();
        } else {
          var r = got.resp;
          if (!r.ok) { send({t: 'dlx', id: id, s: r.status}); return; }
          send({t: 'dlh', id: id, ty: r.headers.get('content-type') || '', l: Number(r.headers.get('content-length') || -1),
            cd: r.headers.get('content-disposition') || '', u: r.url});
          reader = r.body.getReader();
        }
        readers[id] = reader;
        if (stopped[id]) { reader.cancel(); return; }
        var parts = [], size = 0;
        function flush() {
          if (!size) return Promise.resolve();
          var data = join(parts, size); parts = []; size = 0;
          going[id] = (going[id] || 0) + 1;
          try { bridge.postMessage('dlc:' + id + ':' + b64(data)); } catch (e) {}
          return going[id] < AHEAD ? Promise.resolve() : acked(id);
        }
        function pump() {
          return reader.read().then(function (x) {
            if (x.done) { flush(); send({t: 'dle', id: id}); return; }
            parts.push(x.value); size += x.value.length;
            return (size >= PIECE ? flush() : Promise.resolve()).then(pump);
          });
        }
        return pump();
      }).catch(function (e) { send({t: 'dlx', id: id, e: String((e && e.message) || e)}); })
        .then(function () { delete readers[id]; delete going[id]; delete stopped[id]; delete acks[id]; });
    }
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string' || d.indexOf('dl') !== 0) return;
      if (d.indexOf('dlget:') === 0) { try { run(JSON.parse(d.slice(6))); } catch (e) {} }
      else if (d.indexOf('dlack:') === 0) { var k = d.slice(6), f = acks[k]; if (going[k]) going[k]--; if (f) { delete acks[k]; f(); } }
      // Given up half way: the connection needn't stay open for it.
      else if (d.indexOf('dlstop:') === 0) { var z = d.slice(7); stopped[z] = true; if (readers[z]) try { readers[z].cancel(); } catch (e) {} if (acks[z]) acks[z](); }
    });
    send({t: 'hi', u: location.href});
    // Back brought this page back as it was (WebView kept it): say hello again, so the app talks to it.
    window.addEventListener('pageshow', function (e) { if (e.persisted) send({t: 'hi', u: location.href, r: 1}); });
  })();

  // A finger (or mouse) goes down on a link to another site: the app opens the connection to that site
  // during the tap, as Chrome does, so the next page starts sooner. Only where it leads, never more.
  if (bridge && isTop) document.addEventListener('pointerdown', function (ev) {
    try {
      var t = ev.composedPath ? ev.composedPath()[0] : ev.target;
      var a = t && t.closest && t.closest('a[href]');
      if (!a) return;
      var u = new URL(a.href, document.baseURI);
      if ((u.protocol !== 'https:' && u.protocol !== 'http:') || u.origin === location.origin) return;
      bridge.postMessage(JSON.stringify({t: 'pc', u: u.origin}));
    } catch (e) {}
  }, {capture: true, passive: true});

  // The app's bar floats over the end of the page, which runs on to the edge of the screen. A bar of the page's own there
  // (its buttons, a box to write in), an open window, or a page that can't scroll: the app is told, and the page stops
  // above the app's bar for as long as that's there. Small things that float there (a chat bubble, a card about cookies,
  // "back to top") are moved up instead, above the bar, and down again when it slides away.
  if (bridge && isTop) (function () {
    // What the app was told last. 1: the page stops above the bar; 0: it runs on under it; -1: nothing yet.
    var told = -1, why = 0, turns = 0, timer = 0, since = 0, addr = '', fingers = 0;
    // How much of the page's height the app's bar lies on, and what was moved out of its way.
    var part = 0, raised = [], plain = new WeakMap();
    var animate = Element.prototype.animate, can = false;
    try { can = !!animate && CSS.supports('translate', '0 1px'); } catch (e) {}
    var THINGS = 'a,button,input,select,textarea,iframe,canvas,video,img,svg,[role="button"]';
    function up(el) { return el.parentElement || (el.getRootNode && el.getRootNode().host) || null; }
    function held(el) { return /hidden|clip/.test(getComputedStyle(el).overflowY); }
    function at(x, y) {
      var el = document.elementFromPoint(x, y);
      for (var n = 0; n < 4 && el && el.shadowRoot && el.shadowRoot.elementFromPoint; n++) {
        var in_ = el.shadowRoot.elementFromPoint(x, y);
        if (!in_ || in_ === el) break;
        el = in_;
      }
      return el;
    }
    function solid(c) {
      var b = c.backgroundColor || '', m = /^rgba\([^)]*,\s*([\d.]+)\)/.exec(b);
      return (b && b !== 'transparent' && (m ? +m[1] > 0.5 : !/\/ 0\)/.test(b))) || /url|gradient/.test(c.backgroundImage || '') || /blur/.test(c.backdropFilter || '');
    }
    // From edge to edge and down to the last line, with a colour of its own: a bar, not something small in a wide box.
    function isBar(path, W, H) {
      return path.some(function (el) {
        var r = el.getBoundingClientRect();
        return r.left <= 2 && r.right >= W - 2 && r.bottom >= H - 2 && solid(getComputedStyle(el));
      });
    }
    // Moved, it would take what's fixed inside it along to another place.
    function movable(el) {
      if (!can) return false;
      if (!plain.has(el)) {
        var all = el.getElementsByTagName('*'), ok = all.length <= 400;
        for (var i = 0; ok && i < all.length; i++) if (getComputedStyle(all[i]).position === 'fixed') ok = false;
        plain.set(el, ok);
      }
      return plain.get(el);
    }
    // A page that can't scroll, with nothing where the bar is: no words, pictures or anything to press.
    function nothingThere(W, H) {
      var ys = [H - 4, H * 0.97, H * 0.94, H * 0.91], i, j;
      for (i = 0; i < ys.length; i++) for (j = 1; j < 10; j++) {
        var el = at(W * j / 10, ys[i]);
        if (!el || el === document.body || el === document.documentElement) continue;
        if (el.closest && el.closest(THINGS)) return false;
        for (var n = el.firstChild; n; n = n.nextSibling) if (n.nodeType === 3 && n.nodeValue.trim()) return false;
      }
      var all = document.querySelectorAll(THINGS);
      if (all.length > 600) return false;
      for (i = 0; i < all.length; i++) {
        var r = all[i].getBoundingClientRect();
        if (r.width && r.height && r.bottom > H * 0.89 && r.top < H) return false;
      }
      return true;
    }
    // {stop: 0 | 1 (a bar or a window) | 2 (doesn't scroll), small: what can be moved out of the way}
    function finds() {
      var b = document.body, root = document.documentElement, e = document.scrollingElement || root, W = innerWidth, H = innerHeight, small = [];
      if (!b || !e || !H) return null;
      var ys = [H - 5, H * 0.955, H * 0.91], xs = [0.07, 0.3, 0.5, 0.7, 0.93];
      for (var i = 0; i < ys.length; i++) for (var j = 0; j < xs.length; j++) {
        var path = [];
        for (var el = at(W * xs[j], ys[i]); el && el !== b && el !== root; el = up(el)) {
          path.push(el);
          var c = getComputedStyle(el);
          if (c.position !== 'fixed' && c.position !== 'sticky') continue;
          if (small.indexOf(el) >= 0) break;
          var r = el.getBoundingClientRect();
          // A background the size of the screen isn't something you'd tap.
          if (r.height > H * 0.9 && !el.querySelector('a,button,input,textarea,[role="button"]')) break;
          if (c.position === 'sticky' && (!c.bottom || c.bottom === 'auto' || r.bottom < H - 2)) break;
          if (c.opacity !== '' && +c.opacity < 0.05) break;
          if (r.height > H * 0.5 || isBar(path, W, H) || !movable(el)) return {stop: 1};
          small.push(el);
          break;
        }
      }
      // The page is a bar's height shorter while it stops above the bar: it has to be clearly longer to go back under it.
      var locked = held(b) || held(root), short_ = e.scrollHeight - H < H * (told === 1 && why === 2 ? 0.45 : 0.2);
      if (locked || (short_ && (small.length || !nothingThere(W, H)))) return {stop: 2};
      return {stop: 0, small: small};
    }
    function move(x, by) {
      if (Math.abs(x.by - by) < 1) return;
      var before = x.run, from = x.by;
      x.by = by;
      x.run = animate.call(x.el, {translate: ['0 ' + -from + 'px', '0 ' + -by + 'px']}, {duration: 180, easing: 'ease-out', fill: 'forwards', composite: 'add'});
      if (before) before.cancel();
      if (!by) { var run = x.run; run.onfinish = function () { run.cancel(); }; }
    }
    // Everything small goes up by the same: the lowest of it ends just above the bar.
    function raise(found) {
      var H = innerHeight, room = part * H, low = 0;
      raised = raised.filter(function (x) { return x.el.isConnected && /fixed|sticky/.test(getComputedStyle(x.el).position); });
      (found || []).forEach(function (el) { if (!raised.some(function (x) { return x.el === el; })) raised.push({el: el, by: 0, run: null, gap: 0}); });
      raised.forEach(function (x) {
        if (!x.run || x.run.playState !== 'running') { var r = x.el.getBoundingClientRect(); x.gap = r.height ? H - r.bottom - x.by : room; }
        low = Math.max(low, room - x.gap + 4);
      });
      low = room ? Math.min(low, room) : 0;
      // What floats where they're going makes room too.
      for (var i = 0; low && i < raised.length && i < 8; i++) {
        var b = raised[i].el.getBoundingClientRect(), up_ = low - raised[i].by, x = Math.min(innerWidth - 2, Math.max(1, b.left + b.width / 2));
        for (var y = b.bottom - up_ - 4; b.height && y > Math.max(0, b.top - up_ - 8); y -= 20) document.elementsFromPoint(x, y).forEach(function (el) {
          var s = getComputedStyle(el), r = el.getBoundingClientRect();
          if (s.position !== 'fixed' || r.height > H * 0.3 || raised.some(function (o) { return o.el === el || o.el.contains(el) || el.contains(o.el); }) || !movable(el)) return;
          raised.push({el: el, by: 0, run: null, gap: H - r.bottom});
        });
      }
      raised.forEach(function (x) { move(x, low); });
    }
    function tell(v) {
      if (v) { raised.forEach(function (x) { if (x.run) x.run.cancel(); }); raised = []; }
      if (told !== v) { told = v; bridge.postMessage(JSON.stringify({t: 'bb', v: v})); }
    }
    function look(first) {
      timer = 0;
      try {
        // Pages that are apps go to another screen without loading: each is looked at anew.
        var u = location.href.split('#')[0];
        if (u !== addr) { addr = u; turns = 0; since = 0; }
        var f = finds();
        if (!f) return;
        if (f.stop) { why = f.stop; since = 0; tell(1); return; }
        if (told === 1) {
          // Gone, and it stays away: the page runs on again. Not while a finger is on it, nor over and over.
          if (!since) since = Date.now();
          if (turns >= 6) return;
          if (Date.now() - since < 700 || fingers) { soon(400); return; }
          turns++;
        } else if (told < 0 && first !== true) return;
        since = 0;
        tell(0);
        raise(f.small);
      } catch (e) {}
    }
    function soon(ms) { if (!timer) timer = setTimeout(look, ms); }
    function start() {
      setTimeout(look, 250);
      setTimeout(function () { look(true); }, document.readyState === 'complete' ? 900 : 2200);
      try { new MutationObserver(function () { soon(700); }).observe(document.body, {childList: true, subtree: true}); } catch (e) {}
    }
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start); else start();
    window.addEventListener('scroll', function () { soon(300); }, {passive: true, capture: true});
    window.addEventListener('pointerup', function () { soon(400); }, {passive: true, capture: true});
    ['touchstart', 'touchend', 'touchcancel'].forEach(function (k) {
      window.addEventListener(k, function (e) { fingers = e.touches ? e.touches.length : 0; }, {passive: true, capture: true});
    });
    window.addEventListener('popstate', function () { soon(400); });
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string' || d.indexOf('bar:') !== 0) return;
      try { part = Math.min(0.5, parseFloat(d.slice(4)) || 0); if (told === 0) raise(); } catch (e) {}
      if (part) soon(200);
    });
    // Back brought this page back as it was: the app has forgotten what it knew.
    window.addEventListener('pageshow', function (e) { if (e.persisted) { told = -1; turns = 0; look(true); } });
  })();

  // Where you are on the page, for Back. WebView keeps the pages you leave when it can; when it can't
  // and Back builds the page again, the app sends "scrollto" and this takes you back to the same place
  // once the page is long enough again (sites that load as you scroll take a moment), unless you
  // scroll first or the site puts you back itself. Web apps (YouTube, Instagram, X…) never load a new
  // page: they change the address and draw the next screen, and on Back they draw the list again,
  // often at the top. Their places are kept here, in the page, and Back inside them returns you too.
  if (bridge && isTop) (function () {
    function send(o) { try { bridge.postMessage(JSON.stringify(o)); } catch (e) {} }
    function key(u) { return String(u).split('#')[0]; }
    function now() { return Math.round(window.scrollY || window.pageYOffset || 0); }
    var sent = -1, timer = 0, spots = {}, here = key(location.href), tap = null, job = 0;
    function report() {
      timer = 0;
      var y = now();
      if (Math.abs(y - sent) < 40) return;
      sent = y;
      send({t: 'sy', y: y, u: location.href});
    }
    window.addEventListener('scroll', function () { if (!timer) timer = setTimeout(report, 400); }, {passive: true});
    window.addEventListener('pagehide', report);
    function place(y) {
      var id = ++job, stopped = false, giveUp = Date.now() + 8000, started = Date.now(), settled = 0, moved = false, from = now();
      var stop = function () { stopped = true; };
      ['touchstart', 'wheel', 'keydown', 'mousedown'].forEach(function (k) {
        window.addEventListener(k, stop, {passive: true, capture: true, once: true});
      });
      var manual = false;
      try { manual = history.scrollRestoration === 'manual'; } catch (e) {}
      (function tick() {
        if (stopped || id !== job || Date.now() > giveUp) return;
        var el = document.scrollingElement || document.documentElement;
        var room = el ? el.scrollHeight - window.innerHeight : 0, at = now();
        if (Math.abs(at - y) <= 60) {
          // There. Watch a little longer: pictures loading above can push the place down.
          if (!settled) settled = Date.now();
          if (Date.now() - settled > 1500) return;
        } else if (manual && !moved && at > 60 && Math.abs(at - from) > 60) {
          return; // the site keeps its own places and has put you somewhere: left to it
        } else if (room >= y - 10 && Date.now() - started >= 200) {
          // A moment first, for sites that put you back themselves.
          window.scrollTo(0, y); moved = true; settled = 0;
        }
        setTimeout(tick, 100);
      })();
    }
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string' || d.indexOf('scrollto:') !== 0) return;
      var y = parseInt(d.slice(9), 10);
      if (y > 0) place(y);
    });
    // Where you were when you tapped (a video in a list): the site may scroll to the top before it
    // changes the address.
    window.addEventListener('pointerdown', function () { tap = {k: key(location.href), y: now(), t: Date.now()}; }, {capture: true, passive: true});
    function leave(tapped) {
      var at = (tapped && tap && tap.k === here && Date.now() - tap.t < 15000) ? tap.y : now();
      if (at > 0) spots[here] = at; else delete spots[here];
    }
    try {
      var H = History.prototype, ps = H.pushState;
      H.pushState = wrapped(ps, {apply: function (t, th, a) {
        try {
          var to = a.length > 2 && a[2] != null ? key(new URL(String(a[2]), location.href).href) : here;
          if (to !== here) leave(true);
        } catch (e) {}
        var r = Reflect.apply(t, th, a);
        here = key(location.href);
        return r;
      }});
    } catch (e) {}
    window.addEventListener('popstate', function () {
      var k = key(location.href);
      if (k === here) return; // only the #part changed: the browser handles that
      leave(false);
      here = k;
      job++; // a place still being restored belongs to the screen you just left
      if (spots[k] > 0) place(spots[k]);
    });
  })();

  // Touch and hold on a picture, wherever the page puts it. WebView only sees a picture when the
  // finger lands right on an <img>, and only if the page lets its context menu through. Many galleries
  // and photo viewers (Britannica's, for one) put a see-through layer over the photo, show it as a CSS
  // background, turn off pointer events on it, swallow the touch, or block the menu outright. This
  // finds the picture under the finger in all those cases and asks the app to show its menu.
  if (bridge) (function () {
    var HOLD = ${o.longPressMs};
    function bgUrl(el) {
      try {
        var m = /url\(\s*["']?([^"')]+)["']?\s*\)/.exec(getComputedStyle(el).backgroundImage || '');
        return m ? m[1] : null;
      } catch (e) { return null; }
    }
    function lazy(el) {
      var d = el.dataset || {};
      return d.src || d.lazySrc || d.original || d.lazy || d.hiRes || null;
    }
    function imgUrl(el) {
      var u = el.currentSrc || el.src || '';
      // A lazy-loading placeholder: the real picture is in a data- attribute.
      if (!u || /^data:image\/(gif|svg)/i.test(u)) u = lazy(el) || u;
      return u || null;
    }
    function bigEnough(el) {
      var r = el.getBoundingClientRect();
      return r.width >= 40 && r.height >= 40;
    }
    function shown(el) {
      try { var cs = getComputedStyle(el); return cs.display !== 'none' && cs.visibility !== 'hidden' && !(parseFloat(cs.opacity) <= 0.05); }
      catch (e) { return true; }
    }
    function ownText(el) {
      if (!el || !el.childNodes) return false;
      for (var i = 0; i < el.childNodes.length; i++) {
        var n = el.childNodes[i];
        if (n.nodeType === 3 && /\S/.test(n.nodeValue)) return true;
      }
      return false;
    }
    function urlOf(el) {
      if (!el || el.nodeType !== 1) return null;
      var tag = el.tagName.toUpperCase();
      if (tag === 'IMG') return imgUrl(el);
      if (tag === 'PICTURE') { var i = el.querySelector('img'); return i ? imgUrl(i) : null; }
      if (tag === 'IMAGE' && el.href && el.href.baseVal) { try { return new URL(el.href.baseVal, location.href).href; } catch (e) { return null; } }
      if (tag === 'HTML' || tag === 'BODY') return null; // page wallpaper
      var b = bgUrl(el);
      return b ? {bg: b} : null;
    }
    function stack(x, y) {
      var out = [];
      function add(list, depth) {
        for (var i = 0; i < list.length; i++) {
          var el = list[i];
          if (out.indexOf(el) < 0) out.push(el);
          if (depth < 3 && el.shadowRoot && el.shadowRoot.elementsFromPoint) add(el.shadowRoot.elementsFromPoint(x, y), depth + 1);
        }
      }
      try { add(document.elementsFromPoint(x, y), 0); } catch (e) {}
      return out;
    }
    // {src, img: true when a real picture element, el}
    function findAt(x, y, skip) {
      var els = stack(x, y), bg = null;
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (el === skip) continue;
        var u = urlOf(el);
        if (!u || !bigEnough(el)) continue;
        if (typeof u === 'string') return {src: u, img: true, el: el};
        if (!bg) bg = {src: u.bg, img: false, el: el};
      }
      // Pictures with pointer-events: none never show up under the finger: look at where they are.
      var imgs = document.images;
      for (var j = imgs.length - 1; j >= 0; j--) {
        var im = imgs[j];
        if (im === skip) continue;
        var r = im.getBoundingClientRect();
        if (r.width < 40 || r.height < 40 || x < r.left || x > r.right || y < r.top || y > r.bottom) continue;
        if (!shown(im)) continue;
        var s = imgUrl(im);
        if (s) return {src: s, img: true, el: im};
      }
      return bg;
    }
    function blank(img) {
      var u = img.currentSrc || img.src || '';
      if (img.naturalWidth > 0 && img.naturalWidth <= 4 && img.naturalHeight <= 4) return true;
      return /^data:image\/gif/i.test(u) && !lazy(img) || /(spacer|blank|transparent|pixel|clear)\.(gif|png)(\?|$)/i.test(u);
    }
    function linkOf(el) {
      try { var a = el && el.closest && el.closest('a[href]'); return a && /^https?:/i.test(a.href) ? a.href : null; } catch (e) { return null; }
    }
    function send(found, target) {
      var src = found.src;
      var post = function (s) {
        try { bridge.postMessage(JSON.stringify({t: 'press', s: s, h: linkOf(target) || linkOf(found.el)})); } catch (e) {}
      };
      if (/^blob:/i.test(src)) {
        // In-memory pictures: handed over as data, since the app can't open the page's memory.
        try {
          fetch(src).then(function (r) { return r.blob(); }).then(function (b) {
            if (!b || b.size > 8e6 || !/^image\//.test(b.type)) return;
            var fr = new FileReader();
            fr.onload = function () { post(fr.result); };
            fr.readAsDataURL(b);
          }).catch(function () {});
        } catch (e) {}
      } else if (/^(https?:|data:image\/)/i.test(src)) post(src);
    }
    // Used where the page would otherwise get its way: a text-free spot, or any real picture.
    function usable(found, target) { return found && (found.img ? !ownText(target) || found.el === target : !ownText(target)); }

    var down = null, timer = 0, menu = false;
    function stop() { if (timer) { clearTimeout(timer); timer = 0; } }
    window.addEventListener('touchstart', function (ev) {
      stop(); menu = false; down = null;
      if (!ev.isTrusted || !ev.touches || ev.touches.length !== 1) return;
      var t = ev.touches[0];
      down = {x: t.clientX, y: t.clientY, target: ev.target};
      // The page swallowed the touch (photo viewers often do, to swipe): no menu will come, so after
      // the phone's hold delay, look for a picture here.
      timer = setTimeout(function () {
        timer = 0;
        if (menu || !down) return;
        var f = findAt(down.x, down.y);
        if (usable(f, down.target)) send(f, down.target);
      }, HOLD + 300);
    }, {capture: true, passive: true});
    window.addEventListener('touchmove', function (ev) {
      if (!down || !ev.touches || !ev.touches.length) return;
      var t = ev.touches[0];
      if (Math.abs(t.clientX - down.x) > 12 || Math.abs(t.clientY - down.y) > 12) { stop(); down = null; }
    }, {capture: true, passive: true});
    function up() { stop(); down = null; }
    window.addEventListener('touchend', up, {capture: true, passive: true});
    window.addEventListener('touchcancel', up, {capture: true, passive: true});
    window.addEventListener('contextmenu', function (ev) {
      menu = true; stop();
      if (!ev.isTrusted) return;
      var target = ev.target, x = ev.clientX, y = ev.clientY;
      if (target && target.tagName === 'IMG' && blank(target)) {
        // A see-through image laid over the photo to stop saving it: offer the photo underneath.
        var under = findAt(x, y, target);
        if (under && under.img) { ev.preventDefault(); setTimeout(function () { send(under, target); }, 0); }
        return;
      }
      if (target && target.tagName === 'IMG') {
        // Right on the picture: the app's own long press shows the menu, unless the page blocks it.
        setTimeout(function () {
          if (!ev.defaultPrevented) return;
          var f = findAt(x, y);
          if (f) send(f, target);
        }, 0);
        return;
      }
      var found = findAt(x, y);
      if (!usable(found, target)) {
        // Nothing for us here (text to select, an ordinary link): unless the page blocked the menu
        // over a picture-free spot, the app's own long press handles it.
        return;
      }
      // A picture under a layer or drawn as a background: the app's own long press can't see it,
      // so this menu replaces it (and no stray text selection starts).
      ev.preventDefault();
      setTimeout(function () { send(found, target); }, 0);
    }, true);
  })();

  // The built-in password manager. In every frame (some sites sign in inside a frame). It tells the
  // app when a sign-in field gets focus (so it can offer saved passwords above the keyboard), fills
  // what you pick there, and reports a password when a form is sent (so it can offer to save it).
  // It never fills anything by itself.
  if (bridge && ${o.passwords}) (function () {
    var TEXTY = {text: 1, email: 1, tel: 1, number: 0};
    function post(o) { try { bridge.postMessage(JSON.stringify(o)); } catch (e) {} }
    function seen(el) {
      if (!el || !el.isConnected) return false;
      try {
        var r = el.getBoundingClientRect(), cs = getComputedStyle(el);
        return r.width > 2 && r.height > 2 && cs.visibility !== 'hidden' && cs.display !== 'none';
      } catch (e) { return true; }
    }
    function isPass(el) { return !!el && el.tagName === 'INPUT' && (el.type || '').toLowerCase() === 'password'; }
    function isTexty(el) { return !!el && el.tagName === 'INPUT' && TEXTY[(el.type || 'text').toLowerCase()] === 1; }
    function hint(el) {
      return ((el.name || '') + ' ' + (el.id || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' +
        (el.getAttribute('autocomplete') || '')).toLowerCase();
    }
    function inputs(root, test) { try { return [].filter.call(root.querySelectorAll('input'), test); } catch (e) { return []; } }
    function passes(root) { return inputs(root, function (i) { return isPass(i) && seen(i); }); }
    // The part of the page a field belongs to: its form, or the nearest block holding a password field.
    function scopeOf(el) {
      if (el.form) return el.form;
      var n = el.parentElement;
      for (var d = 0; n && d < 10; d++, n = n.parentElement) if (n.querySelector && n.querySelector('input[type=password]')) return n;
      return document;
    }
    function userIn(root, pass, any) {
      var all = inputs(root, function (i) { return isTexty(i) && !i.disabled && (any || seen(i)); });
      for (var k = 0; k < all.length; k++) if (/username|email/.test((all[k].getAttribute('autocomplete') || '').toLowerCase())) return all[k];
      var best = null;
      if (pass) for (var j = 0; j < all.length; j++) if (all[j].compareDocumentPosition(pass) & 4) best = all[j];
      if (best) return best;
      for (var m = 0; m < all.length; m++) if (/user|mail|login|account|phone|ident/.test(hint(all[m]))) return all[m];
      return all.length === 1 ? all[0] : null;
    }
    function looksLikeUser(el) { return el.type === 'email' || /user|mail|login|account|phone|ident/.test(hint(el)); }
    function isOld(el) { var h = hint(el); return /current-password/.test(h) || /\b(old|current)/.test(h); }
    function isNew(el, root) {
      var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
      if (ac.indexOf('new-password') >= 0) return true;
      if (ac.indexOf('current-password') >= 0) return false;
      var ps = passes(root);
      if (ps.length >= 2) return !isOld(el);
      return /new|confirm|repeat|retype|verify|signup|sign_up|register|create/.test(hint(el));
    }

    var last = null, lastKind = null;
    function onFocus(ev) {
      var el = ev.composedPath ? ev.composedPath()[0] : ev.target;
      if (!el || el.tagName !== 'INPUT' || el.disabled || el.readOnly) return;
      var kind = null, root = scopeOf(el);
      if (isPass(el)) kind = isNew(el, root) ? 'new' : 'pass';
      else if (isTexty(el)) {
        var ps = passes(root);
        if (ps.length ? userIn(root, ps[0]) === el : looksLikeUser(el)) kind = 'user';
      }
      if (!kind) return;
      last = el; lastKind = kind;
      post({t: 'pwf', k: kind, m: el.maxLength > 0 ? el.maxLength : 0});
    }
    document.addEventListener('focusin', onFocus, true);
    document.addEventListener('focusout', function (ev) {
      var el = ev.composedPath ? ev.composedPath()[0] : ev.target;
      if (el === last) post({t: 'pwb'});
    }, true);

    function setValue(el, v) {
      try { el.focus(); } catch (e) {}
      var d = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');
      if (d && d.set) d.set.call(el, v); else el.value = v;
      // Frameworks (React, Vue, Angular) only notice a value they're told about.
      el.dispatchEvent(new Event('input', {bubbles: true, composed: true}));
      el.dispatchEvent(new Event('change', {bubbles: true}));
    }
    function fill(c) {
      var el = (last && last.isConnected) ? last : document.activeElement;
      if (!el || el.tagName !== 'INPUT') return;
      var root = scopeOf(el), ps = passes(root);
      var pass = ps.filter(function (p) { return !isNew(p, root) || ps.length === 1; })[0] || ps[0];
      var user = userIn(root, pass || null);
      if (c.u && user) setValue(user, c.u);
      else if (c.u && !pass && isTexty(el)) setValue(el, c.u); // the first step of a two-step sign-in
      if (c.p && pass) setValue(pass, c.p);
      try { (pass || el).focus(); } catch (e) {}
    }
    function fillNew(p) {
      var el = (last && last.isConnected) ? last : document.activeElement;
      if (!el || el.tagName !== 'INPUT') return;
      var root = scopeOf(el);
      passes(root).forEach(function (f) { if (!isOld(f)) setValue(f, p); });
      try { el.focus(); } catch (e) {}
    }
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string' || d.indexOf('pw') !== 0) return;
      try {
        if (d.indexOf('pwfill:') === 0) fill(JSON.parse(d.slice(7)));
        else if (d.indexOf('pwgen:') === 0) fillNew(JSON.parse(d.slice(6)).p);
      } catch (e) {}
    });

    // A form was sent: report the username and password, then tell whether the sign-in seems to
    // have worked (the password field went away) so the app only offers to save one that did.
    var sent = '';
    function capture(root) {
      if (!root || !root.querySelectorAll) return;
      var filled = inputs(root, function (i) { return isPass(i) && i.value; });
      if (!filled.length) {
        var u0 = userIn(root, null, false);
        if (u0 && u0.value && looksLikeUser(u0)) post({t: 'pwu', u: u0.value.trim()});
        return;
      }
      var fresh = filled.filter(function (p) { return !isOld(p); });
      var isNewForm = filled.length >= 2 || isNew(filled[0], root);
      var pel = isNewForm && fresh.length ? fresh[fresh.length - 1] : filled[0];
      var p = pel.value;
      if (!p || p.length > 500) return;
      var uel = userIn(root, pel, true);
      var u = uel && uel.value ? uel.value.trim() : '';
      var key = u + '\n' + p;
      if (key === sent) return;
      sent = key;
      // On a change-password form, the current password tells the app which saved account it is.
      var oldEl = isNewForm ? filled.filter(isOld)[0] : null;
      post({t: 'pws', u: u, p: p, n: isNewForm ? 1 : 0, o: oldEl && oldEl !== pel ? oldEl.value : ''});
      settle(pel, p, location.href);
    }
    // Whether the sign-in went through: the password field goes away (or the address changes).
    // Checked after 2.5 s, when a wrong password has usually been answered, then each second for a
    // slow sign-in, up to 15 s.
    var watching = 0;
    function settle(pel, p, url0) {
      var id = ++watching, waited = 0;
      function check() {
        if (id !== watching) return;
        var still = pel.isConnected && seen(pel) && pel.value === p && location.href === url0;
        if (!still) { watching++; post({t: 'pwok'}); return; }
        if (waited === 0) post({t: 'pwstay'});
        waited += 1000;
        if (waited > 12500) { watching++; sent = ''; return; }
        setTimeout(check, 1000);
      }
      setTimeout(check, 2500);
    }
    document.addEventListener('submit', function (ev) { capture(ev.target); }, true);
    // Sites that sign in with a script instead of sending a form: the button tap or the Enter key.
    // Only a button that sends (not "show password", "forgot password?" and the like).
    var SENDS = /sign|log|continue|next|submit|register|join|create|enter|confirm|save|send|start|get started|\bgo\b|^ok$|weiter|anmelden|connexion|entrar|iniciar|acceder|accedi|войти|далее|登录|登入|ログイン|로그인|लॉग|साइन/i;
    var NOT_SENDS = /show|hide|reveal|visib|forgot|reset|cancel|back|close|google|apple|facebook|microsoft|github|passkey/i;
    function sends(b) {
      if ((b.type || '').toLowerCase() === 'submit' && b.form) return !NOT_SENDS.test(b.getAttribute('aria-label') || '');
      var label = ((b.innerText || b.textContent || b.value || '') + ' ' + (b.getAttribute('aria-label') || '') + ' ' + (b.id || '') + ' ' + (b.name || '')).trim();
      return label.length < 60 && SENDS.test(label) && !NOT_SENDS.test(label);
    }
    document.addEventListener('click', function (ev) {
      var t = ev.target;
      var b = t && t.closest && t.closest('button, input[type=submit], input[type=button], [role=button]');
      if (!b || isPass(b) || !sends(b)) return;
      var root = b.form || null;
      if (!root) {
        var n = b.parentElement;
        for (var d = 0; n && d < 8 && !root; d++, n = n.parentElement) if (n.querySelector && n.querySelector('input')) root = n;
      }
      if (root) capture(root);
    }, true);
    document.addEventListener('keydown', function (ev) {
      var el = ev.target;
      if (ev.key === 'Enter' && (isPass(el) || isTexty(el))) capture(scopeOf(el));
    }, true);
    // Leaving the page while a sign-in was still being checked: it moved on, so it most likely worked.
    window.addEventListener('pagehide', function () { if (watching && sent) post({t: 'pwgo'}); }, true);
  })();

  function addSheet(css) {
    try {
      var s = new CSSStyleSheet(); s.replaceSync(css);
      document.adoptedStyleSheets = document.adoptedStyleSheets.concat([s]);
    } catch (e) {
      try { var st = document.createElement('style'); st.textContent = css; (document.head || document.documentElement).appendChild(st); } catch (e2) {}
    }
  }

  if (shields && ${o.gpc} && !plain) {
    try { Object.defineProperty(Navigator.prototype, 'globalPrivacyControl', {get: function () { return true; }, configurable: true}); } catch (e) {}
  }

  var LEGACY_CSS = $css;
  if (shields && ${o.cosmetic} && isTop && !under(host, NOGEN) && LEGACY_CSS) addSheet(LEGACY_CSS);
  // (A player from another site in the page has rules of its own, too: its frame asks for them itself.)
  if (shields && bridge) {
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string') return;
      if (d.indexOf('css:') === 0 && d.length > 4) addSheet(d.slice(4));
      else if (d.indexOf('proc:') === 0) { try { procedural(JSON.parse(d.slice(5))); } catch (e) {} }
    });
    try { bridge.postMessage(JSON.stringify({t: 'css', h: location.hostname})); } catch (e) {}
    if (${o.cosmetic} && isTop && !under(host, NOGEN)) survey();
  }

  // Generic hiding, as uBlock Origin does it: report the page's classes and ids (each once) and get
  // back only the hiding rules that can match them.
  function survey() {
    var seenC = Object.create(null), seenI = Object.create(null), pc = [], pi = [], total = 0, LIMIT = 30000;
    var queue = [], qTimer = 0, sTimer = 0, mo = null;
    function note(el) {
      if (!el || el.nodeType !== 1) return;
      var id = el.id;
      if (id && typeof id === 'string' && id.length < 128 && !seenI[id]) { seenI[id] = 1; pi.push(id); total++; }
      var cl = el.classList;
      if (cl) for (var k = 0; k < cl.length; k++) { var c = cl[k]; if (c.length < 128 && !seenC[c]) { seenC[c] = 1; pc.push(c); total++; } }
    }
    function sweep(root) {
      note(root);
      if (!root.querySelectorAll) return;
      var list = root.querySelectorAll('[id],[class]');
      for (var k = 0; k < list.length; k++) note(list[k]);
    }
    function send() {
      sTimer = 0;
      if (!pc.length && !pi.length) return;
      try { bridge.postMessage(JSON.stringify({t: 'g', c: pc, i: pi})); } catch (e) {}
      pc = []; pi = [];
      if (total > LIMIT && mo) { mo.disconnect(); mo = null; }
    }
    function later() { if (!sTimer && (pc.length || pi.length)) sTimer = setTimeout(send, 30); }
    function drain() {
      qTimer = 0;
      var n = 0;
      while (queue.length && n < 1500) { sweep(queue.shift()); n++; }
      if (queue.length) qTimer = setTimeout(drain, 16);
      later();
    }
    try {
      mo = new MutationObserver(function (records) {
        for (var r = 0; r < records.length; r++) {
          var rec = records[r];
          if (rec.type === 'attributes') note(rec.target);
          else for (var a = 0; a < rec.addedNodes.length; a++) { var nd = rec.addedNodes[a]; if (nd.nodeType === 1) queue.push(nd); }
        }
        if (queue.length && !qTimer) qTimer = setTimeout(drain, 0);
        later();
      });
      mo.observe(document, {childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'id']});
    } catch (e) {}
    if (document.documentElement) sweep(document.documentElement);
    later();
    document.addEventListener('DOMContentLoaded', function () { if (document.documentElement) sweep(document.documentElement); later(); });
  }

  // uBlock Origin procedural filters: :has-text, :upward, :remove(), :matches-css and friends.
  function procedural(list) {
    if (!list || !list.length) return;
    var OPS = ['has-text', '-abp-contains', 'contains', 'upward', 'nth-ancestor', 'remove', 'matches-css', 'matches-css-before', 'matches-css-after',
      'min-text-length', 'xpath', 'has', '-abp-has', 'if', 'if-not', 'matches-attr', 'remove-attr', 'remove-class', 'style', 'matches-path', 'watch-attr', 'not', 'matches-media', 'others'];
    function textRe(a) {
      var m = /^\/(.+)\/([imsu]*)$/.exec(a);
      if (m) { try { return new RegExp(m[1], m[2]); } catch (e) { return /(?!)/; } }
      return { test: function (t) { return t.indexOf(a) >= 0; } };
    }
    var OP = new RegExp(':(' + OPS.filter(function (o) { return o !== 'has' && o !== 'not'; }).join('|') + ')\\(');
    // Where the "[" at [i] closes: a "]" or ")" in quotes doesn't count.
    function shut(s, i) {
      for (var q = ''; ++i < s.length;) { var c = s[i]; if (c === '\\') i++; else if (q) { if (c === q) q = ''; } else if (c === '"' || c === "'") q = c; else if (c === ']') return i; }
      return i;
    }
    // Where the "(" before [i] closes. In plain [text], a "[" is just a letter.
    function end(s, i, text) {
      for (var d = 1; i < s.length; i++) { var c = s[i]; if (c === '\\') i++; else if (c === '(') d++; else if (c === ')') { if (!--d) return i; } else if (c === '[' && !text) i = shut(s, i); }
      return i;
    }
    // "div:has-text(Ad):upward(2) > p": where to start, then step after step. What stands between and after them is a selector from there on.
    function parse(sel) {
      var steps = [], from = 0, base = null, i, m;
      function plain(to) {
        var t = sel.slice(from, to);
        if (to < sel.length && /\S\s*[>+~\s]\s*$/.test(t)) t += '*'; // ".box > :has-text(Ad)"
        if (base === null) base = t.trim(); else if (t.trim()) steps.push(['at', t]);
      }
      for (i = 0; i < sel.length; i++) {
        if (sel[i] === '\\') i++;
        else if (sel[i] === '[') i = shut(sel, i);
        else if (sel[i] === ':' && (m = /^:(-?[a-z][a-z-]*)\(/.exec(sel.slice(i, i + 40)))) {
          var op = m[1], mine = OPS.indexOf(op) >= 0, at = i + m[0].length, to = end(sel, at, mine && !/^(has|not|if|if-not|-abp-has)$/.test(op)), arg = sel.slice(at, to);
          // The browser does :has() and :not() itself, unless one of these steps is in it.
          if (mine && (!/^(has|not)$/.test(op) || OP.test(arg))) { plain(i); steps.push([op, arg]); from = to + 1; }
          i = to;
        }
      }
      plain(sel.length);
      return { base: base || '', steps: steps };
    }
    var rules = [];
    for (var r = 0; r < list.length; r++) { try { rules.push(parse(list[r])); } catch (e) {} }
    function apply(rule, roots) {
      var nodes;
      if (rule.base) {
        nodes = [];
        roots.forEach(function (rt) { try { var q = rt === document ? document.querySelectorAll(rule.base) : rt.querySelectorAll(':scope ' + rule.base); for (var i = 0; i < q.length; i++) nodes.push(q[i]); } catch (e) {} });
      } else nodes = roots.slice();
      var action = null;
      for (var s = 0; s < rule.steps.length; s++) {
        var op = rule.steps[s][0], a = rule.steps[s][1], next = [];
        if (op === 'at') nodes.forEach(function (n) {
          var p = n.parentElement, q = n === document ? document.querySelectorAll(a) : p ? p.querySelectorAll(':scope > :nth-child(' + (1 + [].indexOf.call(p.children, n)) + ')' + a) : [];
          for (var k = 0; k < q.length; k++) next.push(q[k]);
        });
        else if (op === 'has-text' || op === '-abp-contains' || op === 'contains') { var t = textRe(a); nodes.forEach(function (n) { if (t.test(n.textContent || '')) next.push(n); }); }
        else if (op === 'min-text-length') { var len = parseInt(a, 10) || 0; nodes.forEach(function (n) { if ((n.textContent || '').length >= len) next.push(n); }); }
        else if (op === 'upward' || op === 'nth-ancestor') {
          var num = /^\d+$/.test(a) ? parseInt(a, 10) : -1;
          nodes.forEach(function (n) { var p = n.parentElement;
            if (num >= 0) { for (var k = 1; k < num && p; k++) p = p.parentElement; }
            else { while (p && !(p.matches && p.matches(a))) p = p.parentElement; }
            if (p && p !== document.documentElement && p !== document.body) next.push(p); });
        }
        else if (op === 'has' || op === '-abp-has' || op === 'if') { var sub = parse(a); nodes.forEach(function (n) { if (apply(sub, [n]).length) next.push(n); }); }
        else if (op === 'if-not' || op === 'not') { var sub2 = parse(a); nodes.forEach(function (n) { if (!apply(sub2, [n]).length) next.push(n); }); }
        else if (op === 'matches-css' || op === 'matches-css-before' || op === 'matches-css-after') {
          var c = a.indexOf(':'), prop = a.slice(0, c).trim(), want = textRe(a.slice(c + 1).trim().replace(/^"(.*)"$/, '$1'));
          var pseudo = op === 'matches-css-before' ? '::before' : op === 'matches-css-after' ? '::after' : null;
          nodes.forEach(function (n) { try { if (want.test(getComputedStyle(n, pseudo).getPropertyValue(prop))) next.push(n); } catch (e) {} });
        }
        else if (op === 'matches-attr') {
          var mm = /^"?([^"=]+)"?(?:="?(.*?)"?)?$/.exec(a); if (!mm) return [];
          var nr = textRe(mm[1]), vr = mm[2] !== undefined ? textRe(mm[2]) : null;
          nodes.forEach(function (n) { for (var k = 0; k < n.attributes.length; k++) { var at = n.attributes[k]; if (nr.test(at.name) && (!vr || vr.test(at.value))) { next.push(n); break; } } });
        }
        else if (op === 'xpath') {
          nodes = nodes.length ? nodes : [document];
          nodes.forEach(function (n) { try { var x = document.evaluate(a, n, null, 7, null); for (var k = 0; k < x.snapshotLength; k++) next.push(x.snapshotItem(k)); } catch (e) {} });
          if (!rule.base && s === 0) nodes = [];
        }
        else if (op === 'matches-path') { if (!textRe(a).test(location.pathname + location.search)) return []; next = nodes; }
        else if (op === 'remove' || op === 'remove-attr' || op === 'remove-class' || op === 'style') { action = [op, a]; next = nodes; }
        else if (op === 'watch-attr' || op === 'matches-media' || op === 'others') { next = nodes; }
        nodes = next;
        if (!nodes.length) break;
      }
      nodes.action = action;
      return nodes;
    }
    function run() {
      for (var r = 0; r < rules.length; r++) {
        var hits = apply(rules[r], [document]), act = hits.action;
        for (var i = 0; i < hits.length; i++) {
          var n = hits[i];
          try {
            if (!act) n.style.setProperty('display', 'none', 'important');
            else if (act[0] === 'remove') n.remove();
            else if (act[0] === 'remove-attr') act[1].split('|').forEach(function (x) { n.removeAttribute(x.trim()); });
            else if (act[0] === 'remove-class') act[1].split('|').forEach(function (x) { n.classList.remove(x.trim()); });
            else if (act[0] === 'style') n.setAttribute('style', (n.getAttribute('style') || '') + ';' + act[1].replace(/!important/g, '').split(';').filter(Boolean).map(function (d) { return d + ' !important'; }).join(';'));
          } catch (e) {}
        }
      }
    }
    var timer = 0;
    var go = function () { run(); try { new MutationObserver(function () { if (timer) return; timer = setTimeout(function () { timer = 0; run(); }, 120); }).observe(document.documentElement, {childList: true, subtree: true}); } catch (e) {} };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', go); else go();
  }

  // Sign-in and "are you human?" pages: fingerprint protection's small random changes can make them
  // decide the browser "may not be secure", so they get none. Nor does YouTube's player: its bot check
  // decides whether the video is sent at all.
  var signInPage = plain || under(top, SIGNIN) || under(host, ['youtube.com', 'youtube-nocookie.com', 'youtubekids.com']);
  // Walls that ask you to turn off the ad blocker. One laid over the page is closed, with what's left
  // of it (its dark backdrop, a page that no longer scrolls or is blurred), and the app is told, so
  // that from then on this site's checks find nothing (see ShieldsManager.isQuiet). A page that is
  // nothing but such a request is reported, for the app to open it again that way. Only text about ad
  // blockers counts: sign-in, cookie and subscription boxes are left alone.
  // Menus (many links), and the sites of ad blockers themselves, aren't walls.
  if (bridge && isTop && shields && ${o.adWalls} && !signInPage && !/ad-?(block|guard)|ublock|ghostery/.test(location.hostname)) (function () {
    var WORDS = /\bad[\s\u2010-\u2015-]?block|\bblock(ing|s|ed)?\s+(our\s+|the\s+|all\s+)?ads\b|\bads\s+(are\s+)?(being\s+)?blocked|werbe-?blocker|bloqueurs?\s+de\s+pub|bloqueador(es)?\s+de\s+(an|pub)|bloc\w*\s+(della\s+|la\s+)?pubblicit|блокиров\S*\s+(рекл|объяв)|адблок|reklam\s+engel|blok\S*\s+reklam|advertentieblok|pemblokir\s+iklan|chặn\s+quảng\s+cáo|บล็อกโฆษณา|(مانع|حظر)\s+الإعلانات|विज्ञापन\s+अवरोध|(एड|ऐड)\s?ब्लॉक|広告ブロ|광고\s?차단|广告(拦截|屏蔽)|廣告(攔截|封鎖|阻擋)/i;
    var ASK = /disabl|turn(ed|ing)?\s+(it\s+)?off|switch(ed)?\s+off|activat|white-?list|allow|paus|detect|using|enabled|remov|support|stop|deaktiv|schalt|activ|disattiv|disabilit|отключ|выключ|обнаруж|kapat|devre|wyłącz|uitschak|nonaktif|matikan|tắt|ปิด|تعطيل|إيقاف|बंद|अक्षम|無効|オフ|解除|해제|꺼|끄|禁用|关闭|關閉|停用|白名/i;
    var MUST = /disabl|turn(ed|ing)?\s+(it\s+)?off|switch\s+off|white-?list|allow(ing)?\s+ads|paus|deaktiv|désactiv|desactiv|disattiv|disabilit|отключ|выключ|kapat|devre|wyłącz|uitschak|nonaktif|matikan|tắt|ปิด|تعطيل|إيقاف|बंद|無効|オフ|解除|해제|꺼|끄|禁用|关闭|關閉|停用|白名/i;
    var hid = 0, scans = 0, timer = 0, page = false, typed = false;
    function send(k) { try { bridge.postMessage(JSON.stringify({t: 'aw', k: k, n: typed ? Math.min(hid, 2) : hid})); } catch (e) {} }
    function says(t) { return t.length > 12 && t.length < 2500 && WORDS.test(t) && ASK.test(t); }
    function textOf(el) { return ((el.innerText || el.textContent || '') + (el.shadowRoot ? ' ' + el.shadowRoot.textContent : '')).trim(); }
    function floats(el) {
      if (el.tagName === 'DIALOG' || el.getAttribute('role') === 'dialog' || el.getAttribute('aria-modal') === 'true') return true;
      var c = getComputedStyle(el);
      return c.position === 'fixed' || (c.position === 'absolute' && +c.zIndex > 99);
    }
    function over(x, y, ok) {
      var best = null;
      for (var e = document.elementFromPoint(x, y); e && e !== document.body && e !== document.documentElement; e = e.parentElement) if (floats(e) && ok(e)) best = e;
      return best;
    }
    function css(el, k, v) { el.style.setProperty(k, v, 'important'); }
    function away(el) { try { if (el.close) el.close(); } catch (e) {} css(el, 'display', 'none'); }
    function backdrop(el) {
      var r = el.getBoundingClientRect();
      return r.width > innerWidth * 0.8 && r.height > innerHeight * 0.8 && textOf(el).length < 30 && !el.querySelector('video,canvas,iframe,img,input,button,form');
    }
    function free() {
      [document.documentElement, document.body].forEach(function (el) {
        if (!el) return;
        var c = getComputedStyle(el);
        if (/hidden|clip/.test(c.overflow + c.overflowY)) css(el, 'overflow', 'auto');
        if (c.position === 'fixed') css(el, 'position', 'static');
        if (c.pointerEvents === 'none') css(el, 'pointer-events', 'auto');
      });
      document.querySelectorAll('body, body > *, body > * > *').forEach(function (el) { if (/blur/.test(getComputedStyle(el).filter || '')) css(el, 'filter', 'none'); });
    }
    function scan() {
      timer = 0;
      if (++scans > 90 || !document.body) return;
      try {
        var w = innerWidth, h = innerHeight, found = false;
        [0.5, 0.3, 0.7, 0.93].forEach(function (y) {
          var wall = over(w / 2, h * y, function (e) { return says(textOf(e)) && e.querySelectorAll('a').length < 9; });
          if (wall) { away(wall); found = true; }
        });
        if (found) {
          hid++;
          for (var i = 0; i < 4; i++) { var b = over(w / 2, h / 2, backdrop); if (!b) break; away(b); }
          free();
          send('over');
        } else if (!page && document.readyState === 'complete') {
          var t = textOf(document.body);
          if (t.length < 1500 && says(t) && MUST.test(t)) { page = true; send('page'); }
        }
      } catch (e) {}
    }
    function soon() { if (!timer) timer = setTimeout(scan, 400); }
    window.addEventListener('input', function () { typed = true; }, {capture: true, passive: true});
    document.addEventListener('DOMContentLoaded', function () {
      soon();
      [1200, 2500, 4000, 6000, 9000, 14000, 22000].forEach(function (ms) { setTimeout(soon, ms); });
      try { new MutationObserver(soon).observe(document.documentElement, {childList: true, subtree: true}); } catch (e) {}
    });
    window.addEventListener('load', soon);
    // The same request in a message box.
    try { window.alert = wrapped(window.alert, {apply: function (t, th, a) { if (says(String(a[0]))) { hid++; send('over'); return; } return Reflect.apply(t, th, a); }}); } catch (e) {}
  })();

  if (shields && ${o.fingerprintGuard} && !signInPage) {
    var seed = ${o.seed} | 0;
    for (var i = 0; i < top.length; i++) seed = (seed * 31 + top.charCodeAt(i)) | 0;
    seed = seed & 0x7fffffff;
    // Maps and picture editors read back what they drew and need it exact.
    var here = host + location.pathname;
    var exact = ${JSONArray(o.trueCanvas.toList())}.some(function (p) { return here.indexOf(p) === 0; });
    function farble(data) {
      // A few pixels (a colour picker, a tap on a 3D model) tell nothing about the phone.
      if (exact || !data || data.length < 1024) return;
      var s = seed;
      for (var i = 0; i < data.length; i += 4) {
        s = (s * 1103515245 + 12345) & 0x7fffffff;
        if ((s & 31) === 0) data[i] = data[i] ^ 1;
      }
    }
    try {
      var C2D = CanvasRenderingContext2D.prototype, gid = C2D.getImageData;
      // Wrapped, not replaced: the browser's own function still answers to toString(), name and length.
      C2D.getImageData = wrapped(gid, {apply: function (t, th, a) { var img = Reflect.apply(t, th, a); try { farble(img.data); } catch (e) {} return img; }});
      var HC = HTMLCanvasElement.prototype, tdu = HC.toDataURL, tb = HC.toBlob;
      var copy = function (c) {
        if (!c.width || !c.height || c.width * c.height > 4194304) return null;
        var o = document.createElement('canvas'); o.width = c.width; o.height = c.height;
        var x = o.getContext('2d'); x.drawImage(c, 0, 0);
        var img = gid.call(x, 0, 0, o.width, o.height); farble(img.data); x.putImageData(img, 0, 0);
        return o;
      };
      HC.toDataURL = wrapped(tdu, {apply: function (t, th, a) { try { var o = copy(th); if (o) return Reflect.apply(t, o, a); } catch (e) {} return Reflect.apply(t, th, a); }});
      HC.toBlob = wrapped(tb, {apply: function (t, th, a) { try { var o = copy(th); if (o) return Reflect.apply(t, o, a); } catch (e) {} return Reflect.apply(t, th, a); }});
    } catch (e) {}
    try {
      var AB = AudioBuffer.prototype, gcd = AB.getChannelData, done = new WeakSet();
      AB.getChannelData = wrapped(gcd, {apply: function (t, th, a) {
        var d = Reflect.apply(t, th, a);
        if (!done.has(d)) { try { var s = seed; for (var i = 0; i < d.length; i += 97) { s = (s * 1103515245 + 12345) & 0x7fffffff; d[i] += (s & 1) ? 1e-7 : -1e-7; } done.add(d); } catch (e) {} }
        return d;
      }});
    } catch (e) {}
    // The same for the two numbers: the browser's own getters, wrapped, answering 8.
    var fixed = function (name) {
      try {
        var d = Object.getOwnPropertyDescriptor(Navigator.prototype, name);
        if (!d || !d.get) return;
        Object.defineProperty(Navigator.prototype, name, {get: wrapped(d.get, {apply: function () { return 8; }}), set: d.set, enumerable: d.enumerable, configurable: true});
      } catch (e) {}
    };
    fixed('hardwareConcurrency');
    fixed('deviceMemory');
    // The same for pictures drawn away from the page, and for 3D.
    try {
      var OC = window.OffscreenCanvas && OffscreenCanvas.prototype, OX = window.OffscreenCanvasRenderingContext2D && OffscreenCanvasRenderingContext2D.prototype;
      if (OX) {
        var ogid = OX.getImageData;
        OX.getImageData = wrapped(ogid, {apply: function (t, th, a) { var img = Reflect.apply(t, th, a); try { farble(img.data); } catch (e) {} return img; }});
        OC.convertToBlob = wrapped(OC.convertToBlob, {apply: function (t, th, a) {
          try {
            if (th.width && th.height && th.width * th.height <= 4194304) {
              var o = new OffscreenCanvas(th.width, th.height), x = o.getContext('2d');
              x.drawImage(th, 0, 0);
              var img = ogid.call(x, 0, 0, o.width, o.height); farble(img.data); x.putImageData(img, 0, 0);
              return Reflect.apply(t, o, a);
            }
          } catch (e) {}
          return Reflect.apply(t, th, a);
        }});
      }
    } catch (e) {}
    // The exact graphics chip narrows a phone down to a few models: pages get a common one of the same make.
    var chip = function (v) {
      return typeof v !== 'string' ? v : v.replace(/Adreno \(TM\) \d+/, 'Adreno (TM) 650').replace(/Mali-[A-Z]\d+( M[CP]\d+)?/, 'Mali-G78')
        .replace(/PowerVR [\w-]+ [\w-]+/, 'PowerVR Rogue GE8320').replace(/Xclipse \d+/, 'Xclipse 920');
    };
    ['WebGLRenderingContext', 'WebGL2RenderingContext'].forEach(function (k) {
      try {
        var G = window[k] && window[k].prototype;
        if (!G) return;
        G.getParameter = wrapped(G.getParameter, {apply: function (t, th, a) { var v = Reflect.apply(t, th, a); return a[0] === 37446 ? chip(v) : v; }});
        G.readPixels = wrapped(G.readPixels, {apply: function (t, th, a) {
          var r = Reflect.apply(t, th, a);
          try { if (a[6] instanceof Uint8Array || a[6] instanceof Uint8ClampedArray) farble(a[6]); } catch (e) {}
          return r;
        }});
      } catch (e) {}
    });
    // Sound, measured another way.
    try {
      var hum = function (d) { if (!d || d.length < 128) return; var s = seed; for (var i = 0; i < d.length; i += 97) { s = (s * 1103515245 + 12345) & 0x7fffffff; d[i] += (s & 1) ? 1e-7 : -1e-7; } };
      var AN = window.AnalyserNode && AnalyserNode.prototype;
      if (AN) ['getFloatFrequencyData', 'getFloatTimeDomainData'].forEach(function (k) {
        if (AN[k]) AN[k] = wrapped(AN[k], {apply: function (t, th, a) { var r = Reflect.apply(t, th, a); try { hum(a[0]); } catch (e) {} return r; }});
      });
      var AC = window.AudioBuffer && AudioBuffer.prototype;
      if (AC && AC.copyFromChannel) AC.copyFromChannel = wrapped(AC.copyFromChannel, {apply: function (t, th, a) { var r = Reflect.apply(t, th, a); try { hum(a[0]); } catch (e) {} return r; }});
    } catch (e) {}
    // Your connection, your battery, which apps you have, and Chrome's own ways of telling sites what you
    // like: no page needs them, so, as in Brave, they aren't there.
    [[Navigator.prototype, ['connection', 'getBattery', 'getInstalledRelatedApps', 'joinAdInterestGroup', 'leaveAdInterestGroup', 'updateAdInterestGroups',
      'clearOriginJoinedAdInterestGroups', 'runAdAuction', 'canLoadAdAuctionFencedFrame', 'createAuctionNonce', 'getInterestGroupAdAuctionData']],
      [Document.prototype, ['browsingTopics', 'interestCohort']], [window, ['sharedStorage']]].forEach(function (x) {
      x[1].forEach(function (k) { try { if (k in x[0]) delete x[0][k]; } catch (e) {} });
    });
  }

  // Media that plays, for the media notification, the lock screen, the floating window and background
  // play: what it is, whether it plays, and the controls. And for the Grabber, every source a player
  // plays from: the file, or the playlist (HLS, DASH) it streams from, found by what the server says it
  // is ("/play?id=…" names nothing), not only by the address. Protected (DRM) media is left alone.
  if (bridge && !safe) (function () {
    function send(o) { try { bridge.postMessage(JSON.stringify(o)); } catch (e) {} }
    var cur = null, acts = {}, last = '', told = {}, nTold = 0, watched = new WeakSet(), peek = new WeakSet();
    var M = HTMLMediaElement.prototype;
    function abs(u) { try { return new URL(u, location.href).href; } catch (e) { return ''; } }
    function on(el) { return el && !el.paused && !el.ended; }
    function loud(el) { return on(el) && !el.muted && el.volume > 0; }
    var sAt = 0, sWas = false;
    function sounding() {
      if (loud(cur)) return true;
      if (Date.now() - sAt < 250) return sWas;
      sAt = Date.now(); sWas = false;
      var els = document.querySelectorAll('video,audio');
      for (var i = 0; i < els.length; i++) if (loud(els[i])) { sWas = true; break; }
      return sWas;
    }
    function state(ev) {
      var el = ev.target;
      if (!(el instanceof HTMLMediaElement)) return;
      if (ev.type === 'play' || ev.type === 'playing' || !cur || (!on(cur) && on(el))) cur = el;
      if (el !== cur) return;
      var md = null, art = '';
      try { md = navigator.mediaSession && navigator.mediaSession.metadata; } catch (e) {}
      try { if (md && md.artwork && md.artwork.length) art = md.artwork[md.artwork.length - 1].src; } catch (e) {}
      if (!art && el.poster) art = el.poster;
      if (!art) { var og = document.querySelector('meta[property="og:image"]'); if (og) art = og.content; }
      var src = el.currentSrc || el.src || '';
      var o = {t: 'mp', s: el.ended ? 2 : el.paused ? 0 : 1, ti: (md && md.title) || document.title || '', ar: (md && md.artist) || '',
        art: art ? abs(art) : '', d: isFinite(el.duration) ? el.duration : -1, v: el.tagName === 'VIDEO' && el.videoWidth > 0 ? 1 : 0,
        w: el.videoWidth || 0, h: el.videoHeight || 0, a: (!el.muted && el.volume > 0) ? 1 : 0, n: acts.nexttrack ? 1 : 0,
        b: acts.previoustrack ? 1 : 0, u: /^https?:/.test(src) ? src : '', r: location.href, x: el.mediaKeys ? 1 : 0, rt: el.playbackRate || 1};
      var k = JSON.stringify(o);
      if (k === last && ev.type !== 'seeked') return;
      last = k; o.p = el.currentTime || 0;
      send(o);
      if (!o.x && o.u && typeof report === 'function') report(o.u, el.tagName === 'AUDIO' ? 'audio' : 'video');
    }
    var EVS = ['play', 'playing', 'pause', 'ended', 'emptied', 'loadedmetadata', 'volumechange', 'durationchange', 'seeked', 'ratechange', 'resize'];
    EVS.forEach(function (k) { document.addEventListener(k, state, true); });
    // A player inside a shadow root: its events never reach the document, so they're watched on it.
    try {
      M.play = wrapped(M.play, {apply: function (t, el, a) {
        try { if (!watched.has(el) && el.getRootNode && el.getRootNode() !== document) { watched.add(el); EVS.forEach(function (k) { el.addEventListener(k, state); }); } } catch (e) {}
        return Reflect.apply(t, el, a);
      }});
    } catch (e) {}
    try {
      var MS = window.MediaSession && MediaSession.prototype;
      if (MS && MS.setActionHandler) MS.setActionHandler = wrapped(MS.setActionHandler, {apply: function (t, th, a) {
        try { acts[a[0]] = a[1]; } catch (e) {}
        return Reflect.apply(t, th, a);
      }});
    } catch (e) {}
    bridge.addEventListener('message', function (ev) {
      var d = ev.data;
      if (typeof d !== 'string' || d.indexOf('mc:') !== 0) return;
      var c = d.slice(3), el = cur;
      try {
        if (c === 'rect') {
          // For the floating window: where the video is on the page (the playing one, else the biggest
          // video or player frame in sight), brought into view first if it was scrolled away.
          if (!el && isTop) {
            var best = null, area = 0;
            document.querySelectorAll('video, iframe').forEach(function (v) { var q = v.getBoundingClientRect(), a = q.width * q.height; if (a > area) { area = a; best = v; } });
            el = best;
          }
          if (!el) return;
          var r = el.getBoundingClientRect();
          if (r.bottom <= 0 || r.top >= window.innerHeight) { el.scrollIntoView({block: 'start'}); r = el.getBoundingClientRect(); }
          send({t: 'mr', x: r.left, y: r.top, w: r.width, h: r.height, vw: window.innerWidth, f: isTop ? 0 : 1});
          return;
        }
        if (c === 'next' || c === 'prev') { var h = acts[c === 'next' ? 'nexttrack' : 'previoustrack']; if (h) h({action: c === 'next' ? 'nexttrack' : 'previoustrack'}); return; }
        if (!el) return;
        if (c === 'play') { var pr = el.play(); if (pr && pr.catch) pr.catch(function () {}); }
        else if (c === 'pause') el.pause();
        else if (c.indexOf('seek:') === 0) el.currentTime = Math.max(0, Math.min(isFinite(el.duration) ? el.duration : 1e9, el.currentTime + parseFloat(c.slice(5))));
        else if (c.indexOf('to:') === 0) el.currentTime = parseFloat(c.slice(3));
      } catch (e) {}
    });
    // Background play: while something plays with sound, the page is told it's still in sight, so it
    // doesn't stop when you leave the app or the screen turns off.
    try {
      var D = Document.prototype;
      [['hidden', false], ['webkitHidden', false], ['visibilityState', 'visible'], ['webkitVisibilityState', 'visible']].forEach(function (p) {
        var g = Object.getOwnPropertyDescriptor(D, p[0]);
        if (!g || !g.get) return;
        Object.defineProperty(D, p[0], {get: wrapped(g.get, {apply: function (t, th, a) { return sounding() ? p[1] : Reflect.apply(t, th, a); }}), enumerable: g.enumerable, configurable: true});
      });
      ['visibilitychange', 'webkitvisibilitychange'].forEach(function (k) {
        window.addEventListener(k, function (e) { if (sounding()) e.stopImmediatePropagation(); }, true);
      });
    } catch (e) {}
    // Sources by what the server answers. A piece of a whole file (bytestart=…, range=…) is reported as
    // the whole file: the same address without the piece.
    function told1(u, k) {
      u = abs(u);
      if (!/^https?:/.test(u) || told[u] || nTold > 60) return;
      if (/\.(m4s|ts|m4f|cmf[va]|aac)(\?|$)|[\/_-](seg|segment|chunk|frag|fragment)[-_]?\d+/i.test(u)) return;
      told[u] = 1; nTold++;
      send({t: 'media', u: u, k: k, ti: document.title || '', r: location.href, s: 1});
    }
    function whole(u) {
      try {
        var x = new URL(u), q = x.searchParams, cut = false;
        ['bytestart', 'byteend', 'range'].forEach(function (p) { if (/^[\d-]+$/.test(q.get(p) || 'x')) { q.delete(p); cut = true; } });
        return cut ? x.href : u;
      } catch (e) { return u; }
    }
    function sniff(u, type, peek) {
      type = String(type || '').toLowerCase().split(';')[0].trim();
      if (!u || (cur && cur.mediaKeys)) return;
      if (/mpegurl/.test(type)) told1(u, 'hls');
      else if (type === 'application/dash+xml') told1(u, 'dash');
      else if (/^(video|audio)\//.test(type) && !/mp2t|iso\.segment/.test(type)) told1(whole(u), type.charAt(0) === 'a' ? 'audio' : 'video');
      else if (peek && /^(text\/plain|application\/octet-stream|binary\/octet-stream|)$/.test(type)) return true;
    }
    function looks(u, text) {
      var h = String(text || '').slice(0, 400);
      if (h.indexOf('#EXTM3U') === 0) told1(u, 'hls'); else if (/<MPD[\s>]/.test(h)) told1(u, 'dash');
    }
    try {
      var F = window.fetch;
      if (F) window.fetch = wrapped(F, {apply: function (t, th, a) {
        var p = Reflect.apply(t, th, a);
        try {
          p.then(function (r) {
            try {
              if (r.type === 'opaque') return;
              var len = +(r.headers.get('content-length') || 0);
              if (sniff(r.url, r.headers.get('content-type'), true) && len > 0 && len < 200000) r.clone().text().then(function (x) { looks(r.url, x); }, function () {});
            } catch (e) {}
          }, function () {});
        } catch (e) {}
        return p;
      }});
    } catch (e) {}
    try {
      var X = XMLHttpRequest.prototype, xs = X.send;
      X.send = wrapped(xs, {apply: function (t, th, a) {
        try {
          th.addEventListener('readystatechange', function () {
            try {
              if (th.readyState === 2 && sniff(th.responseURL, th.getResponseHeader('content-type'), true)) peek.add(th);
              else if (th.readyState === 4 && peek.has(th) && (th.responseType === '' || th.responseType === 'text')) looks(th.responseURL, th.responseText);
            } catch (e) {}
          });
        } catch (e) {}
        return Reflect.apply(t, th, a);
      }});
    } catch (e) {}
  })();

  // YouTube's video can be slid down to have it alone on the screen, as in YouTube's own app. The app moves the page for that
  // (see media/VideoSlide); the page only says where its player is, whether a finger is on it, and the colours at the video's
  // edges for the light around it. YouTube's own pull (a jump to full screen that turns the picture sideways) gets no moves.
  if (bridge && isTop && !safe && under(host, ['youtube.com'])) (function () {
    var alone = false, fx = 0, fy = 0, whose = 0, was = '', small = null, timer = 0, LIES = '[role="dialog"],[aria-modal="true"],dialog,tp-yt-iron-overlay-backdrop,bottom-sheet-container,.dialog-container';
    function player() {
      if (!/^\/(watch|live\/)/.test(location.pathname) || document.fullscreenElement || innerHeight <= innerWidth) return null;
      var v = document.querySelector('#movie_player video, .html5-video-player video');
      var p = v && (v.closest('#movie_player, .html5-video-player') || v), r = p && p.getBoundingClientRect();
      return r && r.width > innerWidth * 0.9 && r.height > 80 && r.height < innerHeight * 0.8 && r.top > -2 && r.top < innerHeight * 0.3 ? {v: v, r: r} : null;
    }
    function edges(v) {
      try {
        if (!small) { small = document.createElement('canvas'); small.width = 12; small.height = 8; small = small.getContext('2d', {willReadFrequently: true}); }
        small.drawImage(v, 0, 0, 12, 8);
        var d = small.getImageData(0, 0, 12, 8).data, out = [];
        [0, 6].forEach(function (y) {
          for (var x = 0; x < 12; x += 4) {
            var c = [0, 0, 0];
            for (var j = y; j < y + 2; j++) for (var i = x; i < x + 4; i++) for (var k = 0; k < 3; k++) c[k] += d[(j * 12 + i) * 4 + k] / 8;
            out.push((Math.round(c[0]) << 16) + (Math.round(c[1]) << 8) + Math.round(c[2]));
          }
        });
        return out;
      } catch (e) { return undefined; }
    }
    function say(p, finger) {
      var r = p && p.r;
      try { bridge.postMessage(JSON.stringify(r ? {t: 'vs', x: r.left, y: r.top, w: r.width, h: r.height, vw: innerWidth, d: finger ? 1 : 0, c: alone ? edges(p.v) : undefined} : {t: 'vs', w: 0})); } catch (e) {}
    }
    // Said once for each place it has, so that a finger is known to be on it from its first move.
    function look() {
      var p = document.hidden ? null : player(), k = p ? [p.r.left, p.r.top, p.r.width, p.r.height, location.href].join() : '';
      if (document.hidden || (k === was && !alone)) return;
      was = k; say(p);
    }
    setInterval(function () { if (!alone) look(); }, 1000);
    bridge.addEventListener('message', function (ev) {
      if (ev.data !== 'vs:1' && ev.data !== 'vs:0') return;
      alone = ev.data === 'vs:1'; clearInterval(timer);
      if (alone) { look(); timer = setInterval(look, 400); }
    });
    function moved(e) {
      var t = e.touches ? e.touches[0] : e;
      if (!t) return;
      if (!whose) {
        var dx = t.clientX - fx, dy = t.clientY - fy;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < 4) return;
        whose = Math.abs(dy) > Math.abs(dx) * 1.2 && (dy > 0 || alone) ? 1 : 2;
      }
      if (whose === 1) e.stopImmediatePropagation();
    }
    window.addEventListener('touchstart', function (e) {
      window.removeEventListener('touchmove', moved, true); window.removeEventListener('pointermove', moved, true);
      try {
        var t = e.touches[0], p = e.touches.length === 1 && player(), r = p && p.r;
        if (!r || t.clientX < r.left || t.clientX > r.right || t.clientY < r.top || t.clientY > r.bottom) return;
        if (!alone && e.target.closest && e.target.closest(LIES) && !e.target.closest('#player-container-id, #movie_player')) { was = ''; say(null); return; }
        fx = t.clientX; fy = t.clientY; whose = 0; say(p, true);
        ['touchmove', 'pointermove'].forEach(function (k) { window.addEventListener(k, moved, {capture: true, passive: true}); });
      } catch (x) {}
    }, {capture: true, passive: true});
  })();

  if (bridge) {
    var seen = {}, timer = 0;
    var report = function (u, k) {
      try {
        if (safe || !u || /^(blob|data|mediastream):/.test(u)) return;
        var a = new URL(u, location.href).href;
        if (seen[a]) return; seen[a] = 1;
        bridge.postMessage(JSON.stringify({t: 'media', u: a, k: k, ti: document.title || '', r: location.href}));
      } catch (e) {}
    };
    var scan = function () {
      try {
        var els = document.querySelectorAll('video, audio, video source, audio source');
        for (var i = 0; i < els.length; i++) {
          var el = els[i], p = el.tagName === 'SOURCE' ? el.parentElement : el;
          if (p && p.mediaKeys) continue; // protected (DRM)
          report(el.currentSrc || el.src, (p && p.tagName === 'AUDIO') ? 'audio' : 'video');
        }
      } catch (e) {}
    };
    document.addEventListener('DOMContentLoaded', function () {
      scan();
      try {
        new MutationObserver(function () { clearTimeout(timer); timer = setTimeout(scan, 600); })
          .observe(document.documentElement, {childList: true, subtree: true, attributes: true, attributeFilter: ['src']});
      } catch (e) {}
    });
    // Pull down to refresh: tell the app when a touch starts inside a box the page scrolls by
    // itself (Gmail, chat apps…) that isn't at its top, so pulling there scrolls instead of reloading.
    var innerUp = -1, keeps = -1;
    // A page that keeps pulls at its top for itself (overscroll-behavior: none or contain, as maps,
    // chats and web apps do) gets no pull to refresh, as in Chrome.
    var keepsPull = function () {
      var els = [document.documentElement, document.body, document.scrollingElement];
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (!el) continue;
        var cs = getComputedStyle(el);
        var ob = cs.overscrollBehaviorY || String(cs.overscrollBehavior || '').split(' ').pop();
        if (ob === 'none' || ob === 'contain') return 1;
      }
      return 0;
    };
    var scroller = function (el) {
      for (; el && el.nodeType === 1 && el !== document.documentElement && el !== document.body; el = el.parentElement) {
        var oy = getComputedStyle(el).overflowY;
        if ((oy === 'auto' || oy === 'scroll' || oy === 'overlay') && el.scrollHeight > el.clientHeight + 1) return el;
      }
      return null;
    };
    window.addEventListener('touchstart', function (e) {
      try {
        var el = scroller(e.target);
        var up = (el && el.scrollTop > 0) ? 1 : 0;
        var k = isTop ? keepsPull() : 0;
        if (up !== innerUp || k !== keeps) { innerUp = up; keeps = k; bridge.postMessage(JSON.stringify({t: 'tu', v: up, o: k})); }
      } catch (x) {}
    }, {capture: true, passive: true});
    var sendForm = function (f, submitter) {
      try {
        if (safe || !f || String(f.method || '').toLowerCase() !== 'post') return;
        // Passwords, cards and codes never leave the page: this copy is only for download buttons.
        if ([].some.call(f.elements, function (i) { return i.type === 'password' || /^cc-|one-time|passw|card|cvv|cvc|otp|secret|iban/i.test(i.getAttribute('autocomplete') || i.name || ''); })) return;
        var fd; try { fd = new FormData(f, submitter || undefined); } catch (x) { fd = new FormData(f); }
        var q = new URLSearchParams();
        fd.forEach(function (v, k) { if (typeof v === 'string') q.append(k, v); });
        var act = new URL(f.getAttribute('action') || location.href, location.href).href;
        bridge.postMessage(JSON.stringify({t: 'form', a: act, b: q.toString(), r: location.href}));
      } catch (e) {}
    };
    window.addEventListener('submit', function (e) { sendForm(e.target, e.submitter); }, true);
    try {
      var nativeSubmit = HTMLFormElement.prototype.submit;
      HTMLFormElement.prototype.submit = wrapped(nativeSubmit, {apply: function (t, th, a) { sendForm(th); return Reflect.apply(t, th, a); }});
    } catch (e) {}
    document.addEventListener('loadedmetadata', function (e) {
      var el = e.target;
      if (el && el.currentSrc && !el.mediaKeys) report(el.currentSrc, el.tagName === 'AUDIO' ? 'audio' : 'video');
    }, true);
  }
})();
""".let(::compact)
    }

    /**
     * Every page and frame parses this script, so it goes out without its comments and indentation
     * (a quarter of its size). The script has no multi-line strings, so whole lines are safe to trim.
     */
    internal fun compact(js: String): String =
        js.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.joinToString("\n")
}
