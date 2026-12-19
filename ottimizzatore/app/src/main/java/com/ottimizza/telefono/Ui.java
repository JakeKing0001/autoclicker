package com.ottimizza.telefono;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** Piccoli mattoncini per costruire le schermate senza file XML. */
final class Ui {

    static final int BG = 0xFF0F1419;
    static final int CARD = 0xFF1B2430;
    static final int CARD2 = 0xFF243041;
    static final int TEXT = 0xFFECEFF4;
    static final int SUB = 0xFF9AA5B1;
    static final int ACCENT = 0xFF2EC4B6;
    static final int GOOD = 0xFF3DDC84;
    static final int WARN = 0xFFFFB020;
    static final int BAD = 0xFFFF5A5F;

    private Ui() {}

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] u = {"KB", "MB", "GB", "TB"};
        int i = -1;
        while (v >= 1024 && i < u.length - 1) {
            v /= 1024;
            i++;
        }
        return String.format(Locale.ITALY, v >= 100 ? "%.0f %s" : "%.1f %s", v, u[i]);
    }

    static String daysAgo(long time) {
        if (time <= 0) return "mai";
        long d = (System.currentTimeMillis() - time) / 86_400_000L;
        if (d <= 0) return "oggi";
        if (d == 1) return "ieri";
        return d + " giorni fa";
    }

    /** Colore in base a quanto e' "piena" una risorsa (0..100). */
    static int levelColor(int pctUsed) {
        return pctUsed >= 90 ? BAD : pctUsed >= 75 ? WARN : GOOD;
    }

    /** Pagina scorrevole con titolo. Restituisce la colonna in cui aggiungere il contenuto. */
    static LinearLayout page(Activity a, String title, boolean back) {
        ScrollView sv = new ScrollView(a);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(a, 16), dp(a, 20), dp(a, 16), dp(a, 32));
        sv.addView(col);

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, dp(a, 8));
        if (back) {
            TextView b = new TextView(a);
            b.setText("←");
            b.setTextSize(26);
            b.setTextColor(TEXT);
            b.setPadding(0, 0, dp(a, 14), 0);
            b.setOnClickListener(v -> a.finish());
            head.addView(b);
        }
        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(24);
        t.setTextColor(TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(t);
        col.addView(head);

        a.setContentView(sv);
        return col;
    }

    /**
     * Sposta la pagina in alto e aggiunge una barra fissa in basso (per il pulsante principale).
     * Da chiamare subito dopo page().
     */
    static LinearLayout bottomBar(Activity a, LinearLayout col) {
        ScrollView sv = (ScrollView) col.getParent();
        android.view.ViewGroup content = a.findViewById(android.R.id.content);
        content.removeView(sv);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(CARD);
        bar.setPadding(dp(a, 16), dp(a, 8), dp(a, 16), dp(a, 12));
        root.addView(bar);
        a.setContentView(root);
        return bar;
    }

    static android.widget.CheckBox check(Context c, LinearLayout row, boolean on) {
        android.widget.CheckBox cb = new android.widget.CheckBox(c);
        cb.setChecked(on);
        cb.setButtonTintList(ColorStateList.valueOf(ACCENT));
        row.addView(cb);
        return cb;
    }

    static void icon(Context c, LinearLayout row, android.graphics.drawable.Drawable d) {
        android.widget.ImageView iv = new android.widget.ImageView(c);
        if (d != null) iv.setImageDrawable(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 36));
        lp.rightMargin = dp(c, 12);
        row.addView(iv, lp);
    }

    static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static LinearLayout card(Context c, LinearLayout parent) {
        LinearLayout k = new LinearLayout(c);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setBackground(rounded(CARD, dp(c, 16)));
        k.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 12);
        parent.addView(k, lp);
        return k;
    }

    static TextView text(Context c, LinearLayout parent, CharSequence s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 3), 0, dp(c, 3));
        t.setLineSpacing(0, 1.1f);
        parent.addView(t);
        return t;
    }

    static TextView title(Context c, LinearLayout parent, CharSequence s) {
        TextView t = text(c, parent, s, 17, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static Button button(Context c, LinearLayout parent, String s, boolean primary, Runnable r) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(primary ? BG : TEXT);
        b.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        b.setBackground(rounded(primary ? ACCENT : CARD2, dp(c, 12)));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 48));
        lp.topMargin = dp(c, 8);
        parent.addView(b, lp);
        return b;
    }

    /** Pulsante piccolo a destra di una riga. */
    static Button smallButton(Context c, LinearLayout row, String s, Runnable r) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(TEXT);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        b.setBackground(rounded(CARD2, dp(c, 10)));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(c, 36));
        lp.leftMargin = dp(c, 8);
        row.addView(b, lp);
        return b;
    }

    static ProgressBar bar(Context c, LinearLayout parent, int pct, int color) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(100);
        p.setProgress(Math.max(0, Math.min(100, pct)));
        p.setProgressTintList(ColorStateList.valueOf(color));
        p.setProgressBackgroundTintList(ColorStateList.valueOf(CARD2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 10));
        lp.topMargin = dp(c, 6);
        lp.bottomMargin = dp(c, 4);
        parent.addView(p, lp);
        return p;
    }

    static ProgressBar spinner(Context c, LinearLayout parent) {
        ProgressBar p = new ProgressBar(c);
        p.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(c, 24);
        parent.addView(p, lp);
        return p;
    }

    static LinearLayout row(Context c, LinearLayout parent) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 4), 0, dp(c, 4));
        parent.addView(r);
        return r;
    }

    /** Colonna con titolo e sottotitolo che occupa lo spazio libero di una riga. */
    static LinearLayout labels(Context c, LinearLayout row, CharSequence main, CharSequence sub) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        TextView a = new TextView(c);
        a.setText(main);
        a.setTextSize(15);
        a.setTextColor(TEXT);
        a.setSingleLine(true);
        a.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        l.addView(a);
        if (sub != null) {
            TextView b = new TextView(c);
            b.setText(sub);
            b.setTextSize(12.5f);
            b.setTextColor(SUB);
            l.addView(b);
        }
        row.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return l;
    }

    static View divider(Context c, LinearLayout parent) {
        View v = new View(c);
        v.setBackgroundColor(CARD2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        lp.topMargin = dp(c, 4);
        lp.bottomMargin = dp(c, 4);
        parent.addView(v, lp);
        return v;
    }

    static void confirm(Activity a, String title, String msg, String yes, Runnable r) {
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton(yes, (d, w) -> r.run())
                .setNegativeButton("Annulla", null)
                .show();
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }

    /** Apre una schermata delle impostazioni; se il telefono non ce l'ha prova la successiva. */
    static void open(Activity a, Intent... intents) {
        for (Intent i : intents) {
            try {
                a.startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        toast(a, "Questa schermata non c'è su questo telefono");
    }

    static Intent appInfo(String pkg) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
    }
}
