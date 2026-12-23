package app.cookies.browser.tor

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import app.cookies.browser.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.torproject.jni.TorService
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.Executor

enum class TorState { OFF, STARTING, ON, FAILED }

/**
 * Runs Tor inside Cookies (Guardian Project's tor-android, the same Tor that Orbot uses) and sends
 * all of Cookies' traffic through it while it is on: every tab via WebView's proxy override, and
 * downloads, the Grabber and filter-list updates via [proxySelector].
 *
 * It fails closed: from the moment Tor is switched on until its circuit is ready, traffic is
 * pointed at a dead local port, so nothing goes out directly by mistake.
 */
class TorManager(private val context: Context, private val settings: Settings, private val scope: CoroutineScope) {
    var state by mutableStateOf(TorState.OFF); private set
    /** Bootstrap progress, 0..100, while [state] is STARTING. */
    var progress by mutableIntStateOf(0); private set
    var problem by mutableStateOf<String?>(null); private set

    /** Told when Tor becomes ready or fails, so the browser can say so. */
    var onChange: ((TorState) -> Unit)? = null

    @Volatile private var socksPort = 0
    @Volatile private var service: TorService? = null
    private var bound = false
    private var poll: Job? = null
    private val main = Executor { it.run() }

    val enabled: Boolean get() = settings.useTor
    val supported: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    /**
     * The proxy address for tools that run outside OkHttp (the site downloader), or null when
     * Tor is off. While Tor is still connecting it points at a dead port, so nothing leaks.
     */
    val socksUrl: String?
        get() {
            if (!settings.useTor) return null
            val port = socksPort.takeIf { it > 0 && state == TorState.ON } ?: DEAD_PORT
            return "socks5h://127.0.0.1:$port"
        }

    /** OkHttp asks this for every request: through Tor while it's on, never direct. */
    val proxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> {
            if (!settings.useTor) return listOf(Proxy.NO_PROXY)
            val port = socksPort.takeIf { it > 0 && state == TorState.ON } ?: DEAD_PORT
            return listOf(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port)))
        }
        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.getStringExtra(TorService.EXTRA_STATUS)) {
                TorService.STATUS_ON -> onReady()
                TorService.STATUS_OFF -> if (settings.useTor && state != TorState.OFF) fail("Tor stopped unexpectedly")
            }
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = (binder as? TorService.LocalBinder)?.service
            if (TorService.STATUS_ON == currentStatus()) onReady()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            if (settings.useTor) fail("Tor stopped unexpectedly")
        }
    }

    /** Call once at start-up: brings Tor back if it was on when Cookies last ran. */
    fun restore() { if (settings.useTor) start() }

    fun setEnabled(on: Boolean) {
        if (on) {
            settings.useTor = true
            if (state == TorState.OFF || state == TorState.FAILED) start()
        } else {
            settings.useTor = false
            stop()
        }
    }

    private fun start() {
        if (!supported) {
            settings.useTor = false
            problem = "This phone's WebView is too old to route pages through Tor. Update Android System WebView and try again."
            state = TorState.FAILED
            onChange?.invoke(state)
            return
        }
        problem = null
        progress = 0
        state = TorState.STARTING
        socksPort = 0
        applyProxy(DEAD_PORT) // block everything until Tor is ready
        LocalBroadcastManager.getInstance(context).registerReceiver(receiver, IntentFilter(TorService.ACTION_STATUS))
        if (!bound) {
            bound = context.bindService(Intent(context, TorService::class.java), connection, Context.BIND_AUTO_CREATE)
            if (!bound) { fail("Couldn't start Tor"); return }
        }
        poll?.cancel()
        poll = scope.launch {
            while (isActive && state == TorState.STARTING) {
                val phase = withContext(Dispatchers.IO) { runCatching { service?.getInfo("status/bootstrap-phase") }.getOrNull() }
                parseProgress(phase)?.let { progress = it }
                if (progress >= 100 && service != null) onReady()
                delay(700)
            }
        }
    }

    private fun stop(restarting: Boolean = false) {
        poll?.cancel()
        runCatching { LocalBroadcastManager.getInstance(context).unregisterReceiver(receiver) }
        if (bound) runCatching { context.unbindService(connection) }
        bound = false
        service = null
        socksPort = 0
        state = TorState.OFF
        progress = 0
        // While restarting, pages stay blocked and nobody is told Tor went off (it didn't, for them).
        if (restarting) return
        if (supported) runCatching { ProxyController.getInstance().clearProxyOverride(main) {} }
        onChange?.invoke(state)
    }

    private fun onReady() {
        scope.launch(Dispatchers.Main) {
            if (!settings.useTor || state == TorState.ON) return@launch
            val port = withContext(Dispatchers.IO) { runCatching { service?.socksPort ?: 0 }.getOrDefault(0) }
            if (port <= 0) return@launch // not bound yet: the service connection will call again
            socksPort = port
            applyProxy(port)
            progress = 100
            state = TorState.ON
            onChange?.invoke(state)
        }
    }

    private fun fail(why: String) {
        Log.w(TAG, why)
        problem = why
        state = TorState.FAILED
        // Traffic stays blocked: Tor is still switched on, so nothing goes out directly.
        applyProxy(DEAD_PORT)
        onChange?.invoke(state)
    }

    /** Try again after a failure. */
    fun retry() {
        if (!settings.useTor) return
        stop(restarting = true)
        start()
    }

    private fun applyProxy(port: Int) {
        if (!supported) return
        // socks5:// makes WebView send the host name to Tor, which is what lets .onion names work
        // and keeps DNS lookups inside Tor.
        val config = ProxyConfig.Builder().addProxyRule("socks5://127.0.0.1:$port").build()
        runCatching { ProxyController.getInstance().setProxyOverride(config, main) {} }
            .onFailure { Log.e(TAG, "proxy override failed", it) }
    }

    private fun currentStatus(): String? = runCatching {
        TorService::class.java.getDeclaredField("currentStatus").apply { isAccessible = true }.get(null) as? String
    }.getOrNull()

    companion object {
        private const val TAG = "CookiesTor"
        /** The discard port: nothing listens, so connections fail at once instead of leaking. */
        const val DEAD_PORT = 9

        fun parseProgress(phase: String?): Int? =
            phase?.let { Regex("PROGRESS=(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    }
}
