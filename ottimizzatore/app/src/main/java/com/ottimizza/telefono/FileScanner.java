package com.ottimizza.telefono;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Environment;

import java.io.File;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cerca nella memoria del telefono i file che si possono togliere.
 * Non cancella niente: prepara solo le liste, la scelta la fa l'utente.
 */
final class FileScanner {

    static final int JUNK = 0, APK = 1, LARGE = 2, OLD_DOWNLOAD = 3, DUPLICATE = 4, EMPTY_DIR = 5;
    static final String[] CAT_NAMES = {
            "File temporanei e miniature",
            "Pacchetti di installazione (APK)",
            "File grandi (oltre 100 MB)",
            "Download vecchi (oltre 90 giorni)",
            "File doppi",
            "Cartelle vuote",
    };
    static final String[] CAT_HELP = {
            "File .tmp, .log e miniature della galleria: il telefono li rifà se servono.",
            "Servono solo per installare un'app: se è già installata si possono cancellare.",
            "Video e file pesanti: guarda bene prima di cancellarli.",
            "File scaricati e mai più toccati da almeno 3 mesi.",
            "Copie identiche dello stesso file. Una copia di ogni gruppo resta sempre.",
            "Cartelle senza niente dentro.",
    };
    /** Categorie selezionate in automatico (quelle senza rischi). */
    static final boolean[] CAT_AUTO = {true, false, false, false, false, true};

    static final long LARGE_MIN = 100L * 1024 * 1024;
    static final long DUP_MIN = 256L * 1024;
    static final long OLD_MS = 90L * 86_400_000L;

    static final class Item {
        final File file;
        final long size;
        final int cat;
        String note;
        int group = -1;          // per i doppi: gruppo di copie
        boolean keep;            // la copia che resta
        boolean checked;

        Item(File f, long size, int cat) {
            this.file = f;
            this.size = size;
            this.cat = cat;
        }
    }

    static final class Result {
        final List<List<Item>> cats = new ArrayList<>();
        int filesSeen;
        long scanMs;

        Result() {
            for (int i = 0; i < CAT_NAMES.length; i++) cats.add(new ArrayList<>());
        }

        long total(int cat) {
            long t = 0;
            for (Item it : cats.get(cat)) if (!it.keep) t += it.size;
            return t;
        }

        /** Spazio liberabile "sicuro" (spazzatura + APK gia' installati). */
        long safeTotal() {
            long t = total(JUNK);
            for (Item it : cats.get(APK)) if (it.checked) t += it.size;
            return t;
        }
    }

    interface Progress {
        void update(String what, int files);
    }

    private static final Set<String> JUNK_EXT = new HashSet<>(Arrays.asList(
            "tmp", "temp", "log", "dmp", "chk", "thumb"));
    /** File di servizio di Android: non si toccano mai. */
    private static final Set<String> KEEP_NAMES = new HashSet<>(Arrays.asList(".nomedia", ".database_uuid"));
    /** Download interrotti: spazzatura solo se fermi da almeno un giorno. */
    private static final Set<String> PARTIAL_EXT = new HashSet<>(Arrays.asList("part", "crdownload", "partial"));
    private static final Set<String> JUNK_DIRS = new HashSet<>(Arrays.asList(
            ".thumbnails", ".thumbs", ".cache", ".tmp", ".temp", "lost.dir"));
    /** Cartelle di sistema che non vanno toccate (neanche se vuote). */
    private static final Set<String> PROTECTED_TOP = new HashSet<>(Arrays.asList(
            "android", "dcim", "download", "pictures", "music", "movies", "documents", "alarms",
            "notifications", "ringtones", "podcasts", "audiobooks", "recordings", "screenshots"));

    /** Ultima analisi completa (la riusa la schermata dei file se e' recente). */
    static volatile Result last;
    static volatile long lastTime;

    private final Context ctx;
    private final File root;
    private volatile boolean cancelled;

    FileScanner(Context ctx) {
        this.ctx = ctx;
        this.root = Environment.getExternalStorageDirectory();
    }

    void cancel() {
        cancelled = true;
    }

