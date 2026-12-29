package app.cookies.browser.security

import app.cookies.browser.browser.UrlUtils
import java.text.Normalizer

/**
 * What Cookies knows about sites that hold your money or your identity: which addresses are really
 * theirs, which other addresses are most likely such sites too, and which only look like one of them.
 * All on the phone: no address is looked up anywhere.
 */
object SafeSites {
    /** A bank, payment, investing, tax or password service, and every address that is its own (its main one first). */
    class Known(val name: String, val domains: List<String>)

    /** [host] looks like [real]'s address without being it. */
    class Fake(val real: String, val realDomain: String)

    /**
     * Endings only checked institutions can have: ".bank.in" and ".fin.in" (India's Reserve Bank, through
     * IDRBT), ".bank" and ".insurance" (fTLD). Nobody else can register one.
     */
    private val CHECKED_ENDINGS = listOf("bank.in", "fin.in", "bank", "insurance")

    private fun k(name: String, vararg domains: String) = Known(name, domains.toList())

    val KNOWN: List<Known> = listOf(
        // India
        k("State Bank of India", "sbi.bank.in", "onlinesbi.sbi", "bank.sbi", "sbi.co.in", "onlinesbi.com", "sbicard.com", "sbiyono.sbi"),
        k("HDFC Bank", "hdfc.bank.in", "hdfcbank.com"), k("ICICI Bank", "icici.bank.in", "icicibank.com", "icicidirect.com"),
        k("Axis Bank", "axis.bank.in", "axisbank.com", "axisbank.co.in"), k("Punjab National Bank", "pnb.bank.in", "pnbindia.in", "netpnb.com"),
        k("Kotak Mahindra Bank", "kotak.bank.in", "kotak.com"), k("RBL Bank", "rbl.bank.in", "rblbank.com"),
        k("IndusInd Bank", "indusind.bank.in", "indusind.com"), k("Bank of Baroda", "bankofbaroda.in", "bobibanking.com"),
        k("Canara Bank", "canarabank.com", "canarabank.in"), k("Union Bank of India", "unionbankofindia.co.in"), k("Yes Bank", "yesbank.in"),
        k("IDFC First Bank", "idfcfirstbank.com"), k("Federal Bank", "federalbank.co.in"), k("IDBI Bank", "idbibank.in"),
        k("Bandhan Bank", "bandhanbank.com"), k("Indian Bank", "indianbank.in"), k("Bank of India", "bankofindia.co.in"),
        k("Paytm", "paytm.com", "paytmbank.com"), k("PhonePe", "phonepe.com"), k("Razorpay", "razorpay.com"), k("MobiKwik", "mobikwik.com"),
        k("CRED", "cred.club"), k("Zerodha", "zerodha.com"), k("Groww", "groww.in"), k("Upstox", "upstox.com"), k("Angel One", "angelone.in"),
        k("NSDL", "nsdl.co.in", "protean-tinpan.com"), k("CDSL", "cdslindia.com"), k("CAMS", "camsonline.com"), k("LIC", "licindia.in"),
        k("Income Tax India", "incometax.gov.in"), k("Aadhaar", "uidai.gov.in"), k("EPFO", "epfindia.gov.in"), k("DigiLocker", "digilocker.gov.in"),
        k("GST", "gst.gov.in"),
        // Payments, cards and money transfer
        k("PayPal", "paypal.com", "paypal.me", "paypalobjects.com", "paypal-community.com", "paypal-communication.com"), k("Stripe", "stripe.com"), k("Wise", "wise.com", "transferwise.com"),
        k("Revolut", "revolut.com"), k("Venmo", "venmo.com"), k("Cash App", "cash.app"), k("Skrill", "skrill.com"), k("Payoneer", "payoneer.com"),
        k("Klarna", "klarna.com"), k("Western Union", "westernunion.com"), k("MoneyGram", "moneygram.com"), k("Remitly", "remitly.com"),
        k("Visa", "visa.com"), k("Mastercard", "mastercard.com", "mastercard.us"), k("American Express", "americanexpress.com", "aexp.com"),
        k("Mercado Pago", "mercadopago.com", "mercadopago.com.br", "mercadopago.com.ar", "mercadopago.com.mx"),
        // United States
        k("Chase", "chase.com", "jpmorgan.com"), k("Bank of America", "bankofamerica.com"), k("Wells Fargo", "wellsfargo.com"),
        k("Citi", "citi.com", "citibank.com", "citibankonline.com"), k("U.S. Bank", "usbank.com"), k("Capital One", "capitalone.com"), k("PNC", "pnc.com"),
        k("Truist", "truist.com"), k("TD", "td.com", "tdbank.com"), k("Ally", "ally.com"), k("Discover", "discover.com"), k("Charles Schwab", "schwab.com"),
        k("Fidelity", "fidelity.com"), k("Vanguard", "vanguard.com"), k("Navy Federal", "navyfederal.org"), k("USAA", "usaa.com"),
        k("Synchrony", "synchrony.com", "synchronybank.com", "mysynchrony.com"), k("Marcus", "marcus.com"), k("SoFi", "sofi.com"), k("Chime", "chime.com"),
        k("Robinhood", "robinhood.com"), k("E*TRADE", "etrade.com"), k("Morgan Stanley", "morganstanley.com"), k("Regions", "regions.com"),
        k("KeyBank", "key.com"), k("Huntington", "huntington.com"), k("Citizens", "citizensbank.com"), k("Fifth Third", "53.com"),
        k("IRS", "irs.gov"), k("Social Security", "ssa.gov"), k("Login.gov", "login.gov"), k("ID.me", "id.me"),
        // Canada
        k("RBC", "rbcroyalbank.com", "rbc.com"), k("Scotiabank", "scotiabank.com"), k("CIBC", "cibc.com"), k("BMO", "bmo.com"),
        k("Tangerine", "tangerine.ca"), k("Desjardins", "desjardins.com"), k("Interac", "interac.ca"),
        // United Kingdom and Ireland
        k("Barclays", "barclays.co.uk", "barclays.com", "barclaycard.co.uk", "barclaycardus.com"), k("Lloyds Bank", "lloydsbank.com", "lloydsbank.co.uk"),
        k("Halifax", "halifax.co.uk", "halifax-online.co.uk"), k("NatWest", "natwest.com", "nwolb.com"), k("HSBC", "hsbc.com", "hsbc.co.uk", "hsbc.com.hk", "hsbc.co.in"),
        k("Santander", "santander.co.uk", "santander.com", "santanderbank.com", "bancosantander.es", "santander.com.br"),
        k("Nationwide", "nationwide.co.uk"), k("RBS", "rbs.co.uk", "rbsdigital.com"), k("Monzo", "monzo.com"), k("Starling Bank", "starlingbank.com"),
        k("TSB", "tsb.co.uk"), k("first direct", "firstdirect.com"), k("AIB", "aib.ie"), k("Bank of Ireland", "bankofireland.com"),
        // Europe
        k("N26", "n26.com"), k("ING", "ing.com", "ing.nl", "ing.de", "ing.be"), k("ABN AMRO", "abnamro.nl", "abnamro.com"), k("Rabobank", "rabobank.nl", "rabobank.com"),
        k("Deutsche Bank", "deutsche-bank.de", "db.com"), k("Commerzbank", "commerzbank.de", "commerzbank.com"), k("Sparkasse", "sparkasse.de"),
        k("BBVA", "bbva.com", "bbva.es", "bbva.mx"), k("CaixaBank", "caixabank.es", "caixabank.com"), k("UniCredit", "unicredit.it", "unicreditgroup.eu", "unicreditbanking.net"),
        k("Intesa Sanpaolo", "intesasanpaolo.com"), k("Crédit Agricole", "credit-agricole.fr", "credit-agricole.com"),
        k("Société Générale", "societegenerale.fr", "societegenerale.com"), k("La Banque Postale", "labanquepostale.fr"), k("Nordea", "nordea.com", "nordea.fi", "nordea.se", "nordea.dk", "nordeanetbank.dk"),
        k("Swedbank", "swedbank.se", "swedbank.com"), k("SEB", "seb.se"), k("Danske Bank", "danskebank.dk", "danskebank.com"), k("DNB", "dnb.no"),
        k("UBS", "ubs.com"), k("PostFinance", "postfinance.ch"), k("Raiffeisen", "raiffeisen.ch", "raiffeisen.at"), k("Trade Republic", "traderepublic.com"),
        // Australia and New Zealand
        k("CommBank", "commbank.com.au"), k("Westpac", "westpac.com.au", "westpac.co.nz"), k("ANZ", "anz.com", "anz.com.au", "anz.co.nz"), k("NAB", "nab.com.au"),
        k("Bankwest", "bankwest.com.au"), k("Kiwibank", "kiwibank.co.nz"), k("myGov", "my.gov.au"), k("ATO", "ato.gov.au"),
        // Asia, the Gulf and Africa
        k("DBS", "dbs.com", "dbs.com.sg"), k("OCBC", "ocbc.com"), k("UOB", "uob.com.sg", "uobgroup.com"), k("Maybank", "maybank2u.com.my", "maybank.com"),
        k("CIMB", "cimb.com", "cimbclicks.com.my"), k("BCA", "bca.co.id", "klikbca.com"), k("Bank Mandiri", "bankmandiri.co.id"), k("BPI", "bpi.com.ph"),
        k("BDO", "bdo.com.ph"), k("GCash", "gcash.com"), k("Standard Chartered", "sc.com"), k("Emirates NBD", "emiratesnbd.com"), k("ADCB", "adcb.com"),
        k("HBL", "hbl.com"), k("MCB Bank", "mcb.com.pk"), k("Meezan Bank", "meezanbank.com"), k("bKash", "bkash.com"), k("Singpass", "singpass.gov.sg"),
        k("FNB", "fnb.co.za"), k("Absa", "absa.co.za", "absa.africa"), k("Standard Bank", "standardbank.co.za"), k("Capitec", "capitecbank.co.za"),
        k("Nedbank", "nedbank.co.za"), k("GTBank", "gtbank.com"), k("Zenith Bank", "zenithbank.com"), k("Access Bank", "accessbankplc.com"),
        // Latin America
        k("Itaú", "itau.com.br"), k("Bradesco", "bradesco.com.br", "banco.bradesco"), k("Banco do Brasil", "bb.com.br"), k("Caixa", "caixa.gov.br"),
        k("Nubank", "nubank.com.br"),
        // Investing and crypto
        k("Coinbase", "coinbase.com"), k("Binance", "binance.com", "binance.us"), k("Kraken", "kraken.com"), k("Crypto.com", "crypto.com"), k("Bybit", "bybit.com"),
        k("OKX", "okx.com"), k("KuCoin", "kucoin.com"), k("Gemini", "gemini.com"), k("MetaMask", "metamask.io"), k("Blockchain.com", "blockchain.com"),
        k("WazirX", "wazirx.com"), k("CoinDCX", "coindcx.com"), k("Trust Wallet", "trustwallet.com"), k("Ledger", "ledger.com"),
        k("Interactive Brokers", "interactivebrokers.com"), k("eToro", "etoro.com"), k("Trading 212", "trading212.com"),
        // Password managers
        k("Bitwarden", "bitwarden.com", "bitwarden.eu"), k("1Password", "1password.com", "1password.eu"), k("LastPass", "lastpass.com"), k("Dashlane", "dashlane.com"),
    )

