import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.zip.ZipFile;

/** Offline only. Never copies an owner's private files into the publication directory. */
final class SigningFiles {
    static final String PIN = "cc11baf7b7f495e896a51154ac1bf9566515aaaa6a268abb4ff8a22895cabda8";
    static String digest(Path file) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), sha)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    static String fingerprint(X509Certificate cert) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
    }

    static KeyStore.PrivateKeyEntry unlock(Path file, char[] password) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        // Load the PKCS12 in memory, even if the owner selected the original ZIP.
        if (file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
            try (ZipFile zip = new ZipFile(file.toFile())) {
                var entry = zip.getEntry("Cookies-Release.p12");
                if (entry == null || entry.getSize() > 1024 * 1024) throw new IOException("Choose the signing backup");
                try (var in = zip.getInputStream(entry)) { store.load(in, password); }
            }
        } else {
            try (var in = Files.newInputStream(file)) { store.load(in, password); }
        }
        if (!(store.getCertificate("cookies") instanceof X509Certificate cert) || !PIN.equals(fingerprint(cert)))
            throw new GeneralSecurityException("This is not the Cookies signing certificate");
        cert.checkValidity();
        var protection = new KeyStore.PasswordProtection(password);
        try { return (KeyStore.PrivateKeyEntry) store.getEntry("cookies", protection); }
        finally { protection.destroy(); }
    }
}
