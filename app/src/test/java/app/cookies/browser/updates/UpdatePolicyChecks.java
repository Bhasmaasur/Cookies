package app.cookies.browser.updates;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static app.cookies.browser.updates.UpdatePolicy.*;

/** Standalone test entry point, also invoked from the Android unit suite. */
public final class UpdatePolicyChecks {
    private static final String ID = "io.github.bhasmaasur.cookies.browser";
    private static final String NAME = "Cookies-1.22.0.apk";
    private static final String URL = "https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/" + NAME;
    private static final String SHA = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final byte[] SIGNER = { 3, 12, 2 };
    private static int count;

    private static void expect(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        count++;
    }

    private static boolean copy(String data, long size, String sha) {
        try {
            byte[] input = data.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int[] progress = {-1};
            copyVerified(new ByteArrayInputStream(input), out, size, sha, n -> {
                if (n < progress[0] || n > 100) throw new AssertionError("progress");
                progress[0] = n;
            });
            return progress[0] == 100 && Arrays.equals(input, out.toByteArray());
        } catch (IOException expected) {
            return false;
        }
    }

    public static void main(String[] args) {
        count = 0;
        expect(isNewer("1.10.0", "1.9.9"), "numeric versions");
        expect(isNewer("2.0.0", "1.99.99"), "major");
        expect(isNewer("1.21.1", "1.21.0"), "patch");
        for (String v : new String[]{"1.21.0","1.20.0","2.0.0-beta","1.22","01.22.0","2.a.0","v2.0.0",
                "9999999999999999.2.1","../2.0.0","2.0.0\n","",null})
            expect(!isNewer(v,"1.21.0"), "skip " + v);
        expect(acceptsAsset("1.22.0", NAME, URL, 3, SHA), "exact asset");
        expect(!acceptsAsset("1.22.0", NAME, URL + "?extra=1", 3, SHA), "unexpected query");
        expect(!acceptsAsset("1.22.0", NAME, URL.replace("Bhasmaasur", "other"), 3, SHA), "project");
        expect(!acceptsAsset("1.22.0", NAME, URL, 0, SHA), "empty file");
        expect(!acceptsAsset("1.22.0", NAME, URL, MAX_BYTES + 1, SHA), "too large");
        expect(!acceptsAsset("1.22.0", NAME, URL, 3, null), "missing digest");
        expect(!acceptsAsset("1.22.0", NAME, URL, 3, "sha256:12"), "short digest");
        expect(!acceptsAsset("1.22.0", "Cookies-debug.apk", URL, 3, SHA), "wrong file");
        expect(permitsRedirect(URI.create("https://release-assets.githubusercontent.com/a?q=1")), "CDN");
        expect(permitsRedirect(URI.create("https://objects.githubusercontent.com/a")), "objects");
        for (String u : new String[]{"http://objects.githubusercontent.com/x","https://objects.githubusercontent.com.example/x",
                "https://user@objects.githubusercontent.com/x","https://objects.githubusercontent.com:81/x","/elsewhere"})
            expect(!permitsRedirect(URI.create(u)), "redirect " + u);
        expect(acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID,87,"1.22.0",SIGNER.clone()), "same signer");
        expect(!acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID,87,"1.22.0",new byte[]{4}), "different signer");
        expect(!acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID,87,"1.22.0",null), "missing signer");
        expect(!acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID,86,"1.22.0",SIGNER), "version code");
        expect(!acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID,87,"1.22.1",SIGNER), "metadata mismatch");
        expect(!acceptsPackage(ID,86,"1.21.0",SIGNER,"1.22.0",ID+".debug",87,"1.22.0",SIGNER), "other package");
        expect(!acceptsPackage(ID,89,"1.23.0",SIGNER,"1.24.0","io.github.bhasmaasur.cookies",90,"1.24.0",SIGNER), "old test app ID");
        expect(acceptsPackage(ID,89,"1.23.0",SIGNER,"1.24.0",ID,90,"1.24.0",SIGNER), "stable update");
        byte[] cert = "abc".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String pin = SHA.substring("sha256:".length());
        expect(signedBy(cert, pin), "own certificate");
        expect(!signedBy(new byte[]{4}, pin), "store certificate");
        expect(!signedBy(null, pin) && !signedBy(new byte[0], pin) && !signedBy(cert, null), "no certificate");
        expect(copy("abc",3,SHA), "verified stream");
        expect(!copy("abd",3,SHA), "checksum mismatch");
        expect(!copy("ab",3,SHA), "incomplete file");
        expect(!copy("abcd",3,SHA), "extra bytes");
        expect(!copy("abc",MAX_BYTES + 1,SHA), "oversize");
        System.out.println("PASS " + count + " updater checks");
    }
}