    private val byDomain: Map<String, Known> = HashMap<String, Known>().apply { KNOWN.forEach { e -> e.domains.forEach { put(it, e) } } }

    /** Ordinary words: an address with one of these in it says nothing about the company of that name. */
    private val ORDINARY = setOf(
        "discover", "fidelity", "vanguard", "regions", "nationwide", "blockchain", "halifax", "marcus", "gemini", "ledger", "crypto", "kraken",
        "interac", "synchrony", "huntington", "tangerine", "revolut", "stripe", "chime", "chase", "wise", "visa", "groww", "ally", "login", "ing", "key",
        "indianbank", "firstdirect", "standardbank", "citizensbank", "mygov", "raiffeisen", "sparkasse",
    )

    /** A company's name as it stands in its addresses ("paypal", "wellsfargo"), and the address to send people to. */
    private class Brand(val label: String, val of: Known, val domain: String)

    private val brands: List<Brand> = KNOWN.flatMap { e ->
        e.domains.map { it.substringBefore('.') }.distinct().filter { it.length >= 5 }.map { Brand(it, e, e.domains[0]) }
    }

    /** The names companies have in their addresses, for their sites in other countries (hsbc.fr, citibank.com.sg). */
    private val labels: Set<String> = KNOWN.flatMap { e -> e.domains.map { it.substringBefore('.') } }.filterTo(HashSet()) { it.length >= 4 && it !in ORDINARY && it !in setOf("cash", "cred", "bank", "banco", "sofi") }

