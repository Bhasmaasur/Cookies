package app.cookies.browser.browser

/**
 * What Cookies itself adds to a request, on top of what WebView sends.
 *
 * Never a field without a value: the firewalls in front of SBI, HDFC NetBanking, Kotak, IndusInd and Indian Bank answer an empty
 * "X-Requested-With" with "Request Rejected", so with it these banks couldn't be opened at all.
 */
object RequestFields {
    fun forPage(dontSell: Boolean): Map<String, String> = if (dontSell) mapOf("Sec-GPC" to "1") else emptyMap()
}
