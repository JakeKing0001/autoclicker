package com.ottimizza.telefono;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.provider.Settings;

/** Legge lo stato del telefono e controlla i permessi. */
final class Phone {

    private Phone() {}

    // ---------- Memoria RAM ----------

    static long[] ram(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return new long[]{mi.totalMem, mi.availMem};
    }

    // ---------- Archiviazione ----------

    static long[] storage() {
        StatFs s = new StatFs(Environment.getDataDirectory().getPath());
        return new long[]{s.getTotalBytes(), s.getAvailableBytes()};
    }

    // ---------- Batteria ----------

    static final class Battery {
        int level = -1;          // %
        float tempC = Float.NaN; // gradi
        int voltageMv;
        int health;
        boolean charging;
        int plugged;
        String technology;
        int cycles = -1;         // Android 14+
        int currentMa = Integer.MIN_VALUE;

        String healthText() {
            switch (health) {
                case BatteryManager.BATTERY_HEALTH_GOOD: return "Buona";
                case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Surriscaldata";
                case BatteryManager.BATTERY_HEALTH_DEAD: return "Esaurita";
                case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Tensione troppo alta";
                case BatteryManager.BATTERY_HEALTH_COLD: return "Troppo fredda";
                case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Guasto";
                default: return "Non indicata";
            }
        }

        boolean healthBad() {
            return health != BatteryManager.BATTERY_HEALTH_GOOD
                    && health != BatteryManager.BATTERY_HEALTH_UNKNOWN;
        }

        String plugText() {
            switch (plugged) {
                case BatteryManager.BATTERY_PLUGGED_AC: return "caricabatterie";
                case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
                case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "wireless";
                default: return "";
            }
        }
    }

    static Battery battery(Context c) {
        Battery b = new Battery();
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) {
            int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (lvl >= 0 && scale > 0) b.level = lvl * 100 / scale;
            int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (t != Integer.MIN_VALUE) b.tempC = t / 10f;
            b.voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            b.health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
            int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            b.charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
            b.plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            b.technology = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            if (Build.VERSION.SDK_INT >= 34) b.cycles = i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
        }
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            int ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (ua != Integer.MIN_VALUE && ua != 0) {
                // alcuni telefoni danno mA invece di microA
                b.currentMa = Math.abs(ua) > 20_000 ? ua / 1000 : ua;
            }
        }
        return b;
    }

    static long uptimeHours() {
        return android.os.SystemClock.elapsedRealtime() / 3_600_000L;
    }

    // ---------- Permessi ----------

    static boolean hasFiles(Context c) {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    static void askFiles(Activity a) {
        if (Build.VERSION.SDK_INT >= 30) {
            Ui.open(a,
                    new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + a.getPackageName())),
                    new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        } else {
            a.requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
    }

    @SuppressWarnings("deprecation")
    static boolean hasUsage(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int mode = Build.VERSION.SDK_INT >= 29
                ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        if (mode == AppOpsManager.MODE_DEFAULT)
            return c.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED;
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    static void askUsage(Activity a) {
        Ui.toast(a, "Cerca \"Ottimizza Telefono\" e attiva l'accesso");
        Ui.open(a,
                new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + a.getPackageName())),
                new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }

    static boolean hasWriteSettings(Context c) {
        return Settings.System.canWrite(c);
    }

    static void askWriteSettings(Activity a) {
        Ui.open(a, new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.getPackageName())));
    }

    /** Permesso per le animazioni: si concede solo via ADB. */
    static boolean hasSecureSettings(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    static float animScale(Context c) {
        try {
            return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception e) {
            return 1f;
        }
    }
}
