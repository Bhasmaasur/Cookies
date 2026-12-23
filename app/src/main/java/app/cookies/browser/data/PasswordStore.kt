package app.cookies.browser.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.browser.UrlUtils
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One saved sign-in. [origin] is "https://accounts.example.com" (scheme, host and any port). */
data class SavedLogin(
    val id: String,
    val origin: String,
    val username: String,
    val password: String,
    val created: Long,
    val lastUsed: Long = 0L,
    val timesUsed: Int = 0,
) {
    val host: String get() = PasswordStore.hostOf(origin)
}

/** A saved sign-in offered for a page: [exact] when it was saved on this very origin, not just this site. */
data class LoginMatch(val login: SavedLogin, val exact: Boolean)

/** Seals the password file. The app's is [KeystoreBox]; tests use a plain key. */
interface SealedBox {
    fun seal(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray
}

/**
 * AES-256-GCM with a key that lives in Android's Keystore (in the phone's secure hardware where there
 * is one): it never leaves it, so the file alone is useless, even to someone who copies it off the phone.
 */
class KeystoreBox(private val alias: String = "cookies_passwords_v1") : SealedBox {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    override fun seal(plain: ByteArray): ByteArray = AesGcm.seal(key(), plain)
    override fun open(sealed: ByteArray): ByteArray = AesGcm.open(key(), sealed)
}

/** The file format: "CPW1", the IV's length, the IV, then the encrypted JSON. */
object AesGcm {
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'P'.code.toByte(), 'W'.code.toByte(), '1'.code.toByte())

    fun seal(key: SecretKey, plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key)
        val iv = c.iv
        return MAGIC + byteArrayOf(iv.size.toByte()) + iv + c.doFinal(plain)
    }

    fun open(key: SecretKey, sealed: ByteArray): ByteArray {
        require(sealed.size > 5 && sealed.copyOfRange(0, 4).contentEquals(MAGIC)) { "Not a Cookies password file" }
        val n = sealed[4].toInt()
        require(n in 12..16 && sealed.size > 5 + n) { "Damaged password file" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 5, n))
        return c.doFinal(sealed, 5 + n, sealed.size - 5 - n)
    }
}

/**
 * The built-in password manager's storage. Changes happen on the main thread (the UI reads
 * [logins] and [version]); the file is written in the background, encrypted, all at once.
 * If the file can't be read, nothing is ever written over it (see [unreadable]).
 */
