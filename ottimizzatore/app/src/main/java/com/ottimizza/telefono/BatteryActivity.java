package com.ottimizza.telefono;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Batteria: stato, impostazioni che fanno risparmiare e app che restano sveglie in background. */
public class BatteryActivity extends Activity {

    private static final int[] TIMEOUTS = {15_000, 30_000, 60_000, 120_000, 300_000};
    private static final String[] TIMEOUT_NAMES = {"15 s", "30 s", "1 min", "2 min", "5 min"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout col;
    private List<String[]> awake;   // {pkg, nome}

    private final BroadcastReceiver batt = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            show();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "Batteria", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(batt, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        awake = null;
        show();
        new Thread(() -> {
            List<String[]> l = awakeApps();
            ui.post(() -> {
                awake = l;
                if (!isFinishing() && !isDestroyed()) show();
            });
        }, "batteria").start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(batt);
    }

    private void show() {
        while (col.getChildCount() > 1) col.removeViewAt(1);
        Phone.Battery b = Phone.battery(this);

        // ---- stato ----
        LinearLayout k = Ui.card(this, col);
        Ui.text(this, k, b.charging ? "In carica" + (b.plugText().isEmpty() ? "" : " (" + b.plugText() + ")")
                : "Carica", 14, Ui.SUB);
        Ui.text(this, k, b.level + "%", 34, b.level <= 20 ? Ui.BAD : b.level <= 40 ? Ui.WARN : Ui.GOOD);
        Ui.bar(this, k, b.level, b.level <= 20 ? Ui.BAD : b.level <= 40 ? Ui.WARN : Ui.GOOD);
        StringBuilder sb = new StringBuilder();
        sb.append("Salute: ").append(b.healthText());
        if (!Float.isNaN(b.tempC)) sb.append(String.format(Locale.ITALY, "\nTemperatura: %.1f °C", b.tempC));
        if (b.voltageMv > 0) sb.append(String.format(Locale.ITALY, "\nTensione: %.2f V", b.voltageMv / 1000f));
        if (b.currentMa != Integer.MIN_VALUE) sb.append("\nCorrente: ").append(Math.abs(b.currentMa)).append(" mA");
        if (b.cycles >= 0) sb.append("\nCicli di carica: ").append(b.cycles);
        if (b.technology != null && !b.technology.isEmpty()) sb.append("\nTipo: ").append(b.technology);
        if (b.charging && Build.VERSION.SDK_INT >= 28) {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            long ms = bm.computeChargeTimeRemaining();
            if (ms > 0) sb.append("\nPiena tra: ").append(ms / 3_600_000).append(" h ")
                    .append(ms / 60_000 % 60).append(" min");
        }
        Ui.text(this, k, sb, 14, Ui.TEXT);
        if (!Float.isNaN(b.tempC) && b.tempC >= 40)
            Ui.text(this, k, "⚠ È calda: toglila dal sole, dalla custodia o dalla carica rapida. "
                    + "Il caldo è quello che rovina di più la batteria.", 13, Ui.WARN);
        if (b.healthBad())
            Ui.text(this, k, "⚠ Android segnala un problema alla batteria: valuta di farla controllare.", 13, Ui.BAD);

        // ---- impostazioni ----
        LinearLayout s = Ui.card(this, col);
        Ui.title(this, s, "Impostazioni che fanno risparmiare");
        if (!Phone.hasWriteSettings(this)) {
            Ui.text(this, s, "Per cambiare da qui spegnimento schermo e luminosità serve il permesso "
                    + "\"Modifica impostazioni di sistema\".", 13, Ui.SUB);
            Ui.button(this, s, "Concedi il permesso", true, () -> Phone.askWriteSettings(this));
        } else {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 30_000);
            Ui.text(this, s, "Spegnimento schermo dopo: " + timeoutName(cur), 15,
                    cur > 60_000 ? Ui.WARN : Ui.GOOD);
            Ui.text(this, s, "Lo schermo è quello che consuma di più: 30 secondi bastano.", 13, Ui.SUB);
            LinearLayout r = Ui.row(this, s);
            for (int i = 0; i < TIMEOUTS.length; i++) {
                int v = TIMEOUTS[i];
                android.widget.Button bt = Ui.smallButton(this, r, TIMEOUT_NAMES[i], () -> {
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, v);
                    show();
                });
                if (v == cur) bt.setBackground(Ui.rounded(Ui.ACCENT, Ui.dp(this, 10)));
                if (v == cur) bt.setTextColor(Ui.BG);
                ((LinearLayout.LayoutParams) bt.getLayoutParams()).leftMargin = i == 0 ? 0 : Ui.dp(this, 6);
            }
            boolean auto = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                    == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
            Ui.divider(this, s);
            LinearLayout r2 = Ui.row(this, s);
            Ui.labels(this, r2, "Luminosità automatica", auto ? "attiva ✓" : "spenta: consigliato attivarla");
            Ui.smallButton(this, r2, auto ? "Spegni" : "Attiva", () -> {
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                        auto ? Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                : Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
                show();
            });
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        Ui.divider(this, s);
        LinearLayout r3 = Ui.row(this, s);
        Ui.labels(this, r3, "Risparmio energetico", pm.isPowerSaveMode() ? "attivo" : "spento");
        Ui.smallButton(this, r3, "Apri", () -> Ui.open(this,
                new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        Ui.divider(this, s);
        LinearLayout r4 = Ui.row(this, s);
        Ui.labels(this, r4, "Tema scuro", "sugli schermi OLED consuma meno");
        Ui.smallButton(this, r4, "Apri", () -> Ui.open(this, new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        Ui.divider(this, s);
        LinearLayout r5 = Ui.row(this, s);
        Ui.labels(this, r5, "Quali app consumano", "la classifica di Android");
        Ui.smallButton(this, r5, "Apri", () -> Ui.open(this, new Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));

        // ---- app sempre sveglie ----
        LinearLayout a = Ui.card(this, col);
        Ui.title(this, a, "App che possono restare attive in background");
        if (awake == null) {
            Ui.spinner(this, a);
        } else {
            Ui.text(this, a, awake.isEmpty() ? "Nessuna ✓ Android le mette tutte a riposo quando non le usi."
                    : "Queste app non vengono mai messe a riposo da Android. Per chat, sveglie e smartwatch "
                    + "va bene; per le altre togli l'eccezione: in \"Ottimizzazione batteria\" scegli "
                    + "\"Tutte le app\", tocca l'app e metti \"Ottimizza\".", 13, Ui.SUB);
            for (String[] p : awake) {
                Ui.divider(this, a);
                LinearLayout r = Ui.row(this, a);
                Ui.labels(this, r, p[1], null);
                Ui.smallButton(this, r, "Info", () -> Ui.open(this, Ui.appInfo(p[0])));
            }
            if (!awake.isEmpty())
                Ui.button(this, a, "Apri \"Ottimizzazione batteria\"", true, () -> Ui.open(this,
                        new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        }
    }

    /** App installate dall'utente che Android non mette mai a riposo. */
    private List<String[]> awakeApps() {
        List<String[]> out = new ArrayList<>();
        PackageManager pkm = getPackageManager();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        for (ApplicationInfo ai : pkm.getInstalledApplications(0)) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || ai.packageName.equals(getPackageName())) continue;
            try {
                if (pm.isIgnoringBatteryOptimizations(ai.packageName))
                    out.add(new String[]{ai.packageName, String.valueOf(ai.loadLabel(pkm))});
            } catch (Exception ignored) {
            }
        }
        out.sort((x, y) -> x[1].compareToIgnoreCase(y[1]));
        return out;
    }

    static String timeoutName(int ms) {
        if (ms < 60_000) return ms / 1000 + " secondi";
        if (ms < 3_600_000) return ms / 60_000 + (ms / 60_000 == 1 ? " minuto" : " minuti");
        return "mai (o quasi)";
    }
}
