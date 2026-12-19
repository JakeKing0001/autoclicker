package com.ottimizza.telefono;

import android.app.Activity;
import android.media.MediaScannerConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pulizia dei file: spazzatura, APK, file grandi, download vecchi, doppi, cartelle vuote. */
public class FilesActivity extends Activity {

    private static final int MAX_ROWS = 150;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout col, bar;
    private TextView barText;
    private Button barButton;
    private FileScanner scanner;
    private FileScanner.Result result;
    private final List<Runnable> refreshChecks = new ArrayList<>();
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "Pulizia file", true);
        bar = Ui.bottomBar(this, col);
        barText = Ui.text(this, bar, "", 14, Ui.SUB);
        barButton = Ui.button(this, bar, "Analizza la memoria", true, this::onBarButton);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (busy) return;
        if (!Phone.hasFiles(this)) {
            showPermission();
        } else if (result == null) {
            FileScanner.Result r = FileScanner.last;
            if (r != null && System.currentTimeMillis() - FileScanner.lastTime < 5 * 60_000L) {
                scanner = new FileScanner(getApplicationContext());
                result = r;
                showResult();
            } else {
                startScan();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (scanner != null) scanner.cancel();
    }

    private void clear() {
        while (col.getChildCount() > 1) col.removeViewAt(1);
        refreshChecks.clear();
    }

    private void showPermission() {
        clear();
        LinearLayout k = Ui.card(this, col);
        Ui.title(this, k, "Serve il permesso per i file");
        Ui.text(this, k, "Per trovare i file inutili l'app deve poter guardare nella memoria del telefono. "
                + "Nella prossima schermata attiva \"Consenti la gestione di tutti i file\".\n\n"
                + "L'app non ha accesso a internet: i tuoi file non escono mai dal telefono, "
                + "e non cancella niente senza che tu lo confermi.", 14, Ui.SUB);
        Ui.button(this, k, "Concedi il permesso", true, () -> Phone.askFiles(this));
        barText.setText("");
        barButton.setVisibility(android.view.View.GONE);
    }

    private void onBarButton() {
        if (busy) return;
        if (result == null) startScan();
        else deleteSelected();
    }

    private void startScan() {
        busy = true;
        result = null;
        clear();
        barButton.setVisibility(android.view.View.VISIBLE);
        barButton.setEnabled(false);
        barButton.setText("Analisi in corso…");
        LinearLayout k = Ui.card(this, col);
        Ui.title(this, k, "Sto guardando la memoria…");
        TextView status = Ui.text(this, k, "", 13, Ui.SUB);
        Ui.spinner(this, k);
        barText.setText("");

        scanner = new FileScanner(getApplicationContext());
        new Thread(() -> {
            FileScanner.Result r = scanner.scan((what, n) ->
                    ui.post(() -> status.setText(n + " file controllati\n" + what)));
            ui.post(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                result = r;
                showResult();
            });
        }, "scansione").start();
    }

    private void showResult() {
        clear();
        barButton.setVisibility(android.view.View.VISIBLE);
        barButton.setEnabled(true);
        LinearLayout sum = Ui.card(this, col);
        long all = 0;
        for (int c = 0; c < FileScanner.CAT_NAMES.length; c++) all += result.total(c);
        Ui.title(this, sum, "Analisi finita");
        Ui.text(this, sum, result.filesSeen + " file controllati in "
                + Math.max(1, result.scanMs / 1000) + " s. Trovati " + Ui.size(all)
                + " che potresti togliere.\nHo già selezionato solo quelli sicuri: controlla le altre categorie "
                + "e scegli tu.", 14, Ui.SUB);
        Ui.button(this, sum, "Analizza di nuovo", false, this::startScan);

        boolean any = false;
        for (int c = 0; c < FileScanner.CAT_NAMES.length; c++) {
            if (!result.cats.get(c).isEmpty()) {
                category(c);
                any = true;
            }
        }
        if (!any) {
            LinearLayout k = Ui.card(this, col);
            Ui.title(this, k, "Tutto pulito ✓");
            Ui.text(this, k, "Non ho trovato file inutili.", 14, Ui.SUB);
        }
        updateBar();
    }

    private void category(int c) {
        List<FileScanner.Item> items = result.cats.get(c);
        LinearLayout k = Ui.card(this, col);
        LinearLayout head = Ui.row(this, k);
        int count = 0;
        for (FileScanner.Item it : items) if (!it.keep) count++;
        Ui.labels(this, head, FileScanner.CAT_NAMES[c], count + (count == 1 ? " elemento · " : " elementi · ")
                + Ui.size(result.total(c)));
        Ui.smallButton(this, head, "Tutti/nessuno", () -> {
            boolean anyOff = false;
            for (FileScanner.Item it : items) if (!it.keep && !it.checked) anyOff = true;
            for (FileScanner.Item it : items) if (!it.keep) it.checked = anyOff;
            for (Runnable r : refreshChecks) r.run();
            updateBar();
        });
        Ui.text(this, k, FileScanner.CAT_HELP[c], 13, Ui.SUB);

        boolean[] expanded = {items.size() <= 6};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        k.addView(list);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.removeAllViews();
            int shown = Math.min(items.size(), expanded[0] ? MAX_ROWS : 6);
            for (int i = 0; i < shown; i++) row(list, items.get(i));
            if (items.size() > shown) {
                if (!expanded[0]) {
                    Ui.button(this, list, "Mostra tutti (" + items.size() + ")", false, () -> {
                        expanded[0] = true;
                        fill[0].run();
                    });
                } else {
                    Ui.text(this, list, "…e altri " + (items.size() - shown)
                            + " (inclusi in \"Tutti/nessuno\")", 13, Ui.SUB);
                }
            }
        };
        fill[0].run();
    }

    private void row(LinearLayout list, FileScanner.Item it) {
        Ui.divider(this, list);
        LinearLayout r = Ui.row(this, list);
        CheckBox cb = Ui.check(this, r, it.checked);
        if (it.keep) {
            cb.setEnabled(false);
            cb.setChecked(false);
        }
        cb.setOnCheckedChangeListener((v, on) -> {
            it.checked = on;
            updateBar();
        });
        refreshChecks.add(() -> {
            if (!it.keep && cb.isChecked() != it.checked) cb.setChecked(it.checked);
        });
        String name = it.cat == FileScanner.EMPTY_DIR ? it.file.getName() + "/" : it.file.getName();
        StringBuilder sub = new StringBuilder();
        if (it.cat != FileScanner.EMPTY_DIR) sub.append(Ui.size(it.size)).append(" · ");
        sub.append(scanner.shortPath(it.file.getParentFile() == null ? it.file : it.file.getParentFile()));
        if (it.note != null) sub.append("\n").append(it.note);
        Ui.labels(this, r, name, sub);
        r.setOnClickListener(v -> {
            if (!it.keep) cb.setChecked(!cb.isChecked());
        });
    }

    /** File selezionati (senza ripetizioni: un file puo' stare in due categorie). */
    private List<FileScanner.Item> selected() {
        List<FileScanner.Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (List<FileScanner.Item> l : result.cats)
            for (FileScanner.Item it : l)
                if (it.checked && !it.keep && seen.add(it.file.getPath())) out.add(it);
        return out;
    }

    private void updateBar() {
        if (result == null) return;
        List<FileScanner.Item> sel = selected();
        long tot = 0;
        for (FileScanner.Item it : sel) tot += it.size;
        barText.setText(sel.isEmpty() ? "Niente selezionato"
                : sel.size() + " selezionati · " + Ui.size(tot));
        barButton.setText(sel.isEmpty() ? "Seleziona cosa cancellare" : "Cancella " + Ui.size(tot));
        barButton.setEnabled(!sel.isEmpty());
    }

    private void deleteSelected() {
        List<FileScanner.Item> sel = selected();
        if (sel.isEmpty()) return;
        long tot = 0;
        boolean risky = false;
        for (FileScanner.Item it : sel) {
            tot += it.size;
            if (it.cat == FileScanner.LARGE || it.cat == FileScanner.OLD_DOWNLOAD) risky = true;
        }
        String msg = "Cancello " + sel.size() + " elementi e libero " + Ui.size(tot) + ".\n"
                + (risky ? "\nAttenzione: hai scelto anche file grandi o download: non si possono recuperare."
                : "\nNon si possono recuperare.");
        Ui.confirm(this, "Cancellare?", msg, "Cancella", () -> doDelete(sel));
    }

    private void doDelete(List<FileScanner.Item> sel) {
        busy = true;
        barButton.setEnabled(false);
        barButton.setText("Cancello…");
        new Thread(() -> {
            long freed = 0;
            int ok = 0, fail = 0;
            List<String> paths = new ArrayList<>();
            // prima i file, poi le cartelle vuote (che magari lo diventano adesso)
            sel.sort((a, b) -> Boolean.compare(a.file.isDirectory(), b.file.isDirectory()));
            for (FileScanner.Item it : sel) {
                File f = it.file;
                if (f.delete() || !f.exists()) {
                    ok++;
                    freed += it.size;
                    paths.add(f.getPath());
                } else {
                    fail++;
                }
            }
            if (!paths.isEmpty())
                MediaScannerConnection.scanFile(getApplicationContext(), paths.toArray(new String[0]), null, null);
            long fFreed = freed;
            int fOk = ok, fFail = fail;
            Set<String> gone = new HashSet<>(paths);
            ui.post(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                for (List<FileScanner.Item> l : result.cats) l.removeIf(it -> gone.contains(it.file.getPath()));
                // un gruppo di doppi con una sola copia rimasta non e' piu' un gruppo
                cleanDuplicateGroups();
                FileScanner.last = null;
                Ui.toast(this, "Liberati " + Ui.size(fFreed) + " (" + fOk + " elementi)"
                        + (fFail > 0 ? ", " + fFail + " non cancellabili" : ""));
                getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                        .putLong("freed_total", getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                                .getLong("freed_total", 0) + fFreed).apply();
                showResult();
            });
        }, "cancella").start();
    }

    private void cleanDuplicateGroups() {
        List<FileScanner.Item> d = result.cats.get(FileScanner.DUPLICATE);
        java.util.Map<Integer, Integer> n = new java.util.HashMap<>();
        for (FileScanner.Item it : d) n.merge(it.group, 1, Integer::sum);
        d.removeIf(it -> n.get(it.group) < 2);
    }
}
