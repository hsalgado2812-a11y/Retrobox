package co.retrobox.lite;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import java.io.File;
import co.retrobox.lite.core.Platform;

/** Localiza RetroArch y lanza un juego con su nucleo. */
final class Emulator {
    static final String[] PACKAGES = {"com.retroarch", "com.retroarch.ra32", "com.retroarch.aarch64"};

    static ApplicationInfo find(Context c) {
        for (String p : PACKAGES) {
            try {
                return c.getPackageManager().getApplicationInfo(p, 0);
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return null;
    }

    static boolean launch(Activity a, Store s, File rom, String core) {
        ApplicationInfo ra = find(a);
        if (ra == null) {
            Ui.toast(a, "Falta RetroArch. Entre en Instalar.");
            return false;
        }
        try {
            s.writeConfig(false);
        } catch (Exception e) {
            Ui.toast(a, "No se pudo escribir la configuracion: " + e.getMessage());
            return false;
        }
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setComponent(new ComponentName(ra.packageName, "com.retroarch.browser.retroactivity.RetroActivityFuture"));
        i.putExtra("ROM", rom.getAbsolutePath());
        i.putExtra("LIBRETRO", ra.dataDir + "/cores/" + Platform.coreFile(core));
        i.putExtra("CONFIGFILE", s.config().getAbsolutePath());
        i.putExtra("DATADIR", ra.dataDir);
        i.putExtra("APK", ra.sourceDir);
        i.putExtra("SDCARD", Store.internalRoot());
        i.putExtra("EXTERNAL", Store.internalRoot() + "/Android/data/" + ra.packageName + "/files");
        i.putExtra("IME", Settings.Secure.getString(a.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return Ui.open(a, i);
    }

    /**
     * Enlaza el boton OK del control en el retroarch.cfg de RetroArch y desactiva el autoconfig,
     * que es lo que suele pisar estos controles genericos. RetroArch debe estar cerrado: al cerrarse
     * reescribe su configuracion.
     */
    static String fixOk(Activity a, int keyCode) throws java.io.IOException {
        ApplicationInfo ra = find(a);
        if (ra == null) return "Primero instale RetroArch.";
        File cfg = new File(Store.internalRoot() + "/Android/data/" + ra.packageName + "/files/retroarch.cfg");
        cfg.getParentFile().mkdirs();
        StringBuilder out = new StringBuilder();
        if (cfg.exists()) {
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(cfg));
            try {
                for (String l; (l = in.readLine()) != null; ) {
                    String key = l.contains("=") ? l.substring(0, l.indexOf('=')).trim() : "";
                    if (key.equals("menu_mouse_enable") || key.equals("menu_pointer_enable") || key.equals("input_overlay_enable")
                            || (keyCode >= 0 && key.equals("input_autodetect_enable")) || keyCode >= 0 && key.startsWith("input_player1_") && key.endsWith("_btn")
                            && (key.contains("_a_") || key.contains("_b_") || key.contains("_up_") || key.contains("_down_")
                                || key.contains("_left_") || key.contains("_right_"))) continue;
                    out.append(l).append('\n');
                }
            } finally {
                in.close();
            }
        }
        String[][] bind = {{"a", "" + keyCode}, {"b", "4"}, {"up", "19"}, {"down", "20"}, {"left", "21"}, {"right", "22"}};
        out.append("menu_mouse_enable = \"true\"\nmenu_pointer_enable = \"true\"\ninput_overlay_enable = \"false\"\n");
        if (keyCode >= 0) out.append("input_autodetect_enable = \"false\"\n");
        if (keyCode >= 0) for (String[] b : bind) out.append("input_player1_").append(b[0]).append("_btn = \"").append(b[1]).append("\"\n");
        java.io.FileOutputStream o = new java.io.FileOutputStream(cfg);
        try {
            o.write(out.toString().getBytes("UTF-8"));
        } finally {
            o.close();
        }
        if (keyCode < 0) return "Guardado: clic de raton/puntero activado en RetroArch.";
        return "Guardado: tecla " + android.view.KeyEvent.keyCodeToString(keyCode) + " (codigo " + keyCode + ") = OK.\nAtras del control = volver.";
    }
}
