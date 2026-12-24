package com.aim04z.quran;

import android.content.Context;

/**
 * Which recording the adhan and the iqama use.
 *
 * The owner chose the recordings and accepted that the muezzin recordings carry no licence that
 * allows redistribution; the position is written down in docs/AUDIO-SOURCES.md. He then asked for
 * the list to be cut down to the ones he actually wants: two adhans (the Haram, and al-Afasy for
 * fajr) and one iqama (the Haram). The Wikimedia recording that used to be a third choice is gone
 * from the app and from the APK, so there is no unlicensed-or-licensed mix to explain in the UI.
 *
 * Every choice is a recording that ships in the APK, so a fresh install always has sound and never
 * needs the network. An unknown or stale preference falls back to the first choice rather than to
 * silence.
 */
public class AdhanSounds {

    public static final String PREF_ADHAN = "adhanSound";
    public static final String PREF_IQAMA = "iqamaSound";
    public static final String PREF_IQAMA_DELAY = "iqamaDelay";

    /** Adhan choices, in the order the settings show them. */
    public static final String[] ADHAN_KEYS = {"imadi", "alafasy"};
    public static final String[] ADHAN_LABELS = {
            "أحمد العمادي (الحرم)",
            "مشاري العفاسي (أذان الفجر)",
    };

    /** Iqama choices. */
    public static final String[] IQAMA_KEYS = {"makkah"};
    public static final String[] IQAMA_LABELS = {
            "إقامة الحرم: فاروق حضراوي",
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

    /** The adhan recording for a key. An unknown key falls back to the first choice. */
    public static int adhanRes(String key) {
        if ("alafasy".equals(key)) return R.raw.adhan_alafasy;
        return R.raw.adhan_imadi;
    }

    /** The iqama recording for a key. There is one, so every key resolves to it. */
    public static int iqamaRes(String key) {
        return R.raw.iqama_makkah;
    }

    public static int adhanRes(Context c) { return adhanRes(adhanKey(c)); }

    public static int iqamaRes(Context c) { return iqamaRes(iqamaKey(c)); }
}
