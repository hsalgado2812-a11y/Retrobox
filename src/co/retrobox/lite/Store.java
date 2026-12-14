package co.retrobox.lite;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import co.retrobox.lite.core.Platform;
import co.retrobox.lite.core.RetroConfig;

/** Carpetas, preferencias, favoritos y recientes. */
final class Store {
    final Context c;
    final SharedPreferences prefs;

    Store(Context c) {
        this.c = c;
        prefs = c.getSharedPreferences("rb", Context.MODE_PRIVATE);
    }

    static String internalRoot() {
        return Environment.getExternalStorageDirectory().getAbsolutePath();
    }

    /** Memoria interna mas cualquier volumen USB o SD legible. */
    static List<File> volumes(Context c) {
        List<File> out = new ArrayList<File>();
        out.add(new File(internalRoot()));
        File[] dirs = new File("/storage").listFiles();
        if (dirs != null) for (File d : dirs) {
            String n = d.getName();
            if (!n.equals("emulated") && !n.equals("self") && d.isDirectory() && d.canRead()) out.add(d);
        }
        for (File f : c.getExternalFilesDirs(null)) {
            if (f == null) continue;
            int i = f.getAbsolutePath().indexOf("/Android/");
            if (i <= 0) continue;
            File root = new File(f.getAbsolutePath().substring(0, i));
            if (!root.getPath().startsWith("/storage/emulated") && !out.contains(root)) out.add(root);
        }
        return out;
    }

    /** Raiz donde estan los juegos (puede ser USB). */
    File library() {
        return new File(prefs.getString("root", internalRoot()), "RetroBox");
    }

    /** Partidas, BIOS y configuracion van siempre en memoria interna, que es escribible. */
    File data() {
        return new File(internalRoot(), "RetroBox");
    }

    File games(Platform p) {
        return new File(library(), "Juegos/" + p.folder);
    }

    File cover(Platform p, String base) {
        File dir = new File(library(), "Caratulas/" + p.folder);
        File png = new File(dir, base + ".png");
        return png.exists() ? png : new File(dir, base + ".jpg");
    }

    File config() {
        return new File(data(), "Config/retroarch.cfg");
    }

    boolean createFolders() {
        for (String n : new String[] {"BIOS", "Partidas", "Estados", "Config"}) new File(data(), n).mkdirs();
        for (Platform p : Platform.values()) {
            games(p).mkdirs();
            new File(library(), "Caratulas/" + p.folder).mkdirs();
        }
        return data().isDirectory();
    }

    long totalRamMb() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        return m.totalMem >> 20;
    }

    /** No pisa los ajustes del usuario salvo que se pida. */
    void writeConfig(boolean overwrite) throws IOException {
        createFolders();
        File f = config();
        if (f.exists() && !overwrite) return;
        FileOutputStream o = new FileOutputStream(f);
        try {
            o.write(RetroConfig.build(data().getAbsolutePath(), totalRamMb()).getBytes("UTF-8"));
        } finally {
            o.close();
        }
    }

    List<String> list(String key) {
        String s = prefs.getString(key, "");
        return new ArrayList<String>(s.length() == 0 ? new ArrayList<String>() : Arrays.asList(s.split("\n")));
    }

    private void save(String key, List<String> l) {
        StringBuilder s = new StringBuilder();
        for (String x : l) s.append(x).append('\n');
        prefs.edit().putString(key, s.toString().trim()).apply();
    }

    boolean toggleFavorite(String path) {
        List<String> l = list("fav");
        boolean add = !l.remove(path);
        if (add) l.add(path);
        save("fav", l);
        return add;
    }

    void addRecent(String path) {
        List<String> l = list("rec");
        l.remove(path);
        l.add(0, path);
        save("rec", l.size() > 24 ? l.subList(0, 24) : l);
    }
}
