import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import java.io.Console;
import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;

/**
 * Signs or verifies an APK with Google's apksig library (the engine behind apksigner).
 *
 *   java -cp external/apksig-9.5.3.jar tools/app/SignApk.java sign   keys/release.p12 awesomewidgets in.apk out.apk
 *   java -cp external/apksig-9.5.3.jar tools/app/SignApk.java verify out.apk
 *
 * The keystore password is asked for on the terminal (hidden). For automation only,
 * it can come from the AW_KEYSTORE_PASS environment variable instead.
 */
public class SignApk {
    public static void main(String[] args) throws Exception {
        if (args.length == 5 && args[0].equals("sign")) {
            sign(new File(args[1]), args[2], new File(args[3]), new File(args[4]));
            verify(new File(args[4]));
        } else if (args.length == 2 && args[0].equals("verify")) {
            verify(new File(args[1]));
        } else {
            System.err.println("usage: sign <keystore.p12> <alias> <in.apk> <out.apk> | verify <apk>");
            System.exit(2);
        }
    }

    static char[] password(File keystore) {
        String env = System.getenv("AW_KEYSTORE_PASS");
        if (env != null) return env.toCharArray();
        Console c = System.console();
        if (c == null) throw new IllegalStateException("No terminal to ask for the keystore password.");
        return c.readPassword("Password for %s: ", keystore.getName());
    }

    static void sign(File keystore, String alias, File in, File out) throws Exception {
        char[] pass = password(keystore);
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream(keystore)) {
            ks.load(fis, pass);
        }
        PrivateKey key = (PrivateKey) ks.getKey(alias, pass);
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);
        java.util.Arrays.fill(pass, '\0');
        if (key == null || cert == null) throw new IllegalStateException("Alias '" + alias + "' not found in " + keystore);

        ApkSigner.SignerConfig signer =
                new ApkSigner.SignerConfig.Builder("release", new com.android.apksig.KeyConfig.Jca(key), List.of(cert)).build();
        new ApkSigner.Builder(List.of(signer))
                .setInputApk(in)
                .setOutputApk(out)
                .setMinSdkVersion(23)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .build()
                .sign();
        System.out.println("Signed: " + out);
    }

    static void verify(File apk) throws Exception {
        ApkVerifier.Result r = new ApkVerifier.Builder(apk).build().verify();
        System.out.println("Verified: " + r.isVerified()
                + " (v1 " + r.isVerifiedUsingV1Scheme()
                + ", v2 " + r.isVerifiedUsingV2Scheme()
                + ", v3 " + r.isVerifiedUsingV3Scheme() + ")");
        for (ApkVerifier.IssueWithParams e : r.getErrors()) System.out.println("  error: " + e);
        if (!r.isVerified()) System.exit(1);
        X509Certificate cert = r.getSignerCertificates().get(0);
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        StringBuilder fp = new StringBuilder();
        for (byte b : md.digest(cert.getEncoded())) fp.append(String.format("%02X:", b));
        System.out.println("Signer: " + cert.getSubjectX500Principal().getName());
        System.out.println("SHA-256: " + fp.substring(0, fp.length() - 1));
    }
}