    fun knownAt(host: String): Known? {
        var h = clean(host)
        while (h.isNotEmpty()) {
            byDomain[h]?.let { return it }
            h = h.substringAfter('.', "")
        }
        return null
    }

    /** Whether [host]'s ending is one only checked institutions can have. */
    fun hasCheckedEnding(host: String): Boolean = clean(host).let { h -> CHECKED_ENDINGS.any { h.endsWith(".$it") } }

    /**
     * What can be said for certain about whose address this is, or null. Never a guess: a site whose name
     * merely has "bank" in it gets the protection (see [isImportant]) but not a word about being genuine.
     */
    fun certainly(host: String): String? {
        knownAt(host)?.let { return "This is ${it.name}\u2019s own address" }
        val h = clean(host)
        return when {
            h.endsWith(".bank.in") -> "Only banks regulated by India\u2019s Reserve Bank can have an address ending in .bank.in"
            h.endsWith(".fin.in") -> "Only finance companies regulated in India can have an address ending in .fin.in"
            h.endsWith(".bank") -> "Only checked banks can have an address ending in .bank"
            else -> null
        }
    }

    private val NOT_BANKS = Regex("food|data|power|piggy|blood|world|seed|word|question|image|photo|river|west|left|right|snow|time|job|talent|idea|sperm|milk|book|stock|clip|gene|sand|fire|cloud|bottle|embank|click|news|koto|soft|bankrate|bankers|ifsc")
    private val BANKING = Regex("net-?banking|e-?banking|(online|internet|mobile|home|web|i)-?banking|securebank|(^|-)banking(-|$)")

