package app.cookies.browser.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.accounts.AccountProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** An account added to Cookies: which service, the address, and what to show for it. */
data class Account(
    val id: String,
    val provider: AccountProvider,
    val email: String,
    val name: String = "",
    /** For an address from another service: its webmail, for "Open inbox". */
    val webmail: String? = null,
    /** A picture chosen for it (a file in the app's storage), or null for its initials. */
    val photo: String? = null,
    /** Which of the avatar colours its initials sit on. */
    val color: Int = 0,
    /** Cookies saw you signed in to the service (cleared when you sign out or clear site data). */
    val signedIn: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val signedInAt: Long = 0L,
    val syncPhoto: Boolean = photo == null,
) {
    /** What it's called on screen: the name if there is one, else the address, else the service. */
    val title: String get() = name.ifBlank { email.ifBlank { "${provider.label} account" } }

    /** Two letters for the avatar. */
    val initials: String
        get() {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val s = when {
                words.size >= 2 -> "${words.first().first()}${words.last().first()}"
                words.size == 1 -> words[0].take(1)
                email.isNotBlank() -> email.take(1)
                else -> provider.letter
            }
            return s.uppercase()
        }

    val inbox: String? get() = webmail?.takeIf { it.startsWith("https://") } ?: provider.inboxUrl
}

/**
 * The accounts added to Cookies. Kept in the app's own storage, never sent anywhere: they're
 * addresses and names to show and offer, not passwords (those are in the password manager).
 */
class AccountStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, FILE))

    val items = mutableStateListOf<Account>()
    /** The account shown on the home page's button and offered first. */
    var mainId by mutableStateOf<String?>(null)
        private set
    /** Addresses you said no to adding after signing in somewhere: not asked again. */
    private val declined = HashSet<String>()

    init { load() }

    val main: Account? get() = items.firstOrNull { it.id == mainId } ?: items.firstOrNull()

    fun get(id: String): Account? = items.firstOrNull { it.id == id }

    /** The account of [provider] with [email] (any service when [provider] is null), if added. */
    fun find(provider: AccountProvider?, email: String): Account? =
        items.firstOrNull { (provider == null || it.provider == provider) && it.email.isNotBlank() && it.email.equals(email.trim(), true) }

    fun add(provider: AccountProvider, email: String, name: String = "", webmail: String? = null, signedIn: Boolean = false): Account {
        val e = email.trim().lowercase()
        find(provider, e)?.let { old ->
            // Adding one again updates it.
            val updated = old.copy(name = name.ifBlank { old.name }, webmail = webmail ?: old.webmail, signedIn = old.signedIn || signedIn)
            update(updated)
            return updated
        }
        val a = Account(
            id = UUID.randomUUID().toString(), provider = provider, email = e, name = name.trim(),
            webmail = webmail?.trim()?.takeIf { it.isNotEmpty() }, color = colorFor(e.ifEmpty { provider.name + items.size }),
            signedIn = signedIn, signedInAt = if (signedIn) System.currentTimeMillis() else 0L,
        )
        items.add(a)
        if (mainId == null || items.size == 1) mainId = a.id
        if (e.isNotEmpty()) declined.remove(e)
        save()
        return a
    }

    fun update(a: Account) {
        val i = items.indexOfFirst { it.id == a.id }
        if (i < 0) return
        items[i] = a
        save()
    }

    fun remove(id: String): Account? {
        val a = get(id) ?: return null
        items.remove(a)
        if (mainId == id) mainId = items.firstOrNull()?.id
        a.photo?.let { File(file.parentFile, it).delete() }
        save()
        return a
    }

    fun setMain(id: String) {
        if (get(id) == null) return
        mainId = id
        save()
    }

    fun markSignedIn(id: String, signedIn: Boolean) {
        val a = get(id) ?: return
        if (a.signedIn == signedIn) return
        update(a.copy(signedIn = signedIn, signedInAt = if (signedIn) System.currentTimeMillis() else a.signedInAt))
    }

    /** Site data was cleared, or a service signed out: no account is signed in any more. */
    fun markAllSignedOut(provider: AccountProvider? = null) {
        var changed = false
        items.indices.forEach { i ->
            val a = items[i]
            if (a.signedIn && (provider == null || a.provider == provider)) { items[i] = a.copy(signedIn = false); changed = true }
        }
        if (changed) save()
    }

    fun decline(email: String) { declined.add(email.trim().lowercase()); save() }
    fun isDeclined(email: String) = email.trim().lowercase() in declined

    /** The addresses to offer in a sign-in form on [host]: that service's first, then the main one. */
    fun emailsFor(host: String): List<Account> {
        val site = AccountProvider.ofHost(host)
        val main = mainId
        return items.filter { it.email.isNotBlank() }
            .sortedWith(compareByDescending<Account> { site != null && it.provider == site }.thenByDescending { it.id == main }.thenBy { it.addedAt })
    }

    // ---------------------------------------------------------------- storage

    private fun load() {
        if (!file.exists()) return
        runCatching { decode(file.readText()) }.onSuccess { (list, main, no) ->
            items.clear(); items.addAll(list)
            mainId = main?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
            declined.clear(); declined.addAll(no)
        }
    }

    private fun save() {
        runCatching {
            val tmp = File(file.parentFile, "$FILE.tmp")
            tmp.writeText(encode(items.toList(), mainId, declined))
            if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
        }
    }

    /** For a backup: the accounts without their pictures or sign-in state (those belong to this phone). */
    fun exportJson(): JSONArray = JSONArray().apply {
        items.forEach { a ->
            put(JSONObject().put("provider", a.provider.name).put("email", a.email).put("name", a.name)
                .put("webmail", a.webmail ?: "").put("main", a.id == mainId))
        }
    }

    /** Adds the accounts in a backup that aren't here yet; returns how many. */
    fun importJson(arr: JSONArray): Int {
        var added = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val p = runCatching { AccountProvider.valueOf(o.optString("provider")) }.getOrNull() ?: continue
            val email = o.optString("email").trim()
            if (email.isNotEmpty() && !AccountProvider.looksLikeEmail(email)) continue
            if (email.isEmpty() && p == AccountProvider.OTHER) continue
            if (find(p, email) != null) continue
            val a = add(p, email, o.optString("name"), o.optString("webmail").ifBlank { null })
            if (o.optBoolean("main")) setMain(a.id)
            added++
        }
        return added
    }

    companion object {
        const val FILE = "accounts.json"
        /** Avatar colours: calm, distinct, readable with white letters in light and dark themes. */
        val COLORS = longArrayOf(0xFF1E88E5, 0xFF43A047, 0xFFF4511E, 0xFF8E24AA, 0xFF00897B, 0xFFD81B60, 0xFF6D4C41, 0xFF3949AB)

        fun colorFor(seed: String): Int = Math.floorMod(seed.hashCode(), COLORS.size)

        internal fun encode(list: List<Account>, main: String?, declined: Collection<String>): String = JSONObject()
            .put("v", 1)
            .put("main", main ?: "")
            .put("declined", JSONArray(declined.toList()))
            .put("accounts", JSONArray().apply {
                list.forEach { a ->
                    put(JSONObject().put("id", a.id).put("provider", a.provider.name).put("email", a.email).put("name", a.name)
                        .put("webmail", a.webmail ?: "").put("photo", a.photo ?: "").put("color", a.color)
                        .put("syncPhoto", a.syncPhoto).put("signedIn", a.signedIn).put("addedAt", a.addedAt).put("signedInAt", a.signedInAt))
                }
            }).toString()

        internal fun decode(text: String): Triple<List<Account>, String?, List<String>> {
            val o = JSONObject(text)
            val arr = o.optJSONArray("accounts") ?: JSONArray()
            val list = (0 until arr.length()).mapNotNull { i ->
                val a = arr.optJSONObject(i) ?: return@mapNotNull null
                val p = runCatching { AccountProvider.valueOf(a.optString("provider")) }.getOrNull() ?: return@mapNotNull null
                Account(
                    id = a.optString("id").ifEmpty { UUID.randomUUID().toString() }, provider = p,
                    email = a.optString("email"), name = a.optString("name"), webmail = a.optString("webmail").ifBlank { null },
                    photo = a.optString("photo").ifBlank { null }, color = a.optInt("color").coerceIn(0, COLORS.size - 1),
                    syncPhoto = a.optBoolean("syncPhoto", a.optString("photo").isBlank()),
                    signedIn = a.optBoolean("signedIn"), addedAt = a.optLong("addedAt"), signedInAt = a.optLong("signedInAt"),
                )
            }
            val declined = o.optJSONArray("declined")?.let { d -> (0 until d.length()).map { d.optString(it) }.filter { it.isNotEmpty() } } ?: emptyList()
            return Triple(list, o.optString("main").ifBlank { null }, declined)
        }
    }
}