    Result scan(Progress p) {
        long t0 = System.currentTimeMillis();
        Result r = new Result();
        Map<Long, List<File>> bySize = new HashMap<>();
        File download = new File(root, Environment.DIRECTORY_DOWNLOADS);
        long now = System.currentTimeMillis();

        ArrayDeque<File[]> stack = new ArrayDeque<>(); // {dir, inJunkDir?}
        stack.push(new File[]{root, null});
        List<File> dirs = new ArrayList<>();
        while (!stack.isEmpty() && !cancelled) {
            File[] e = stack.pop();
            File dir = e[0];
            boolean inJunk = e[1] != null;
            String rel = rel(dir);
            // Android/data e Android/obb: dati delle app, non si toccano
            if (rel.equals("android/data") || rel.equals("android/obb") || rel.equals("android/media")) continue;
            File[] list = dir.listFiles();
            if (list == null) continue;
            if (dir != root) dirs.add(dir);
            for (File f : list) {
                if (cancelled) break;
                if (isLink(f)) continue;
                if (f.isDirectory()) {
                    boolean junkDir = inJunk || JUNK_DIRS.contains(f.getName().toLowerCase(Locale.ROOT));
                    stack.push(new File[]{f, junkDir ? f : null});
                    continue;
                }
                r.filesSeen++;
                if (r.filesSeen % 250 == 0 && p != null) p.update(rel(dir), r.filesSeen);
                long len = f.length();
                String name = f.getName().toLowerCase(Locale.ROOT);
                if (KEEP_NAMES.contains(name)) continue;
                String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";

                boolean stalePartial = PARTIAL_EXT.contains(ext) && now - f.lastModified() > 86_400_000L;
                boolean junk = inJunk || stalePartial || JUNK_EXT.contains(ext) || name.startsWith("thumbdata");
                if (junk) {
                    add(r, new Item(f, len, JUNK));
                } else if (ext.equals("apk")) {
                    Item it = new Item(f, len, APK);
                    describeApk(it);
                    add(r, it);
                } else if (len >= LARGE_MIN) {
                    add(r, new Item(f, len, LARGE));
                } else if (isInside(f, download) && now - f.lastModified() > OLD_MS) {
                    Item it = new Item(f, len, OLD_DOWNLOAD);
                    it.note = "modificato " + Ui.daysAgo(f.lastModified());
                    add(r, it);
                }
                if (len >= DUP_MIN && !junk && !ext.equals("apk")) {
                    bySize.computeIfAbsent(len, k -> new ArrayList<>()).add(f);
                }
            }
        }

        // cartelle vuote (dalla piu' profonda)
        for (int i = dirs.size() - 1; i >= 0 && !cancelled; i--) {
            File d = dirs.get(i);
            String[] in = d.list();
            if (in != null && in.length == 0 && !isProtected(d)) add(r, new Item(d, 0, EMPTY_DIR));
        }

        findDuplicates(r, bySize, p);
        // un file doppio compare solo tra i doppi (cosi' l'originale non si cancella per sbaglio)
        Set<String> dup = new HashSet<>();
        for (Item it : r.cats.get(DUPLICATE)) dup.add(it.file.getPath());
        r.cats.get(LARGE).removeIf(it -> dup.contains(it.file.getPath()));
        r.cats.get(OLD_DOWNLOAD).removeIf(it -> dup.contains(it.file.getPath()));
        for (List<Item> l : r.cats) l.sort((a, b) -> Long.compare(b.size, a.size));
        r.scanMs = System.currentTimeMillis() - t0;
        if (!cancelled) {
            last = r;
            lastTime = System.currentTimeMillis();
        }
        return r;
    }

    private void add(Result r, Item it) {
        if (it.cat == APK) it.checked = it.note != null && it.note.startsWith("già installata");
        else it.checked = CAT_AUTO[it.cat];
        r.cats.get(it.cat).add(it);
    }

