package com.aim04z.quran;

/** Direction of the Kaaba from a place, and the calculation methods the app offers. */
public class Qibla {

    /** The Kaaba, to the precision the published coordinates give. */
    public static final double KAABA_LAT = 21.4225;
    public static final double KAABA_LON = 39.8262;

    /** Degrees clockwise from true north. */
    public static double bearing(double lat, double lon) {
        double p1 = Math.toRadians(lat);
        double p2 = Math.toRadians(KAABA_LAT);
        double dl = Math.toRadians(KAABA_LON - lon);
        double y = Math.sin(dl);
        double x = Math.cos(p1) * Math.tan(p2) - Math.sin(p1) * Math.cos(dl);
        double deg = Math.toDegrees(Math.atan2(y, x));
        return (deg + 360.0) % 360.0;
    }

    /** Great-circle distance in kilometres, for the line under the compass. */
    public static double distanceKm(double lat, double lon) {
        double r = 6371.0;
        double dLat = Math.toRadians(KAABA_LAT - lat);
        double dLon = Math.toRadians(KAABA_LON - lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(KAABA_LAT))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    /** A calculation method: what the app calls it and the two twilight angles it uses. */
    public static class Method {
        public final int id;
        public final String ar;
        public final double fajr, isha;
        Method(int id, String ar, double fajr, double isha) {
            this.id = id; this.ar = ar; this.fajr = fajr; this.isha = isha;
        }
    }

    public static final Method[] METHODS = {
            new Method(5, "الهيئة المصرية العامة للمساحة", 19.5, 17.5),
            new Method(4, "أم القرى، مكة المكرمة", 18.5, 18.5),
            new Method(3, "رابطة العالم الإسلامي", 18.0, 17.0),
            new Method(1, "جامعة العلوم الإسلامية، كراتشي", 18.0, 18.0),
            new Method(2, "الجمعية الإسلامية لأمريكا الشمالية", 15.0, 15.0),
    };

    public static Method method(int id) {
        for (Method m : METHODS) if (m.id == id) return m;
        return METHODS[0];
    }
}
