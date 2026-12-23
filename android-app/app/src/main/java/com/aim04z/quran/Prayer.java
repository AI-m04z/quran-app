package com.aim04z.quran;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Prayer time calculation. This is a calculation, not an announcement: local mosques may
 * differ by a few minutes, and the app says which method it used.
 */
public class Prayer {

    public static final String[] NAMES_AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};

    /**
     * The zone's real offset on that date, in hours, from the device's own time zone database.
     * Egypt is on summer time from the last Friday of April to the last Thursday of October, so a
     * fixed +2 puts every time an hour early for half the year. The adhan alarms always used the
     * real offset; this is what makes the screen agree with them.
     */
    public static double offsetHours(String tzId, int year, int month, int day) {
        TimeZone tz = TimeZone.getTimeZone(tzId);
        Calendar c = Calendar.getInstance(tz);
        c.set(year, month - 1, day, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return tz.getOffset(c.getTimeInMillis()) / 3600000.0;
    }

    public static double[] times(int year, int month, int day, double lat, double lon,
                                 double tzHours, double fajrAngle, double ishaAngle) {
        double jd = julianDay(year, month, day) - lon / (15.0 * 24.0);
        double d = jd - 2451545.0;

        double g = fix360(357.529 + 0.98560028 * d);
        double q = fix360(280.459 + 0.98564736 * d);
        double L = fix360(q + 1.915 * Math.sin(rad(g)) + 0.020 * Math.sin(rad(2 * g)));
        double e = 23.439 - 0.00000036 * d;

        double decl = Math.asin(Math.sin(rad(e)) * Math.sin(rad(L)));
        double ra = Math.atan2(Math.cos(rad(e)) * Math.sin(rad(L)), Math.cos(rad(L))) * 180.0 / Math.PI;
        double eqt = q / 15.0 - fix24(ra / 15.0);
        double noon = fix24(12.0 - eqt) + tzHours - lon / 15.0;

        double[] out = new double[6];
        out[0] = noon - hourAngle(fajrAngle, lat, decl);
        out[1] = noon - hourAngle(0.833, lat, decl);
        out[2] = noon;
        out[3] = noon + asrHourAngle(lat, decl);
        out[4] = noon + hourAngle(0.833, lat, decl);
        out[5] = noon + hourAngle(ishaAngle, lat, decl);
        return out;
    }

    private static double hourAngle(double altitude, double lat, double decl) {
        double cosH = (Math.sin(rad(-altitude)) - Math.sin(rad(lat)) * Math.sin(decl))
                / (Math.cos(rad(lat)) * Math.cos(decl));
        if (cosH > 1.0 || cosH < -1.0) return Double.NaN;
        return Math.acos(cosH) * 180.0 / Math.PI / 15.0;
    }

    private static double asrHourAngle(double lat, double decl) {
        double alt = Math.atan(1.0 / (1.0 + Math.tan(Math.abs(rad(lat) - decl))));
        double cosH = (Math.sin(alt) - Math.sin(rad(lat)) * Math.sin(decl))
                / (Math.cos(rad(lat)) * Math.cos(decl));
        if (cosH > 1.0 || cosH < -1.0) return Double.NaN;
        return Math.acos(cosH) * 180.0 / Math.PI / 15.0;
    }

    private static double julianDay(int y, int m, int d) {
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    private static double rad(double deg) { return deg * Math.PI / 180.0; }

    private static double fix360(double x) { double v = x % 360.0; return v < 0 ? v + 360.0 : v; }

    private static double fix24(double x) { double v = x % 24.0; return v < 0 ? v + 24.0 : v; }

    public static String clock(double hours) {
        if (Double.isNaN(hours)) return "--:--";
        int total = (int) Math.round(hours * 60.0);
        total = ((total % 1440) + 1440) % 1440;
        return arabicDigits(String.format(java.util.Locale.US, "%02d:%02d", total / 60, total % 60));
    }

    /** The app writes numbers in Arabic-Indic digits everywhere, prayer times included. */
    private static String arabicDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        }
        return b.toString();
    }
}
