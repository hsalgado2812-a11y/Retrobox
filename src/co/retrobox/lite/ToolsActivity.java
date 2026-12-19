package co.retrobox.lite;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Instalar, diagnostico, optimizar y ajustes. */
public final class ToolsActivity extends Activity {
    private static boolean busy;
    private static ToolsActivity current;
    private static String lastMessage = "";
    private static int lastPercent = -1;

    private Store store;
    private LinearLayout box;
    private TextView info;
    private ProgressBar bar;
    private String mode;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "settings";
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 24);
        box.setPadding(p, p, p, p);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        current = this;
        build();
    }

    @Override protected void onPause() {
        super.onPause();
        if (current == this) current = null;
    }

    private void add(String label, final Runnable r) {
        View v = Ui.button(this, label, new View.OnClickListener() {
            @Override public void onClick(View x) { r.run(); }
        });
        box.addView(v, new LinearLayout.LayoutParams(Ui.dp(this, 420), -2));
        ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin = Ui.dp(this, 6);
        if (box.getChildCount() < 4) v.requestFocus();
    }

    private void title(String t, String body) {
        box.removeAllViews();
        box.addView(Ui.text(this, t, 24, Ui.TEXT));
        info = Ui.text(this, body, 15, Ui.DIM);
        box.addView(info);
    }

    private void build() {
        if (mode.equals("install")) install();
        else if (mode.equals("diag")) diag();
        else if (mode.equals("optimize")) optimize();
        else if (mode.equals("ok")) okScreen();
        else settings();
    }

    private void screen(final String action) {
        Ui.open(this, new Intent(action));
    }

    private void install() {
        boolean installed = Emulator.find(this) != null;
        if (installed) Downloader.clean(this);
        title("Instalar RetroArch", installed
            ? "RetroArch ya esta instalado.\n\nPasos en RetroArch (una sola vez):\n"
              + "1. Abralo y acepte el permiso de almacenamiento.\n"
              + "2. Online Updater > Update Core Info Files.\n"
              + "3. Online Updater > Core Downloader, e instale:\n" + cores()
            : "Se descarga desde el repositorio oficial F-Droid (unos 30 MB, mas un catalogo temporal) y se "
              + "verifica su firma antes de instalar.\n\nSi Android lo bloquea, active Origenes desconocidos en "
              + "Ajustes > Seguridad, instale, y vuelva a desactivarlo.");
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(busy ? View.VISIBLE : View.GONE);
        box.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 420), -2));
        if (installed) {
            add("Abrir RetroArch", new Runnable() { @Override public void run() {
                Intent i = getPackageManager().getLaunchIntentForPackage(Emulator.find(ToolsActivity.this).packageName);
                if (i != null) Ui.open(ToolsActivity.this, i);
            }});
        } else if (!busy) {
            add("Descargar e instalar", new Runnable() { @Override public void run() { download(); }});
        }
        if (busy) show(lastMessage, lastPercent);
    }

    private String cores() {
        StringBuilder s = new StringBuilder();
        for (co.retrobox.lite.core.Platform p : co.retrobox.lite.core.Platform.values())
            s.append("   ").append(p.title).append(": ").append(p.cores[0]).append('\n');
        return s.toString();
    }

    private static void show(final String message, final int percent) {
        lastMessage = message;
        lastPercent = percent;
        final ToolsActivity a = current;
        if (a == null) return;
        a.runOnUiThread(new Runnable() { @Override public void run() {
            if (!a.mode.equals("install") || a.bar == null) return;
            a.info.setText(message);
            a.bar.setVisibility(View.VISIBLE);
            a.bar.setIndeterminate(percent < 0);
            a.bar.setProgress(Math.max(percent, 0));
        }});
    }

    private void download() {
        busy = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        build();
        final Context app = getApplicationContext();
        new Thread() {
            @Override public void run() {
                String error = null;
                try {
                    new Downloader(app, new Downloader.Progress() {
                        @Override public void update(String m, int p) { show(m, p); }
                    }).retroArch();
                } catch (Throwable e) {
                    error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                }
                busy = false;
                final String failed = error;
                final ToolsActivity a = current;
                if (a == null) return;
                a.runOnUiThread(new Runnable() { @Override public void run() {
                    a.build();
                    if (failed == null) a.offerInstall();
                    else a.info.setText("No se pudo completar: " + failed + "\n\nPulse de nuevo para reintentar.");
                }});
            }
        }.start();
    }

    private void offerInstall() {
        add("Instalar ahora", new Runnable() { @Override public void run() { startInstaller(); }});
        startInstaller();
    }

    private void startInstaller() {
        Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        i.setDataAndType(ApkProvider.URI, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Ui.open(this, i);
    }

    private void diag() {
        title("Diagnostico", Diagnostics.report(this, store));
        add("Actualizar", new Runnable() { @Override public void run() { build(); }});
    }

    private void optimize() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
        title("Optimizar", "RAM disponible: " + (m.availMem >> 20) + " de " + (m.totalMem >> 20) + " MB"
            + "\nzRAM: " + Diagnostics.zram()
            + "\n\nAnimaciones: en Opciones de desarrollador ponga las tres escalas en 'desactivada' o 0,5x."
            + "\nResolucion: si el equipo va lento, use 720p en los ajustes de pantalla."
            + "\nSincronizacion: desactive la sincronizacion automatica."
            + "\nAplicaciones: deshabilite solo las que reconozca; no toque las del sistema que no conozca.");
        add("Revisar aplicaciones", new Runnable() { @Override public void run() { apps(); }});
        add("Opciones de desarrollador (animaciones)", new Runnable() { @Override public void run() {
            screen(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS); }});
        add("Ajustes de pantalla", new Runnable() { @Override public void run() { screen(Settings.ACTION_DISPLAY_SETTINGS); }});
        add("Sincronizacion", new Runnable() { @Override public void run() { screen(Settings.ACTION_SYNC_SETTINGS); }});
        add("Borrar temporales de RetroBox", new Runnable() { @Override public void run() {
            if (busy) Ui.toast(ToolsActivity.this, "Hay una descarga en curso");
            else Ui.toast(ToolsActivity.this, "Liberados " + (Downloader.clean(ToolsActivity.this) >> 10) + " KB");
        }});
    }

    private void apps() {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final List<String> names = new ArrayList<String>(), pkgs = new ArrayList<String>();
        for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || pkgs.contains(p)) continue;
            pkgs.add(p);
            names.add(r.loadLabel(getPackageManager()).toString());
        }
        new AlertDialog.Builder(this).setTitle("Elija una aplicacion")
            .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    Ui.open(ToolsActivity.this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + pkgs.get(i))));
                }
            }).show();
    }

    private void okScreen() {
        String r;
        try {
            r = Emulator.fixOk(this, -1);
        } catch (Exception ex) {
            r = "Error: " + ex.getMessage();
        }
        title("Reparar boton OK", r + "\n\nPrueba A (control con puntero o raton): cierre RetroArch y abralo; "
            + "mueva el puntero y haga clic en las opciones.\n\nPrueba B (control con teclas): 1. Cierre RetroArch si esta abierto (en su menu: Cerrar RetroArch).\n"
            + "2. Pulse ahora el boton OK de su control.\n"
            + "3. Cuando diga Guardado, pulse Atras y abra RetroArch.\n\n"
            + "Si pulsa otra tecla por error, pulse de nuevo la correcta: vale la ultima.");
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        boolean nav = k == android.view.KeyEvent.KEYCODE_DPAD_UP || k == android.view.KeyEvent.KEYCODE_DPAD_DOWN
            || k == android.view.KeyEvent.KEYCODE_DPAD_LEFT || k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
            || k == android.view.KeyEvent.KEYCODE_BACK || k == android.view.KeyEvent.KEYCODE_HOME;
        if (mode.equals("ok") && !nav) {
            if (e.getAction() == android.view.KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                String r;
                try {
                    r = Emulator.fixOk(this, k);
                } catch (Exception ex) {
                    r = "Error: " + ex.getMessage();
                }
                info.setText(r + "\n\nPulse Atras cuando termine.");
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void settings() {
        title("Ajustes", "Juegos en: " + store.library() + "/Juegos\nBIOS en: " + store.data() + "/BIOS"
            + "\nCaratulas: " + store.library() + "/Caratulas/<consola>/<nombre del juego>.png"
            + "\n\nMandos: conectelos antes de abrir un juego. En el juego, Start + Select abre el menu de "
            + "RetroArch; para remapear: Settings > Input.");
        add("Elegir almacenamiento (interno o USB)", new Runnable() { @Override public void run() { chooseRoot(); }});
        add("Reparar boton OK del control (RetroArch)", new Runnable() { @Override public void run() {
            startActivity(new Intent(ToolsActivity.this, ToolsActivity.class).putExtra("mode", "ok")); }});
        add("Configurar mandos", new Runnable() { @Override public void run() { screen(Settings.ACTION_BLUETOOTH_SETTINGS); }});
        add("Restablecer configuracion ligera", new Runnable() { @Override public void run() {
            try {
                store.writeConfig(true);
                Ui.toast(ToolsActivity.this, "Configuracion restablecida");
            } catch (Exception e) {
                Ui.toast(ToolsActivity.this, "Error: " + e.getMessage());
            }
        }});
        add("Elegir launcher predeterminado", new Runnable() { @Override public void run() {
            screen(Settings.ACTION_HOME_SETTINGS); }});
        add("Volver al launcher original", new Runnable() { @Override public void run() { originalLauncher(); }});
        add("Ajustes de Android", new Runnable() { @Override public void run() { screen(Settings.ACTION_SETTINGS); }});
        add("Permitir acceso a archivos", new Runnable() { @Override public void run() {
            requestPermissions(new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1); }});
    }

    private void chooseRoot() {
        final List<File> v = Store.volumes(this);
        String[] labels = new String[v.size()];
        for (int i = 0; i < labels.length; i++)
            labels[i] = (i == 0 ? "Memoria interna" : "USB/SD " + v.get(i).getName()) + " - "
                + (v.get(i).getUsableSpace() >> 20) + " MB libres";
        new AlertDialog.Builder(this).setTitle("Donde estan los juegos")
            .setItems(labels, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    store.prefs.edit().putString("root", v.get(i).getAbsolutePath()).apply();
                    store.createFolders();
                    if (!new File(store.library(), "Juegos").isDirectory())
                        Ui.toast(ToolsActivity.this, "La USB es de solo lectura: cree en ella RetroBox/Juegos/<consola>");
                    build();
                }
            }).show();
    }

    private void originalLauncher() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(home, 0)) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || p.equals("com.android.settings")) continue;
            Ui.open(this, new Intent(home).setClassName(p, r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        Ui.toast(this, "No se encontro otro launcher");
    }
}
