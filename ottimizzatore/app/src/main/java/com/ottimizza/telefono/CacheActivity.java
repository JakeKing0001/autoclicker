package com.ottimizza.telefono;

import android.app.Activity;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Cache delle app. Android non permette a nessuna app (senza root) di svuotare la cache delle altre:
 * questa schermata trova quelle che ne hanno di piu' e apre la loro pagina, dove basta toccare
 * "Svuota cache". La "pulizia guidata" le passa una dopo l'altra.
 */
public class CacheActivity extends Activity {

    static final long MIN_CACHE = 1024 * 1024;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout col;
    private List<AppData.App> apps;
    private boolean loading, guided;
    private AppData.App pending;     // app di cui e' aperta la pagina
    private long pendingBefore;
    private final java.util.Set<String> skipped = new java.util.HashSet<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "Cache delle app", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Phone.hasUsage(this)) {
            showPermission();
            return;
        }
        if (pending != null) {
            checkPending();
        } else if (apps == null && !loading) {
            load();
        }
    }

    private void clear() {
        while (col.getChildCount() > 1) col.removeViewAt(1);
    }

    private void showPermission() {
        clear();
        LinearLayout k = Ui.card(this, col);
        Ui.title(this, k, "Serve l'accesso ai dati di utilizzo");
        Ui.text(this, k, "Serve per sapere quanto spazio e quanta cache usa ogni app. "
                + "Nella prossima schermata scegli \"Ottimizza Telefono\" e attiva l'interruttore.", 14, Ui.SUB);
        Ui.button(this, k, "Concedi l'accesso", true, () -> Phone.askUsage(this));
    }

    private void load() {
        loading = true;
        clear();
        Ui.spinner(this, col);
        new Thread(() -> {
            List<AppData.App> l = AppData.load(getApplicationContext(), true);
            l.sort((a, b) -> Long.compare(b.cacheBytes, a.cacheBytes));
            ui.post(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                apps = l;
                show();
            });
        }, "app").start();
    }

    private List<AppData.App> withCache() {
        List<AppData.App> out = new ArrayList<>();
        for (AppData.App a : apps) if (a.cacheBytes >= MIN_CACHE) out.add(a);
        out.sort((a, b) -> Long.compare(b.cacheBytes, a.cacheBytes));
        return out;
    }

    private void show() {
        clear();
        List<AppData.App> list = withCache();
        long tot = AppData.totalCache(apps);

        LinearLayout k = Ui.card(this, col);
        Ui.text(this, k, "Cache totale", 14, Ui.SUB);
        Ui.text(this, k, Ui.size(tot), 30, tot > 1024L * 1024 * 1024 ? Ui.WARN : Ui.TEXT);
        Ui.text(this, k, "La cache sono file temporanei: svuotarla libera spazio e non cancella "
                + "account, foto o messaggi. L'app la ricrea piano piano mentre la usi.", 13, Ui.SUB);
        if (guided) {
            AppData.App next = null;
            for (AppData.App a : list) {
                if (!skipped.contains(a.pkg)) {
                    next = a;
                    break;
                }
            }
            AppData.App fNext = next;
            if (next != null) {
                Ui.button(this, k, "Avanti: " + next.label + " (" + Ui.size(next.cacheBytes) + ")", true,
                        () -> openApp(fNext));
                Ui.button(this, k, "Basta così", false, () -> {
                    guided = false;
                    show();
                });
            } else {
                guided = false;
            }
        } else if (!list.isEmpty()) {
            Ui.button(this, k, "Pulizia guidata (dalla più pesante)", true, () -> {
                guided = true;
                skipped.clear();
                Ui.toast(this, "Tocca \"Spazio di archiviazione\" e poi \"Svuota cache\", poi torna indietro");
                openApp(list.get(0));
            });
        }
        Ui.button(this, k, "Apri \"Libera spazio\" di Android", false, () -> Ui.open(this,
                new Intent(StorageManager.ACTION_MANAGE_STORAGE),
                new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)));

        LinearLayout lk = Ui.card(this, col);
        Ui.title(this, lk, list.isEmpty() ? "Nessuna app con cache da svuotare ✓" : "App con più cache");
        for (AppData.App a : list) {
            Ui.divider(this, lk);
            LinearLayout r = Ui.row(this, lk);
            Ui.icon(this, r, a.icon);
            Ui.labels(this, r, a.label, "cache " + Ui.size(a.cacheBytes) + " · totale " + Ui.size(a.total()));
            Ui.smallButton(this, r, "Svuota", () -> openApp(a));
        }
    }

    private void openApp(AppData.App a) {
        pending = a;
        pendingBefore = a.cacheBytes;
        Ui.open(this, Ui.appInfo(a.pkg));
    }

    /** Tornati dalla pagina dell'app: rileggo la sua cache per vedere quanto si e' liberato. */
    private void checkPending() {
        AppData.App a = pending;
        pending = null;
        new Thread(() -> {
            long cache = a.cacheBytes;
            try {
                StorageStatsManager ssm = (StorageStatsManager) getSystemService(STORAGE_STATS_SERVICE);
                StorageStats st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, a.pkg, Process.myUserHandle());
                cache = st.getCacheBytes();
                a.dataBytes = Math.max(0, st.getDataBytes() - cache);
                a.appBytes = st.getAppBytes();
            } catch (Exception e) {
                // l'app e' stata disinstallata
                cache = 0;
                ui.post(() -> apps.remove(a));
            }
            long freed = Math.max(0, pendingBefore - cache);
            long fCache = cache;
            ui.post(() -> {
                a.cacheBytes = fCache;
                if (freed > 0) {
                    Ui.toast(this, "Liberati " + Ui.size(freed) + " da " + a.label);
                    getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                            .putLong("freed_total", getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                                    .getLong("freed_total", 0) + freed).apply();
                }
                // fatta (o saltata): la guida passa alla prossima
                if (guided) skipped.add(a.pkg);
                show();
            });
        }, "cache").start();
    }
}
