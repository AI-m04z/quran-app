package com.aim04z.quran;

import android.content.Context;
import android.content.SharedPreferences;

/** The adhan settings: a master switch, one switch per prayer, and the pre-adhan reminder. */
public class AdhanPrefs {

    public static final int[] REMINDER_CHOICES = {0, 10, 15, 30};

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("quran", Context.MODE_PRIVATE);
    }

    /** The master switch. Off means no adhan and no reminder, whatever the per-prayer switches say. */
    public static boolean master(Context c) { return p(c).getBoolean("adhan_master", true); }

    public static void setMaster(Context c, boolean on) {
        p(c).edit().putBoolean("adhan_master", on).apply();
    }

    public static boolean prayer(Context c, int i) {
        return p(c).getBoolean("adhan_" + AdhanTimes.KEYS[i], true);
    }

    public static void setPrayer(Context c, int i, boolean on) {
        p(c).edit().putBoolean("adhan_" + AdhanTimes.KEYS[i], on).apply();
    }

    /** Minutes before the adhan for a silent reminder; 0 turns it off. */
    public static int reminder(Context c) { return p(c).getInt("adhan_reminder", 0); }

    public static void setReminder(Context c, int minutes) {
        p(c).edit().putInt("adhan_reminder", minutes).apply();
    }

    /** True when this prayer should sound at all. */
    public static boolean sounds(Context c, int i) {
        return master(c) && prayer(c, i);
    }
}
