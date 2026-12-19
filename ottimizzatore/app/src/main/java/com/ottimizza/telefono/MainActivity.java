package com.ottimizza.telefono;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Cruscotto: punteggio, stato del telefono, controllo completo e strumenti. */
public class MainActivity extends Activity {

    static final String PREFS = "prefs";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout col, findings, stats;
    private ScoreView score;
    private TextView scoreInfo, checkStatus;
    private Button checkButton;
    private TextView freedText;
    private boolean checking;
    private FileScanner scanner;

    /** Un problema trovato dal controllo. */
    private static final class Issue {
        final int penalty;
        final String title, detail, action;
        final Runnable fix;

        Issue(int penalty, String title, String detail, String action, Runnable fix) {
            this.penalty = penalty;
            this.title = title;
            this.detail = detail;
            this.action = action;
            this.fix = fix;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "Ottimizza Telefono", false);

        LinearLayout k = Ui.card(this, col);
        score = new ScoreView(this);
        k.addView(score);
        scoreInfo = Ui.text(this, k, "", 13, Ui.SUB);
        scoreInfo.setGravity(android.view.Gravity.CENTER);
        checkStatus = Ui.text(this, k, "", 13, Ui.SUB);
        checkStatus.setGravity(android.view.Gravity.CENTER);
        checkButton = Ui.button(this, k, "Controlla e ottimizza", true, this::runCheck);

        findings = new LinearLayout(this);
        findings.setOrientation(LinearLayout.VERTICAL);
        col.addView(findings);

        stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        col.addView(stats);

        LinearLayout t = Ui.card(this, col);
        Ui.title(this, t, "Strumenti");
        tool(t, "🧹  Pulizia file", "spazzatura, APK, file grandi e doppi", FilesActivity.class, null);
        tool(t, "🗂  Cache delle app", "trova le app con più cache e svuotala", CacheActivity.class, null);
        tool(t, "📦  App non usate", "disinstalla quello che non apri da mesi", AppsActivity.class, false);
        tool(t, "⚖  App più pesanti", "quanto spazio occupa ogni app", AppsActivity.class, true);
        tool(t, "⚡  Velocità", "animazioni più rapide e consigli", SpeedActivity.class, null);
        tool(t, "🔋  Batteria", "stato, risparmio e app sempre sveglie", BatteryActivity.class, null);

        LinearLayout f = Ui.card(this, col);
        freedText = Ui.text(this, f, "", 14, Ui.TEXT);
        Ui.text(this, f, "Questa app non usa internet: niente pubblicità, niente dati inviati. "
                + "Non cancella mai niente senza chiedertelo.", 12.5f, Ui.SUB);

        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        int last = p.getInt("score", -1);
        score.setScore(last, false);
    }

