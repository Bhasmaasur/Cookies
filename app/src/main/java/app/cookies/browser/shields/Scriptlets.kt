package app.cookies.browser.shields

import org.json.JSONArray
import org.json.JSONObject

/**
 * The small scripts filter rules call by name to defuse a page's ad and anti-adblock code, like
 * `example.com##+js(set-constant, adsEnabled, false)`. They're uBlock Origin's own (GPL-3.0), as they are in
 * uBlock Origin, so a rule does here what its author saw it do there. They came with the app
 * (assets/scriptlets/ubo.json, made by tools/scriptlets/make.mjs): a list can ask for one by name, never bring its own.
 */
object Scriptlets {

    /** One of them: what its function is called, its text, and the others it's built on. */
    private class Piece(val fn: String, val js: String, val needs: List<String>)

    private class Library(text: String) {
        val names = HashMap<String, String>()
        val pieces = HashMap<String, Piece>()
        val trusted = HashSet<String>()

        init {
            val o = JSONObject(text)
            o.getJSONObject("names").let { n -> for (k in n.keys()) names[k] = n.getString(k) }
            o.getJSONArray("trusted").let { t -> for (i in 0 until t.length()) trusted.add(t.getString(i)) }
            o.getJSONObject("pieces").let { p ->
                for (k in p.keys()) p.getJSONObject(k).let { x ->
                    val needs = x.optJSONArray("needs")
                    pieces[k] = Piece(x.getString("fn"), x.getString("js"), List(needs?.length() ?: 0) { needs!!.getString(it) })
                }
            }
        }
    }

    @Volatile private var source: () -> String = { "" }
    @Volatile private var opened: Library? = null

    /** Where ubo.json is read from, when the first page needs it. */
    fun readFrom(text: () -> String) { source = text; opened = null }

    private fun library(): Library? = opened ?: synchronized(this) {
        opened ?: runCatching { Library(source()) }.getOrNull()?.also { opened = it }
    }

    /**
     * "set-constant, a.b, 'false'" → ["set-constant", "a.b", "false"], read the way uBlock Origin reads it: an argument may
     * be in quotes, and a comma (or that quote) inside one is written "\,".
     */
    fun parse(call: String): List<String> {
        val out = ArrayList<String>()
        var at = 0
        while (at < call.length) {
            var begin = at
            while (begin < call.length && call[begin].isWhitespace()) begin++
            val quote = call.getOrNull(begin)?.takeIf { it == '"' || it == '\'' || it == '`' }
            if (quote != null) {
                val end = separatorAt(call, begin + 1, quote)
                var next = end + 1
                while (next < call.length && call[next].isWhitespace()) next++
                // Quotes only count around the whole argument.
                if (end < call.length && (next >= call.length || call[next] == ',')) {
                    out.add(unescaped(call.substring(begin + 1, end), quote))
                    at = next + 1
                    if (next < call.length && at == call.length) out.add("")
                    continue
                }
            }
            val end = separatorAt(call, begin, ',')
            out.add(unescaped(call.substring(begin, end), ',').trimEnd())
            at = end + 1
            if (end < call.length && at == call.length) out.add("")
        }
        return if (out.firstOrNull().isNullOrEmpty()) emptyList() else out
    }

    /** Where the next [separator] without a backslash before it is, from [from]; the end if there's none. */
    private fun separatorAt(text: String, from: Int, separator: Char): Int {
        var at = from
        while (true) {
            at = text.indexOf(separator, at)
            if (at < 0) return text.length
            var slashes = 0
            while (at - slashes > 0 && text[at - slashes - 1] == '\\') slashes++
            if (slashes % 2 == 0) return at
            at++
        }
    }

    /** Takes the backslash off each escaped [separator]; all others stay (they belong to expressions). */
    private fun unescaped(text: String, separator: Char): String {
        if (text.indexOf(separator) < 0) return text
        val out = StringBuilder(text.length)
        for (c in text) {
            if (c == separator) {
                var slashes = 0
                while (out.length - slashes > 0 && out[out.length - slashes - 1] == '\\') slashes++
                if (slashes % 2 == 1) out.setLength(out.length - 1)
            }
            out.append(c)
        }
        return out.toString()
    }

    private val OWN = mapOf("cookies-hide-promo" to "hidePromo", "nofab" to "noFab", "fuckadblock.js-3.2.0" to "noFab",
        "popads-dummy" to "popadsDummy", "popads.net" to "popadsDummy", "popads" to "popadsDummy")
    /** Names uBlock Origin keeps for scripts it hands out in another way; here they're the same as one of the others. */
    private val ALSO = mapOf("noeval" to "noeval-if", "silent-noeval" to "noeval-if", "noeval-silent" to "noeval-if", "nobab2" to "prevent-bab")

    private fun plain(name: String) = name.removeSuffix(".js").let { ALSO[it] ?: it }

    /** The scriptlets uBlock Origin only runs for lists it trusts: these can put anything on a page. */
    fun needsTrust(call: String): Boolean {
        val name = plain(call.substringBefore(',').trim().trim('\'', '"', '`'))
        return name.startsWith("trusted-") || name in TRUSTED
    }
    internal val TRUSTED = setOf("rpnt", "replace-node-text", "prevent-clipboard-write")

    /** Whether there's a scriptlet for [call]. */
    fun knows(call: String): Boolean = parse(call).firstOrNull()?.let { n -> plain(n).let { it in OWN || library()?.names?.containsKey(it) == true } } == true

