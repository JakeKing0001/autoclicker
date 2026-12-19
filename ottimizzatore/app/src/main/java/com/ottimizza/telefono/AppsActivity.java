package com.ottimizza.telefono;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** App che non usi da tempo e app che occupano piu' spazio: da qui si disinstallano. */
public class AppsActivity extends Activity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout col;
    private List<AppData.App> apps;
    private boolean loading;
    private boolean bySize;
    private AppData.App uninstalling;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "App", true);
        bySize = getIntent().getBooleanExtra("bySize", false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Phone.hasUsage(this)) {
            clear();
            LinearLayout k = Ui.card(this, col);
            Ui.title(this, k, "Serve l'accesso ai dati di utilizzo");
            Ui.text(this, k, "Serve per sapere da quanto tempo non apri ogni app e quanto spazio occupa. "
                    + "Nella prossima schermata scegli \"Ottimizza Telefono\" e attiva l'interruttore.", 14, Ui.SUB);
            Ui.button(this, k, "Concedi l'accesso", true, () -> Phone.askUsage(this));
            return;
        }
        if (uninstalling != null) {
            AppData.App a = uninstalling;
            uninstalling = null;
            if (apps != null && !AppData.isInstalled(this, a.pkg)) {
                apps.remove(a);
                Ui.toast(this, a.label + " disinstallata: liberati circa " + Ui.size(a.total()));
                getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                        .putLong("freed_total", getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                                .getLong("freed_total", 0) + a.total()).apply();
                show();
            }
            return;
        }
        if (apps == null && !loading) load();
    }

    private void clear() {
        while (col.getChildCount() > 1) col.removeViewAt(1);
    }

    private void load() {
        loading = true;
        clear();
        Ui.spinner(this, col);
        new Thread(() -> {
            List<AppData.App> l = AppData.load(getApplicationContext(), true);
            ui.post(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                apps = l;
                show();
            });
        }, "app").start();
    }

    private void show() {
        clear();
        long now = System.currentTimeMillis();

        LinearLayout tabs = Ui.row(this, col);
        tabs.setWeightSum(2);
        addTab(tabs, "Non usate", !bySize, () -> {
            bySize = false;
            show();
        });
        addTab(tabs, "Più pesanti", bySize, () -> {
            bySize = true;
            show();
        });

        List<AppData.App> list = new ArrayList<>();
        for (AppData.App a : apps) {
            if (a.system) continue;
            if (bySize || a.unused(now)) list.add(a);
        }
        if (bySize) list.sort((a, b) -> Long.compare(b.total(), a.total()));
        else list.sort((a, b) -> Long.compare(a.lastUsed, b.lastUsed));

        LinearLayout k = Ui.card(this, col);
        if (!bySize) {
            long tot = 0;
            for (AppData.App a : list) tot += a.total();
            Ui.title(this, k, list.isEmpty() ? "Usi tutte le tue app ✓"
                    : list.size() + " app non usate da più di 30 giorni");
            if (!list.isEmpty()) {
                Ui.text(this, k, "Occupano " + Ui.size(tot) + ". Le app che non usi possono comunque "
                        + "girare in background, consumare batteria e dati: se non ti servono, disinstallale.", 13, Ui.SUB);
            }
        } else {
            Ui.title(this, k, "Le app che occupano più spazio");
            Ui.text(this, k, "Totale = app + dati + cache. Se un'app ha molti \"dati\", spesso sono "
                    + "foto, video o file scaricati dentro l'app (es. chat): puoi pulirli dall'app stessa.", 13, Ui.SUB);
        }

        for (AppData.App a : list) {
            Ui.divider(this, k);
            LinearLayout r = Ui.row(this, k);
            Ui.icon(this, r, a.icon);
            String sub = bySize
                    ? Ui.size(a.total()) + " (app " + Ui.size(a.appBytes) + ", dati " + Ui.size(a.dataBytes)
                    + ", cache " + Ui.size(a.cacheBytes) + ")"
                    : "usata " + (a.lastUsed > 0 ? Ui.daysAgo(a.lastUsed) : "mai nell'ultimo anno")
                    + " · " + Ui.size(a.total());
            LinearLayout lab = Ui.labels(this, r, a.label, sub);
            lab.setOnClickListener(v -> Ui.open(this, Ui.appInfo(a.pkg)));
            Ui.smallButton(this, r, "Disinstalla", () -> {
                uninstalling = a;
                Ui.open(this, new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
            });
        }
    }

    private void addTab(LinearLayout tabs, String label, boolean on, Runnable r) {
        android.widget.Button b = new android.widget.Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(on ? Ui.BG : Ui.TEXT);
        b.setBackground(Ui.rounded(on ? Ui.ACCENT : Ui.CARD, Ui.dp(this, 12)));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1);
        lp.leftMargin = Ui.dp(this, 3);
        lp.rightMargin = Ui.dp(this, 3);
        tabs.addView(b, lp);
    }
}
