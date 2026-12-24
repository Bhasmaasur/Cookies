package app.cookies.browser.updates;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

/** Pure Java so the release checks also run without a device or the Android SDK. */
public final class UpdatePolicy {
    private UpdatePolicy() {}
    public static final String PROJECT = "Bhasmaasur/Cookies";
    public static final String LATEST = "https://api.github.com/repos/" + PROJECT + "/releases/latest";
    public static final String LATEST_PAGE = "https://github.com/" + PROJECT + "/releases/latest";
    public static final long MAX_BYTES = 256L * 1024 * 1024;
    private static final String PART = "(0|[1-9][0-9]{0,8})";
    private static final Pattern VERSION = Pattern.compile(PART + "\\." + PART + "\\." + PART);
    private static final Pattern DIGEST = Pattern.compile("sha256:[a-f0-9]{64}");

    public static boolean isNewer(String version, String installed) {
        if (version == null || installed == null || !VERSION.matcher(version).matches()
                || !VERSION.matcher(installed).matches()) return false;
        String[] next = version.split("\\."), old = installed.split("\\.");
        for (int i = 0; i < 3; i++) {
            int a = Integer.parseInt(next[i]), b = Integer.parseInt(old[i]);
            if (a != b) return a > b;
        }
        return false;
    }

    /** A redirect is a version hint only. It can never provide a download URL. */
    public static String releaseHint(String location) {
        String prefix = "https://github.com/" + PROJECT + "/releases/tag/v";
        if (location == null || !location.startsWith(prefix)) return null;
        String version = location.substring(prefix.length());
        return VERSION.matcher(version).matches() ? version : null;
    }

    public static String fileName(String version) { return "Cookies-" + version + ".apk"; }

    public static boolean acceptsAsset(String version, String name, String url, long size, String digest) {
        return version != null && VERSION.matcher(version).matches() && fileName(version).equals(name)
                && ("https://github.com/" + PROJECT + "/releases/download/v" + version + "/" + name).equals(url)
                && size > 0 && size <= MAX_BYTES && digest != null && DIGEST.matcher(digest).matches();
    }

    /** Only GitHub's release CDN may receive a redirect from the exact asset URL. */
    public static boolean permitsRedirect(URI uri) {
        return "https".equals(uri.getScheme()) && uri.getRawUserInfo() == null && uri.getFragment() == null
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && ("release-assets.githubusercontent.com".equals(uri.getHost())
                    || "objects.githubusercontent.com".equals(uri.getHost()));
    }

    /** We support a single, unchanged release signer. Reject unknown or rotated keys. */
    public static boolean acceptsPackage(String appId, long currentCode, String currentName, byte[] currentSigner,
            String requested, String apkId, long apkCode, String apkName, byte[] apkSigner) {
        return "io.github.bhasmaasur.cookies.browser".equals(appId) && appId.equals(apkId)
                && apkCode > currentCode && isNewer(requested, currentName) && requested.equals(apkName)
                && currentSigner != null && currentSigner.length > 0 && apkSigner != null
                && MessageDigest.isEqual(currentSigner, apkSigner);
    }

    /** Whether a signer is the certificate with this SHA-256, written as lowercase hex. */
    public static boolean signedBy(byte[] signer, String sha256) {
        if (signer == null || signer.length == 0 || sha256 == null) return false;
        try { return hex(MessageDigest.getInstance("SHA-256").digest(signer)).equals(sha256); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte b : bytes) text.append(Character.forDigit((b & 255) >> 4, 16)).append(Character.forDigit(b & 15, 16));
        return text.toString();
    }

    /** Always bound the bytes written, including when the response has no Content-Length. */
    public static void copyVerified(InputStream source, OutputStream target, long size, String digest,
            IntConsumer progress) throws IOException {
        if (size <= 0 || size > MAX_BYTES || digest == null || !DIGEST.matcher(digest).matches())
            throw new IOException("Invalid release metadata");
        MessageDigest sha;
        try { sha = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        byte[] block = new byte[65536];
        long count = 0;
        int percent = -1;
        for (int n; (n = source.read(block)) != -1; ) {
            count += n;
            if (count > size) throw new IOException("Unexpected update size");
            sha.update(block, 0, n);
            target.write(block, 0, n);
            int now = (int) (100 * count / size);
            if (now > percent) { progress.accept(now); percent = now; }
        }
        if (count != size) throw new IOException("Incomplete download");
        StringBuilder actual = new StringBuilder("sha256:");
        for (byte b : sha.digest()) {
            actual.append(Character.forDigit((b & 255) >> 4, 16)).append(Character.forDigit(b & 15, 16));
        }
        if (!digest.contentEquals(actual)) throw new IOException("Update checksum mismatch");
    }
}
