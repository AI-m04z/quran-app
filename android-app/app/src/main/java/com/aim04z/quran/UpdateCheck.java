package com.aim04z.quran;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;

/**
 * Tells the reader once, quietly, when a newer release exists.
 *
 * It reads the latest release tag from the public GitHub releases API on a background thread and
 * compares it with the version installed. No download, no repeated asking, and it says nothing at
 * all when it is offline, when the API is slow, or when anything about the reply is unexpected.
 */
public class UpdateCheck {

    public static final String LATEST_URL =
            "https://api.github.com/repos/AI-m04z/quran-app/releases/latest";
    public static final String RELEASES_URL = "https://github.com/AI-m04z/quran-app/releases/latest";

    /**
     * Compares two version names like "0.5.2" and "0.5.10". Returns a positive number when
     * {@code a} is newer than {@code b}, negative when it is older, 0 when they are the same.
     * Anything that is not a number counts as 0, so a malformed tag never looks newer.
     */
    public static int compare(String a, String b) {
        String[] x = clean(a).split("\\.");
        String[] y = clean(b).split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? number(x[i]) : 0;
            int yi = i < y.length ? number(y[i]) : 0;
            if (xi != yi) return xi - yi;
        }
        return 0;
    }

    private static String clean(String v) {
        if (v == null) return "0";
        String s = v.trim();
        while (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        return s.isEmpty() ? "0" : s;
    }

    private static int number(String s) {
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') digits.append(c);
            else break;
        }
        if (digits.length() == 0) return 0;
        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * True when a version string is something to compare against. An unknown installed version must
     * never be read as "0": zero is older than every release, so the newest build would offer its
     * reader an update to the version he is already on. That mistake has shipped twice.
     */
    public static boolean known(String version) {
        if (version == null) return false;
        String bare = version.trim().replaceFirst("^[vV]", "");
        if (bare.isEmpty()) return false;
        // "0" is not a release number, it is what a version reads as when it could not be read.
        // Treating it as a real version is exactly the mistake that shipped twice.
        return !bare.matches("0+(\\.0+)*");
    }

    /** The newer tag to offer, or null when the installed version is the latest (or ahead). */
    public static String newerTag(String latestTag, String installed) {
        if (!known(latestTag) || !known(installed)) return null;
        return compare(latestTag, installed) > 0 ? latestTag : null;
    }

    /** Reads the latest tag from the API. Returns null on any failure; never throws. */
    public static String fetchLatestTag() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(LATEST_URL).openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(4000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "quran-app");
            if (c.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            JSONObject o = new JSONObject(sb.toString());
            String tag = o.optString("tag_name", "");
            return tag.isEmpty() ? null : tag;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Checks in the background and hands a newer tag to the callback on the main thread. Silence
     * when there is nothing newer or nothing to read.
     */
    public static void check(Context c, String installed, Consumer<String> onNewer) {
        if (!known(installed)) return;   // nothing to compare against, so nothing to say
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            String tag = fetchLatestTag();
            final String newer = newerTag(tag, installed);
            if (newer == null) return;
            new Handler(Looper.getMainLooper()).post(() -> onNewer.accept(newer));
        }).start();
    }
}