    /** Every name rules may use for those that need trust, as the library has them (to check [needsTrust] by). */
    internal fun trustedNames(): Set<String> = library()?.let { lib -> lib.names.filterValues { it in lib.trusted }.keys }.orEmpty()

    /**
     * The script for one page: the functions its [calls] need, and the calls. Empty when nothing applies.
     * [mark] is the name that keeps it from running twice on a page; [policies] say what the page may load.
     */
    fun build(calls: List<String>, mark: String = "__cookiesSL", policies: List<String> = emptyList()): String {
        if (calls.isEmpty() && policies.isEmpty()) return ""
        val lib = library()
        val todo = StringBuilder()
        val pieces = LinkedHashMap<String, String>()
        fun need(name: String) {
            val piece = lib?.pieces?.get(name) ?: return
            if (pieces.containsKey(name)) return
            pieces[name] = piece.js
            piece.needs.forEach { need(it) }
        }
        var own = policies.isNotEmpty()
        if (own) todo.append("[policy,").append(JSONArray(policies)).append("],\n")
        for (call in calls) {
            val args = parse(call)
            val name = plain(args.firstOrNull() ?: continue)
            val fn = OWN[name]?.also { own = true } ?: lib?.names?.get(name)?.let { full -> need(full); lib.pieces.getValue(full).fn } ?: continue
            todo.append("[").append(fn).append(',').append(JSONArray(args.drop(1))).append("],\n")
        }
        if (todo.isEmpty()) return ""
        return "(function(){var mark=" + JSONObject.quote(mark) + ";if(window[mark])return;try{Object.defineProperty(window,mark,{value:1});}catch(e){}\n" +
            "const scriptletGlobals={};\n" + pieces.values.joinToString("\n") + "\n" + (if (own) COOKIES_OWN else "") +
            // Two lines apart, so that one that throws doesn't keep the others from running.
            "[" + todo + "].forEach(function(c){try{c[0].apply(null,c[1]);}catch(e){}});})();"
    }

    /** What uBlock Origin has no scriptlet for, or gives in another way. */
    private val COOKIES_OWN = """
function pat(s){ if(!s||s==='*')return /^/; var neg=false;
  if(s.charAt(0)==='!'){neg=true;s=s.slice(1);}
  var m=/^\/(.+)\/([gimsu]*)$/.exec(s), re;
  if(m){ try{re=new RegExp(m[1],m[2]);}catch(e){re=/(?!)/;} } else re=new RegExp(s.replace(/[.*+?^${'$'}{}()|[\]\\]/g,'\\${'$'}&'));
  return neg?{test:function(t){return !re.test(t);}}:re; }
// Hides a box floating over the page that has a button (or title) with these words, found by what it says, since the
// site's class names change with every build. Menus, forms and suggestion lists, and anything with more to say than a
// short notice, stay.
function hidePromo(words){ var re=pat(words), t=0, keep='input,textarea,form,[role=listbox],[role=menu]';
  function floats(e){ if(e.tagName==='DIALOG'||e.hasAttribute('popover'))return true; return /fixed|sticky|absolute/.test(getComputedStyle(e).position); }
  function run(){ t=0; var els=document.querySelectorAll('a,button,h1,h2,h3,h4,h5,h6,p,span,div,strong'); for(var i=0;i<els.length;i++){ var e=els[i], own=e.children.length>3?'':(e.textContent||'').trim(); if(own.length>60||!re.test(own))continue;
      var best=null; for(var x=e;x&&x!==document.body&&x!==document.documentElement;x=x.parentElement){ if((x.textContent||'').trim().length>220||x.matches(keep)||x.querySelector(keep))break; if(floats(x))best=x; }
      if(best&&best.style.display!=='none'){ try{ if(best.close)best.close(); }catch(e){} best.style.setProperty('display','none','important'); } } }
  function soon(){ if(!t)t=setTimeout(run,60); }
  var go=function(){ run(); try{ new MutationObserver(soon).observe(document.documentElement,{childList:true,subtree:true}); }catch(e){} };
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go); else go(); }
function noFab(){ var F=function(){}, later=function(f){ if(typeof f==='function')setTimeout(f,1); };
  F.prototype={setOption:function(){return this;},check:function(){return true;},emitEvent:function(){return this;},clearEvent:function(){return this;},
    on:function(d,f){ if(!d)later(f); return this; },onDetected:function(){return this;},onNotDetected:function(f){ later(f); return this; }};
  ['FuckAdBlock','BlockAdBlock','SniffAdBlock'].forEach(function(k){ [[k,F],[k.charAt(0).toLowerCase()+k.slice(1),new F()]].forEach(function(d){ try{ Object.defineProperty(window,d[0],{get:function(){return d[1];},set:function(){},configurable:true}); }catch(e){} }); }); }
function popadsDummy(){ try{ delete window.PopAds; delete window.popns; Object.defineProperty(window,'PopAds',{value:{}}); Object.defineProperty(window,'popns',{value:{}}); }catch(e){} }
// What the lists let this page load (csp), put at its beginning, before anything of its own is read.
function policy(){ var said=[].slice.call(arguments), put=function(){ var h=document.createElement('head'); said.forEach(function(p){ var m=document.createElement('meta'); m.httpEquiv='Content-Security-Policy'; m.content=p; h.appendChild(m); });
    document.documentElement.appendChild(h); h.remove(); };
  if(document.documentElement)put(); else new MutationObserver(function(r,o){ if(document.documentElement){ o.disconnect(); put(); } }).observe(document,{childList:true}); }
"""
}
