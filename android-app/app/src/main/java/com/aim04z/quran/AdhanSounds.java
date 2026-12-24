package com.aim04z.quran;

import android.content.Context;

/**
 * Which recording the adhan and the iqama use.
 *
 * The owner chose the recordings and accepted that the muezzin recordings carry no licence that
 * allows redistribution; the position is written down in docs/AUDIO-SOURCES.md. The Wikimedia
 * recording (CC BY-SA 3.0) is the one that is licensed, and it is the fallback that always works
 * with no network. A fresh install always has sound: the default is a recording that ships in
 * the APK.
 */
public class AdhanSounds {

    public static final String PREF_ADHAN = "adhanSound";
    public static final String PREF_IQAMA = "iqamaSound";
    public static final String PREF_IQAMA_DELAY = "iqamaDelay";

    /** Adhan choices, in the order the settings show them. */
    public static final String[] ADHAN_KEYS = {"imadi", "alafasy", "commons"};
    public static final String[] ADHAN_LABELS = {
            "أحمد العمادي (الحرم)",
            "مشاري العفاسي (أذان الفجر)",
            "تسجيل ويكيميديا",
    };

    /** Iqama choices. */
    public static final String[] IQAMA_KEYS = {"makkah", "commons"};
    public static final String[] IQAMA_LABELS = {
            "إقامة الحرم: فاروق حضراوي",
            "تسجيل ويكيميديا",
    };

    /** Minutes after the adhan at which the iqama sounds. 0 turns it off. */
    public static final int[] IQAMA_DELAYS = {0, 5, 10, 15, 20};

    public static String adhanKey(Context c) {
        String k = c.getSharedPreferences("quran", Context.MODE_PRIVATE)
                .getString(PREF_ADHAN, ADHAN_KEYS[0]);
        for (String known : ADHAN_KEYS) if (known.equals(k)) return k;
        return ADHAN_KEYS[0];
    }

    public static void setAdhanKey(Context c, String key) {
        c.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putString(PREF_ADHAN, key).apply();
    }

    public static String iqamaKey(Context c) {
        String k = c.getSharedPreferences("quran", Context.MODE_PRIVATE)
                .getString(PREF_IQAMA, IQAMA_KEYS[0]);
        for (String known : IQAMA_KEYS) if (known.equals(k)) return k;
        return IQAMA_KEYS[0];
    }

    public static void setIqamaKey(Context c, String key) {
        c.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putString(PREF_IQAMA, key).apply();
    }

    public static int iqamaDelay(Context c) {
        return c.getSharedPreferences("quran", Context.MODE_PRIVATE).getInt(PREF_IQAMA_DELAY, 10);
    }

    public static void setIqamaDelay(Context c, int minutes) {
        c.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putInt(PREF_IQAMA_DELAY, minutes).apply();
    }

    /** The adhan recording for a key. An unknown key falls back to the licensed one. */
    public static int adhanRes(String key) {
        if ("imadi".equals(key)) return R.raw.adhan_imadi;
        if ("alafasy".equals(key)) return R.raw.adhan_alafasy;
        return R.raw.adhan_commons;
    }

    /** The iqama recording for a key. An unknown key falls back to the licensed one. */
    public static int iqamaRes(String key) {
        if ("makkah".equals(key)) return R.raw.iqama_makkah;
        return R.raw.adhan_commons;
    }

    public static int adhanRes(Context c) { return adhanRes(adhanKey(c)); }

    public static int iqamaRes(Context c) { return iqamaRes(iqamaKey(c)); }
}
