package com.aim04z.quran;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * The alarm side of the adhan. One exact alarm for the next adhan, plus one for the reminder if
 * it is on. Both are set with setExactAndAllowWhileIdle so Doze does not hold them back, and the
 * next one is set again as soon as one fires.
 */
public class AdhanSchedule {

    public static final String ACTION_ADHAN = "com.aim04z.quran.ADHAN";
    public static final String ACTION_REMINDER = "com.aim04z.quran.ADHAN_REMINDER";
    public static final String ACTION_STOP = "com.aim04z.quran.ADHAN_STOP";
    public static final String ACTION_IQAMA = "com.aim04z.quran.IQAMA";

    /** True when the system will let us set exact alarms. Android 12+ makes the user grant it. */
    public static boolean canBeExact(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private static PendingIntent alarmIntent(Context c, String action, int prayer, int requestCode) {
        Intent i = new Intent(c, AdhanReceiver.class).setAction(action).putExtra("prayer", prayer);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, requestCode, i, flags);
    }

    /** Drops every alarm this app has set for the adhan. */
    public static void cancelAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < 5; i++) {
            am.cancel(alarmIntent(c, ACTION_ADHAN, i, 100 + i));
            am.cancel(alarmIntent(c, ACTION_REMINDER, i, 200 + i));
            am.cancel(alarmIntent(c, ACTION_IQAMA, i, 300 + i));
        }
    }

    /**
     * Sets the alarm for the next adhan, and the reminder before it when one is asked for.
     * Returns the instant of the next adhan, or 0 when there is none to set.
     */
    public static long scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return 0L;
        cancelAll(c);
        long now = System.currentTimeMillis();
        long[] next = AdhanTimes.next(c, now);
        if (next == null) return 0L;
        long at = next[0];
        int prayer = (int) next[1];
        set(am, at, alarmIntent(c, ACTION_ADHAN, prayer, 100 + prayer), canBeExact(c));

        int iqamaDelay = AdhanSounds.iqamaDelay(c);
        if (iqamaDelay > 0) {
            long when = at + iqamaDelay * 60000L;
            set(am, when, alarmIntent(c, ACTION_IQAMA, prayer, 300 + prayer), canBeExact(c));
        }

        int mins = AdhanPrefs.reminder(c);
        if (mins > 0) {
            long when = at - mins * 60000L;
            if (when > now) set(am, when, alarmIntent(c, ACTION_REMINDER, prayer, 200 + prayer), canBeExact(c));
        }
        return at;
    }

    private static void set(AlarmManager am, long at, PendingIntent pi, boolean exact) {
        if (exact) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } else {
            // No permission for an exact alarm: still fire, but the system may move it a little.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            }
        }
    }
}
