package com.ottimizza.telefono;

import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.os.storage.StorageManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Elenco delle app installate con spazio occupato, cache e ultimo utilizzo. */
final class AppData {

    static final long UNUSED_MS = 30L * 86_400_000L;

    static final class App {
        String pkg;
        String label;
        boolean system;
        long appBytes, dataBytes, cacheBytes;
        long lastUsed;      // 0 = mai (nel periodo che Android ricorda)
        long installed;
        Drawable icon;

        long total() {
            return appBytes + dataBytes + cacheBytes;
        }

        boolean unused(long now) {
            return !system && now - installed > UNUSED_MS && now - lastUsed > UNUSED_MS;
        }
    }

    private AppData() {}

    /** Da chiamare fuori dal thread dell'interfaccia: puo' durare qualche secondo. */
    static List<App> load(Context c, boolean withIcons) {
        PackageManager pm = c.getPackageManager();
        StorageStatsManager ssm = (StorageStatsManager) c.getSystemService(Context.STORAGE_STATS_SERVICE);
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UserHandle me = Process.myUserHandle();
        long now = System.currentTimeMillis();

        Map<String, UsageStats> usage = null;
        try {
            usage = usm.queryAndAggregateUsageStats(now - 365L * 86_400_000L, now);
        } catch (Exception ignored) {
        }

        List<App> out = new ArrayList<>();
        for (PackageInfo pi : pm.getInstalledPackages(0)) {
            ApplicationInfo ai = pi.applicationInfo;
            if (ai == null || pi.packageName.equals(c.getPackageName())) continue;
            App a = new App();
            a.pkg = pi.packageName;
            a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            // le app di sistema senza icona nel menu non interessano
            if (a.system && pm.getLaunchIntentForPackage(a.pkg) == null) continue;
            a.label = String.valueOf(ai.loadLabel(pm));
            a.installed = pi.firstInstallTime;
            if (withIcons) {
                try {
                    a.icon = ai.loadIcon(pm);
                } catch (Exception ignored) {
                }
            }
            try {
                StorageStats st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, a.pkg, me);
                a.appBytes = st.getAppBytes();
                a.cacheBytes = st.getCacheBytes();
                a.dataBytes = Math.max(0, st.getDataBytes() - a.cacheBytes); // getDataBytes include la cache
            } catch (Exception ignored) {
            }
            if (usage != null) {
                UsageStats u = usage.get(a.pkg);
                if (u != null) {
                    a.lastUsed = u.getLastTimeUsed();
                    if (android.os.Build.VERSION.SDK_INT >= 29)
                        a.lastUsed = Math.max(a.lastUsed, u.getLastTimeVisible());
                }
            }
            out.add(a);
        }
        return out;
    }

    static long totalCache(List<App> apps) {
        long t = 0;
        for (App a : apps) t += a.cacheBytes;
        return t;
    }

    static int countUnused(List<App> apps) {
        long now = System.currentTimeMillis();
        int n = 0;
        for (App a : apps) if (a.unused(now)) n++;
        return n;
    }

    static boolean isInstalled(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
