import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.awt.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Signs the checked build on the owner's computer, using Google's APK signing library. */
public final class CookiesSigner {
    private static final String TITLE = "Cookies for Android";
    private static void sign(Path in, Path out, KeyStore.PrivateKeyEntry entry) throws Exception {
        var cert = (X509Certificate) entry.getCertificate();
        var signer = new ApkSigner.SignerConfig.Builder("cookies", entry.getPrivateKey(), List.of(cert)).build();
        new ApkSigner.Builder(List.of(signer)).setInputApk(in.toFile()).setOutputApk(out.toFile())
            .setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true)
            .setV4SigningEnabled(false).setDebuggableApkPermitted(false).build().sign();
        var result = new ApkVerifier.Builder(out.toFile()).build().verify();
        if (!result.isVerified() || result.getSignerCertificates().size() != 1 ||
                !result.getSignerCertificates().get(0).equals(cert))
            throw new SecurityException("APK signature verification failed");
    }

    static void create(Path dir, Path store, char[] pass) throws Exception {
        String version = Files.readString(dir.resolve("version.txt")).trim();
        if (!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")) throw new IllegalArgumentException();
        String stem = "Cookies-" + version;
        Path apk = dir.resolve("unsigned.apk"), source = dir.resolve(stem + "-source.zip");
        if (!SigningFiles.digest(apk).equals(Files.readString(dir.resolve("unsigned.sha256")).trim())
                || !SigningFiles.digest(source).equals(Files.readString(dir.resolve("source.sha256")).trim()))
            throw new SecurityException("Download the original build kit again");
        var entry = SigningFiles.unlock(store, pass);
        Path ready = dir.resolve("Ready-" + version);
        if (Files.exists(ready)) throw new FileAlreadyExistsException(ready.toString());
        Path temp = Files.createTempDirectory(dir, "working-");
        Path signed = temp.resolve(stem + ".apk");
        Path copy = temp.resolve(source.getFileName());
        Path sums = temp.resolve("SHA256SUMS.txt");
        try {
            sign(apk, signed, entry);
            Files.copy(source, copy);
            Files.writeString(sums, SigningFiles.digest(signed) + "  " + signed.getFileName() + "\n" +
                    SigningFiles.digest(copy) + "  " + copy.getFileName() + "\n");
            Files.move(temp, ready);
        } finally {
            for (Path p : List.of(signed, copy, sums, temp)) Files.deleteIfExists(p);
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(CookiesSigner.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        SwingUtilities.invokeLater(() -> show(dir));
    }

    private static void show(Path dir) {
        String message = "Sign the Cookies build from this folder?\n\nOnly continue with your own checked GitHub build.\n"
                + "Your key and password stay on this computer.\nChoose the encrypted backup ZIP in the next window.";
        if (JOptionPane.showConfirmDialog(null, message, TITLE, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        JFileChooser pick = new JFileChooser();
        pick.setDialogTitle("Select your private signing backup");
        pick.setFileFilter(new FileNameExtensionFilter("Encrypted backup or keystore", "zip","p12"));
        if (pick.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return;
        Path file = pick.getSelectedFile().toPath();
        JPasswordField box = new JPasswordField(32);
        if (JOptionPane.showConfirmDialog(null, new Object[]{"Keystore password from your recovery record",box},
                TITLE, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        char[] password = box.getPassword();
        box.setText("");
        JDialog wait = new JDialog((Frame) null, TITLE);
        wait.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JLabel info = new JLabel("Checking the build and signing Cookies…");
        info.setBorder(BorderFactory.createEmptyBorder(24,28,24,28));
        wait.add(info);
        wait.pack();
        wait.setLocationRelativeTo(null);
        wait.setVisible(true);
        new SwingWorker<String,Void>() {
            @Override protected String doInBackground() {
                try {
                    create(dir,file,password);
                    return "Signed and verified. See the Ready folder beside this tool.\n"
                         + "Test the APK on a phone before publishing the three files in that folder.";
                } catch (FileAlreadyExistsException e) {
                    return "The Ready folder already exists. Move it to a safe place before trying again.";
                } catch (Exception e) {
                    return "Could not sign this build. Check the original kit, your backup and password.\n"
                         + "No new release was created. Error type: " + e.getClass().getSimpleName();
                } finally { Arrays.fill(password, (char) 0); }
            }
            @Override protected void done() {
                wait.dispose();
                try { JOptionPane.showMessageDialog(null, get(), TITLE, JOptionPane.INFORMATION_MESSAGE); }
                catch (Exception e) { JOptionPane.showMessageDialog(null,"Signing stopped. Please try again."); }
            }
        }.execute();
    }
}