    private void tool(LinearLayout parent, String name, String sub, Class<?> cls, Boolean bySize) {
        Ui.divider(this, parent);
        LinearLayout r = Ui.row(this, parent);
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Ui.labels(this, r, name, sub);
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(24);
        arrow.setTextColor(Ui.SUB);
        r.addView(arrow);
        r.setOnClickListener(v -> {
            Intent i = new Intent(this, cls);
            if (bySize != null) i.putExtra("bySize", bySize);
            startActivity(i);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        showStats();
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        long when = p.getLong("score_time", 0);
        scoreInfo.setText(when == 0 ? "Fai un controllo per vedere come sta il tuo telefono."
                : "Ultimo controllo: " + Ui.daysAgo(when));
        long freed = p.getLong("freed_total", 0);
        freedText.setText(freed > 0 ? "Spazio liberato finora: " + Ui.size(freed) : "Ancora nessuna pulizia fatta.");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (scanner != null) scanner.cancel();
    }

    private void showStats() {
        stats.removeAllViews();
        LinearLayout k = Ui.card(this, stats);
        Ui.title(this, k, "Il tuo telefono adesso");

        long[] st = Phone.storage();
        int stPct = pct(st[0] - st[1], st[0]);
        Ui.text(this, k, "Memoria: " + Ui.size(st[0] - st[1]) + " usati su " + Ui.size(st[0])
                + " (liberi " + Ui.size(st[1]) + ")", 14, Ui.TEXT);
        Ui.bar(this, k, stPct, Ui.levelColor(stPct));

        long[] ram = Phone.ram(this);
        int ramPct = pct(ram[0] - ram[1], ram[0]);
        Ui.text(this, k, "RAM: " + ramPct + "% in uso su " + Ui.size(ram[0]), 14, Ui.TEXT);
        Ui.bar(this, k, ramPct, ramPct >= 92 ? Ui.WARN : Ui.ACCENT);

        Phone.Battery b = Phone.battery(this);
        Ui.text(this, k, "Batteria: " + b.level + "%" + (b.charging ? " in carica" : "")
                + (Float.isNaN(b.tempC) ? "" : String.format(Locale.ITALY, " · %.0f °C", b.tempC))
                + " · salute " + b.healthText().toLowerCase(Locale.ITALY), 14, Ui.TEXT);
        Ui.bar(this, k, b.level, b.level <= 20 ? Ui.BAD : b.level <= 40 ? Ui.WARN : Ui.GOOD);
    }

    static int pct(long part, long total) {
        return total <= 0 ? 0 : (int) (part * 100 / total);
    }

    // ---------------- controllo completo ----------------

    private void runCheck() {
        if (checking) return;
        checking = true;
        checkButton.setEnabled(false);
        checkButton.setText("Controllo in corso…");
        findings.removeAllViews();
        checkStatus.setText("Inizio…");
        boolean files = Phone.hasFiles(this), usage = Phone.hasUsage(this);

        new Thread(() -> {
            List<Issue> out = new ArrayList<>();
            List<Issue> missing = new ArrayList<>();

            // memoria
            long[] st = Phone.storage();
            int stPct = pct(st[0] - st[1], st[0]);
            if (stPct >= 90)
                out.add(new Issue(25, "Memoria quasi piena (" + stPct + "%)",
                        "Sotto il 10% libero il telefono rallenta molto e le app si bloccano.",
                        "Pulisci", () -> open(FilesActivity.class)));
            else if (stPct >= 80)
                out.add(new Issue(10, "Memoria piena all'" + stPct + "%",
                        "Meglio tenere libero almeno il 15-20%.", "Pulisci", () -> open(FilesActivity.class)));

            // file
            if (files) {
                post("Cerco i file inutili…");
                scanner = new FileScanner(getApplicationContext());
                FileScanner.Result r = scanner.scan((what, n) -> post(n + " file controllati"));
                long junk = r.safeTotal();
                long dup = r.total(FileScanner.DUPLICATE);
                long apk = r.total(FileScanner.APK);
                if (junk >= 500L << 20)
                    out.add(new Issue(10, Ui.size(junk) + " di file inutili",
                            "File temporanei, miniature e APK già installati: si tolgono senza rischi.",
                            "Pulisci", () -> open(FilesActivity.class)));
                else if (junk >= 50L << 20)
                    out.add(new Issue(4, Ui.size(junk) + " di file inutili",
                            "File temporanei, miniature e APK già installati.", "Pulisci",
                            () -> open(FilesActivity.class)));
                if (dup >= 200L << 20)
                    out.add(new Issue(5, Ui.size(dup) + " di file doppi",
                            "Foto, video o documenti salvati più volte.", "Guarda", () -> open(FilesActivity.class)));
                if (apk - (junk - r.total(FileScanner.JUNK)) >= 200L << 20)
                    out.add(new Issue(2, "Pacchetti APK da " + Ui.size(apk),
                            "File di installazione rimasti nei download.", "Guarda", () -> open(FilesActivity.class)));
            } else {
                missing.add(new Issue(0, "Controllo dei file non fatto",
                        "Concedi l'accesso ai file per cercare spazzatura, doppi e file grandi.",
                        "Concedi", () -> Phone.askFiles(this)));
            }

            // app
            if (usage) {
                post("Guardo le app…");
                List<AppData.App> apps = AppData.load(getApplicationContext(), false);
                long cache = AppData.totalCache(apps);
                int unused = AppData.countUnused(apps);
                if (cache >= 2L << 30)
                    out.add(new Issue(10, Ui.size(cache) + " di cache nelle app",
                            "Svuotarla libera spazio e non cancella i tuoi dati.", "Svuota",
                            () -> open(CacheActivity.class)));
                else if (cache >= 500L << 20)
                    out.add(new Issue(5, Ui.size(cache) + " di cache nelle app",
                            "Svuotarla libera spazio e non cancella i tuoi dati.", "Svuota",
                            () -> open(CacheActivity.class)));
                if (unused >= 5)
                    out.add(new Issue(10, unused + " app che non usi da più di un mese",
                            "Occupano spazio e possono girare in background.", "Guarda",
                            () -> open(AppsActivity.class)));
                else if (unused >= 1)
                    out.add(new Issue(3, unused + (unused == 1 ? " app che non usi" : " app che non usi")
                            + " da più di un mese", "Se non ti serve, disinstallala.", "Guarda",
                            () -> open(AppsActivity.class)));
            } else {
                missing.add(new Issue(0, "Controllo delle app non fatto",
                        "Concedi l'accesso ai dati di utilizzo per vedere cache e app non usate.",
                        "Concedi", () -> Phone.askUsage(this)));
            }

            // velocita'
            float anim = Phone.animScale(this);
            if (anim >= 1f)
                out.add(new Issue(5, "Animazioni a velocità normale",
                        "A 0,5x il telefono sembra molto più scattante.", "Velocizza",
                        () -> open(SpeedActivity.class)));
            long h = Phone.uptimeHours();
            if (h > 24 * 7)
                out.add(new Issue(5, "Acceso da " + (h / 24) + " giorni senza riavvio",
                        "Un riavvio libera la memoria e chiude i processi rimasti appesi.", "Come",
                        () -> open(SpeedActivity.class)));

            // batteria
            Phone.Battery b = Phone.battery(this);
            if (b.healthBad())
                out.add(new Issue(10, "Batteria: " + b.healthText().toLowerCase(Locale.ITALY),
                        "Android segnala un problema alla batteria.", "Dettagli", () -> open(BatteryActivity.class)));
            if (!Float.isNaN(b.tempC) && b.tempC >= 42)
                out.add(new Issue(5, String.format(Locale.ITALY, "Batteria calda (%.0f °C)", b.tempC),
                        "Il caldo la rovina: toglila dal sole e dalla custodia.", "Dettagli",
                        () -> open(BatteryActivity.class)));
            int timeout = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 30_000);
            if (timeout > 120_000)
                out.add(new Issue(4, "Lo schermo si spegne dopo " + BatteryActivity.timeoutName(timeout),
                        "È la cosa che consuma più batteria: 30 secondi bastano.", "Cambia",
                        () -> open(BatteryActivity.class)));

            int s = 100;
            for (Issue i : out) s -= i.penalty;
            int fs = Math.max(5, s);
            ui.post(() -> {
                checking = false;
                if (isFinishing() || isDestroyed()) return;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putInt("score", fs).putLong("score_time", System.currentTimeMillis()).apply();
                score.setScore(fs, true);
                scoreInfo.setText("Ultimo controllo: adesso");
                checkStatus.setText(missing.isEmpty() ? "" : "Controllo parziale: mancano dei permessi.");
                checkButton.setEnabled(true);
                checkButton.setText("Controlla di nuovo");
                showFindings(out, missing);
                showStats();
            });
        }, "controllo").start();
    }

    private void post(String s) {
        ui.post(() -> checkStatus.setText(s));
    }

    private void open(Class<?> cls) {
        startActivity(new Intent(this, cls));
    }

    private void showFindings(List<Issue> out, List<Issue> missing) {
        findings.removeAllViews();
        out.sort((a, b) -> Integer.compare(b.penalty, a.penalty));
        LinearLayout k = Ui.card(this, findings);
        Ui.title(this, k, out.isEmpty() ? "Tutto a posto ✓" : "Cosa puoi migliorare");
        if (out.isEmpty()) Ui.text(this, k, "Non ho trovato niente da sistemare.", 14, Ui.SUB);
        for (Issue i : out) issueRow(k, i, i.penalty >= 10 ? Ui.BAD : i.penalty >= 5 ? Ui.WARN : Ui.SUB);
        for (Issue i : missing) issueRow(k, i, Ui.ACCENT);
    }

    private void issueRow(LinearLayout k, Issue i, int color) {
        Ui.divider(this, k);
        LinearLayout r = Ui.row(this, k);
        TextView dot = new TextView(this);
        dot.setText("●");
        dot.setTextColor(color);
        dot.setPadding(0, 0, Ui.dp(this, 10), 0);
        r.addView(dot);
        Ui.labels(this, r, i.title, i.detail);
        ((TextView) ((LinearLayout) r.getChildAt(1)).getChildAt(0)).setSingleLine(false);
        Ui.smallButton(this, r, i.action, i.fix);
    }
}
