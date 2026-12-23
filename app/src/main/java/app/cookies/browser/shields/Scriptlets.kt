package app.cookies.browser.shields

import org.json.JSONArray

/**
 * Cookies' own versions of the most used uBlock Origin scriptlets: small pieces of script that
 * run at the start of a page to defuse its ad and anti-adblock code, called from filter rules like
 * `example.com##+js(set-constant, adsEnabled, false)`. These are written for Cookies (not copied
 * from uBO) and follow the behaviour described in uBO's scriptlet documentation. Scriptlets that
 * aren't here are skipped.
 */
object Scriptlets {

    /** "set-constant, a.b, false" → ["set-constant", "a.b", "false"]. Commas can be escaped as \, */
    fun parse(call: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        var quote: Char? = null
        while (i < call.length) {
            val ch = call[i]
            when {
                ch == '\\' && i + 1 < call.length && call[i + 1] == ',' -> { cur.append(','); i++ }
                quote == null && (ch == '\'' || ch == '"') && cur.isBlank() -> { quote = ch; cur.setLength(0) }
                quote != null && ch == quote -> quote = null
                quote == null && ch == ',' -> { out.add(cur.toString().trim()); cur.setLength(0) }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return if (out.firstOrNull().isNullOrEmpty()) emptyList() else out
    }

    /** The script for one page: the library plus one call per rule. Empty when nothing applies. */
    fun build(calls: List<String>): String {
        val parsed = calls.map { parse(it) }.filter { it.isNotEmpty() && canonical(it[0]) != null }
        if (parsed.isEmpty()) return ""
        val arr = JSONArray()
        for (p in parsed) arr.put(JSONArray(listOf(canonical(p[0])) + p.drop(1)))
        return "(function(){if(window.__cookiesSL)return;try{Object.defineProperty(window,'__cookiesSL',{value:1});}catch(e){}\n" +
            LIBRARY + "\nvar calls=" + arr + ";for(var i=0;i<calls.length;i++){var c=calls[i];try{S[c[0]].apply(null,c.slice(1));}catch(e){}}})();"
    }

    private val aliases = mapOf(
        "set" to "set-constant", "set-constant.js" to "set-constant", "trusted-set" to "set-constant", "trusted-set-constant" to "set-constant",
        "aopr" to "abort-on-property-read", "abort-on-property-read.js" to "abort-on-property-read",
        "aopw" to "abort-on-property-write", "abort-on-property-write.js" to "abort-on-property-write",
        "acs" to "abort-current-script", "acis" to "abort-current-script", "abort-current-inline-script" to "abort-current-script", "abort-current-script.js" to "abort-current-script",
        "nostif" to "no-setTimeout-if", "prevent-setTimeout" to "no-setTimeout-if", "setTimeout-defuser" to "no-setTimeout-if",
        "nosiif" to "no-setInterval-if", "prevent-setInterval" to "no-setInterval-if", "setInterval-defuser" to "no-setInterval-if",
        "aeld" to "prevent-addEventListener", "addEventListener-defuser" to "prevent-addEventListener",
        "no-fetch-if" to "prevent-fetch", "no-xhr-if" to "prevent-xhr", "trusted-prevent-xhr" to "prevent-xhr",
        "nowoif" to "prevent-window-open", "window.open-defuser" to "prevent-window-open", "no-window-open-if" to "prevent-window-open",
        "noeval-if" to "noeval-if", "prevent-eval-if" to "noeval-if", "noeval" to "noeval-if", "silent-noeval" to "noeval-if",
        "rmnt" to "remove-node-text", "rpnt" to "replace-node-text", "trusted-rpnt" to "replace-node-text", "trusted-replace-node-text" to "replace-node-text",
        "ra" to "remove-attr", "rc" to "remove-class",
        "nano-sib" to "adjust-setInterval", "nano-setInterval-booster" to "adjust-setInterval",
        "nano-stb" to "adjust-setTimeout", "nano-setTimeout-booster" to "adjust-setTimeout",
        "json-prune" to "json-prune", "json-prune-fetch-response" to "json-prune-fetch-response", "json-prune-xhr-response" to "json-prune-xhr-response",
        "set-local-storage-item" to "set-local-storage-item", "set-session-storage-item" to "set-session-storage-item",
        "set-cookie" to "set-cookie", "trusted-set-cookie" to "set-cookie",
        "remove-cookie" to "remove-cookie", "cookie-remover" to "remove-cookie",
        "nowebrtc" to "nowebrtc", "set-attr" to "set-attr",
        "nobab" to "nobab", "bab-defuser" to "nobab",
        "popads-dummy" to "popads-dummy", "popads.net" to "popads-dummy",
        "aost" to "abort-on-stack-trace", "abort-on-stack-trace" to "abort-on-stack-trace",
        "cookies-hide-promo" to "cookies-hide-promo",
        "nofab" to "nofab", "fuckadblock.js-3.2.0" to "nofab",
        "alert-buster" to "alert-buster", "spoof-css" to "spoof-css",
        "norafif" to "no-raf-if", "no-requestAnimationFrame-if" to "no-raf-if", "prevent-requestAnimationFrame" to "no-raf-if",
        "refresh-defuser" to "prevent-refresh", "prevent-refresh" to "prevent-refresh",
        "prevent-innerHTML" to "prevent-innerHTML",
        "trusted-suppress-native-method" to "suppress-native-method",
        "trusted-prevent-dom-bypass" to "prevent-dom-bypass",
        "trusted-override-element-method" to "override-element-method",
        "trusted-replace-argument" to "replace-argument",
        "trusted-prevent-fetch" to "prevent-fetch",
        "trusted-set-attr" to "set-attr", "trusted-create-html" to "create-html",
        "trusted-set-local-storage-item" to "trusted-set-local-storage-item", "trusted-set-session-storage-item" to "trusted-set-session-storage-item",
    )

    /** The library's own names work as they are: rules use both the long and the short ones. */
    private val own = aliases.values.toSet()

    private fun canonical(name: String): String? = name.removeSuffix(".js").let { n -> aliases[n] ?: n.takeIf { it in own } } ?: aliases[name]

    // The library. Every function takes the rule's arguments as strings.
    private val LIBRARY = """
var S={};
function pat(s){ if(!s||s==='*')return /^/; var neg=false;
  if(s.charAt(0)==='!'){neg=true;s=s.slice(1);}
  var m=/^\/(.+)\/([gimsu]*)$/.exec(s), re;
  if(m){ try{re=new RegExp(m[1],m[2]);}catch(e){re=/(?!)/;} } else re=new RegExp(s.replace(/[.*+?^${'$'}{}()|[\]\\]/g,'\\${'$'}&'));
  return neg?{test:function(t){return !re.test(t);}}:re; }
var SKIP={};
// A rule's value, as uBO reads it. "json:" values (trusted rules) are JSON: json:"visible" is the
// text visible, not 'json:"visible"' (which made YouTube think the page was never on screen).
// {"value": …} is the long form, whose value is the part inside.
function val(v){
  if(typeof v!=='string')return v;
  if(v.indexOf('json:')===0){ try{ return JSON.parse(v.slice(5)); }catch(e){ return SKIP; } }
  if(/^'.*'$/.test(v)&&v.length>1&&v.charAt(1)==='{'){ v=v.slice(1,-1); }
  if(v.charAt(0)==='{'&&v.length>2){ try{ var o=JSON.parse(v); if(o&&typeof o==='object'&&Object.prototype.hasOwnProperty.call(o,'value'))return o.value; }catch(e){} }
  switch(v){ case 'undefined':return undefined; case 'false':return false; case 'true':return true; case 'null':return null;
  case "''":case '""':case 'emptyStr':return ''; case 'noopFunc':return function(){}; case 'trueFunc':return function(){return true;};
  case 'falseFunc':return function(){return false;}; case 'emptyArr':case '[]':return []; case 'emptyObj':case '{}':return {};
  case 'noopCallbackFunc':return function(){return function(){};}; case 'throwFunc':return function(){throw new Error();};
  case 'yes':return 'yes'; case 'no':return 'no'; case '-1':return -1; case '-0':return -0; }
  if(/^-?\d+(\.\d+)?$/.test(v)){ var n=Number(v); if(Math.abs(n)<=32767)return n; }
  if(/^'.*'$/.test(v))return v.slice(1,-1);
  try{ return JSON.parse(v);}catch(e){}
  return v; }
// Runs fn(owner, prop) once the chain a.b.c exists, trapping missing links on the way.
function chain(path, fn){
  var parts=path.split('.'); var owner=window;
  (function walk(o, i){
    var p=parts[i];
    if(i===parts.length-1){ fn(o,p); return; }
    var v=o[p];
    if(v instanceof Object || (typeof v==='object'&&v!==null)){ walk(v,i+1); return; }
    if(v!==undefined)return;
    // Several rules can wait for the same object (ytInitialPlayerResponse.adPlacements, .playerAds,
    // .adSlots): each wait hands the object on to the one set before it, so all of them run.
    var d0=Object.getOwnPropertyDescriptor(o,p); if(d0&&!d0.configurable)return;
    var prevGet=d0&&d0.get, prevSet=d0&&d0.set, stored;
    try{ Object.defineProperty(o,p,{configurable:true,enumerable:true,
      get:function(){ return prevGet?prevGet.call(this):stored; },
      set:function(nv){
        if(prevSet){ prevSet.call(this,nv); } else { stored=nv; if(nv instanceof Object||(typeof nv==='object'&&nv!==null)){ try{ Object.defineProperty(o,p,{value:nv,writable:true,configurable:true,enumerable:true}); }catch(e){} } }
        if(nv instanceof Object||(typeof nv==='object'&&nv!==null))walk(nv,i+1); }}); }catch(e){}
  })(owner,0); }
function abortErr(){ return new ReferenceError('aborted'); }
S['set-constant']=function(path, v, opt, as){ if(!path)return; var value=val(v); if(value===SKIP)return;
  // "as, function" and the like: the value handed over the way the page expects it.
  if(opt==='as'){ var inner=value;
    if(as==='function'){ value=function(){return inner;}; }
    else if(as==='callback'){ value=function(){return function(){return inner;};}; }
    else if(as==='resolved'){ value=Promise.resolve(inner); }
    else if(as==='rejected'){ value=Promise.reject(inner); value.catch(function(){}); } }
  chain(path,function(o,p){ try{ Object.defineProperty(o,p,{configurable:false,get:function(){return value;},set:function(){}}); }catch(e){ try{o[p]=value;}catch(e2){} } }); };
S['abort-on-property-read']=function(path){ if(!path)return;
  chain(path,function(o,p){ try{ Object.defineProperty(o,p,{configurable:false,get:function(){throw abortErr();},set:function(){}}); }catch(e){} }); };
S['abort-on-property-write']=function(path){ if(!path)return;
  chain(path,function(o,p){ var cur=o[p]; try{ Object.defineProperty(o,p,{configurable:false,get:function(){return cur;},set:function(){throw abortErr();}}); }catch(e){} }); };
S['abort-current-script']=function(path, needle){ if(!path)return; var re=pat(needle);
  var me=document.currentScript;
  chain(path,function(o,p){
    var d=Object.getOwnPropertyDescriptor(o,p), value=o[p];
    var check=function(){ var s=document.currentScript; if(!s||s===me)return;
      var t=s.src?s.src:s.textContent; if(!needle||re.test(t)||(s.src&&re.test(s.textContent)))throw abortErr(); };
    try{ Object.defineProperty(o,p,{configurable:true,
      get:function(){ check(); return d&&d.get?d.get.call(this):value; },
      set:function(nv){ check(); if(d&&d.set)d.set.call(this,nv); else value=nv; }}); }catch(e){} }); };
function timerIf(name, needle, delay){ var re=pat(needle), orig=window[name];
  var dl=delay?(delay.charAt(0)==='!'?{n:true,v:parseInt(delay.slice(1),10)}:{n:false,v:parseInt(delay,10)}):null;
  window[name]=new Proxy(orig,{apply:function(t,th,a){ var fn=String(a[0]), ms=a[1];
    var hit=re.test(fn); if(dl&&!isNaN(dl.v)){ var dm=(ms===dl.v); hit=hit&&(dl.n?!dm:dm); }
    if(hit){ a[0]=function(){}; }
    return Reflect.apply(t,th,a); }}); }
S['no-setTimeout-if']=function(n,d){ timerIf('setTimeout',n,d); };
S['no-setInterval-if']=function(n,d){ timerIf('setInterval',n,d); };
function adjust(name, needle, delay, boost){ var re=pat(needle||''), want=delay?parseInt(delay,10):1000, f=parseFloat(boost||'0.05');
  if(isNaN(f)||f<0.001||f>50)f=0.05; var orig=window[name];
  window[name]=new Proxy(orig,{apply:function(t,th,a){ if((delay==='*'||a[1]===want||(!delay&&a[1]===1000))&&re.test(String(a[0])))a[1]=a[1]*f; return Reflect.apply(t,th,a); }}); }
S['adjust-setTimeout']=function(n,d,b){ adjust('setTimeout',n,d,b); };
S['adjust-setInterval']=function(n,d,b){ adjust('setInterval',n,d,b); };
S['prevent-addEventListener']=function(type, needle){ var tr=pat(type), hr=pat(needle);
  var orig=EventTarget.prototype.addEventListener;
  EventTarget.prototype.addEventListener=new Proxy(orig,{apply:function(t,th,a){ var h=''; try{h=String(a[1]);}catch(e){}
    if(tr.test(String(a[0]))&&hr.test(h))return; return Reflect.apply(t,th,a); }}); };
function urlOf(a){ try{ if(typeof a==='string')return a; if(a&&a.url)return a.url; return String(a);}catch(e){return '';} }
function propsMatch(spec, url, method){ if(!spec||spec==='*')return true;
  var ok=true; spec.split(/\s+/).forEach(function(kv){ var i=kv.indexOf(':'); var k=i>0?kv.slice(0,i):'url', v=i>0?kv.slice(i+1):kv;
    var t=k==='method'?(method||'GET'):url; if(!pat(v).test(t))ok=false; }); return ok; }
// What a request that's kept from leaving answers with: nothing, "length:10" (that much text), or the text given.
function fakeBody(b){ if(!b||b==='true')return ''; if(b==='emptyArr')return '[]'; if(b==='emptyObj')return '{}';
  var m=/^length:(\d+)(?:-(\d+))?${'$'}/.exec(b); if(m){ var lo=+m[1], hi=m[2]?+m[2]:lo, n=Math.min(500000,lo+Math.floor(Math.random()*(hi-lo+1))), t=''; while(t.length<n)t+=Math.random().toString(36).slice(2); return t.slice(0,n); }
  if(/^war:/.test(b))return '(function(){})();'; return /^'[\s\S]*'${'$'}/.test(b)?b.slice(1,-1):b; }
S['prevent-fetch']=function(spec, body, how){ var of=window.fetch; if(!of)return; var extra={}; try{ extra=JSON.parse(how||'{}'); }catch(e){ if(how)extra={type:how}; }
  window.fetch=new Proxy(of,{apply:function(t,th,a){ var u=urlOf(a[0]), m=(a[1]&&a[1].method)||(a[0]&&a[0].method);
    if(propsMatch(spec,u,m)){ var r=new Response(fakeBody(body),{status:200,statusText:'OK',headers:extra.headers||{}}), full=u; try{ full=new URL(u,location.href).href; }catch(e){}
      try{ Object.defineProperty(r,'url',{value:extra.url||full}); Object.defineProperty(r,'type',{value:extra.type||'basic'}); }catch(e){}
      return Promise.resolve(r); }
    return Reflect.apply(t,th,a); }}); };
S['prevent-xhr']=function(spec, body){ var X=XMLHttpRequest.prototype, open=X.open, send=X.send, mine=new WeakMap();
  X.open=function(m,u){ var hit=propsMatch(spec,String(u),m); if(hit){ var full=String(u); try{ full=new URL(u,location.href).href; }catch(e){} mine.set(this,full); } else mine.delete(this); return open.apply(this,arguments); };
  X.send=function(){ if(!mine.has(this))return send.apply(this,arguments); var x=this, txt=fakeBody(body), res=txt;
    if(x.responseType==='json'){ try{ res=JSON.parse(txt||'{}'); }catch(e){ res={}; } } else if(x.responseType==='arraybuffer')res=new ArrayBuffer(0); else if(x.responseType==='blob')res=new Blob([]); else if(x.responseType==='document')res=document.implementation.createHTMLDocument('');
    try{ var P={readyState:4,status:200,statusText:'OK',response:res,responseURL:mine.get(x)}; if(x.responseType===''||x.responseType==='text')P.responseText=txt; Object.keys(P).forEach(function(k){ Object.defineProperty(x,k,{value:P[k],configurable:true}); });
      x.getResponseHeader=function(k){ return /^content-length${'$'}/i.test(k)?String(txt.length):null; }; }catch(e){}
    setTimeout(function(){ try{ x.dispatchEvent(new Event('readystatechange')); x.dispatchEvent(new Event('load')); x.dispatchEvent(new Event('loadend')); }catch(e){} },1); }; };
S['prevent-window-open']=function(needle){ var re=pat(needle||''), neg=needle&&needle.charAt(0)==='!';
  var orig=window.open; window.open=new Proxy(orig,{apply:function(t,th,a){ var u=String(a[0]||'');
    if(!needle||re.test(u)){ return null; } return Reflect.apply(t,th,a); }}); };
S['noeval-if']=function(needle){ var re=pat(needle||''); var oe=window.eval;
  window.eval=new Proxy(oe,{apply:function(t,th,a){ if(re.test(String(a[0])))return; return Reflect.apply(t,th,a); }}); };
function onNodes(sel, fn){ var run=function(){ try{ document.querySelectorAll(sel).forEach(fn); }catch(e){} };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',run); else run();
  var t=0; try{ new MutationObserver(function(){ if(t)return; t=setTimeout(function(){t=0;run();},50); }).observe(document,{childList:true,subtree:true}); }catch(e){} }
S['remove-attr']=function(attrs, sel){ if(!attrs)return; var list=attrs.split(/\s*\|\s*/); sel=sel||list.map(function(a){return '['+a+']';}).join(',');
  onNodes(sel,function(n){ list.forEach(function(a){ n.removeAttribute(a); }); }); };
S['remove-class']=function(cls, sel){ if(!cls)return; var list=cls.split(/\s*\|\s*/); sel=sel||list.map(function(c){return '.'+c;}).join(',');
  onNodes(sel,function(n){ list.forEach(function(c){ n.classList.remove(c); }); }); };
S['set-attr']=function(sel, attr, v){ if(!sel||!attr)return; v=v||''; if(/^on/i.test(attr))return;
  onNodes(sel,function(n){ n.setAttribute(attr,v); }); };
function textNodes(name, needle, fn){ var nm=pat(name?'/^'+name.replace(/[.*+?^${'$'}{}()|[\]\\]/g,'\\${'$'}&')+'$/i':'*'), re=pat(needle);
  var touch=function(n){ if(n.nodeType===1&&nm.test(n.nodeName)&&re.test(n.textContent))fn(n); else if(n.nodeType===3&&n.parentNode&&nm.test(n.parentNode.nodeName)&&re.test(n.textContent))fn(n); };
  try{ new MutationObserver(function(ms){ ms.forEach(function(m){ m.addedNodes.forEach(touch); }); }).observe(document,{childList:true,subtree:true}); }catch(e){}
  var all=function(){ try{ document.querySelectorAll(name||'script').forEach(touch);}catch(e){} };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',all); else all(); }
S['remove-node-text']=function(name, needle){ textNodes(name, needle, function(n){ n.textContent=''; }); };
S['replace-node-text']=function(name, needle, repl){ var re=pat(needle); var r=repl||'';
  textNodes(name, needle, function(n){ try{ n.textContent=n.textContent.replace(re instanceof RegExp?re:/(?!)/,r);}catch(e){} }); };
function prunePaths(obj, paths){ paths.forEach(function(path){ var parts=path.split('.');
  (function walk(o,i){ if(o===null||typeof o!=='object')return; var k=parts[i];
    if(i===parts.length-1){ if(k==='*'||k==='[]'){ Object.keys(o).forEach(function(kk){ delete o[kk]; }); } else if(k in o){ delete o[k]; } return; }
    if(k==='[]'||k==='*'){ Object.keys(o).forEach(function(kk){ walk(o[kk],i+1); }); } else if(k in o) walk(o[k],i+1);
  })(obj,0); }); return obj; }
function hasPaths(obj, req){ if(!req)return true; return req.split(/\s+/).every(function(path){ var o=obj;
  return path.split('.').every(function(k){ if(o===null||typeof o!=='object'||!(k in o))return false; o=o[k]; return true; }); }); }
S['json-prune']=function(props, need){ if(!props)return; var paths=props.split(/\s+/);
  JSON.parse=new Proxy(JSON.parse,{apply:function(t,th,a){ var r=Reflect.apply(t,th,a); try{ if(hasPaths(r,need))prunePaths(r,paths);}catch(e){} return r; }}); };
S['json-prune-fetch-response']=function(props, need, x, spec){ if(!props||!window.fetch)return; var paths=props.split(/\s+/);
  var sp=(x==='propsToMatch')?spec:null;
  window.fetch=new Proxy(window.fetch,{apply:function(t,th,a){ var u=urlOf(a[0]), p=Reflect.apply(t,th,a);
    if(sp&&!propsMatch(sp,u))return p;
    return p.then(function(resp){ return resp.clone().json().then(function(j){ if(!hasPaths(j,need))return resp;
      prunePaths(j,paths); return new Response(JSON.stringify(j),{status:resp.status,statusText:resp.statusText,headers:resp.headers}); }).catch(function(){ return resp; }); }); }}); };
S['json-prune-xhr-response']=function(props, need){ if(!props)return; var paths=props.split(/\s+/);
  var d=Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype,'responseText');
  if(!d||!d.get)return;
  Object.defineProperty(XMLHttpRequest.prototype,'responseText',{configurable:true,get:function(){ var t=d.get.call(this);
    try{ var j=JSON.parse(t); if(hasPaths(j,need)){ prunePaths(j,paths); return JSON.stringify(j);} }catch(e){} return t; }}); };
function store(kind, key, v){ var allowed={'undefined':1,'false':1,'true':1,'null':1,'':1,'emptyArr':1,'emptyObj':1,'yes':1,'no':1,'on':1,'off':1,'\x24\x24remove\x24\x24':1};
  if(!key)return; try{ var s=window[kind]; if(v==='\x24\x24remove\x24\x24'){ s.removeItem(key); return; }
    if(!(v in allowed)&&!/^\d+$/.test(v))return; s.setItem(key, v==='emptyArr'?'[]':v==='emptyObj'?'{}':v);}catch(e){} }
S['set-local-storage-item']=function(k,v){ store('localStorage',k,v); };
S['set-session-storage-item']=function(k,v){ store('sessionStorage',k,v); };
S['set-cookie']=function(name, v, path){ if(!name)return; try{ document.cookie=encodeURIComponent(name)+'='+encodeURIComponent(v||'')+'; path='+(path==='none'?'':'/'); }catch(e){} };
S['remove-cookie']=function(needle){ var re=pat(needle||''); var rm=function(){ try{ document.cookie.split(';').forEach(function(c){ var n=c.split('=')[0].trim();
    if(n&&re.test(n)){ var h=location.hostname; ['', h, '.'+h].forEach(function(dm){ document.cookie=n+'=; max-age=0; path=/'+(dm?'; domain='+dm:''); }); } }); }catch(e){} };
  rm(); window.addEventListener('beforeunload',rm); };
S['nowebrtc']=function(){ ['RTCPeerConnection','webkitRTCPeerConnection'].forEach(function(k){ if(window[k]) window[k]=function(){ throw new DOMException('blocked'); }; }); };
S['nobab']=function(){ var orig=window.setTimeout; window.setTimeout=new Proxy(orig,{apply:function(t,th,a){ var s=String(a[0]);
  if(/\.bab_elementid|_+bab|adblock.*detect/i.test(s))a[0]=function(){}; return Reflect.apply(t,th,a); }}); };
// Where code was called from, one line per caller, as uBO's rules describe it.
function ckStack(){ var ls=(new Error().stack||'').split('\n').slice(1), out=[], doc=location.href.split('#')[0];
  ls.forEach(function(l){ l=l.trim(); if(/\bck(Stack|Get|Set|Apply)\b/.test(l))return; var m=/(\S+?)(:\d+:\d+)\)?${'$'}/.exec(l); if(!m)return;
    var u=m[1].replace(/^\(/,''), fn=l.slice(0,m.index).trim(); if(u.split('#')[0]===doc)u='inlineScript'; else if(u.indexOf('<anonymous>')===0)u='injectedScript'; out.push((fn+' '+u+m[2]).trim()); });
  return ['stackDepth:'+out.length].concat(out).join('\t'); }
S['abort-on-stack-trace']=function(path, needle){ if(!path)return; var re=pat(needle);
  chain(path,function(o,p){ var v=o[p]; try{ Object.defineProperty(o,p,{configurable:true,
    get:function ckGet(){ if(re.test(ckStack()))throw abortErr(); return v; }, set:function ckSet(nv){ if(re.test(ckStack()))throw abortErr(); v=nv; }}); }catch(e){} }); };
// Cookies' own: hides a box floating over the page that has a button (or title) with these words, found
// by what it says, since the site's class names change with every build. Menus, forms and suggestion
// lists, and anything with more to say than a short notice, stay.
S['cookies-hide-promo']=function(words){ var re=pat(words), t=0, keep='input,textarea,form,[role=listbox],[role=menu]';
  function floats(e){ if(e.tagName==='DIALOG'||e.hasAttribute('popover'))return true; return /fixed|sticky|absolute/.test(getComputedStyle(e).position); }
  function run(){ t=0; var els=document.querySelectorAll('a,button,h1,h2,h3,h4,h5,h6,p,span,div,strong'); for(var i=0;i<els.length;i++){ var e=els[i], own=e.children.length>3?'':(e.textContent||'').trim(); if(own.length>60||!re.test(own))continue;
      var best=null; for(var x=e;x&&x!==document.body&&x!==document.documentElement;x=x.parentElement){ if((x.textContent||'').trim().length>220||x.matches(keep)||x.querySelector(keep))break; if(floats(x))best=x; }
      if(best&&best.style.display!=='none'){ try{ if(best.close)best.close(); }catch(e){} best.style.setProperty('display','none','important'); } } }
  function soon(){ if(!t)t=setTimeout(run,60); }
  var go=function(){ run(); try{ new MutationObserver(soon).observe(document.documentElement,{childList:true,subtree:true}); }catch(e){} };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go); else go(); };
S['nofab']=function(){ var F=function(){}, later=function(f){ if(typeof f==='function')setTimeout(f,1); };
  F.prototype={setOption:function(){return this;},check:function(){return true;},emitEvent:function(){return this;},clearEvent:function(){return this;},
    on:function(d,f){ if(!d)later(f); return this; },onDetected:function(){return this;},onNotDetected:function(f){ later(f); return this; }};
  ['FuckAdBlock','BlockAdBlock','SniffAdBlock'].forEach(function(k){ [[k,F],[k.charAt(0).toLowerCase()+k.slice(1),new F()]].forEach(function(d){ try{ Object.defineProperty(window,d[0],{get:function(){return d[1];},set:function(){},configurable:true}); }catch(e){} }); }); };
S['alert-buster']=function(){ window.alert=new Proxy(window.alert,{apply:function(){}}); };
S['no-raf-if']=function(n){ timerIf('requestAnimationFrame',n); };
S['prevent-refresh']=function(d){ var go=function(){ var m=document.querySelector('meta[http-equiv="refresh" i][content]'); if(!m)return; var s=d?parseFloat(d):parseFloat(m.getAttribute('content')); setTimeout(function(){ window.stop(); },Math.max((isNaN(s)?1:s)*1000-100,1)); };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go); else go(); };
S['prevent-innerHTML']=function(sel, needle){ var d=Object.getOwnPropertyDescriptor(Element.prototype,'innerHTML'), re=pat(needle); if(!d||!d.set)return;
  Object.defineProperty(Element.prototype,'innerHTML',{configurable:true,enumerable:d.enumerable,get:d.get,set:function(v){ try{ if((!sel||sel==='*'||this.matches(sel))&&re.test(String(v)))return; }catch(e){} d.set.call(this,v); }}); };
S['spoof-css']=function(sel){ if(!sel)return; var want={}, a=[].slice.call(arguments,1), cam=function(p){ return p.replace(/-([a-z])/g,function(m,c){return c.toUpperCase();}); };
  for(var i=0;i+1<a.length;i+=2)want[cam(a[i])]=a[i+1];
  var g=window.getComputedStyle; window.getComputedStyle=new Proxy(g,{apply:function(t,th,b){ var st=Reflect.apply(t,th,b); try{ if(!b[0].matches(sel))return st; }catch(e){ return st; }
    return new Proxy(st,{get:function(o,k){ if(k==='getPropertyValue')return function(p){ var c=cam(String(p)); return c in want?want[c]:o.getPropertyValue(p); };
      var c=typeof k==='string'?cam(k):k; if(typeof c==='string'&&Object.prototype.hasOwnProperty.call(want,c))return want[c]; var v=o[k]; return typeof v==='function'?v.bind(o):v; }}); }}); };
// The object a path's last part lives on, and that part.
function ownerOf(path){ var ps=path.split('.'), o=window; for(var i=0;i<ps.length-1;i++){ o=o[ps[i]]; if(o===null||o===undefined)return null; } return {o:o,p:ps[ps.length-1]}; }
function wrapMethod(path, fn){ var w=ownerOf(path); if(!w||typeof w.o[w.p]!=='function')return; try{ w.o[w.p]=new Proxy(w.o[w.p],{apply:fn}); }catch(e){} }
S['suppress-native-method']=function(path, sig, how, where){ if(!path)return; var parts=[], cur='', inRe=false; sig=sig||'';
  for(var i=0;i<sig.length;i++){ var ch=sig.charAt(i); if(ch==='/'&&sig.charAt(i-1)!=='\\'&&(inRe||cur.trim()===''))inRe=!inRe; if(ch==='|'&&!inRe){ parts.push(cur.trim()); cur=''; } else cur+=ch; } parts.push(cur.trim());
  var tests=parts.map(function(x){ x=x.replace(/^"([\s\S]*)"${'$'}/,'${'$'}1'); return x===''||x==='*'?null:pat(x); }), st=where?pat(where):null;
  wrapMethod(path,function ckApply(t,th,a){ var hit=tests.every(function(r,i){ if(!r)return true; if(i>=a.length)return false; try{ return r.test(String(a[i])); }catch(e){ return false; } });
    if(hit&&(!st||st.test(ckStack()))){ if(how==='prevent')return; if(how!=='debug')throw abortErr(); } return Reflect.apply(t,th,a); }); };
S['prevent-dom-bypass']=function(path, props){ if(!path)return; var seen=new WeakSet();
  wrapMethod(path,function(t,th,a){ var r=Reflect.apply(t,th,a); [].concat(a).concat([r]).forEach(function(n){ try{ if(!(n instanceof HTMLIFrameElement)||seen.has(n)||!n.contentWindow)return; seen.add(n);
      if(!props){ Object.defineProperty(n,'contentWindow',{value:window}); return; }
      props.split(/\s+/).forEach(function(q){ var here=ownerOf(q), ps=q.split('.'), o=n.contentWindow; for(var i=0;i<ps.length-1;i++)o=o&&o[ps[i]]; if(here&&o)o[here.p]=here.o[here.p]; }); }catch(e){} }); return r; }); };
S['override-element-method']=function(path, sel, how){ if(!path)return; wrapMethod(path,function(t,th,a){ var hit=false; try{ hit=!sel||th.matches(/^'[\s\S]*'${'$'}/.test(sel)?sel.slice(1,-1):sel); }catch(e){} if(!hit)return Reflect.apply(t,th,a); if(how==='throw')throw abortErr(); }); };
S['replace-argument']=function(path, pos, raw){ if(!path)return; var x=[].slice.call(arguments,3), ci=x.indexOf('condition'), cond=ci>=0?pat(x[ci+1]):null, rp=/^repl:\/(.+)\/(.*)\/([gimsu]*)${'$'}/.exec(raw||''), v=raw===''||raw===undefined?raw:val(raw), re=rp?new RegExp(rp[1],rp[3]):null; if(v===SKIP)return;
  var fix=function(old){ if(cond&&!cond.test(String(old)))return old; return re?String(old).replace(re,rp[2]):v; };
  wrapMethod(path,function(t,th,a){ try{ if(pos==='this')th=fix(th); else { var i=parseInt(pos,10); if(i<0)i+=a.length; if(i<a.length)a[i]=fix(a[i]); } }catch(e){} return Reflect.apply(t,th,a); }); };
// Adds an element a detector looks for. Never one that runs code.
S['create-html']=function(sel, html, ms){ if(!html)return; var go=function(){ var to=document.querySelector(sel||'body'); if(!to)return; var d=new DOMParser().parseFromString(/^'[\s\S]*'${'$'}/.test(html)?html.slice(1,-1):html,'text/html');
    d.querySelectorAll('script,iframe,object,embed').forEach(function(n){ n.remove(); }); d.querySelectorAll('*').forEach(function(n){ [].slice.call(n.attributes).forEach(function(at){ if(/^on/i.test(at.name))n.removeAttribute(at.name); }); });
    [].concat([].slice.call(d.head.childNodes),[].slice.call(d.body.childNodes)).forEach(function(n){ to.appendChild(n); if(ms)setTimeout(function(){ n.remove(); },parseInt(ms,10)||0); }); };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go); else go(); };
function keep(kind, key, v){ if(!key)return; try{ v=String(v===undefined?'':v); if(/^'[\s\S]*'${'$'}/.test(v))v=v.slice(1,-1);
  v=v.replace('${'$'}now${'$'}',String(Date.now())).replace('${'$'}currentDate${'$'}',Date()).replace('${'$'}currentISODate${'$'}',new Date().toISOString()); window[kind].setItem(key,v); }catch(e){} }
S['trusted-set-local-storage-item']=function(k,v){ keep('localStorage',k,v); };
S['trusted-set-session-storage-item']=function(k,v){ keep('sessionStorage',k,v); };
S['popads-dummy']=function(){ try{ delete window.PopAds; delete window.popns; Object.defineProperty(window,'PopAds',{value:{}}); Object.defineProperty(window,'popns',{value:{}}); }catch(e){} };
"""
}
