package com.ottimizza.telefono;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;

import java.util.Locale;

/** Velocita': animazioni piu' corte e consigli onesti su cosa aiuta davvero. */
public class SpeedActivity extends Activity {

    static final String ADB_CMD = "adb shell pm grant com.ottimizza.telefono android.permission.WRITE_SECURE_SETTINGS";
    private static final String[] KEYS = {
            Settings.Global.WINDOW_ANIMATION_SCALE,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            Settings.Global.ANIMATOR_DURATION_SCALE,
    };

    private LinearLayout col;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        col = Ui.page(this, "Velocità", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        while (col.getChildCount() > 1) col.removeViewAt(1);

        // ---- animazioni ----
        LinearLayout k = Ui.card(this, col);
        float cur = Phone.animScale(this);
        Ui.title(this, k, "Animazioni");
        Ui.text(this, k, "Ogni volta che apri un'app o cambi schermata il telefono mostra un'animazione. "
                + "Accorciarle fa sembrare tutto subito più veloce, su qualsiasi telefono.", 13, Ui.SUB);
        Ui.text(this, k, "Adesso: " + scaleName(cur), 15, cur > 0.5f ? Ui.WARN : Ui.GOOD);

        if (Phone.hasSecureSettings(this)) {
            Ui.button(this, k, "Veloci (0,5x) — consigliato", cur != 0.5f, () -> setScale(0.5f));
            Ui.button(this, k, "Spente (il più veloce)", false, () -> setScale(0f));
            Ui.button(this, k, "Normali (1x)", false, () -> setScale(1f));
        } else {
            Ui.text(this, k, "Android non lascia cambiare le animazioni alle app normali. Hai due strade:", 14, Ui.TEXT);
            Ui.title(this, k, "A. Una volta sola dal PC (poi si fa con un tocco)");
            Ui.text(this, k, "Col telefono collegato al PC e il Debug USB attivo (lo stesso che usi per "
                    + "il bot), scrivi nel Prompt dei comandi:\n\n" + ADB_CMD, 13, Ui.SUB);
            Ui.button(this, k, "Copia il comando", false, () -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("adb", ADB_CMD));
                Ui.toast(this, "Comando copiato");
            });
            Ui.title(this, k, "B. A mano, dalle Opzioni sviluppatore");
            Ui.text(this, k, "1. Impostazioni → Info telefono → tocca 7 volte \"Numero build\".\n"
                    + "2. Apri Opzioni sviluppatore e cerca la sezione \"Disegno\".\n"
                    + "3. Metti a 0,5x: Scala animazione finestra, Scala animazione transizione, "
                    + "Scala durata animatore.", 13, Ui.SUB);
            Ui.button(this, k, "Apri Opzioni sviluppatore", true, () -> Ui.open(this,
                    new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                    new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)));
        }

        // ---- riavvio ----
        LinearLayout r = Ui.card(this, col);
        long h = Phone.uptimeHours();
        Ui.title(this, r, "Riavvio");
        Ui.text(this, r, "Il telefono è acceso da " + (h >= 48 ? (h / 24) + " giorni" : h + " ore") + ".", 15,
                h > 24 * 7 ? Ui.WARN : Ui.GOOD);
        Ui.text(this, r, h > 24 * 7
                ? "Riavvialo: chiude i processi rimasti appesi e libera la memoria meglio di qualsiasi \"booster\". "
                + "Tieni premuto il tasto di accensione → Riavvia."
                : "Bene. Un riavvio a settimana basta.", 13, Ui.SUB);

        // ---- consigli ----
        LinearLayout t = Ui.card(this, col);
        Ui.title(this, t, "Cosa aiuta davvero (e cosa no)");
        Ui.text(this, t,
                "✓ Tenere libero almeno il 15% della memoria: quando è piena il telefono rallenta molto.\n\n"
                        + "✓ Disinstallare le app che non usi: meno app = meno roba che gira in background.\n\n"
                        + "✓ Aggiornare Android e le app (Play Store → profilo → Gestisci app e dispositivo).\n\n"
                        + "✓ Togliere sfondi animati e widget che si aggiornano spesso.\n\n"
                        + "✗ \"Chiudere tutte le app\" dal multitasking o con i \"RAM booster\": Android usa la RAM "
                        + "libera per tenere le app pronte. Se le chiudi, dopo le deve ricaricare da zero: "
                        + "ci mette di più e consuma più batteria. Per questo questa app non lo fa.", 13, Ui.SUB);
        Ui.button(this, t, "Cerca aggiornamenti di sistema", false, () -> Ui.open(this,
                new Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
                new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)));
    }

    private void setScale(float v) {
        try {
            for (String key : KEYS) Settings.Global.putFloat(getContentResolver(), key, v);
            Ui.toast(this, "Animazioni: " + scaleName(v));
        } catch (Exception e) {
            Ui.toast(this, "Non riesco a cambiarle: " + e.getMessage());
        }
        show();
    }

    static String scaleName(float v) {
        if (v == 0f) return "spente";
        if (v == 1f) return "normali (1x)";
        return String.format(Locale.ITALY, "%.1fx", v).replace(".0x", "x");
    }
}
