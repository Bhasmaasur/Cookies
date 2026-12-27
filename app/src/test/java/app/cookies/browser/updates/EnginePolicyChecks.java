package app.cookies.browser.updates;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static app.cookies.browser.updates.EnginePolicy.*;

/** Standalone test entry point, also invoked from the Android unit suite. The signed lists are yt-dlp's own. */
public final class EnginePolicyChecks {
    private static int count;

    private static void expect(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        count++;
    }

    public static byte[] sample(String name) throws IOException {
        try (InputStream in = EnginePolicyChecks.class.getResourceAsStream("/engine/" + name)) { return readAll(in, MAX_SUMS); }
    }

    private static byte[] changed(byte[] bytes, int at) {
        byte[] copy = bytes.clone();
        copy[at] ^= 1;
        return copy;
    }

    private static boolean release(String version, String project, String channel, String askedProject, String asked) throws IOException {
        return release("__version__ = '" + version + "'\n\nCHANNEL = '" + channel + "'\n\nORIGIN = '" + project + "'\n", askedProject, asked);
    }

    private static boolean release(String text, String askedProject, String asked) throws IOException {
        File file = File.createTempFile("engine", ".zip");
        try {
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write("#!/usr/bin/env python3\n".getBytes(StandardCharsets.UTF_8));
                ZipOutputStream zip = new ZipOutputStream(out);
                zip.putNextEntry(new ZipEntry("__main__.py"));
                zip.putNextEntry(new ZipEntry("yt_dlp/version.py"));
                zip.write(text.getBytes(StandardCharsets.UTF_8));
                zip.close();
            }
            return isRelease(file, askedProject, asked);
        } finally { file.delete(); }
    }

    public static void main(String[] args) throws IOException {
        count = 0;
        expect(isNewer("2026.12.12", "2026.12.06"), "day");
        expect(isNewer("2027.01.02", "2026.12.12"), "year");
        expect(isNewer("2026.12.22.232701", "2026.12.12"), "early after regular");
        expect(isNewer("2026.12.12.232701", "2026.12.12"), "early on the same day");
        expect(isNewer("2027.01.02", "2026.12.22.232701"), "regular after early");
        for (String v : new String[]{"2026.12.12", "2026.12.06", "2026.12.12.0", "2026.13", "v2027.01.01", "2027.1.1", "2027.01.01-rc", "2027.01.01\n",
                "../2027.01.01", "2027.01.01.1234567", "", null})
            expect(!isNewer(v, "2026.12.12"), "skip " + v);

        String tag = "https://github.com/yt-dlp/yt-dlp/releases/tag/";
        expect("2026.12.12".equals(versionIn(REGULAR, tag + "2026.12.12")), "latest regular");
        expect("2026.12.22.232701".equals(versionIn(EARLY, "https://github.com/yt-dlp/yt-dlp-nightly-builds/releases/tag/2026.12.22.232701")), "latest early");
        for (String u : new String[]{null, "", tag, tag + "latest", tag + "2026.12.12/x", "http" + tag.substring(5) + "2026.12.12",
                "https://github.com/other/yt-dlp/releases/tag/2026.12.12", "https://github.com.example/yt-dlp/yt-dlp/releases/tag/2026.12.12"})
            expect(versionIn(REGULAR, u) == null, "redirect " + u);
        expect(versionIn("other/yt-dlp", "https://github.com/other/yt-dlp/releases/tag/2026.12.12") == null, "other project");
        expect("https://github.com/yt-dlp/yt-dlp/releases/download/2026.12.12/yt-dlp".equals(address(REGULAR, "2026.12.12", FILE)), "address");
        for (String[] a : new String[][]{{"other/yt-dlp", "2026.12.12", FILE}, {REGULAR, "../x", FILE}, {REGULAR, "2026.12.12", "yt-dlp.exe"}}) {
            boolean refused = false;
            try { address(a[0], a[1], a[2]); } catch (IllegalArgumentException e) { refused = true; }
            expect(refused, "address of " + String.join(" ", a));
        }

        byte[] sums = sample("regular.sums"), signature = sample("regular.sig");
        byte[] early = sample("early.sums"), earlySignature = sample("early.sig");
        expect(signedByMaker(sums, signature), "yt-dlp's regular release");
        expect(signedByMaker(early, earlySignature), "yt-dlp's early release");
        expect(!signedByMaker(early, signature) && !signedByMaker(sums, earlySignature), "signature of another list");
        expect(!signedByMaker(changed(sums, 0), signature), "one changed letter");
        expect(!signedByMaker(java.util.Arrays.copyOf(sums, sums.length + 1), signature), "something added");
        for (int at = 0; at < signature.length; at++) {
            // These only repeat which key it was and how long the number is; they aren't part of what's signed.
            if (at < 40 || at >= 54) expect(!signedByMaker(sums, changed(signature, at)), "changed signature at " + at);
        }
        for (int size = 0; size < signature.length; size += 7)
            expect(!signedByMaker(sums, java.util.Arrays.copyOf(signature, size)), "cut signature " + size);
        expect(!signedByMaker(sums, null) && !signedByMaker(null, signature) && !signedByMaker(sums, new byte[MAX_SIGNATURE + 1]), "no signature");

        expect("sha256:64dc23fcd1838b1c085d20b4e60c63add7d8847f93348f58f28dc91ddf9a07cf".equals(digestIn(sums)), "checksum in the list");
        String line = "a".repeat(64) + "  yt-dlp\n";
        expect(("sha256:" + "a".repeat(64)).equals(digestIn(line.getBytes(StandardCharsets.UTF_8))), "plain list");
        for (String s : new String[]{"", line + line, line.replace("yt-dlp", "yt-dlp.exe"), line.substring(1), line.replace("  ", " ")})
            expect(digestIn(s.getBytes(StandardCharsets.UTF_8)) == null, "list " + s);

        expect(release("2027.01.02", REGULAR, "stable", REGULAR, "2027.01.02"), "regular version");
        expect(release("2027.01.02.1234", EARLY, "nightly", EARLY, "2027.01.02.1234"), "early version");
        expect(!release("2026.01.02", REGULAR, "stable", REGULAR, "2027.01.02"), "an old release under a new name");
        expect(!release("2027.01.02", REGULAR, "stable", EARLY, "2027.01.02"), "other source");
        expect(!release("2027.01.02", REGULAR, "nightly", REGULAR, "2027.01.02"), "other channel");
        expect(!release("", REGULAR, "2027.01.02"), "no version");
        expect(!release("__version__ = '2027.01.02'\n__version__ = '2027.01.02'\nCHANNEL = 'stable'\nORIGIN = 'yt-dlp/yt-dlp'\n", REGULAR, "2027.01.02"), "said twice");
        expect(!isRelease(new File("no such file"), REGULAR, "2027.01.02"), "no file");

        boolean refused = false;
        try { readAll(new ByteArrayInputStream(new byte[11]), 10); } catch (IOException e) { refused = true; }
        expect(refused && readAll(new ByteArrayInputStream(new byte[10]), 10).length == 10, "size limit");
        System.out.println("PASS " + count + " engine checks");
    }
}