class PasswordStore(
    private val file: File,
    private val box: SealedBox,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val items = ArrayList<SavedLogin>()
    private val never = LinkedHashSet<String>()
    private val writeLock = Mutex()

    /** Bumped on every change, for Compose to redraw. */
    var version by mutableIntStateOf(0)
        private set
    var loaded by mutableStateOf(false)
        private set
    /** The file exists but couldn't be opened (for example, the phone's keystore was reset). */
    var unreadable by mutableStateOf(false)
        private set

    // Each reads [version], so a Compose screen showing them redraws when the store changes.
    val logins: List<SavedLogin> get() { version; return items.toList() }
    val neverSave: Set<String> get() { version; return never.toSet() }
    val count: Int get() { version; return items.size }

    /** Reads the file in the background; [then] runs on the main thread when it's done. */
    fun load(then: () -> Unit = {}) {
        scope.launch(io) {
            val parsed = runCatching {
                if (!file.exists()) null else decode(String(box.open(file.readBytes()), Charsets.UTF_8))
            }
            withContext(Dispatchers.Main) {
                parsed.onSuccess { data ->
                    if (data != null) {
                        items.clear(); items.addAll(data.first)
                        never.clear(); never.addAll(data.second)
                    }
                }.onFailure { unreadable = true }
                loaded = true
                version++
                then()
            }
        }
    }

    /** Only for tests and for loading synchronously before first use. */
    internal fun loadNow() {
        if (file.exists()) {
            val data = runCatching { decode(String(box.open(file.readBytes()), Charsets.UTF_8)) }
            data.onSuccess { items.clear(); items.addAll(it.first); never.clear(); never.addAll(it.second) }
                .onFailure { unreadable = true }
        }
        loaded = true
        version++
    }

    /** Gives up on a file that can't be read, so new passwords can be saved. */
    fun startOver() {
        file.renameTo(File(file.parentFile, file.name + ".unreadable"))
        unreadable = false
        items.clear(); never.clear()
        version++
    }

    // ------------------------------------------------------------------ queries

    /** Saved sign-ins to offer on a page of [origin]: that origin's first, then the rest of its site. */
    fun matches(origin: String): List<LoginMatch> {
        val o = normalizeOrigin(origin) ?: return emptyList()
        val scheme = o.substringBefore("://")
        val host = hostOf(o)
        return items.mapNotNull { l ->
            when {
                l.origin == o -> LoginMatch(l, true)
                // Never offer a secure site's password to a page that isn't secure (the other way is fine).
                (l.origin.substringBefore("://") == scheme || scheme == "https") && UrlUtils.sameSite(l.host, host) -> LoginMatch(l, false)
                else -> null
            }
        }.sortedWith(compareByDescending<LoginMatch> { it.exact }.thenByDescending { it.login.lastUsed }.thenBy { it.login.username })
    }

    fun find(origin: String, username: String): SavedLogin? {
        val o = normalizeOrigin(origin) ?: return null
        return items.firstOrNull { it.origin == o && it.username == username }
    }

    fun isNever(origin: String): Boolean = normalizeOrigin(origin)?.let { it in never } == true

    /** What saving would do: nothing (already saved), add, or change a saved password. */
    enum class Outcome { SAME, NEW, UPDATE }

    fun outcome(origin: String, username: String, password: String): Outcome {
        val existing = find(origin, username) ?: return Outcome.NEW
        return if (existing.password == password) Outcome.SAME else Outcome.UPDATE
    }

    // ------------------------------------------------------------------ changes

    /** Saves a sign-in, or changes the password of the one already saved for that origin and username. */
    fun save(origin: String, username: String, password: String): SavedLogin? {
        if (unreadable || password.isEmpty()) return null
        val o = normalizeOrigin(origin) ?: return null
        val t = now()
        val i = items.indexOfFirst { it.origin == o && it.username == username }
        val saved = if (i >= 0) items[i].copy(password = password, lastUsed = t).also { items[i] = it }
        else SavedLogin(UUID.randomUUID().toString(), o, username, password, created = t, lastUsed = t).also { items.add(it) }
        never.remove(o)
        changed()
        return saved
    }

    fun edit(id: String, username: String, password: String): Boolean {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0 || password.isEmpty()) return false
        val other = items.indexOfFirst { it.id != id && it.origin == items[i].origin && it.username == username }
        if (other >= 0) return false // that username is already saved for this site
        items[i] = items[i].copy(username = username, password = password)
        changed()
        return true
    }

    fun markUsed(id: String) {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return
        items[i] = items[i].copy(lastUsed = now(), timesUsed = items[i].timesUsed + 1)
        changed()
    }

    fun delete(id: String) {
        if (items.removeAll { it.id == id }) changed()
    }

    fun deleteAll() {
        items.clear(); never.clear()
        changed()
    }

    fun addNever(origin: String) {
        normalizeOrigin(origin)?.let { if (never.add(it)) changed() }
    }

    fun removeNever(origin: String) {
        if (never.remove(origin)) changed()
    }

    private fun changed() {
        version++
        if (unreadable) return
        val snapshot = items.toList() to never.toList()
        scope.launch(io) {
            writeLock.withLock {
                runCatching {
                    val bytes = box.seal(encode(snapshot.first, snapshot.second).toByteArray(Charsets.UTF_8))
                    val tmp = File(file.parentFile, file.name + ".tmp")
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
                }.onFailure { android.util.Log.e("CookiesPasswords", "Couldn't save passwords", it) }
            }
        }
    }

    // --------------------------------------------------------- import / export

    data class ImportResult(val added: Int, val updated: Int, val skipped: Int)

    /** Reads a CSV exported by Chrome, Brave, Edge, Firefox, Bitwarden or Cookies itself. */
    fun importCsv(text: String): ImportResult {
        val rows = Csv.parse(text)
        if (rows.isEmpty()) return ImportResult(0, 0, 0)
        val head = rows[0].map { it.trim().lowercase() }
        fun col(vararg names: String) = names.firstNotNullOfOrNull { n -> head.indexOf(n).takeIf { it >= 0 } } ?: -1
        val urlCol = col("url", "login_uri", "origin", "website", "web site", "uri", "login url")
        val userCol = col("username", "login_username", "user", "login", "email", "user name")
        val passCol = col("password", "login_password", "pass")
        require(urlCol >= 0 && passCol >= 0) { "This file doesn't look like a password export" }
        var added = 0; var updated = 0; var skipped = 0
        for (r in rows.drop(1)) {
            val url = r.getOrNull(urlCol)?.trim().orEmpty()
            val pass = r.getOrNull(passCol).orEmpty()
            val user = if (userCol >= 0) r.getOrNull(userCol).orEmpty().trim() else ""
            val origin = normalizeOrigin(url)
            if (origin == null || pass.isEmpty()) { skipped++; continue }
            when (outcome(origin, user, pass)) {
                Outcome.SAME -> skipped++
                Outcome.UPDATE -> { saveQuiet(origin, user, pass); updated++ }
                Outcome.NEW -> { saveQuiet(origin, user, pass); added++ }
            }
        }
        if (added + updated > 0) changed()
        return ImportResult(added, updated, skipped)
    }

    private fun saveQuiet(origin: String, username: String, password: String) {
        val i = items.indexOfFirst { it.origin == origin && it.username == username }
        if (i >= 0) items[i] = items[i].copy(password = password)
        else items.add(SavedLogin(UUID.randomUUID().toString(), origin, username, password, created = now()))
    }

    /** Chrome's export format, which every password manager can import. */
    fun exportCsv(): String {
        val sb = StringBuilder("name,url,username,password,note\n")
        for (l in items.sortedBy { it.host }) {
            sb.append(Csv.field(l.host.removePrefix("www."))).append(',')
                .append(Csv.field(l.origin + "/")).append(',')
                .append(Csv.field(l.username)).append(',')
                .append(Csv.field(l.password)).append(",\n")
        }
        return sb.toString()
    }

    companion object {
        const val FILE = "passwords.enc"

        /** "https://Accounts.Example.com:443/path?q" → "https://accounts.example.com". Null if not a web address. */
        fun normalizeOrigin(url: String): String? {
            val m = Regex("^(https?)://([^/?#@]+@)?([^/?#:]+)(:(\\d+))?", RegexOption.IGNORE_CASE).find(url.trim()) ?: return null
            val scheme = m.groupValues[1].lowercase()
            val host = m.groupValues[3].lowercase().trimEnd('.')
            if (host.isEmpty()) return null
            val port = m.groupValues[5]
            val keepPort = port.isNotEmpty() && !((scheme == "https" && port == "443") || (scheme == "http" && port == "80"))
            return "$scheme://$host" + (if (keepPort) ":$port" else "")
        }

        fun hostOf(origin: String): String = origin.substringAfter("://").substringBefore('/').substringBefore(':')

        private val random = SecureRandom()
        private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
        private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val DIGITS = "23456789"
        private const val SYMBOLS = "-_.:!"

        /**
         * A strong password, as Chrome makes them: 15 characters with lower and upper case letters,
         * digits and a symbol, without look-alikes (l, 1, I, O, 0). Shorter only if the field allows
         * fewer characters.
         */
        fun generate(maxLength: Int = 0): String {
            val len = if (maxLength in 8..14) maxLength else 15
            val sets = listOf(LOWER, UPPER, DIGITS, SYMBOLS)
            val chars = CharArray(len)
            for (i in sets.indices) chars[i] = sets[i][random.nextInt(sets[i].length)]
            val all = LOWER + UPPER + DIGITS + LOWER + UPPER + DIGITS + SYMBOLS
            for (i in sets.size until len) chars[i] = all[random.nextInt(all.length)]
            for (i in len - 1 downTo 1) { val j = random.nextInt(i + 1); val t = chars[i]; chars[i] = chars[j]; chars[j] = t }
            return String(chars)
        }

        internal fun encode(list: List<SavedLogin>, never: Collection<String>): String {
            val arr = JSONArray()
            for (l in list) arr.put(
                JSONObject().put("i", l.id).put("o", l.origin).put("u", l.username).put("p", l.password)
                    .put("c", l.created).put("l", l.lastUsed).put("n", l.timesUsed),
            )
            return JSONObject().put("v", 1).put("logins", arr).put("never", JSONArray(never.toList())).toString()
        }

        internal fun decode(text: String): Pair<List<SavedLogin>, List<String>> {
            val o = JSONObject(text)
            val arr = o.optJSONArray("logins") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { i ->
                val e = arr.optJSONObject(i) ?: return@mapNotNull null
                val origin = normalizeOrigin(e.optString("o")) ?: return@mapNotNull null
                SavedLogin(e.optString("i").ifEmpty { UUID.randomUUID().toString() }, origin, e.optString("u"), e.optString("p"),
                    e.optLong("c"), e.optLong("l"), e.optInt("n"))
            }
            val nv = o.optJSONArray("never")
            return list to (0 until (nv?.length() ?: 0)).mapNotNull { nv?.optString(it)?.takeIf { s -> s.isNotEmpty() } }
        }
    }
}

/** Just enough CSV (RFC 4180: quotes, doubled quotes, line breaks inside quotes) for password files. */
object Csv {
    fun parse(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        val s = text.removePrefix("\uFEFF")
        while (i < s.length) {
            val ch = s[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < s.length && s[i + 1] == '"') { field.append('"'); i++ } else quoted = false
                } else field.append(ch)
            } else when (ch) {
                '"' -> quoted = true
                ',' -> { row.add(field.toString()); field.setLength(0) }
                '\r' -> {}
                '\n' -> { row.add(field.toString()); field.setLength(0); if (row.any { it.isNotEmpty() }) rows.add(row); row = ArrayList() }
                else -> field.append(ch)
            }
            i++
        }
        row.add(field.toString())
        if (row.any { it.isNotEmpty() }) rows.add(row)
        return rows
    }

    fun field(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || v.startsWith(' ') || v.endsWith(' ')) "\"" + v.replace("\"", "\"\"") + "\""
        else v
}
