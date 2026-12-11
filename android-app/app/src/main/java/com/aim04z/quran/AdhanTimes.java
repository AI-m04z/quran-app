package com.aim04z.quran;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * When the five adhans fall, as instants rather than clock strings, so an alarm can be set for
 * them. The times come from {@link Prayer}, the same calculation the prayer screen shows.
 */
public class AdhanTimes {

    /** The five prayers that have an adhan. Sunrise is a time, not a prayer. */
    public static final int[] PRAYERS = {0, 2, 3, 4, 5};
    public static final String[] NAMES_AR = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    public static final String[] KEYS = {"fajr", "dhuhr", "asr", "maghrib", "isha"};

    /** The prayer index in {@link Prayer#times} for each of the five adhans. */
    public static int prayerSlot(int i) { return PRAYERS[i]; }

    /** Epoch millis of the five adhans on the day that contains {@code at}. NaN becomes 0. */
    public static long[] day(Context ctx, long at) {
        SharedPreferences p = ctx.getSharedPreferences("quran", Context.MODE_PRIVATE);
        return day(at, MainActivity.TZ_ID,
                p.getFloat("placeLat", 30.0444f), p.getFloat("placeLon", 31.2357f),
                p.getInt("methodId", 5));
    }

    static long[] day(long at, String tzId, double lat, double lon, int methodId) {
        TimeZone tz = TimeZone.getTimeZone(tzId);
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(at);
        Qibla.Method m = Qibla.method(methodId);
        double[] h = Prayer.times(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), lat, lon, tz.getOffset(at) / 3600000.0, m.fajr, m.isha);
        long[] out = new long[5];
        for (int i = 0; i < 5; i++) {
            double hours = h[PRAYERS[i]];
            if (Double.isNaN(hours)) { out[i] = 0L; continue; }
            Calendar e = Calendar.getInstance(tz);
            e.setTimeInMillis(at);
            e.set(Calendar.HOUR_OF_DAY, 0);
            e.set(Calendar.MINUTE, 0);
            e.set(Calendar.SECOND, 0);
            e.set(Calendar.MILLISECOND, 0);
            long midnight = e.getTimeInMillis();
            out[i] = midnight + Math.round(hours * 3600000.0);
        }
        return out;
    }

    /** {instant, index into NAMES_AR} of the next adhan after {@code now}, or null if none. */
    public static long[] next(Context ctx, long now) {
        SharedPreferences p = ctx.getSharedPreferences("quran", Context.MODE_PRIVATE);
        String tzId = MainActivity.TZ_ID;
        double lat = p.getFloat("placeLat", 30.0444f);
        double lon = p.getFloat("placeLon", 31.2357f);
        int method = p.getInt("methodId", 5);
        for (int d = 0; d < 3; d++) {
            long at = now + d * 86400000L;
            long[] times = day(at, tzId, lat, lon, method);
            long best = 0L;
            int idx = -1;
            for (int i = 0; i < 5; i++) {
                if (times[i] > now && (idx < 0 || times[i] < best)) { best = times[i]; idx = i; }
            }
            if (idx >= 0) return new long[]{best, idx};
        }
        return null;
    }

    /** The instant as hours of the day, for {@link Prayer#clock}. */
    public static double hoursOf(long instant) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone(MainActivity.TZ_ID));
        c.setTimeInMillis(instant);
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60.0 + c.get(Calendar.SECOND) / 3600.0;
    }

    /** The adhan that is playing or about to play within a few minutes, else -1. */
    public static int dueNow(Context ctx, long now, long windowMillis) {
        long[] times = day(ctx, now);
        for (int i = 0; i < 5; i++) {
            if (times[i] > 0 && now >= times[i] && now - times[i] < windowMillis) return i;
        }
        return -1;
    }
}
