package app.cookies.browser.downloads

import app.cookies.browser.grabber.GrabNet
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

/**
 * What belongs to the private tabs that are open together: their cookies, and the connections that their downloads, links and the
 * Grabber use. It has nothing to do with your normal sign-ins, and it's never written down.
 *
 * When the last of those tabs closes, the web engine's copy of the cookies is wiped. A download of theirs that's still running goes
 * on with the ones it has used, which are kept in memory until it's done.
 */
class PrivateSession(client: OkHttpClient, directMedia: () -> Boolean = { true }) : CookieStore {
    @Volatile private var jar: CookieStore? = null
    /** By server, what it was last sent. */
    private val sent = ConcurrentHashMap<String, String>()
    private val whole = ConcurrentHashMap<String, List<String>>()
    /** What servers set after the tabs closed. */
    private val later = ArrayList<Cookie>()

    private val plain = client.newBuilder().connectionPool(ConnectionPool()).build()
    /** For downloads and for reading links: with these cookies, and connections nothing else uses. */
    val http: OkHttpClient = plain.newBuilder().cookieJar(WebViewCookieJar(this)).build()
    val links by lazy { LinkInspector(http) }
    val pictures by lazy { GrabNet(plain, ::get, directMedia) }
    /** What fetches their files (see DownloadRepository). */
    internal var engine: DownloadEngine? = null

    /** The first private tab has its web engine: [store] is where its cookies are. */
    fun open(store: CookieStore) { jar = store }

    /** The private tabs are closed, and what they stored is being wiped. */
    fun close() { jar = null }

    /** For a download that may have to go on without the tabs: what these servers are sent is remembered now. */
    fun keepFor(vararg urls: String?) { if (jar != null) for (url in urls) if (url?.startsWith("http") == true) { get(url); whole(url) } }

    private fun server(url: String) = url.toHttpUrlOrNull()?.let { "${it.scheme}://${it.host}:${it.port}" }

    override fun get(url: String): String? {
        val server = server(url) ?: return null
        jar?.let { open -> return runCatching { open.get(url) }.getOrNull()?.also { if (it.isNotBlank()) sent[server] = it } }
        val address = url.toHttpUrlOrNull() ?: return null
        val new = synchronized(later) { later.filter { it.matches(address) } }.associate { it.name to it.value }
        val old = sent[server].orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() && it.substringBefore('=').trim() !in new }
        return (old + new.map { (name, value) -> "$name=$value" }).joinToString("; ").ifEmpty { null }
    }

    override fun set(url: String, setCookie: String) {
        jar?.let { it.set(url, setCookie); return }
        val cookie = url.toHttpUrlOrNull()?.let { Cookie.parse(it, setCookie) } ?: return
        synchronized(later) {
            later.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            later.add(cookie)
        }
    }

    override fun whole(url: String): List<String>? {
        val server = server(url) ?: return null
        val open = jar ?: return whole[server]
        return open.whole(url)?.also { whole[server] = it }
    }
}