    private void describeApk(Item it) {
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageArchiveInfo(it.file.getPath(), 0);
            if (pi == null) {
                it.note = "pacchetto non leggibile";
                return;
            }
            String label = pi.packageName;
            if (pi.applicationInfo != null) {
                pi.applicationInfo.sourceDir = it.file.getPath();
                pi.applicationInfo.publicSourceDir = it.file.getPath();
                label = String.valueOf(pi.applicationInfo.loadLabel(pm));
            }
            try {
                PackageInfo inst = pm.getPackageInfo(pi.packageName, 0);
                it.note = (inst.getLongVersionCode() >= pi.getLongVersionCode()
                        ? "già installata: " : "versione più nuova di quella installata: ") + label;
            } catch (PackageManager.NameNotFoundException e) {
                it.note = "non installata: " + label;
            }
        } catch (Exception e) {
            it.note = null;
        }
    }

    private void findDuplicates(Result r, Map<Long, List<File>> bySize, Progress p) {
        int group = 0;
        int done = 0;
        for (Map.Entry<Long, List<File>> e : bySize.entrySet()) {
            if (cancelled) return;
            List<File> same = e.getValue();
            if (same.size() < 2) continue;
            Map<String, List<File>> byHash = new HashMap<>();
            for (File f : same) {
                String h = hash(f, e.getKey());
                if (h != null) byHash.computeIfAbsent(h, k -> new ArrayList<>()).add(f);
                if (++done % 20 == 0 && p != null) p.update("confronto i file doppi", done);
            }
            for (List<File> copies : byHash.values()) {
                if (copies.size() < 2) continue;
                // resta quella che sembra l'originale: nome senza "(1)"/"copia", fuori dai download,
                // a parita' la piu' vecchia
                copies.sort((a, b) -> {
                    int c = Integer.compare(copyScore(a), copyScore(b));
                    return c != 0 ? c : Long.compare(a.lastModified(), b.lastModified());
                });
                for (int i = 0; i < copies.size(); i++) {
                    Item it = new Item(copies.get(i), e.getKey(), DUPLICATE);
                    it.group = group;
                    it.keep = i == 0;
                    it.note = it.keep ? "originale (resta)" : "copia di " + copies.get(0).getName();
                    it.checked = false;
                    r.cats.get(DUPLICATE).add(it);
                }
                group++;
            }
        }
        // i doppi restano raggruppati: ordina per gruppo
        r.cats.get(DUPLICATE).sort((a, b) -> a.group != b.group ? Integer.compare(a.group, b.group)
                : Boolean.compare(b.keep, a.keep));
    }

    private static final java.util.regex.Pattern COPY_NAME = java.util.regex.Pattern.compile(
            "(\\(\\d+\\)|cop(y|ia)|dup)", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Piu' e' alto, piu' il file sembra una copia. */
    private int copyScore(File f) {
        String n = f.getName();
        int dot = n.lastIndexOf('.');
        String base = dot > 0 ? n.substring(0, dot) : n;
        int s = 0;
        if (COPY_NAME.matcher(base).find()) s += 2;
        String r = rel(f);
        if (r.startsWith("download/") || r.contains("/sent/") || r.contains("copia") || r.contains("copy")) s += 1;
        return s;
    }

    /** Impronta del file: intero se piccolo, altrimenti inizio + meta' + fine (con la stessa dimensione). */
    private static String hash(File f, long len) {
        final int CHUNK = 1024 * 1024;
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[64 * 1024];
            if (len <= 8L * CHUNK) {
                int n;
                while ((n = raf.read(buf)) > 0) md.update(buf, 0, n);
            } else {
                for (long pos : new long[]{0, len / 2 - CHUNK / 2, len - CHUNK}) {
                    raf.seek(pos);
                    int left = CHUNK;
                    while (left > 0) {
                        int n = raf.read(buf, 0, Math.min(buf.length, left));
                        if (n <= 0) break;
                        md.update(buf, 0, n);
                        left -= n;
                    }
                }
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private String rel(File f) {
        String rp = root.getPath();
        String p = f.getPath();
        if (p.equals(rp)) return "";
        return (p.startsWith(rp + "/") ? p.substring(rp.length() + 1) : p).toLowerCase(Locale.ROOT);
    }

    private boolean isProtected(File d) {
        String r = rel(d);
        return !r.contains("/") && PROTECTED_TOP.contains(r) || r.startsWith("android");
    }

    private static boolean isInside(File f, File dir) {
        return f.getPath().startsWith(dir.getPath() + "/");
    }

    private static boolean isLink(File f) {
        try {
            return java.nio.file.Files.isSymbolicLink(f.toPath());
        } catch (Exception e) {
            return false;
        }
    }

    String shortPath(File f) {
        String rp = root.getPath();
        String p = f.getPath();
        return p.startsWith(rp + "/") ? p.substring(rp.length() + 1) : p;
    }
}