    /** Whether to give [host] the extra protection: a known site, a bank's ending, or an address that reads like a bank's. */
    fun isImportant(host: String): Boolean {
        val h = clean(host)
        if (h.isEmpty() || '.' !in h) return false
        if (hasCheckedEnding(h) || knownAt(h) != null) return true
        val label = UrlUtils.site(h).substringBefore('.')
        if (h.split('.').any { BANKING.containsMatchIn(it) }) return true
        if (label in labels) return true
        val bank = label.endsWith("bank") || label.startsWith("bank") || "-bank" in label || "bank-" in label
        return bank && !NOT_BANKS.containsMatchIn(label)
    }

    // ------------------------------------------------------------------ look-alikes

    /** Endings that are free or nearly so, and hosts where anyone gets an address in a minute: where most fake sites live. */
    private val CHEAP = listOf(
        "xyz", "top", "online", "site", "website", "shop", "club", "live", "icu", "vip", "cc", "tk", "ml", "ga", "cf", "gq", "cyou", "sbs", "click", "link",
        "buzz", "work", "support", "help", "rest", "bond", "quest", "cfd", "lol", "monster", "beauty", "space", "fun", "store", "info", "pw", "ws", "su", "zip", "mov",
        "app", "cam", "beer", "earth", "services", "today", "world", "life", "bid", "loan", "win", "men", "date", "stream", "download", "review", "party",
        "trade", "accountant", "science", "racing", "faith", "cricket", "digital", "network", "email", "systems", "solutions", "center", "tech", "finance",
        "web.app", "firebaseapp.com", "weebly.com", "vercel.app", "netlify.app", "pages.dev", "workers.dev", "github.io", "blogspot.com", "wixsite.com",
        "webflow.io", "glitch.me", "r2.dev", "square.site", "godaddysites.com", "000webhostapp.com", "replit.app", "repl.co", "herokuapp.com", "duckdns.org",
        "azurewebsites.net", "web.core.windows.net", "onrender.com", "surge.sh", "framer.app", "wordpress.com", "ngrok.io", "ngrok-free.app", "trycloudflare.com",
    )

