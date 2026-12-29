package app.cookies.browser.reader

/**
 * Finds the article on the page (with Mozilla's Readability, assets/reader/readability.js) and hands it over as a list
 * of plain pieces: headings, paragraphs, pictures, lists. The reading view draws those itself: none of the page's own
 * code or styles come with it.
 */
object ReaderScript {
    /** Whether the page looks like an article: a quick look, run when a page has loaded. [readerable] is that file's text. */
    fun looks(readerable: String): String =
        "(function(){var module;try{$readerable\nreturn document.body?isProbablyReaderable(document,{minContentLength:200,minScore:28}):false;}catch(e){return false;}})()"

    /** The article as JSON (see [Article.parse]), or null. */
    fun read(readability: String): String = "(function(){var module;try{$readability\n$PIECES\nreturn pieces();}catch(e){return null;}})()"

    private const val PIECES = """
function pieces(){
  var a=new Readability(document.cloneNode(true),{charThreshold:250,serializer:function(e){return e;}}).parse(); if(!a||!a.content) return null;
  var box=a.content, out=[], cur=[], len=0, total=0, MOST=4000;
  function put(b){ if(out.length<MOST) out.push(b); }
  function flush(t,d,n){ var s=[], any=false, last=' ';
    cur.forEach(function(r){ var x=r[0].replace(/[\s\u00a0]+/g,' '); if(last===' ') x=x.replace(/^ /,''); if(!x) return; last=x.charAt(x.length-1); if(/\S/.test(x)) any=true; s.push(r[2]?[x,r[1],r[2]]:[x,r[1]]); });
    cur=[]; if(!any) return; var e=s[s.length-1]; e[0]=e[0].replace(/ $/,''); s.forEach(function(r){ total+=r[0].length; }); if(total>2e6) return;
    var b={t:t,s:s}; if(d) b.d=d; if(n) b.n=n; put(b); }
  function http(u){ return /^https?:/i.test(u||'')?u:''; }
  function picture(i){ var best='', w=0; (i.getAttribute('srcset')||i.getAttribute('data-srcset')||'').split(/,\s+/).forEach(function(x){ var p=x.trim().split(/\s+/), k=parseFloat(p[1])||1; if(p[0]&&k>w&&k<=1600){ w=k; best=p[0]; } });
    var u=best||i.getAttribute('src')||''; if(!/^https?:/i.test(u)) u=i.getAttribute('data-src')||i.getAttribute('data-original')||i.getAttribute('data-lazy-src')||u; try{ u=new URL(u,document.baseURI).href; }catch(e){ return; }
    var wide=+i.getAttribute('width'), high=+i.getAttribute('height'); if(wide&&wide<60||high&&high<60||!http(u)) return; return {t:'img',u:u,a:(i.getAttribute('alt')||'').trim().slice(0,300),w:wide||0,h:high||0}; }
  var BLOCK=/^(ADDRESS|ARTICLE|ASIDE|DIV|DL|DT|DD|FIGURE|FOOTER|HEADER|MAIN|P|SECTION|CENTER|DETAILS|SUMMARY)$/;
  function walk(el,f,k){ for(var c=el.firstChild;c;c=c.nextSibling){
      if(c.nodeType===3){ cur.push([c.data,f.s,f.h]); continue; } if(c.nodeType!==1) continue; var g=c.tagName, m, q;
      if(m=/^H([1-6])$/.exec(g)){ flush(k.t,k.d,k.n); walk(c,{s:f.s,h:f.h},k); flush(+m[1]<=2?'h2':'h3'); }
      else if(g==='BR'){ cur.push(['\ue000',f.s,f.h]); }
      else if(g==='HR'){ flush(k.t,k.d,k.n); put({t:'hr'}); }
      else if(g==='IMG'){ if(q=picture(c)){ flush(k.t,k.d,k.n); put(q); } }
      else if(g==='FIGCAPTION'){ flush(k.t,k.d,k.n); walk(c,f,{t:'cap'}); flush('cap'); }
      else if(g==='PRE'){ flush(k.t,k.d,k.n); q=c.textContent.replace(/\s+$/,''); total+=q.length; if(q&&total<2e6) put({t:'pre',s:[[q,0]]}); }
      else if(g==='BLOCKQUOTE'){ flush(k.t,k.d,k.n); walk(c,f,{t:'q'}); flush('q'); }
      else if(g==='UL'||g==='OL'){ flush(k.t,k.d,k.n); var n=+c.getAttribute('start')||1, d=(k.t==='li'?k.d||1:0)+1; for(var l=c.firstElementChild;l;l=l.nextElementSibling){ var here={t:'li',d:d,n:g==='OL'?n++:0}; walk(l,f,here); flush('li',here.d,here.n); } }
      else if(g==='TABLE'){ flush(k.t,k.d,k.n); q=[].slice.call(c.rows,0,80).map(function(r){ return [].slice.call(r.cells,0,10).map(function(x){ return x.textContent.replace(/\s+/g,' ').trim().slice(0,400); }); }).filter(function(r){ return r.join(''); });
        if(q.length>1&&q.some(function(r){ return r.length>1; })) put({t:'tab',r:q}); else { walk(c,f,k); flush(k.t,k.d,k.n); } }
      else if(BLOCK.test(g)){ flush(k.t,k.d,k.n); walk(c,f,k); flush(k.t,k.d,k.n); }
      else if(/^(SCRIPT|STYLE|SVG|IFRAME|VIDEO|AUDIO|FORM|BUTTON|INPUT|NOSCRIPT|TEMPLATE)$/i.test(g)){}
      else { var s=f.s|(/^(B|STRONG)$/.test(g)?1:/^(I|EM|CITE|DFN|VAR)$/.test(g)?2:/^(CODE|KBD|SAMP|TT)$/.test(g)?4:/^SUP$/.test(g)?8:/^SUB$/.test(g)?16:0); walk(c,{s:s,h:g==='A'?http(c.href)||f.h:f.h},k); } } }
  walk(box,{s:0,h:''},{t:'p'}); flush('p');
  if(total<200) return null;
  var name=(a.title||document.title||'').trim(), h=[].map.call(document.querySelectorAll('h1'),function(x){ return (x.textContent||'').replace(/\s+/g,' ').trim(); }).filter(function(x){ return x.length>8&&name.indexOf(x)>=0; })[0];
  return JSON.stringify({title:(h||name).trim().slice(0,400),by:(a.byline||'').replace(/\s+/g,' ').trim().slice(0,200),site:(a.siteName||'').trim().slice(0,100),lang:(a.lang||document.documentElement.lang||'').slice(0,20),dir:a.dir||document.documentElement.dir||'',at:(a.publishedTime||'').slice(0,40),b:out});
}
"""
}
