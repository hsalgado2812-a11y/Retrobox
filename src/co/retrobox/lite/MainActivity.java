package co.retrobox.lite;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import co.retrobox.lite.core.Platform;

/** Launcher: categorias a la izquierda, biblioteca a la derecha. */
public final class MainActivity extends Activity {
    private static final class Game {
        final File file;
        final Platform platform;
        final String name;
        Game(File f, Platform p) {
            file = f;
            platform = p;
            int dot = f.getName().lastIndexOf('.');
            name = f.getName().substring(0, dot);
        }
    }

    private static final int ALL = 0, FAVORITES = 1, RECENT = 2, FIRST_PLATFORM = 3;

    private Store store;
    private final List<Game> games = new ArrayList<Game>(), shown = new ArrayList<Game>();
    private final List<View> tabs = new ArrayList<View>();
    private final LruCache<String, Bitmap> covers = new LruCache<String, Bitmap>(3 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
    };
    private int category = ALL, scanId;
    private String query = "";
    private TextView status, empty;
    private GridView grid;

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup parent) {
            TextView t = (TextView) v;
            if (t == null) {
                t = Ui.text(MainActivity.this, "", 14, Ui.TEXT);
                t.setGravity(Gravity.CENTER);
                t.setMaxLines(2);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setDuplicateParentStateEnabled(false);
                t.setLayoutParams(new AbsListView.LayoutParams(-1, Ui.dp(MainActivity.this, 130)));
            }
            Game g = shown.get(i);
            Bitmap cover = cover(g);
            boolean fav = store.list("fav").contains(g.file.getPath());
            t.setText((fav ? "★ " : "") + g.name);
            if (cover != null) {
                t.setCompoundDrawablesWithIntrinsicBounds(null, new BitmapDrawable(getResources(), cover), null, null);
                t.setBackgroundColor(Ui.PANEL);
            } else {
                t.setCompoundDrawables(null, null, null, null);
                t.setBackground(Ui.box(MainActivity.this, g.platform.color));
            }
            return t;
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        setContentView(layout());
        tabs.get(0).requestFocus();
        if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        if (b == null && store.prefs.getBoolean("first", true)) {
            store.prefs.edit().putBoolean("first", false).apply();
            tool("diag");
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        covers.evictAll();
    }

    private View layout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20); // margen para televisores con sobrebarrido
        root.setPadding(p, p, p, p);

        LinearLayout top = new LinearLayout(this);
        top.addView(Ui.text(this, "RETROBOX LITE", 20, Ui.ACCENT));
        status = Ui.text(this, "", 13, Ui.DIM);
        top.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        EditText search = new EditText(this);
        search.setHint("Buscar");
        search.setSingleLine(true);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.DIM);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().toLowerCase(Locale.ROOT).trim();
                filter();
            }
        });
        top.addView(search, new LinearLayout.LayoutParams(Ui.dp(this, 180), -2));
        String[][] menu = {{"Instalar", "install"}, {"Diagnostico", "diag"}, {"Optimizar", "optimize"}, {"Ajustes", "settings"}};
        for (final String[] m : menu) {
            top.addView(Ui.button(this, m[0], new View.OnClickListener() {
                @Override public void onClick(View v) { tool(m[1]); }
            }));
        }
        root.addView(top);

        LinearLayout body = new LinearLayout(this);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        List<String> names = new ArrayList<String>();
        names.add("Todos");
        names.add("Favoritos");
        names.add("Recientes");
        for (Platform pl : Platform.values()) names.add(pl.title);
        for (int i = 0; i < names.size(); i++) {
            final int index = i;
            View t = Ui.button(this, names.get(i), new View.OnClickListener() {
                @Override public void onClick(View v) { select(index); }
            });
            tabs.add(t);
            side.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView sc = new ScrollView(this);
        sc.addView(side);
        body.addView(sc, new LinearLayout.LayoutParams(Ui.dp(this, 170), -1));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        empty = Ui.text(this, "", 15, Ui.DIM);
        right.addView(empty);
        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(Ui.dp(this, 140));
        grid.setVerticalSpacing(Ui.dp(this, 10));
        grid.setHorizontalSpacing(Ui.dp(this, 10));
        grid.setSelector(getResources().getDrawable(android.R.color.transparent, getTheme()));
        android.graphics.drawable.GradientDrawable ring = Ui.box(this, 0x00000000);
        ring.setStroke(Ui.dp(this, 3), 0xFFFFFFFF);
        grid.setSelector(ring);
        grid.setDrawSelectorOnTop(true);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> a, View v, int i, long id) {
                play(shown.get(i), shown.get(i).platform.cores[0]);
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> a, View v, int i, long id) {
                options(shown.get(i));
                return true;
            }
        });
        right.addView(grid, new LinearLayout.LayoutParams(-1, -1));
        body.addView(right, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    private void tool(String mode) {
        startActivity(new Intent(this, ToolsActivity.class).putExtra("mode", mode));
    }

    private void select(int i) {
        category = i;
        filter();
    }

    /** Escanea en segundo plano; el hilo termina al acabar. */
    private void refresh() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
        status.setText("RAM libre " + (m.availMem >> 20) + " MB   Disco libre " + (store.library().getParentFile().getUsableSpace() >> 20) + " MB");
        final int id = ++scanId;
        new Thread() {
            @Override public void run() {
                store.createFolders();
                final List<Game> found = new ArrayList<Game>();
                for (Platform p : Platform.values()) scan(store.games(p), p, found, 0);
                Collections.sort(found, new Comparator<Game>() {
                    @Override public int compare(Game a, Game b) { return a.name.compareToIgnoreCase(b.name); }
                });
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (id != scanId) return;
                    games.clear();
                    games.addAll(found);
                    filter();
                }});
            }
        }.start();
    }

    private static void scan(File dir, Platform p, List<Game> out, int depth) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                if (depth < 2) scan(f, p, out, depth + 1);
            } else if (p.accepts(f.getName()) && !p.isBios(f.getName())) {
                out.add(new Game(f, p));
            }
        }
    }

    private void filter() {
        shown.clear();
        List<String> order = category == FAVORITES ? store.list("fav") : category == RECENT ? store.list("rec") : null;
        if (order != null) {
            for (String path : order)
                for (Game g : games) if (g.file.getPath().equals(path) && matches(g)) shown.add(g);
        } else {
            for (Game g : games)
                if ((category == ALL || g.platform.ordinal() == category - FIRST_PLATFORM) && matches(g)) shown.add(g);
        }
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).setSelected(i == category);
        String hint = "";
        if (shown.isEmpty()) {
            if (category >= FIRST_PLATFORM) {
                Platform p = Platform.values()[category - FIRST_PLATFORM];
                hint = "Copie sus juegos en " + store.games(p) + "\n" + p.biosNote;
            } else hint = "No hay juegos aqui. Copie sus juegos en " + store.library() + "/Juegos/<consola>";
        }
        empty.setText(hint);
        empty.setVisibility(hint.length() == 0 ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private boolean matches(Game g) {
        return query.length() == 0 || g.name.toLowerCase(Locale.ROOT).contains(query);
    }

    private Bitmap cover(Game g) {
        String key = g.file.getPath();
        Bitmap b = covers.get(key);
        if (b != null) return b;
        File f = store.cover(g.platform, g.name);
        if (!f.isFile()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int target = Ui.dp(this, 90);
        o.inSampleSize = 1;
        while (o.outHeight / (o.inSampleSize * 2) >= target) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null || b.getHeight() <= 0) return null;
        b = Bitmap.createScaledBitmap(b, Math.max(1, Math.min(target * 2, b.getWidth() * target / b.getHeight())), target, true);
        covers.put(key, b);
        return b;
    }

    private void play(Game g, String core) {
        if (Emulator.launch(this, store, g.file, core)) store.addRecent(g.file.getPath());
    }

    private void options(final Game g) {
        final List<String> items = new ArrayList<String>();
        items.add(store.list("fav").contains(g.file.getPath()) ? "Quitar de favoritos" : "Agregar a favoritos");
        for (String c : g.platform.cores) items.add("Jugar con " + c);
        new AlertDialog.Builder(this).setTitle(g.name)
            .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    if (i == 0) {
                        store.toggleFavorite(g.file.getPath());
                        filter();
                    } else play(g, g.platform.cores[i - 1]);
                }
            }).show();
    }

    /** L1/R1 cambian de consola; Y o Menu abren las opciones del juego. */
    @Override public boolean onKeyDown(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_BUTTON_L1 || key == KeyEvent.KEYCODE_BUTTON_R1) {
            int step = key == KeyEvent.KEYCODE_BUTTON_R1 ? 1 : tabs.size() - 1;
            select((category + step) % tabs.size());
            return true;
        }
        if (key == KeyEvent.KEYCODE_BUTTON_Y || key == KeyEvent.KEYCODE_MENU) {
            int i = grid.getSelectedItemPosition();
            if (grid.hasFocus() && i >= 0 && i < shown.size()) options(shown.get(i));
            return true;
        }
        return super.onKeyDown(key, e);
    }

    /** Como launcher, Atras no debe cerrar la pantalla principal. */
    @Override public void onBackPressed() {
        if (category != ALL) select(ALL);
    }
}