    private val BAIT = Regex(
        "login|logon|log-in|signin|sign-in|secur|verif|update|kyc|account|unlock|confirm|suspend|alert|reward|refund|claim|recover|blocked|limited|" +
            "netbank|ebank|banking|helpdesk|support|wallet|authent|validat|redeem|otp|pan-?card|aadhaar|webscr",
    )

    /** Services that show another site through their own address on purpose. */
    private val STAND_INS = listOf("translate.goog", "cdn.ampproject.org", "webcache.googleusercontent.com")

    /**
     * Whether [host] pretends to be one of [KNOWN]'s addresses, or null. It says yes only to the tricks fake
     * sites really use: a real address put in front of another ("paypal.com.login.example"), letters swapped
     * for ones that look the same ("paypa1", a Cyrillic "а"), one letter off in a long name, or the name next
     * to bait ("hdfcbank-kyc-update") or on a free host.
     */
    fun lookalike(host: String): Fake? {
        val h = clean(host)
        if (h.isEmpty() || '.' !in h || h.all { it.isDigit() || it == '.' || it == ':' || it == '[' } || h.startsWith("[")) return null
        if (knownAt(h) != null || hasCheckedEnding(h) || isGovernment(h) || STAND_INS.any { h.endsWith(".$it") }) return null
        val site = UrlUtils.site(h)
        val front = "." + h.removeSuffix(site) // what stands before the site's own name
        for ((domain, e) in byDomain) if (domain.length >= 7) {
            // "paypal.com.login.example" and "paypal.com-login.example" (not hsbc.com.br, a site of its own).
            val at = ".$h".indexOf(domain)
            if (at > 0 && ".$h"[at - 1] in ".-" && (front.contains("$domain.") || ".$h".contains("$domain-"))) return Fake(e.name, e.domains[0])
            val dashed = domain.replace('.', '-')
            val d = h.indexOf(dashed)
            if (d >= 0 && (d == 0 || h[d - 1] in ".-") && (d + dashed.length == h.length || h[d + dashed.length] in ".-")) return Fake(e.name, e.domains[0])
        }
        val cheap = CHEAP.filter { h.endsWith(".$it") }.maxByOrNull { it.length }
        val own = if (cheap != null) h.removeSuffix(".$cheap").substringAfterLast('.') else site.substringBefore('.')
        val label = unicode(own)
        val shape = shape(label)
        for (b in brands) {
            // Only a dash apart, at an ordinary ending: the company's own in another country (deutschebank.co.in).
            if (cheap == null && label.replace("-", "") == b.label.replace("-", "")) continue
            // The same to the eye, not the same letters.
            if (label != b.label && shape == b.shape) return b.fake()
            if (b.label in ORDINARY) continue
            if (cheap != null && (label == b.label || b.label.length >= 6 && b.label in label)) return b.fake()
            if (b.label.length >= 8 && label != b.label && b.label !in HAS_NEIGHBOURS && offByOne(label, b.label)) return b.fake()
            // "protect-coinbase", "binance-web": the name as a word among others.
            if (b.label.length >= 6 && label != b.label && b.label in label.split('-')) return b.fake()
            if (b.label.length >= 6 && label != b.label && b.label in label && BAIT.containsMatchIn(label.replaceFirst(b.label, "-"))) return b.fake()
            // "paypal.secure-login.example": the name as a subdomain of bait.
            if (b.label.length >= 6 && BAIT.containsMatchIn(label) && h.removeSuffix(site).split('.').any { it == b.label || it.startsWith(b.label + "-") }) return b.fake()
        }
        return null
    }

