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
}
