package app.cookies.browser.browser;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** An optional second copy action. Never rewrites a navigation, credential, or download request. */
public final class CleanLinks {
    private CleanLinks() {}

    public static String alternative(String url) {
        if (url == null || url.length() > 16384 || url.indexOf('?') < 0) return null;
        final URI uri;
        try { uri = new URI(url); }
        catch (URISyntaxException e) { return null; }
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getRawUserInfo() != null) return null;
        String query = uri.getRawQuery();
        if (query == null || query.isEmpty()) return null;

        StringBuilder kept = new StringBuilder();
        boolean changed = false;
        for (String part : query.split("&", -1)) {
            int pos = part.indexOf('=');
            String key = (pos < 0 ? part : part.substring(0, pos)).toLowerCase(Locale.ROOT);
            if (key.isEmpty() || key.contains("%") || key.equals("sig") || key.contains("signature")
                    || key.contains("token") || key.startsWith("x-amz-") || key.startsWith("x-goog-")
                    || key.equals("code") || key.equals("state") || key.equals("expires")) return null;
            if (key.startsWith("utm_") || key.equals("gclid") || key.equals("fbclid") || key.equals("msclkid")
                    || key.equals("dclid") || key.equals("mc_eid") || key.equals("mc_cid") || key.equals("twclid")) {
                changed = true;
                continue;
            }
            if (kept.length() > 0) kept.append('&');
            kept.append(part);
        }
        if (!changed) return null;
        int fragment = url.indexOf('#');
        return url.substring(0, url.indexOf('?')) + (kept.length() == 0 ? "" : "?" + kept)
                + (fragment < 0 ? "" : url.substring(fragment));
    }
}