    /** The site among [mine] (sites you have a password for) that [host] is the same as to the eye, but isn't. */
    fun looksLikeOneOf(host: String, mine: Collection<String>): String? {
        val site = UrlUtils.site(clean(host))
        val label = unicode(site.substringBefore('.'))
        if (label.length < 5) return null
        val s = shape(label)
        if (mine.any { UrlUtils.site(it) == site }) return null
        return mine.map { UrlUtils.site(it) }.firstOrNull { m -> unicode(m.substringBefore('.')).let { it != label && shape(it) == s } }
    }

    /** Names one letter away from another real company's. */
    private val HAS_NEIGHBOURS = setOf("onlinesbi", "rbsdigital", "angelone", "commbank", "unicredit", "barclays")

    private fun Brand.fake() = Fake(of.name, domain)
    private val shapes = HashMap<String, String>()
    private val Brand.shape: String get() = synchronized(shapes) { shapes.getOrPut(label) { shape(label) } }

    private val government = Regex("(^|\\.)(gov|mil)(\\.[a-z]{2})?$|\\.(gob|gouv|govt)\\.[a-z]{2}$|\\.gc\\.ca$")
    private fun isGovernment(h: String) = government.containsMatchIn(h)

    private fun clean(host: String) = host.lowercase().trimEnd('.').removePrefix("www.")

    private fun unicode(label: String): String =
        if (!label.startsWith("xn--")) label else runCatching { java.net.IDN.toUnicode(label) }.getOrDefault(label)

    /** Letters of other alphabets (and digits) that look like Latin ones. */
    private val TWINS: Map<Char, Char> = HashMap<Char, Char>().apply {
        fun put(from: String, to: String) = from.indices.forEach { put(from[it], to[it]) }
        put("\u0430\u0435\u043e\u0440\u0441\u0443\u0445\u0456\u0458\u0455\u0501\u0261\u04bb\u043a\u043c\u0442\u0432\u043d\u04cf\u0457\u051b\u051d", "aeopcyxijsdghkmtbhliqw")
        put("\u03bf\u03b1\u03bd\u03c1\u03c4\u03ba\u03b9\u03c5\u03b7\u03b5\u03c9\u0131\u0142\u00f8\u0111", "oavptkiunewilod")
        put("01358", "olesb")
    }

    /** [label] as the eye takes it in: look-alike letters become the same letter. */
    internal fun shape(label: String): String {
        val plain = Normalizer.normalize(label.lowercase(), Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return plain.map { TWINS[it] ?: it }.joinToString("").replace("rn", "m").replace("vv", "w").replace('i', 'l').replace("-", "")
    }

    /** One letter added, missing, changed, or two swapped. */
    internal fun offByOne(a: String, b: String): Boolean {
        if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        return when {
            a.length == b.length -> a.substring(i + 1) == b.substring(i + 1) ||
                (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.substring(i + 2) == b.substring(i + 2))
            a.length > b.length -> a.substring(i + 1) == b.substring(i)
            else -> a.substring(i) == b.substring(i + 1)
        }
    }
}
