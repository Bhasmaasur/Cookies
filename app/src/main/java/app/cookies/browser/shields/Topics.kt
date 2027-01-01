package app.cookies.browser.shields

import java.util.Locale

/**
 * A filter list you can add to the ones that are always on: against one more kind of annoyance, or for the ads of
 * sites in one language. They're the lists Brave offers too, from their makers' own addresses.
 */
class Topic(
    val id: String,
    val title: String,
    val detail: String?,
    /** The names its files are kept under, and where they're fetched from. */
    val files: List<Pair<String, String>>,
    /** For the sites of a language or a country: on by itself where the phone uses one of these. */
    val languages: Set<String> = emptySet(),
    val countries: Set<String> = emptySet(),
    val byDefault: Boolean = false,
) {
    val isRegional get() = languages.isNotEmpty() || countries.isNotEmpty()

    /** Whether it's on for someone who never chose: [locales] are the phone's. */
    fun startsOn(locales: List<Locale>): Boolean =
        byDefault || isRegional && locales.any { it.language in languages || it.country.uppercase() in countries }

    companion object {
        private const val EASYLIST = "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/"
        private const val BRAVE = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/"
        private const val FANBOY = "https://secure.fanboy.co.nz/"
        private const val ABP = "https://easylist-downloads.adblockplus.org/"
        private const val ADGUARD = "https://filters.adtidy.org/extension/ublock/filters/"
        private const val GITHUB = "https://raw.githubusercontent.com/"

        private fun kind(id: String, title: String, detail: String, url: String, on: Boolean = false) =
            Topic(id, title, detail, listOf("topic-$id.txt" to url), byDefault = on)

        private fun region(id: String, title: String, languages: String, countries: String, vararg urls: String) = Topic(
            id, title, null, urls.mapIndexed { i, u -> "topic-$id${if (i == 0) "" else "-$i"}.txt" to u },
            languages.split(' ').filter { it.isNotEmpty() }.toSet(), countries.split(' ').filter { it.isNotEmpty() }.toSet(),
        )

        /** What to hide besides ads. The first five came with the app, so they work at once. */
        val KINDS = listOf(
            kind("app-banners", "\u201cOpen in app\u201d banners", "Sites asking you to get or open their app", FANBOY + "fanboy-mobile-notifications.txt", on = true),
            kind("yt-shorts", "YouTube Shorts", "On YouTube\u2019s site: no Shorts in lists, search and the menu", BRAVE + "yt-shorts.txt"),
            kind("yt-suggestions", "YouTube suggestions", "No list of other videos under the one you watch", BRAVE + "yt-recommended.txt"),
            kind("ai", "AI suggestions", "AI answers and buttons that sites and search engines put in your way", EASYLIST + "fanboy-addon/fanboy_ai_suggestions.txt"),
            kind("chat", "Chat bubbles", "The \u201cHow can I help?\u201d boxes that float over sites", EASYLIST + "fanboy-addon/fanboy_chatapps_third-party.txt"),
            kind("newsletter", "Newsletter pop-ups", "Requests for your email address", FANBOY + "fanboy-newsletter.txt"),
            kind("social", "Share and like buttons", "Social networks\u2019 buttons and boxes on other sites", ABP + "fanboy-social.txt"),
        )

        val REGIONS = listOf(
            region("ar", "Arabic", "ar", "AE BH DZ EG IQ JO KW LB LY MA OM QA SA SY TN YE", ABP + "Liste_AR.txt"),
            region("bg", "Bulgarian", "bg", "BG", "https://stanev.org/abp/adblock_bg.txt"),
            region("zh", "Chinese", "zh", "CN HK MO TW", ADGUARD + "224.txt"),
            region("cs", "Czech and Slovak", "cs sk", "CZ SK", GITHUB + "tomasko126/easylistczechandslovak/master/filters.txt"),
            region("nl", "Dutch", "nl", "NL", ADGUARD + "8.txt"),
            region("et", "Estonian", "et", "EE", "https://ubo-et.lepik.io/list.txt"),
            region("fi", "Finnish", "fi", "FI", GITHUB + "finnish-easylist-addition/finnish-easylist-addition/gh-pages/Finland_adb.txt"),
            region("fr", "French", "fr", "FR", ADGUARD + "16.txt"),
            region("de", "German", "de", "DE AT", ABP + "easylistgermany.txt"),
            region("el", "Greek", "el", "GR CY", GITHUB + "kargig/greek-adblockplus-filter/master/void-gr-filters.txt"),
            region("he", "Hebrew", "he iw", "IL", GITHUB + "easylist/EasyListHebrew/master/EasyListHebrew.txt"),
            region("hu", "Hungarian", "hu", "HU", "https://cdn.jsdelivr.net/gh/hufilter/hufilter@gh-pages/hufilter-ublock.txt"),
            region("in", "Indian sites", "hi bn ta te ml mr gu kn pa or as ur", "IN BD LK NP PK", ABP + "indianlist.txt"),
            region("id", "Indonesian and Malay", "id in ms", "ID MY", GITHUB + "heradhis/indonesianadblockrules/master/subscriptions/abpindo.txt"),
            region("it", "Italian", "it", "IT", ABP + "easylistitaly.txt"),
            region("ja", "Japanese", "ja", "JP", ADGUARD + "7.txt"),
            region("ko", "Korean", "ko", "KR", "https://cdn.jsdelivr.net/npm/@filteringdev/filterslists-ko@latest/dist/filterslist-uBlockOrigin-classic.txt"),
            region("lv", "Latvian", "lv", "LV", GITHUB + "Latvian-List/adblock-latvian/master/lists/latvian-list.txt"),
            region("lt", "Lithuanian", "lt", "LT", GITHUB + "EasyList-Lithuania/easylist_lithuania/master/easylistlithuania.txt"),
            region("mk", "Macedonian", "mk", "MK", GITHUB + "DeepSpaceHarbor/Macedonian-adBlock-Filters/master/Filters"),
            region("nordic", "Nordic", "nb nn no da is", "NO DK IS", GITHUB + "DandelionSprout/adfilt/master/NorwegianList.txt"),
            region("fa", "Persian", "fa", "IR AF", GITHUB + "MasterKia/PersianBlocker/main/PersianBlockerAds.txt"),
            region("pl", "Polish", "pl", "PL", GITHUB + "MajkiIT/polish-ads-filter/master/polish-adblock-filters/adblock.txt"),
            region("ro", "Romanian", "ro", "RO MD", GITHUB + "tcptomato/ROad-Block/master/road-block-filters-light.txt"),
            region("ru", "Russian and Ukrainian", "ru uk be", "RU UA BY", ABP + "advblock.txt"),
            region("sl", "Slovenian", "sl", "SI", GITHUB + "betterwebleon/slovenian-list/master/filters.txt"),
            region("es", "Spanish and Portuguese", "es pt", "ES PT BR MX AR CO CL PE VE", ADGUARD + "9.txt"),
            region("sv", "Swedish", "sv", "SE", GITHUB + "lassekongo83/Frellwits-filter-lists/master/Frellwits-Swedish-Filter.txt"),
            region("th", "Thai", "th", "TH", GITHUB + "easylist-thailand/easylist-thailand/master/subscription/easylist-thailand.txt"),
            region("tr", "Turkish", "tr", "TR", ADGUARD + "13.txt"),
            region("vi", "Vietnamese", "vi", "VN", GITHUB + "abpvn/abpvn/master/filter/abpvn_ublock.txt"),
        )

        val ALL = KINDS + REGIONS

        /**
         * What a new phone starts with, as the settings write it, besides what's on by itself. Not every language: with all of
         * their rules on every page, a long one took three times as long to load.
         */
        const val START = "chat|1,newsletter|1,social|1"

        /** The topics in use: what was chosen ("id|1", "id|0"), and for the others what they start with. */
        fun on(chosen: Map<String, Boolean>, locales: List<Locale>): List<Topic> = ALL.filter { chosen[it.id] ?: it.startsOn(locales) }
    }
}

/** A list someone added by its address. */
class OwnList(val url: String, val on: Boolean = true) {
    /** The name its file is kept under. */
    val file: String get() = "own-" + Integer.toHexString(url.hashCode()) + ".txt"
    val label: String get() = url.substringAfter("://").removePrefix("www.").removePrefix("raw.githubusercontent.com/")

    companion object {
        private const val MOST = 20

        fun read(text: String): List<OwnList> = text.lines().mapNotNull { l ->
            val url = l.drop(2)
            if (l.length > 2 && isAddress(url)) OwnList(url, l[0] == '1') else null
        }.distinctBy { it.url }.take(MOST)

        fun write(lists: List<OwnList>): String = lists.take(MOST).joinToString("\n") { (if (it.on) "1 " else "0 ") + it.url }

        /** Only over an encrypted connection: whoever could change a list on its way could change your pages. */
        fun isAddress(url: String): Boolean = url.length in 12..500 && url.startsWith("https://") && url.none { it.isWhitespace() } &&
            app.cookies.browser.browser.UrlUtils.host(url).contains('.')
    }
}
