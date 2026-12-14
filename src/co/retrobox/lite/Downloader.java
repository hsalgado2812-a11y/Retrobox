package co.retrobox.lite;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import co.retrobox.lite.core.FdroidIndex;

/**
 * Cadena de confianza: entry.jar firmado por F-Droid -> SHA-256 del indice -> SHA-256 del APK.
 */
final class Downloader {
    interface Progress { void update(String message, int percent); }

    private static final String REPO = "https://f-droid.org/repo";
    private static final String FDROID_CERT = "43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab";

    private final Context c;
    private final Progress progress;

    Downloader(Context c, Progress p) {
        this.c = c;
        this.progress = p;
    }

    File retroArch() throws Exception {
        File dir = c.getCacheDir();
        File jar = new File(dir, "entry.jar"), index = new File(dir, "index.json"), apk = new File(dir, "retroarch.apk");
        jar.delete();
        fetch(REPO + "/entry.jar", jar, 0, "Consultando F-Droid");
        FdroidIndex.Release entry = signedEntry(jar);
        jar.delete();

        if (!matches(index, entry.sha256)) {
            index.delete();
            need(dir, entry.size + 120L * 1024 * 1024);
            fetch(REPO + entry.name, index, entry.size, "Descargando catalogo");
            verify(index, entry.sha256);
        }
        progress.update("Buscando la version compatible...", -1);
        FdroidIndex.Release r;
        Reader in = new BufferedReader(new InputStreamReader(new FileInputStream(index), "UTF-8"));
        try {
            r = FdroidIndex.latest(in, "com.retroarch", Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS);
        } finally {
            in.close();
        }

        if (!matches(apk, r.sha256)) {
            need(dir, r.size + 100L * 1024 * 1024);
            File part = new File(dir, r.sha256 + ".part");
            fetch(REPO + r.name, part, r.size, "Descargando RetroArch");
            verify(part, r.sha256);
            apk.delete();
            if (!part.renameTo(apk)) throw new IOException("No se pudo guardar el APK");
        }
        PackageInfo info = c.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (info == null || !"com.retroarch".equals(info.packageName)) {
            apk.delete();
            throw new IOException("El archivo descargado no es RetroArch");
        }
        index.delete();
        return apk;
    }

    /** Borra temporales propios y devuelve los bytes liberados. */
    static long clean(Context c) {
        long total = 0;
        File[] files = c.getCacheDir().listFiles();
        if (files != null) for (File f : files) {
            long n = f.length();
            if (f.isFile() && f.delete()) total += n;
        }
        return total;
    }

    private void need(File dir, long bytes) throws IOException {
        if (dir.getUsableSpace() < bytes)
            throw new IOException("Espacio interno insuficiente: libere al menos " + (bytes >> 20) + " MB");
    }

    private FdroidIndex.Release signedEntry(File jar) throws Exception {
        JarFile j = new JarFile(jar, true);
        try {
            JarEntry e = j.getJarEntry("entry.json");
            if (e == null) throw new IOException("entry.jar incompleto");
            byte[] buf = new byte[8192];
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            InputStream in = j.getInputStream(e);
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > 1 << 20) throw new IOException("entry.json demasiado grande");
            }
            in.close();
            Certificate[] certs = e.getCertificates(); // solo tras leer la entrada completa
            if (certs == null || !hex(MessageDigest.getInstance("SHA-256").digest(certs[0].getEncoded())).equals(FDROID_CERT))
                throw new SecurityException("La firma del catalogo no es la de F-Droid");
            return FdroidIndex.entry(new java.io.StringReader(out.toString("UTF-8")));
        } finally {
            j.close();
        }
    }

    private void fetch(String url, File dest, long size, String label) throws Exception {
        long have = size > 0 && dest.exists() ? dest.length() : 0;
        if (size > 0 && have >= size) { dest.delete(); have = 0; }
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        if (h instanceof HttpsURLConnection) ((HttpsURLConnection) h).setSSLSocketFactory(tls().getSocketFactory());
        h.setConnectTimeout(20000);
        h.setReadTimeout(30000);
        h.setRequestProperty("Accept-Encoding", "identity");
        if (have > 0) h.setRequestProperty("Range", "bytes=" + have + "-");
        try {
            int code = h.getResponseCode();
            if (code != 200 && code != 206) throw new IOException("El servidor respondio " + code);
            if (code == 200) have = 0;
            InputStream in = h.getInputStream();
            OutputStream out = new FileOutputStream(dest, have > 0);
            try {
                byte[] buf = new byte[32768];
                int last = -2;
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    have += n;
                    int pct = size > 0 ? (int) (have * 100 / size) : -1;
                    if (pct != last) progress.update(label + (pct >= 0 ? " " + pct + " %" : "..."), last = pct);
                }
            } finally {
                out.close();
                in.close();
            }
        } finally {
            h.disconnect();
        }
    }

    /**
     * Certificados del sistema mas las raices de Let's Encrypt, que Android 7.0 no trae.
     * La validacion TLS sigue activa.
     */
    private SSLContext tls() throws Exception {
        TrustManagerFactory sys = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        sys.init((KeyStore) null);
        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        int i = 0;
        for (TrustManager t : sys.getTrustManagers())
            if (t instanceof X509TrustManager)
                for (X509Certificate x : ((X509TrustManager) t).getAcceptedIssuers()) ks.setCertificateEntry("s" + i++, x);
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        for (int id : new int[] {R.raw.isrg_x1, R.raw.isrg_x2}) {
            InputStream in = c.getResources().openRawResource(id);
            ks.setCertificateEntry("r" + i++, cf.generateCertificate(in));
            in.close();
        }
        TrustManagerFactory all = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        all.init(ks);
        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(null, all.getTrustManagers(), null);
        return ssl;
    }

    private boolean matches(File f, String sha) throws Exception {
        if (!f.exists()) return false;
        progress.update("Verificando integridad...", -1);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        InputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[32768];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
        } finally {
            in.close();
        }
        return hex(md.digest()).equalsIgnoreCase(sha);
    }

    private void verify(File f, String sha) throws Exception {
        if (matches(f, sha)) return;
        f.delete();
        throw new SecurityException("La verificacion SHA-256 fallo. Reintente.");
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 255));
        return s.toString();
    }
}
