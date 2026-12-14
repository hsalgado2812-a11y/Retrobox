package co.retrobox.lite;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/** Estilo comun: fondo oscuro y foco muy visible para control remoto. */
final class Ui {
    static final int BG = 0xFF0F0E1A, PANEL = 0xFF1A1830, ACCENT = 0xFF7C4DFF, TEXT = 0xFFECEAF6, DIM = 0xFF9D99B8;

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static StateListDrawable selector(Context c, int normal) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable on = box(c, ACCENT);
        on.setStroke(dp(c, 2), Color.WHITE);
        s.addState(new int[] {android.R.attr.state_focused}, on);
        s.addState(new int[] {android.R.attr.state_pressed}, on);
        s.addState(new int[] {android.R.attr.state_selected}, box(c, 0xFF3A2F6B));
        s.addState(new int[] {}, box(c, normal));
        return s;
    }

    static GradientDrawable box(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, 4));
        return g;
    }

    static Button button(Context c, String label, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setBackground(selector(c, PANEL));
        b.setStateListAnimator(null);
        b.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        b.setOnClickListener(l);
        return b;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(dp(c, 6), dp(c, 4), dp(c, 6), dp(c, 4));
        return t;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }

    /** Abre una pantalla del sistema; muchos TV Box carecen de algunas. */
    static boolean open(Activity a, Intent i) {
        try {
            a.startActivity(i);
            return true;
        } catch (Exception e) {
            toast(a, "Este equipo no tiene esa pantalla. Entre desde Ajustes.");
            return false;
        }
    }
}
