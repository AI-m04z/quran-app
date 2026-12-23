package com.aim04z.quran;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * The tafsir pack: al-Muyassar plus the word-level meanings, downloaded on first use and
 * kept on the device. Data from the Tafsir Center for Quranic Studies database,
 * CC BY 4.0, credit: Tafsir Center for Quranic Studies (https://tafsir.net).
 */
public class TafsirStore {

    /** Where the pack is published. Filled in when the pack is hosted. */
    public static final String PACK_URL =
            "https://github.com/AI-m04z/quran-app/releases/download/tafsir-pack/tafsir-pack.db.gz";
    /** The pack that ships inside the app, plain or gzipped, whichever the build produced. */
    public static final String BUNDLED = "tafsir-pack.db";
    public static final String BUNDLED_GZ = "tafsir-pack.db.gz";
    public static final String CREDIT = "التفسير: مركز تفسير للدراسات القرآنية · tafsir.net · CC BY 4.0";

    private final Context ctx;
    private SQLiteDatabase db;

    public TafsirStore(Context c) { ctx = c; }

    public File packFile() { return new File(ctx.getFilesDir(), "tafsir-pack.db"); }

    public boolean ready() { return packFile().isFile() && packFile().length() > 1000000; }

    /** True when the pack came with the app, so no network is needed to get it. */
    public boolean bundled() {
        return assetExists(BUNDLED) || assetExists(BUNDLED_GZ);
    }

    private boolean assetExists(String name) {
        try (InputStream in = ctx.getAssets().open(name)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Unpacks the copy that ships inside the app, once. The pack is gzipped in assets to keep the
     * download small; it is written out to the app's files directory the first time the app runs.
     */
    public void ensurePack() {
        if (ready() || !bundled()) return;
        new Thread(() -> {
            File tmp = new File(ctx.getFilesDir(), "tafsir-pack.db.part");
            try (InputStream raw = ctx.getAssets().open(assetExists(BUNDLED) ? BUNDLED : BUNDLED_GZ);
                 java.io.BufferedInputStream buf = new java.io.BufferedInputStream(raw, 65536)) {
                buf.mark(2);
                int b0 = buf.read(), b1 = buf.read();
                buf.reset();
                // the build may ship the database plain or gzipped; both are handled here
                InputStream in = (b0 == 0x1f && b1 == 0x8b)
                        ? new GZIPInputStream(buf, 65536) : buf;
                try (FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] chunk = new byte[65536];
                    int n;
                    while ((n = in.read(chunk)) > 0) out.write(chunk, 0, n);
                }
                if (tmp.length() > 1000000) {
                    File dest = packFile();
                    if (dest.exists()) dest.delete();
                    if (!tmp.renameTo(dest)) tmp.delete();
                } else {
                    tmp.delete();
                }
            } catch (Exception e) {
                if (tmp.isFile()) tmp.delete();
            }
        }).start();
    }

    public interface Progress { void onDone(boolean ok, String message); }

    /** Downloads and unpacks the pack off the main thread. */
    public void download(final Progress p) {
        new Thread(() -> {
            File tmp = new File(ctx.getFilesDir(), "tafsir-pack.db.part");
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(PACK_URL).openConnection();
                c.setConnectTimeout(20000);
                c.setReadTimeout(60000);
                c.setInstanceFollowRedirects(true);
                InputStream in = c.getInputStream();
                // the asset is gzipped; detect by magic bytes so a plain db also works
                java.io.BufferedInputStream buf = new java.io.BufferedInputStream(in, 65536);
                buf.mark(2);
                int b0 = buf.read(), b1 = buf.read();
                buf.reset();
                if (b0 == 0x1f && b1 == 0x8b) buf = new java.io.BufferedInputStream(new GZIPInputStream(buf), 65536);
                FileOutputStream out = new FileOutputStream(tmp);
                byte[] chunk = new byte[65536];
                int n;
                while ((n = buf.read(chunk)) > 0) out.write(chunk, 0, n);
                out.close();
                buf.close();
                if (tmp.length() < 1000000) throw new Exception("short");
                File dest = packFile();
                if (dest.exists()) dest.delete();
                if (!tmp.renameTo(dest)) throw new Exception("rename");
                p.onDone(true, "التفسير ات نزّل");
            } catch (Exception e) {
                p.onDone(false, "مش قادر أنزّل التفسير · اتأكد من الإنترنت");
            }
        }).start();
    }

    private SQLiteDatabase db() {
        if (db == null || !db.isOpen()) {
            db = SQLiteDatabase.openDatabase(packFile().getPath(), null, SQLiteDatabase.OPEN_READONLY);
        }
        return db;
    }

    /** al-Muyassar for one ayah, or null. */
    public String tafsir(int surah, int ayah) {
        if (!ready()) return null;
        try (Cursor c = db().rawQuery(
                "select tafsir from tafsir_moyassar where sura=? and aya=?",
                new String[]{String.valueOf(surah), String.valueOf(ayah)})) {
            return c.moveToFirst() ? c.getString(0) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Meaning of one word, or null. */
    public String meaning(int surah, int ayah, int word) {
        if (!ready() || word < 1) return null;
        try (Cursor c = db().rawQuery(
                "select meaning from word_meaning where surahNo=? and ayahNo=? and wordNo=?",
                new String[]{String.valueOf(surah), String.valueOf(ayah), String.valueOf(word)})) {
            return c.moveToFirst() ? c.getString(0) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Words of one ayah as {word, root} pairs, in order. */
    public List<String[]> words(int surah, int ayah) {
        List<String[]> out = new ArrayList<>();
        if (!ready()) return out;
        try (Cursor c = db().rawQuery(
                "select wordText, root from word_text where surahNo=? and ayahNo=? order by wordNo",
                new String[]{String.valueOf(surah), String.valueOf(ayah)})) {
            while (c.moveToNext()) out.add(new String[]{c.getString(0), c.getString(1)});
        } catch (Exception ignored) { }
        return out;
    }

    public void close() {
        if (db != null && db.isOpen()) db.close();
        db = null;
    }
}
