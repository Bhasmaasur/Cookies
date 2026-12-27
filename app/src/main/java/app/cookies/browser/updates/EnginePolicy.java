package app.cookies.browser.updates;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * What a download engine (yt-dlp) has to prove before Cookies runs it. Pure Java, like UpdatePolicy, so these
 * checks also run without a device or the Android SDK.
 */
public final class EnginePolicy {
    private EnginePolicy() {}
    /** The regular versions, and the early ones made on any day yt-dlp's code changes. One key signs both. */
    public static final String REGULAR = "yt-dlp/yt-dlp";
    public static final String EARLY = "yt-dlp/yt-dlp-nightly-builds";
    public static final String FILE = "yt-dlp";
    public static final String SUMS = "SHA2-256SUMS";
    public static final String SUMS_SIGNATURE = "SHA2-256SUMS.sig";
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    public static final int MAX_SUMS = 64 * 1024;
    public static final int MAX_SIGNATURE = 4096;

    /** yt-dlp's signing key (public.key in its repository), RSA with 4096 bits. */
    private static final String KEY =
            "9Kxfc4xjwLdLYZbeQtXm83HAFV+zW9b/nqkI5PlhGXUxE1QoN1gDOZ4AK5R3Zv32as1IDvqQGKwetBinoO331A3/ktFxShGXXkS2"
            + "HgGqqioUom1WpQ47zgTs7bt1utOxyxE0AKgO8Ez7iLdlqpqS+tDSHMq9uy8apoHTd5jb2doizvmz9Jykfwvj4BPR+MrcsA2tdszM"
            + "ej5mQp1Tjjrul2RBZnVMcXUPXxQ6nfS3ASmNiwznEmKNbGmNGFomVh7c1aGbtZDs450uRY6v8gRySyJgx+6TcR5u7Pz52rq6ZkBb"
            + "Qxa7pLftpYQ56SlJhq/yP9yB6h/1/vZz6EuLoqkOR6W5QfASvuFn6WohIO+S577jj32SDymMl2v9AO0KIzMIDqw/PKM0/lQpCpJC"
            + "foo12e4BzY5nAWlHSiu3wyBDmCOty8nOkFpBkE4oBX30lF1hwwjvWlzYT93o6hVoBjLQlLK25HCZFrlmO6uQEcv9OR20jNyuA1PX"
            + "qrZ8ZoldVkPJ17iPSYCUEb4eT05J8uS7cas3Jqr1jvU4xwW67NeATxDvX3F8Si/whQW81w0r7wIAK3aqpTKJ3EP8onE5Xy+qsyfB"
            + "ChYqlteEDE3QJ+krrmU6HVwk4iJ8KE+1o47hTyinb3x9Rj+G56nc058y8QkgyBLX8nz7CF/vRiOyZJP82Y0=";
    private static final int KEY_BYTES = 512;
    private static final Pattern VERSION = Pattern.compile("20[0-9]{2}\\.[0-9]{2}\\.[0-9]{2}(\\.[0-9]{1,6})?");
    private static final Pattern DIGEST_LINE = Pattern.compile("([a-f0-9]{64}) [ *](.+)");

    private static boolean known(String project) { return REGULAR.equals(project) || EARLY.equals(project); }

    public static boolean isVersion(String version) { return version != null && VERSION.matcher(version).matches(); }

