package co.retrobox.lite.core;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** Lee entry.json e index-v2.json del repositorio oficial de F-Droid. */
public final class FdroidIndex {
    private FdroidIndex() {}

    public static final class Release {
        public String name, sha256;
        public long size, versionCode, minSdk;
        public final List<String> abis = new ArrayList<String>();

        boolean runsOn(int sdk, String[] device) {
            if (minSdk > sdk) return false;
            if (abis.isEmpty()) return true;
            for (String a : device) if (abis.contains(a)) return true;
            return false;
        }
    }

    /** Devuelve name, sha256 y size del indice anunciado en entry.json. */
    public static Release entry(Reader r) throws IOException {
        Json j = new Json(r);
        j.beginObject();
        while (j.hasNext()) {
            if (j.string().equals("index")) {
                Release out = new Release();
                file(j, out);
                return out;
            }
            j.skip();
        }
        throw new IOException("entry.json sin indice");
    }

    public static Release latest(Reader r, String pkg, int sdk, String[] abis) throws IOException {
        Json j = new Json(r);
        j.beginObject();
        while (j.hasNext()) {
            if (!j.string().equals("packages")) { j.skip(); continue; }
            j.beginObject();
            while (j.hasNext()) {
                if (!j.string().equals(pkg)) { j.skip(); continue; }
                j.beginObject();
                while (j.hasNext()) {
                    if (!j.string().equals("versions")) { j.skip(); continue; }
                    return best(j, sdk, abis);
                }
            }
        }
        throw new IOException("El paquete no esta en el indice: " + pkg);
    }

    private static Release best(Json j, int sdk, String[] abis) throws IOException {
        Release best = null;
        j.beginObject();
        while (j.hasNext()) {
            j.string(); // hash de la version
            Release c = new Release();
            j.beginObject();
            while (j.hasNext()) {
                String k = j.string();
                if (k.equals("file")) file(j, c);
                else if (k.equals("manifest")) manifest(j, c);
                else j.skip();
            }
            if (c.name != null && c.sha256 != null && c.runsOn(sdk, abis)
                    && (best == null || c.versionCode > best.versionCode)) best = c;
        }
        if (best == null) throw new IOException("No hay version compatible con este equipo");
        return best;
    }

    private static void file(Json j, Release out) throws IOException {
        j.beginObject();
        while (j.hasNext()) {
            String k = j.string();
            if (k.equals("name")) out.name = j.string();
            else if (k.equals("sha256")) out.sha256 = j.string();
            else if (k.equals("size")) out.size = j.number();
            else j.skip();
        }
    }

    private static void manifest(Json j, Release out) throws IOException {
        j.beginObject();
        while (j.hasNext()) {
            String k = j.string();
            if (k.equals("versionCode")) out.versionCode = j.number();
            else if (k.equals("nativecode")) {
                j.beginArray();
                while (j.hasNext()) out.abis.add(j.string());
            } else if (k.equals("usesSdk")) {
                j.beginObject();
                while (j.hasNext()) {
                    if (j.string().equals("minSdkVersion")) out.minSdk = j.number();
                    else j.skip();
                }
            } else j.skip();
        }
    }
}
