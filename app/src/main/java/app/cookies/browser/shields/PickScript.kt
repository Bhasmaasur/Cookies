package app.cookies.browser.shields

/**
 * The part of "Hide something" that runs in the page: a clear pane over it takes your taps, and what's under your finger gets a
 * frame. The app asks it how things stand (see PageTools): the page is never told what this is for.
 */
object PickScript {
    /** Puts the pane up, under the name [name] on the window. Commands go to that object. [at]: a finger's place on the page, "x,y,width of the page's view", all in its pixels: what's there is framed at once. */
    fun start(name: String, at: String? = null): String = "(function(N,at){$CODE})(${org.json.JSONObject.quote(name)},${at?.let { "[$it]" } ?: "null"})"

    private const val CODE = """
if(window[N]) return 1;
var host=document.createElement('div'), root=host.attachShadow({mode:'closed'});
host.style.cssText='all:initial!important;position:fixed!important;inset:0!important;z-index:2147483647!important;display:block!important';
function sheet(t){ var c=new CSSStyleSheet(); c.replaceSync(t); return c; }
root.adoptedStyleSheets=[sheet('.v{position:absolute;inset:0;background:rgba(0,0,0,.18);touch-action:pan-x pan-y pinch-zoom}.b{position:absolute;box-sizing:border-box;border:2.5px solid #ff453a;border-radius:8px;background:rgba(255,69,58,.24);pointer-events:none;transition:all .16s ease-out}.b.o{border-style:dashed;background:rgba(255,69,58,.12)}')];
var veil=document.createElement('div'), frames=document.createElement('div'), hidden=[]; veil.className='v'; root.append(veil,frames);
var el=null, trail=[], all=false, turn=0, alive=true, raf=0, gone=null, edge=[0,1], edgeAt=0;
function put(c,on){ var l=document.adoptedStyleSheets; document.adoptedStyleSheets=on?l.concat([c]):l.filter(function(x){ return x!==c; }); }
// A place on the page as a part of the height of what's on screen, zoomed in or not.
function part(y){ var v=window.visualViewport; return v?(y-v.offsetTop)/v.height:y/innerHeight; }
// What keeps its place at the top or the bottom while the page scrolls: the bar stays off it, that's where the banners are.
function stuck(low){ var end=low?1:0; [4,30,68].forEach(function(d){ [0.5,0.12,0.88].forEach(function(w){ var l=document.elementsFromPoint(innerWidth*w,low?innerHeight-d:d);
    for(var n=l[0]===host?l[1]:l[0];n&&n!==document.documentElement&&n!==document.body;n=n.parentElement) if(/fixed|sticky/.test(getComputedStyle(n).position)){ var r=n.getBoundingClientRect(); if(r.height<innerHeight*0.45&&r.height>0) end=low?Math.min(end,part(r.top)):Math.max(end,part(r.bottom)); } }); }); return Math.min(1,Math.max(0,end)); }
function edges(){ var now=Date.now(); if(now-edgeAt>700){ edgeAt=now; edge=[stuck(false),stuck(true)]; } return edge; }
function peek(on){ if(gone){ put(gone,false); gone=null; } if(on&&el){ gone=sheet(sel()+'{display:none!important}'); put(gone,true); } edgeAt=0; soon(); }
function esc(s){ return CSS.escape(s); }
function count(s){ try{ return document.querySelectorAll(s).length; }catch(e){ return 0; } }
// A name someone gave, not one a program made up for this build of the site.
function given(s){ return s.length>2&&s.length<48&&!/\d{3,}|[0-9a-f]{6,}|^[a-z]{1,2}\d|[A-Za-z]\d[A-Za-z]|^css-|^sc-|^jsx-|^_|__[A-Za-z0-9]{5}|(active|open|show|visible|hover|focus|selected|loaded|lazy)/.test(s)&&!/[a-z][A-Z]{2,}[a-z]|[bcdfghjklmnpqrstvwxz]{6}/.test(s); }
function own(e){ var t=e.localName, i=e.id; if(i&&given(i)&&count('#'+esc(i))===1) return '#'+esc(i);
  var c=[].filter.call(e.classList,given).slice(0,3); if(c.length) return t+c.map(function(x){ return '.'+esc(x); }).join('');
  var l=['data-testid','data-ad','data-component','aria-label','role','name','title']; for(var k=0;k<l.length;k++){ var v=e.getAttribute(l[k]); if(v&&v.length<60&&!/["\\\n{}]/.test(v)) return t+'['+l[k]+'="'+v+'"]'; } return ''; }
function exact(e){ var out=[]; for(var n=e;n&&n!==document.body&&n!==document.documentElement;n=n.parentElement){ var s=own(n)||n.localName, p=n.parentElement;
    if(p&&s.charAt(0)!=='#'){ var same=[].filter.call(p.children,function(x){ return x.matches(s); }); if(same.length>1){ var kin=[].filter.call(p.children,function(x){ return x.localName===n.localName; }); s+=':nth-of-type('+(kin.indexOf(n)+1)+')'; } }
    out.unshift(s); if(s.charAt(0)==='#'||count(out.join(' > '))===1) break; } return out.join(' > '); }
function alike(e){ var s=own(e); return s&&s.charAt(0)!=='#'&&/[.\[]/.test(s)?s:''; }
// Not the page itself, or all there is to read on it.
function fits(e){ if(!e||e===document.body||e===document.documentElement||e.contains(document.body)) return false; var r=e.getBoundingClientRect(), d=document.documentElement, fixed=/fixed|sticky/.test(getComputedStyle(e).position);
  if(r.width<1||r.height<1) return false; if(fixed) return true; return r.width*r.height<0.6*d.scrollWidth*Math.max(d.scrollHeight,innerHeight); }
function sel(){ return el?(all&&alike(el))||exact(el):''; }
function draw(){ raf=0; if(!alive) return; var l=el?(all?document.querySelectorAll(sel()):[el]):[], n=0; [].slice.call(l,0,60).forEach(function(e){ var r=e.getBoundingClientRect(); if(r.width<1||r.height<1) return; var b=frames.children[n]||frames.appendChild(document.createElement('div')); n++;
    b.className=e===el?'b':'b o'; b.style.cssText='left:'+(r.left-3)+'px;top:'+(r.top-3)+'px;width:'+(r.width+6)+'px;height:'+(r.height+6)+'px'; }); while(frames.children.length>n) frames.lastChild.remove(); }
function soon(){ if(!raf) raf=requestAnimationFrame(draw); }
function what(e){ var t=(e.innerText||'').replace(/\s+/g,' ').trim(), g=e.localName; if(/^(img|picture|svg|canvas)$/.test(g)||(!t&&e.querySelector('img,svg,canvas'))) return ['picture',(e.alt||e.title||'').slice(0,60)]; if(g==='video'||!t&&e.querySelector('video')) return ['video','']; if(g==='iframe'||!t&&e.querySelector('iframe')) return ['frame','']; return ['box',t.slice(0,60)]; }
function take(e){ while(e&&!fits(e)&&e.parentElement&&e.getBoundingClientRect().height<1) e=e.parentElement; if(!fits(e)) return; peek(false); el=e; trail=[]; all=false; turn++; soon(); }
function under(x,y){ var l=document.elementsFromPoint(x,y); return l[0]===host?l[1]:l[0]; }
veil.addEventListener('click',function(ev){ ev.preventDefault(); ev.stopPropagation(); if(gone){ peek(false); return; } var e=under(ev.clientX,ev.clientY); if(e) take(e); },true);
window.addEventListener('scroll',soon,{passive:true,capture:true}); window.addEventListener('resize',soon,{passive:true});
Object.defineProperty(window,N,{configurable:true,value:{
  state:function(){ var g=edges(); if(!el||!el.isConnected){ return JSON.stringify({t:turn,g0:g[0],g1:g[1]}); } var r=el.getBoundingClientRect(), w=what(el), a=alike(el), p=el.parentElement; while(p&&!fits(p)&&p!==document.body) p=p.parentElement; return JSON.stringify({t:turn,g0:g[0],g1:g[1],y0:gone?-1:part(r.top),y1:gone?-1:part(r.bottom),peek:!!gone,k:w[0],x:w[1],s:sel(),n:count(sel()),a:a&&count(a)>1?count(a):0,all:all,up:!!(p&&fits(p)),down:trail.length>0}); },
  peek:function(on){ peek(on); },
  wider:function(){ if(!el) return; peek(false); var r=el.getBoundingClientRect(), p=el.parentElement; while(p&&p!==document.body){ var q=p.getBoundingClientRect(); if(Math.abs(q.width-r.width)+Math.abs(q.height-r.height)>6) break; p=p.parentElement; } if(!fits(p)) return; trail.push(el); el=p; all=false; turn++; soon(); },
  narrower:function(){ if(!trail.length) return; peek(false); el=trail.pop(); all=false; turn++; soon(); },
  every:function(on){ var was=!!gone; peek(false); all=!!on; turn++; if(was) peek(true); soon(); },
  hide:function(){ var s=sel(); if(!s) return ''; peek(false); var c=sheet(s+'{display:none!important}'); put(c,true); el=null; trail=[]; all=false; turn++; edgeAt=0; soon(); hidden.push(c); return s; },
  back:function(){ var c=hidden.pop(); if(c) put(c,false); edgeAt=0; },
  stop:function(){ peek(false); alive=false; window.removeEventListener('scroll',soon,true); window.removeEventListener('resize',soon); host.remove(); delete window[N]; }
}});
document.documentElement.appendChild(host);
if(at){ var v=window.visualViewport, k=(v?v.width:innerWidth)/at[2], e=under(at[0]*k+(v?v.offsetLeft:0),at[1]*k+(v?v.offsetTop:0)); if(e) take(e); }
return 1;
"""
}
