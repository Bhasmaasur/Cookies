package app.cookies.browser.shields

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.data.Settings
import app.cookies.browser.security.ThreatList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Owns the filter engine and everything Shields shows: rule counts, list updates,
 * per-site switches and the running totals.
 */
class ShieldsManager(
    private val context: Context,
    private val settings: Settings,
    private val scope: CoroutineScope,
    private val http: OkHttpClient,
) {
    @Volatile private var engine: FilterEngine? = null
    private val firstLoad = CountDownLatch(1)
    /**
     * Requests made while the rules load wait for them, but only until this moment. Before, each
     * request could wait 4 seconds by itself, so the first page after opening the app stalled for
     * many seconds and often had to be reloaded.
     */
    @Volatile private var waitUntil = 0L

    var ready by mutableStateOf(false); private set
    var ruleCount by mutableIntStateOf(0); private set
    var updating by mutableStateOf(false); private set

    /** Bumped whenever the start-of-page script must be rebuilt (lists or switches changed). */
    var scriptVersion by mutableIntStateOf(0); private set

    var blockedTotal by mutableLongStateOf(settings.statBlocked); private set
    var upgradesTotal by mutableLongStateOf(settings.statUpgrades); private set
    var popupsTotal by mutableLongStateOf(settings.statPopups); private set
    private val unsavedBlocked = AtomicLong(0)

    /** Random per launch, so pages can't look for a fixed, browser-specific name. */
    val bridgeName: String = "_" + (1..10).map { "abcdefghijklmnopqrstuvwxyz"[SecureRandom().nextInt(26)] }.joinToString("")
    private val sessionSeed = SecureRandom().nextInt()

    private val dir = File(context.filesDir, "filters").apply { mkdirs() }

    /** Banking and other important sites: nothing of Shields runs in their pages (see [siteScriptlets]). */
    val protectedSites = app.cookies.browser.security.ProtectedSites(settings)
    /** The protected hosts opened since Cookies started: the page script is told these, and stays out of them. */
    private val safeHosts = LinkedHashSet<String>()

    /** Takes trackers' codes off links, and skips their stops on the way. */
    val links by lazy { LinkGuard.open(context) }
    private fun asset(name: String) = runCatching { context.assets.open("filters/$name").bufferedReader().use { it.readText() } }.getOrDefault("")
    /** Sites that may talk to this phone and the network at home: their service needs it. */
    val trustedAtHome: Set<String> by lazy { app.cookies.browser.security.HomeNet.trusted(asset("brave-localhost.txt")) }
    /** Where the fingerprint guard leaves pictures exact, from Brave's list of sites it broke (MPL-2.0). */
    private val trueCanvas: List<String> by lazy { exactPlaces(asset("brave-webcompat.json")) }

    /** Whether [pageHost]'s page is stopped from asking this phone, or the network at home, for something at [host]. */
    fun blocksHome(host: String, pageHost: String): Boolean =
        app.cookies.browser.security.HomeNet.isHome(host) && isOn(pageHost) && !app.cookies.browser.security.HomeNet.allows(pageHost, host, trustedAtHome)

    /**
     * A request from a site's service worker, which no page's WebView sees. Whose it is comes from the address it says it
     * comes from; without one only what's dangerous anywhere is stopped. Null: let it through.
     */
    fun answerWorker(request: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? {
        val url = request.url.toString()
        val host = request.url.host?.lowercase()
        if (host == null || !url.startsWith("http")) return null
        fun header(name: String) = request.requestHeaders?.entries?.firstOrNull { it.key.equals(name, true) }?.value
        val owner = app.cookies.browser.browser.UrlUtils.host(header("Referer") ?: header("Origin") ?: "")
        if (owner.isNotEmpty() && !isOn(owner)) return null
        val stop = isThreat(host) || owner.isNotEmpty() && (blocksHome(host, owner) || shouldBlock(url, host, owner, header("Accept"), wait = false))
        if (!stop) return null
        scope.launch(Dispatchers.Main) { onBlocked() }
        return Stealth.response(request, url, redirectFor(url, host, owner, header("Accept")), quiet = isQuiet(owner))
    }

    /** [host] is about to open. True when the page script has to be registered again to know it. Main thread. */
    fun noteProtected(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        if (h.isEmpty()) return false
        val changed = if (protectedSites.isProtected(host)) safeHosts.add(h) else safeHosts.remove(h)
        if (changed) scriptVersion++
        return changed
    }

    // ---- phishing, scam and malware sites

    @Volatile private var threats: app.cookies.browser.security.ThreatList? = null
    private val threatsReady = CountDownLatch(1)

    private fun threatSource(): Pair<File?, Long> {
        val f = File(dir, THREATS.first)
        return if (f.exists() && f.length() > MIN_THREATS_BYTES) f to f.length() * 31 + f.lastModified() else null to app.cookies.browser.BuildConfig.VERSION_CODE.toLong()
    }

    private fun loadThreats() {
        try {
            val (file, signature) = threatSource()
            val quick = File(dir, "threats.bin")
            val cached = ThreatList.load(quick, signature)?.takeIf { it.size >= MIN_THREAT_COUNT }
            val updated = if (cached == null && file != null) runCatching {
                file.bufferedReader().use { ThreatList.parse(it) }.takeIf { it.size >= MIN_THREAT_COUNT }
            }.getOrNull() else null
            val list = cached ?: updated ?: context.assets.open("filters/${THREATS.first}").bufferedReader().use {
                ThreatList.parse(it)
            }
            check(list.size >= MIN_THREAT_COUNT)
            // WebView can use the in-memory list immediately, before the optional disk write.
            threats = list
            threatsReady.countDown()
            if (cached == null && (file == null || updated != null)) runCatching { list.save(quick, signature) }
        } catch (failure: Exception) {
            android.util.Log.e("CookiesShields", "Couldn't load the scam-site list", failure)
        } finally {
            threatsReady.countDown()
        }
    }

    val threatCount: Int get() = threats?.size ?: 0

    /** Only the initial page request can wait. Never block Android's UI thread. */
    internal fun readyForNavigation(): Boolean {
        if (threats != null) return true
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return false
        return try {
            threatsReady.await(5, TimeUnit.SECONDS) && threats != null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    fun isThreat(host: String): Boolean {
        // Hold speculative connections and subrequests until the first list is available.
        val t = threats ?: return true
        return t.contains(host) && app.cookies.browser.security.SafeSites.knownAt(host) == null && !app.cookies.browser.security.SafeSites.hasCheckedEnding(host)
    }

    /** Fetches today's scam-site list, if there's a newer one. */
    suspend fun updateThreats(quietly: Boolean = false): Boolean = withContext(listThread) {
        if (quietly) waitForQuiet()
        runCatching { if (fetchList(THREATS.first, THREATS.second, MIN_THREATS_BYTES)) loadThreats() }
            .onSuccess { File(dir, THREATS.first + ".checked").writeText(System.currentTimeMillis().toString()) }.isSuccess
    }

    private fun threatsCheckedAt(): Long = runCatching { File(dir, THREATS.first + ".checked").readText().toLong() }.getOrDefault(0L)

    /** Whether pages are loading right now (set by the browser): list downloads wait for a quiet moment. */
    @Volatile var pagesBusy: () -> Boolean = { false }

    /**
     * Fetching and rebuilding the lists happens on one low-priority thread, so it never takes the
     * phone's time from the page you're opening.
     */
    private val listThread = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread({ android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "cookies-lists")
            .apply { isDaemon = true }
    }.asCoroutineDispatcher()

    fun start() {
        waitUntil = android.os.SystemClock.uptimeMillis() + MAX_START_WAIT_MS
        // Read away from the main thread, before the first link needs it.
        scope.launch(Dispatchers.Default) { links; trustedAtHome; trueCanvas }
        scope.launch(Dispatchers.Default) {
            loadThreats()
            // Fake sites live for hours or days: this list is looked at daily, the others every four days.
            val age = System.currentTimeMillis() - threatsCheckedAt()
            if (age > THREATS_EVERY_MS) {
                kotlinx.coroutines.delay(THREATS_DELAY_MS)
                if (!isMetered() || age > 3 * THREATS_EVERY_MS) runCatching { updateThreats(quietly = true) }
            }
        }
        scope.launch(Dispatchers.Default) {
            try {
                // The host list saved by the last launch goes in first (a few milliseconds), so pages
                // opened right away are already protected while the full lists load.
                val quick = runCatching { loadQuickStart() }.getOrDefault(false)
                if (quick) {
                    // Building the full rules reads ~13 MB of lists: a second or more of a phone's
                    // processor, right when you open the app and search. With the saved host list
                    // already blocking ad and tracker servers, it waits until the first pages have
                    // loaded (a few seconds at most) and runs at low priority.
                    firstLoad.countDown()
                    withContext(listThread) {
                        waitForQuiet(FULL_RULES_WAIT_MS, stepMs = 250)
                        loadEngine()
                    }
                } else loadEngine()
            } catch (e: Throwable) {
                android.util.Log.e("CookiesShields", "Couldn't load the filter lists", e)
            } finally {
                firstLoad.countDown() // never leave requests waiting, even if loading failed
            }
            // Fresh lists are fetched later, away from the busy first moments after opening the app.
            val age = System.currentTimeMillis() - settings.filtersUpdatedAt
            if (age > UPDATE_EVERY_MS) {
                kotlinx.coroutines.delay(UPDATE_DELAY_MS)
                // About 15 MB of lists: on mobile data, wait for Wi-Fi unless they're getting old.
                if (!isMetered() || age > 3 * UPDATE_EVERY_MS) runCatching { update(quietly = true) }
            }
        }
    }

    private fun isMetered(): Boolean = runCatching {
        context.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false
    }.getOrDefault(false)

    private fun quickStartFile() = File(dir, "hosts.bin")

    /**
     * What the saved host list was made from: when any list changes, it's rebuilt. A list still read
     * from inside the app changes with the app, so then the app's version counts too; lists Cookies
     * has downloaded don't, so an app update no longer throws the saved list away (the first launch
     * after each update used to build every rule before pages were fully protected).
     */
    private fun quickStartSignature(): Long {
        var h = 1125899906842597L
        for ((name, _) in activeLists().filter { isDomainList(it.first) }) {
            val f = File(dir, name)
            h = 31 * h + name.hashCode()
            if (f.exists() && f.length() > MIN_LIST_BYTES) { h = 31 * h + f.length(); h = 31 * h + f.lastModified() }
            else h = 31 * h + app.cookies.browser.BuildConfig.VERSION_CODE
        }
        return h
    }

    /** Loads the host list saved by the last launch; false when there's none that fits the lists now. */
    private fun loadQuickStart(): Boolean {
        val f = quickStartFile()
        if (!f.exists() || engine != null) return false
        val (hashes, exceptions) = java.io.DataInputStream(java.io.BufferedInputStream(f.inputStream(), 1 shl 16)).use { input ->
            if (input.readInt() != QUICK_MAGIC || input.readLong() != quickStartSignature()) return false
            val n = input.readInt()
            if (n <= 0 || n > 5_000_000) return false
            val block = LongArray(n) { input.readLong() }
            val m = input.readInt()
            if (m < 0 || m > 1_000_000) return false
            block to LongArray(m) { input.readLong() }
        }
        val e = FilterEngine()
        e.loadPlainHostHashes(hashes, exceptions)
        if (engine != null) return false
        engine = e
        firstLoad.countDown()
        return true
    }

    private fun saveQuickStart(e: FilterEngine) {
        runCatching {
            val hashes = e.plainHostHashes()
            val exceptions = e.exceptionHostHashes()
            val tmp = File(dir, "hosts.bin.tmp")
            java.io.DataOutputStream(java.io.BufferedOutputStream(tmp.outputStream(), 1 shl 16)).use { out ->
                out.writeInt(QUICK_MAGIC)
                out.writeLong(quickStartSignature())
                out.writeInt(hashes.size)
                for (v in hashes) out.writeLong(v)
                out.writeInt(exceptions.size)
                for (v in exceptions) out.writeLong(v)
            }
            if (!tmp.renameTo(quickStartFile())) tmp.delete()
        }
    }

    private suspend fun loadEngine() {
        val e = FilterEngine()
        val (big, small) = activeLists().partition { isDomainList(it.first) }
        val texts = small.mapNotNull { (name, _) ->
            runCatching {
                val cached = File(dir, name)
                if (cached.exists() && cached.length() > MIN_LIST_BYTES) cached.readText()
                else context.assets.open("filters/$name").bufferedReader().use { it.readText() }
            }.getOrNull()
        }
        val extra = runCatching { context.assets.open("filters/cookies-extra.txt").bufferedReader().use { it.readText() } }.getOrNull()
        e.addLists(if (extra != null) texts + extra else texts)
        // The big domain lists are read straight from the file, a line at a time.
        for ((name, _) in big) {
            runCatching {
                val cached = File(dir, name)
                val stream = if (cached.exists() && cached.length() > MIN_LIST_BYTES) cached.inputStream()
                else context.assets.open("filters/$name")
                stream.bufferedReader().use { e.addDomainList(it) }
            }
        }
        e.freeze()
        engine = e
        scriptletCache.clear()
        firstLoad.countDown()
        withContext(Dispatchers.IO) { saveQuickStart(e) }
        withContext(Dispatchers.Main) {
            ruleCount = e.networkRules + e.cosmeticRules
            ready = true
            scriptVersion++
        }
    }

    /** The lists in use: uBlock Origin's defaults, plus its annoyance lists when that switch is on. */
    private fun activeLists() = if (settings.blockAnnoyances) LISTS + ANNOYANCE_LISTS else LISTS

    /** Reloads the rules, after the annoyances switch changes. */
    fun reload() {
        scope.launch(Dispatchers.Default) {
            runCatching { loadEngine() }
            val missing = activeLists().any { !File(dir, it.first).exists() }
            if (missing) runCatching { update() }
        }
    }

    private fun isDomainList(name: String) = name.startsWith("hagezi-") || name == "peter-lowe.txt"

    /**
     * Fetches fresh copies of the lists that changed (each list's server says whether it did, so an
     * unchanged list costs a few hundred bytes, not megabytes). Returns false if any couldn't be fetched.
     * [quietly]: wait before each list while pages are loading (automatic updates; a tap on "Update
     * now" doesn't wait).
     */
    suspend fun update(quietly: Boolean = false): Boolean {
        withContext(Dispatchers.Main) { updating = true }
        var ok = true
        var changed = 0
        try {
            withContext(listThread) {
                for ((name, url) in activeLists()) {
                    if (quietly) waitForQuiet()
                    val result = runCatching { fetchList(name, url, MIN_LIST_BYTES) }
                    if (result.getOrNull() == true) changed++
                    if (result.isFailure) ok = false
                }
                if (ok) {
                    withContext(Dispatchers.Main) { settings.filtersUpdatedAt = System.currentTimeMillis() }
                    // Nothing new: the rules in use are already these.
                    if (changed > 0 || engine == null) loadEngine()
                }
            }
        } finally {
            withContext(NonCancellable + Dispatchers.Main) { updating = false }
        }
        return ok
    }

    /** Fetches one list if it changed: true when there's a new copy. Throws when it couldn't be fetched. */
    private fun fetchList(name: String, url: String, minBytes: Long): Boolean {
        val saved = File(dir, name)
        val meta = File(dir, "$name.meta")
        val req = Request.Builder().url(url)
        if (saved.exists() && saved.length() > minBytes && meta.exists()) {
            val (etag, modified) = meta.readLines().let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
            if (etag.isNotBlank()) req.header("If-None-Match", etag)
            if (modified.isNotBlank()) req.header("If-Modified-Since", modified)
        }
        http.newCall(req.build()).execute().use { resp ->
            if (resp.code == 304) return false // unchanged since the last time
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            // Straight to a file: some lists are several megabytes.
            val tmp = File(dir, "$name.tmp")
            resp.body!!.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
            val head = tmp.bufferedReader().use { r -> CharArray(800).let { b -> String(b, 0, maxOf(0, r.read(b))) } }
            val looksRight = head.startsWith("[Adblock") || head.contains("! Title:") || head.contains("pgl.yoyo.org")
            if (!looksRight || tmp.length() < minBytes) { tmp.delete(); error("Not a filter list") }
            if (!tmp.renameTo(saved)) error("Couldn't save list")
            runCatching { meta.writeText("${resp.header("ETag").orEmpty()}\n${resp.header("Last-Modified").orEmpty()}\n") }
            return true
        }
    }

    /** Waits (up to two minutes) until no page is loading, so a list download never slows one down. */
    private suspend fun waitForQuiet(maxMs: Long = 120_000, stepMs: Long = 1_000) {
        val until = android.os.SystemClock.uptimeMillis() + maxMs
        // A moment first: the page you open right after the app can take that long to start.
        if (maxMs < 120_000) kotlinx.coroutines.delay(minOf(maxMs, QUIET_SETTLE_MS))
        while (android.os.SystemClock.uptimeMillis() < until && runCatching { pagesBusy() }.getOrDefault(false)) {
            kotlinx.coroutines.delay(minOf(stepMs, maxOf(1L, until - android.os.SystemClock.uptimeMillis())))
        }
    }

    fun isOn(host: String) = settings.shieldsOn(host)

    /** Called on WebView's network thread for every subresource. */
    fun shouldBlock(url: String, host: String, pageHost: String, accept: String?, wait: Boolean = true): Boolean {
        // Right after launch the rules may still be loading: hold the request briefly rather than let
        // ads through, but never past a shared deadline (see [waitUntil]), and never on the main thread.
        val e = engine ?: (if (wait && android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            val left = waitUntil - android.os.SystemClock.uptimeMillis()
            if (left > 0) runCatching { firstLoad.await(left, TimeUnit.MILLISECONDS) }
            engine
        } else null) ?: return false
        return e.shouldBlock(FilterRequest(url, host, pageHost, ResourceType.infer(url, accept)))
    }

    // ---- sites that check for ad blockers

    /** Found in private tabs: known only until the app closes. */
    private val quietForNow = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * [host]'s site checks for ad blockers, so there blocking keeps out of sight: blocked requests look
     * as if they worked (see [Stealth]), its test elements aren't hidden, and the well-known detectors
     * are told there's no ad blocker. Any thread.
     */
    fun isQuiet(host: String): Boolean {
        if (host.isEmpty() || !settings.passAdWalls) return false
        val known = settings.adWallSites
        if (known.isEmpty() && quietForNow.isEmpty()) return false
        var h = host.lowercase()
        while (true) {
            if (h in known || h in quietForNow) return true
            val dot = h.indexOf('.')
            if (dot < 0) return false
            h = h.substring(dot + 1)
        }
    }

    /** [remember]: also after the app closes (never for a site seen in a private tab). */
    fun setQuiet(host: String, on: Boolean, remember: Boolean = true) {
        val site = app.cookies.browser.browser.UrlUtils.site(host)
        if (site.isEmpty()) return
        if (on && !remember) { quietForNow.add(site); return }
        if (!on) quietForNow.remove(site)
        settings.setAdWallSite(site, on)
    }

    /** With the last private tab, what was found in them goes too. */
    fun forgetPrivateQuietSites() = quietForNow.clear()

    fun forgetQuietSites() { quietForNow.clear(); settings.forgetAdWalls() }

    /** The uBO stand-in to answer a blocked request with, or null to fail it. Network thread. */
    fun redirectFor(url: String, host: String, pageHost: String, accept: String?): String? =
        engine?.redirectFor(FilterRequest(url, host, pageHost, ResourceType.infer(url, accept)))

    /** uBO procedural filters for this site, as JSON for the page script. */
    fun siteProcedural(pageHost: String): String {
        if (!settings.hideAdLeftovers || !isOn(pageHost)) return ""
        val list = engine?.proceduralFor(pageHost.lowercase()).orEmpty()
        return if (list.isEmpty()) "" else org.json.JSONArray(list).toString()
    }

    /** The scriptlets uBO's lists set for this site, as one script; empty when there are none. */
    fun siteScriptlets(pageHost: String): String {
        if (!settings.blockAds || !isOn(pageHost)) return ""
        val h = pageHost.lowercase()
        // The lists come from outside and change every few days: none of their scripts run on your bank's pages.
        if (protectedSites.isProtected(h)) return ""
        // These change the page's functions, which a site that checks the browser takes for tampering.
        if (app.cookies.browser.browser.UrlUtils.CHECKING_HOSTS.any { h == it || h.endsWith(".$it") }) return ""
        val js = scriptletCache[h] ?: Scriptlets.build(engine?.scriptletsFor(h).orEmpty()).replace("__cookiesSL", bridgeName + "_s").also {
            if (scriptletCache.size > 200) scriptletCache.clear()
            scriptletCache[h] = it
        }
        return if (isQuiet(h)) PageScripts.quiet(bridgeName + "_q") + "\n" + js else js
    }
    private val scriptletCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** True when the lists say a window opened to [url] from [openerHost] is an ad pop-up. */
    fun blocksPopup(url: String, host: String, openerHost: String): Boolean {
        if (!settings.blockAds || !isOn(openerHost)) return false
        val e = engine ?: return false
        return e.blocksPopup(url, host.lowercase(), openerHost.lowercase())
    }

    /** True when the lists name [host] itself as an ad or tracking server (path rules don't count). Any thread. */
    fun blocksAdHost(url: String, host: String, pageHost: String): Boolean {
        val e = engine ?: return false
        return e.blocksHost(FilterRequest(url, host.lowercase(), pageHost.lowercase(), ResourceType.SUBDOCUMENT))
    }

    /**
     * True when opening this page at all is blocked: it's on the list of phishing, scam and malware sites
     * or in uBO's badware rules. Also with ad blocking off: only turning Shields off for the site itself lets it open.
     */
    fun blocksPage(url: String, host: String): Boolean {
        if (host.removePrefix("www.").lowercase() in settings.shieldsOffHosts) return false
        if (isThreat(host)) return true
        val e = engine ?: return false
        return e.blocksDocument(url, host.lowercase())
    }

    fun siteCss(pageHost: String): String {
        if (!settings.hideAdLeftovers || !isOn(pageHost)) return ""
        return engine?.siteCss(pageHost.lowercase()) ?: ""
    }

    private fun cosmeticOn(pageHost: String) = settings.blockAds && settings.hideAdLeftovers && isOn(pageHost)

    /** The generic selectors that apply to every page (a few hundred), sent when a page starts. */
    fun highGenericCss(pageHost: String): String =
        if (!cosmeticOn(pageHost) || isQuiet(pageHost)) "" else engine?.highGenericCss(pageHost.lowercase()).orEmpty()

    /** Generic hiding for the classes and ids a page reported (see PageScripts' surveyor). Any thread. */
    fun genericCssFor(pageHost: String, classes: Collection<String>, ids: Collection<String>): String =
        if (!cosmeticOn(pageHost) || isQuiet(pageHost)) "" else engine?.genericCssFor(pageHost.lowercase(), classes, ids).orEmpty()

    /**
     * The start-of-page script. Generic hiding no longer rides along in it (that made it 565 KB, parsed
     * again by every page and every frame): pages report their classes and ids and get just what
     * matches. Only WebViews too old to talk back to the app still get the whole stylesheet.
     */
    fun documentStartScript(canTalkBack: Boolean = true): String = PageScripts.documentStart(
        PageScripts.Options(
            bridgeName = bridgeName,
            offHosts = settings.shieldsOffHosts,
            safeHosts = safeHosts.toList(),
            noGenericHosts = emptyList(),
            genericCss = if (canTalkBack) "" else legacyGenericCss(),
            cosmetic = settings.blockAds && settings.hideAdLeftovers && engine != null,
            gpc = settings.globalPrivacyControl,
            fingerprintGuard = settings.blockAds && settings.fingerprintGuard,
            seed = sessionSeed,
            blockWebRtc = settings.useTor,
            homeHosts = trustedAtHome,
            trueCanvas = trueCanvas,
            longPressMs = android.view.ViewConfiguration.getLongPressTimeout(),
            passwords = settings.savePasswords || settings.fillPasswords,
            adWalls = settings.blockAds && settings.passAdWalls,
        )
    )

    @Volatile private var legacyCss: Pair<FilterEngine, String>? = null
    private fun legacyGenericCss(): String {
        val e = engine ?: return ""
        legacyCss?.let { if (it.first === e) return it.second }
        return e.genericCss().also { legacyCss = e to it }
    }

    /** Rebuild page scripts after a switch changes. */
    fun invalidate() { scriptVersion++ }

    // Totals (main thread)
    fun onBlocked(n: Int = 1) { blockedTotal += n; if (unsavedBlocked.addAndGet(n.toLong()) >= 25) flush() }
    fun onUpgrade() { upgradesTotal++; settings.statUpgrades = upgradesTotal }
    fun onPopupBlocked() { popupsTotal++; settings.statPopups = popupsTotal }

    fun flush() {
        unsavedBlocked.set(0)
        settings.statBlocked = blockedTotal
    }

    companion object {
        /** "www.example.com/maps/": the pages of Brave's list ([text]) whose pictures must stay exact, as the beginning of their address without "www.". */
        internal fun exactPlaces(text: String): List<String> = runCatching {
            val a = org.json.JSONArray(text)
            (0 until a.length()).map { a.getJSONObject(it) }.filter { "\"canvas\"" in it.optString("exceptions") }.flatMap { o ->
                val inc = o.getJSONArray("include")
                (0 until inc.length()).map { inc.getString(it).substringAfter("://").removePrefix("*.").removePrefix("www.").substringBefore('*') }
            }.filter { it.isNotEmpty() && '/' in it }.distinct()
        }.getOrDefault(emptyList())

        const val UPDATE_EVERY_MS = 4L * 24 * 60 * 60 * 1000
        /** The longest any request waits for the rules after the app opens. */
        const val MAX_START_WAIT_MS = 1_200L
        /** With the saved host list in place, the longest the full rules wait for pages to finish loading. */
        const val FULL_RULES_WAIT_MS = 6_000L
        private const val QUIET_SETTLE_MS = 1_500L
        private const val THREATS_EVERY_MS = 24L * 60 * 60 * 1000
        private const val THREATS_DELAY_MS = 20_000L
        /** The scam-site list has 125,000 names: a much shorter file is a broken one. */
        private const val MIN_THREATS_BYTES = 400_000L
        private const val MIN_THREAT_COUNT = 20_000
        private const val UPDATE_DELAY_MS = 45_000L
        private const val QUICK_MAGIC = 0x434B4832 // "CKH2"
        // Some of HaGeZi's phone-maker lists are only a few kilobytes.
        private const val MIN_LIST_BYTES = 1_500L
        private const val HAGEZI = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/"
        private const val UBO = "https://raw.githubusercontent.com/uBlockOrigin/uAssetsCDN/main/filters/"

        /** The same lists uBlock Origin turns on by default (Peter Lowe's and URLhaus aside). */
        val LISTS = listOf(
            "ubo-filters.txt" to UBO + "filters.min.txt",
            "ubo-badware.txt" to UBO + "badware.min.txt",
            "ubo-privacy.txt" to UBO + "privacy.min.txt",
            "ubo-quick-fixes.txt" to UBO + "quick-fixes.min.txt",
            "ubo-unbreak.txt" to UBO + "unbreak.min.txt",
            "easylist.txt" to "https://easylist.to/easylist/easylist.txt",
            "easyprivacy.txt" to "https://easylist.to/easylist/easyprivacy.txt",
            // Peter Lowe's ad and tracking server list (on by default in uBlock Origin and Brave).
            "peter-lowe.txt" to "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/thirdparties/pgl.yoyo.org/as/serverlist",
            // HaGeZi's Multi PRO: ad, tracker, analytics and telemetry domains, blocked with all their subdomains.
            "hagezi-pro.txt" to HAGEZI + "pro.txt",
        ) + listOf("oppo-realme", "xiaomi", "samsung", "huawei", "vivo", "apple", "amazon", "tiktok", "winoffice", "lgwebos").map {
            // Phone and device makers' own ad and tracking servers (OPPO/realme, Xiaomi, Samsung…).
            "hagezi-native-$it.txt" to HAGEZI + "native.$it.txt"
        }

        /** Phishing, scam and malware sites, in the size HaGeZi makes for phones. */
        val THREATS = "threats.txt" to HAGEZI + "tif.mini.txt"

        /** uBlock filters – Cookie Notices and – Annoyances: off unless chosen in Settings. */
        val ANNOYANCE_LISTS = listOf(
            "ubo-annoyances-cookies.txt" to UBO + "annoyances-cookies.txt",
            "ubo-annoyances-others.txt" to UBO + "annoyances-others.txt",
        )
    }
}
