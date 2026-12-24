package com.aim04z.quran;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.function.Consumer;

/**
 * Keeps the occasions current without shipping a new APK.
 *
 * The dates in the app are a calculation, and the real dates in Egypt are the ones Dar al-Ifta
 * announces. Those announcements, and any correction to the table, are published as the calendar
 * file in the project's own repository. This class reads that file whenever the phone has a
 * connection, and if it is different from the copy already on the phone it saves it and the screen
 * shows the new dates straight away. Nothing is downloaded when there is no connection, nothing is
 * shown when the reply is not the file it expects, and a failed fetch leaves the bundled dates in
 * place rather than emptying the screen.
 *
 * The file is the same one the build writes, so a date fixed once reaches every installed copy
 * without an app release: the app asks the source, not the release page.
 */
public class CalendarSync {

    /** The calendar data as published in the repository, read directly, with no API in between. */
    public static final String LIVE_URL =
            "https://raw.githubusercontent.com/AI-m04z/quran-app/main/data/calendar/hijri-calendar.json";

    /** Where the last accepted copy is kept on the phone. */
    public static final String FILE = "calendar-live.json";

    /** The copy saved on the phone, or null when there is none. Never throws. */
    public static String saved(Context c) {
        File f = new File(c.getFilesDir(), FILE);
        if (!f.isFile()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), Charset.forName("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * True when the text really is the calendar file: it parses, it carries occurrences, and every
     * occurrence has the two fields the screen reads. A captive-portal page or a truncated download
     * fails here and is thrown away instead of replacing good data.
     */
    public static boolean usable(String body) {
        if (body == null || body.trim().isEmpty()) return false;
        try {
            JSONObject o = new JSONObject(body);
            JSONArray occ = o.optJSONArray("occurrences");
            if (occ == null || occ.length() == 0) return false;
            for (int i = 0; i < occ.length(); i++) {
                JSONObject x = occ.optJSONObject(i);
                if (x == null) return false;
                if (x.optString("name_ar", "").isEmpty()) return false;
                String date = x.optString("gregorian_expected", "");
                if (date.length() < 10) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Saves the body as the phone's copy. Returns true when it changed what was there. */
    public static boolean save(Context c, String body) {
        File f = new File(c.getFilesDir(), FILE);
        String old = saved(c);
        if (old != null && old.trim().equals(body.trim())) return false;
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(body.getBytes(Charset.forName("UTF-8")));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Reads the file. Returns null on any failure; never throws. */
    public static String fetch() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(LIVE_URL).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "quran-app");
            c.setRequestProperty("Cache-Control", "no-cache");
            if (c.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), Charset.forName("UTF-8")))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Checks in the background. {@code onChanged} runs on the main thread and only when the dates
     * on the phone actually changed; offline, a slow server and a bad reply all end in silence.
     */
    public static void refresh(Context c, Consumer<String> onChanged) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            String body = fetch();
            if (!usable(body)) return;
            final boolean changed = save(app, body);
            if (!changed) return;
            new Handler(Looper.getMainLooper()).post(() -> onChanged.accept(body));
        }).start();
    }
}