    public static boolean isNewer(String version, String installed) {
        if (!isVersion(version) || !isVersion(installed)) return false;
        String[] next = version.split("\\."), old = installed.split("\\.");
        for (int i = 0; i < 4; i++) {
            int a = i < next.length ? Integer.parseInt(next[i]) : 0, b = i < old.length ? Integer.parseInt(old[i]) : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    public static String latestPage(String project) {
        if (!known(project)) throw new IllegalArgumentException(project);
        return "https://github.com/" + project + "/releases/latest";
    }

    /** Which version the latest release has, from where its page redirects to. Null when it says anything else. */
    public static String versionIn(String project, String location) {
        String prefix = "https://github.com/" + project + "/releases/tag/";
        if (!known(project) || location == null || !location.startsWith(prefix)) return null;
        String version = location.substring(prefix.length());
        return isVersion(version) ? version : null;
    }

    public static String address(String project, String version, String file) {
        if (!known(project) || !isVersion(version) || !(FILE.equals(file) || SUMS.equals(file) || SUMS_SIGNATURE.equals(file)))
            throw new IllegalArgumentException("Not an engine file");
        return "https://github.com/" + project + "/releases/download/" + version + "/" + file;
    }

    private static int two(byte[] b, int at) { return (b[at] & 255) << 8 | b[at + 1] & 255; }

    /**
     * Whether [signature] is yt-dlp's own OpenPGP signature of [data]. Only the one form its releases use is read:
     * a single version 4 packet, of a binary file, by RSA with SHA-512. Anything else is refused.
     */
    public static boolean signedByMaker(byte[] data, byte[] signature) {
        try {
            byte[] s = signature;
            if (data == null || s == null || s.length > MAX_SIGNATURE || (s[0] & 255) != 0x89 || two(s, 1) != s.length - 3) return false;
            int at = 3;
            if (s[at] != 4 || s[at + 1] != 0 || s[at + 2] != 1 || s[at + 3] != 10) return false;
            int hashed = 6 + two(s, at + 4);
            int number = at + hashed + 2 + two(s, at + hashed) + 2;
            int length = (two(s, number) + 7) / 8;
            if (length < 1 || length > KEY_BYTES || number + 2 + length != s.length) return false;
            byte[] value = new byte[KEY_BYTES];
            System.arraycopy(s, number + 2, value, KEY_BYTES - length, length);
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(new BigInteger(1, Base64.getDecoder().decode(KEY)), BigInteger.valueOf(65537)));
            Signature check = Signature.getInstance("SHA512withRSA");
            check.initVerify(key);
            check.update(data);
            check.update(s, at, hashed);
            check.update(new byte[]{4, (byte) 255, 0, 0, (byte) (hashed >> 8), (byte) hashed});
            return check.verify(value);
        } catch (GeneralSecurityException | RuntimeException refused) {
            return false;
        }
    }

    /** The checksum that a signed list gives for the engine, as "sha256:…". Null unless it's there exactly once. */
    public static String digestIn(byte[] sums) {
        String found = null;
        for (String line : new String(sums, StandardCharsets.UTF_8).split("\r?\n")) {
            Matcher m = DIGEST_LINE.matcher(line);
            if (!m.matches() || !m.group(2).equals(FILE)) continue;
            if (found != null) return null;
            found = "sha256:" + m.group(1);
        }
        return found;
    }

    /**
     * Whether the engine in [file] says of itself that it is [version], from [project]. The signed list of checksums
     * doesn't name its version, so without this an old, genuine release could be passed off as a new one.
     * Read from the file, without running it.
     */
    public static boolean isRelease(File file, String project, String version) {
        if (!known(project) || !isVersion(version)) return false;
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry entry = zip.getEntry("yt_dlp/version.py");
            if (entry == null || zip.getEntry("__main__.py") == null) return false;
            byte[] text = new byte[8192];
            int size = 0;
            try (InputStream in = zip.getInputStream(entry)) {
                for (int n; size < text.length && (n = in.read(text, size, text.length - size)) != -1; ) size += n;
            }
            if (size == text.length) return false;
            String said = new String(text, 0, size, StandardCharsets.UTF_8);
            return version.equals(value(said, "__version__")) && project.equals(value(said, "ORIGIN"))
                    && (REGULAR.equals(project) ? "stable" : "nightly").equals(value(said, "CHANNEL"));
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }

    private static String value(String text, String name) {
        Matcher m = Pattern.compile("(?m)^" + name + " = '([^'\\\\]*)'\\s*$").matcher(text);
        if (!m.find()) return null;
        String value = m.group(1);
        return m.find() ? null : value;
    }

    /** Keeps [limit] bytes at most, and says so when there were more. */
    public static byte[] readAll(InputStream in, int limit) throws IOException {
        byte[] all = new byte[limit + 1];
        int size = 0;
        for (int n; size < all.length && (n = in.read(all, size, all.length - size)) != -1; ) size += n;
        if (size > limit) throw new IOException("Unexpected size");
        return Arrays.copyOf(all, size);
    }
}
