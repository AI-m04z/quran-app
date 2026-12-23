package com.aim04z.quran;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything shown in the app comes from the verified data files that ship in assets/.
 * Nothing here generates or edits religious text.
 */
public class Data {

    public static class Ayah {
        public int number;
        public int global;
        public int surah;
        public String text;
        public String basmala;
    }

    public static class Surah {
        public int number;
        public int ayahCount;
        public int firstGlobal;
        public String ar, tr, en, revelation;
        public List<Ayah> ayahs = new ArrayList<>();
    }

    public static class Dhikr {
        public int hisn;
        public int chapter;
        public String chapterTitle, chapterAr, title, arabic, reason, reasonSource, reference, repeatText, gradingNote;
    }

    public static class Occ {
        public String nameAr, nameEn, date, label;
    }

    public List<Surah> surahs = new ArrayList<>();
    /** Every ayah in mushaf order, indexed by global - 1. */
    public List<Ayah> flat = new ArrayList<>();
    /** Global ayah number where each of the 604 Madani pages starts. */
    public int[] pageStart = new int[0];
    /** Global ayah number where each of the 30 juz starts. */
    public int[] juzStart = new int[0];
    public List<Dhikr> adhkar = new ArrayList<>();
    public List<Occ> occurrences = new ArrayList<>();

    public String methodName = "";
    public String editionTitle = "";
    public String adhkarSource = "";
    public double fajrAngle = 19.5;
    public double ishaAngle = 17.5;
    public int adhkarTotal = 0;
    public int adhkarExcluded = 0;
    public int ayahTotal = 0;

    private static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    public static Data load(Context c) throws Exception {
        Data d = new Data();

        JSONObject q = new JSONObject(read(c, "quran.json"));
        d.ayahTotal = q.optInt("ayah_total");
        JSONObject ed = q.optJSONObject("edition");
        if (ed != null) d.editionTitle = ed.optString("title");
        JSONArray ss = q.getJSONArray("surahs");
        for (int i = 0; i < ss.length(); i++) {
            JSONObject o = ss.getJSONObject(i);
            Surah s = new Surah();
            s.number = o.getInt("number");
            s.ar = o.getString("name_arabic");
            s.tr = o.getString("name_transliteration");
            s.en = o.getString("name_english");
            s.revelation = o.optString("revelation");
            s.ayahCount = o.getInt("ayah_count");
            s.firstGlobal = o.getInt("first_global_ayah");
            JSONArray as = o.getJSONArray("ayahs");
            for (int j = 0; j < as.length(); j++) {
                JSONObject a = as.getJSONObject(j);
                Ayah ay = new Ayah();
                ay.number = a.getInt("number");
                ay.global = a.getInt("global");
                ay.text = a.getString("text");
                ay.basmala = a.optString("basmala", null);
                s.ayahs.add(ay);
            }
            d.surahs.add(s);
        }

        for (Surah s : d.surahs) {
            for (Ayah a : s.ayahs) {
                a.surah = s.number;
                d.flat.add(a);
            }
        }
        d.pageStart = starts(q.optJSONArray("pages"), d);
        d.juzStart = starts(q.optJSONArray("juz"), d);

        // The Arabic section names and the source's own context lines, built by
        // scripts/build_adhkar_ar.py. Absent file means the screen falls back to the chapter number.
        JSONObject arNames = null;
        try { arNames = new JSONObject(read(c, "adhkar-ar.json")); } catch (Exception ignored) { }
        JSONObject arSections = arNames == null ? null : arNames.optJSONObject("sections");
        JSONObject arReasons = arNames == null ? null : arNames.optJSONObject("reasons");

        JSONObject ad = new JSONObject(read(c, "adhkar.json"));
        JSONObject src = ad.optJSONObject("source");
        if (src != null) d.adhkarSource = src.optString("name");
        JSONArray en = ad.getJSONArray("entries");
        d.adhkarTotal = en.length();
        for (int i = 0; i < en.length(); i++) {
            JSONObject o = en.getJSONObject(i);
            if (!"ready".equals(o.optString("ship_status"))) {
                d.adhkarExcluded++;
                continue;
            }
            Dhikr k = new Dhikr();
            k.hisn = o.optInt("hisn_number");
            JSONObject ch = o.optJSONObject("chapter");
            if (ch != null) {
                k.chapter = ch.optInt("number");
                k.chapterTitle = ch.optString("title");
            }
            k.title = o.optString("title");
            if (arSections != null) k.chapterAr = arSections.optString(String.valueOf(k.chapter), "");
            if (arReasons != null) {
                JSONObject r = arReasons.optJSONObject(String.valueOf(k.hisn));
                if (r != null) {
                    k.reason = r.optString("text", "");
                    k.reasonSource = r.optString("source", "");
                }
            }
            StringBuilder sb = new StringBuilder();
            JSONArray rec = o.optJSONArray("recitation");
            if (rec != null) {
                for (int j = 0; j < rec.length(); j++) {
                    if (j > 0) sb.append("\n\n");
                    sb.append(rec.getJSONObject(j).optString("arabic"));
                }
            }
            if (sb.length() == 0) {
                // Some entries carry no du'a of their own: the source states the act to do in its
                // instruction instead. Showing that is right; showing an empty card is not.
                JSONArray ins = o.optJSONArray("instructions");
                if (ins != null) {
                    for (int j = 0; j < ins.length(); j++) {
                        if (j > 0) sb.append("\n\n");
                        sb.append(ins.getJSONObject(j).optString("arabic"));
                    }
                }
            }
            k.arabic = sb.toString();
            k.reference = o.optString("source_reference");
            int r = o.optInt("repeat", 1);
            k.repeatText = r > 1 ? ("التكرار: " + r + " مرات") : "";
            k.gradingNote = o.optString("grading_note");
            d.adhkar.add(k);
        }

        JSONObject cal = new JSONObject(read(c, "calendar.json"));
        JSONArray occ = cal.getJSONArray("occurrences");
        for (int i = 0; i < occ.length(); i++) {
            JSONObject o = occ.getJSONObject(i);
            Occ oc = new Occ();
            oc.nameAr = o.optString("name_ar");
            oc.nameEn = o.optString("name_en");
            oc.date = o.optString("gregorian_expected");
            oc.label = o.optString("label");
            if (oc.date.length() >= 10) d.occurrences.add(oc);
        }

        JSONObject pc = new JSONObject(read(c, "prayer-config.json"));
        JSONObject calc = pc.optJSONObject("calculation");
        if (calc != null) {
            d.methodName = calc.optString("method_name");
            d.fajrAngle = calc.optDouble("fajr_angle", 19.5);
            d.ishaAngle = calc.optDouble("isha_angle", 17.5);
        }
        return d;
    }

    private static int[] starts(JSONArray arr, Data d) {
        if (arr == null) return new int[0];
        int[] out = new int[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            int sura = Integer.parseInt(o.optString("sura", "0"));
            int aya = Integer.parseInt(o.optString("aya", "0"));
            if (sura < 1 || sura > d.surahs.size()) { out[i] = 0; continue; }
            out[i] = d.surahs.get(sura - 1).firstGlobal + aya - 1;
        }
        return out;
    }

    /** Page that holds a given global ayah (1-based). */
    public int pageOf(int global) {
        int lo = 0, hi = pageStart.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (pageStart[mid] <= global) lo = mid; else hi = mid - 1;
        }
        return lo + 1;
    }

    /** First page of a surah. */
    public int pageOfSurah(int surahNumber) {
        return pageOf(surahs.get(surahNumber - 1).firstGlobal);
    }

    /** Juz that holds a given global ayah (1-based). */
    public int juzOf(int global) {
        int n = 1;
        for (int i = 0; i < juzStart.length; i++) if (juzStart[i] <= global) n = i + 1;
        return n;
    }

    /** The reciters the app offers, as everyayah.com names their folders. All checked live. */
    public static final String[][] RECITERS = {
            {"Alafasy_128kbps", "مشاري العفاسي"},
            {"Abdul_Basit_Murattal_192kbps", "عبد الباسط عبد الصمد"},
            {"Husary_128kbps", "محمود خليل الحصري"},
            {"Minshawy_Murattal_128kbps", "محمد صديق المنشاوي"},
            {"Husary_Mujawwad_64kbps", "الحصري مجود"},
    };

    /** Audio URL for one ayah, built from the pattern everyayah.com serves and the manifest records. */
    public static String audioUrl(int surah, int ayah) {
        return audioUrl(surah, ayah, "Alafasy_128kbps");
    }

    public static String audioUrl(int surah, int ayah, String reciter) {
        if (reciter == null || reciter.isEmpty()) reciter = "Alafasy_128kbps";
        return String.format(java.util.Locale.US,
                "https://everyayah.com/data/%s/%03d%03d.mp3", reciter, surah, ayah);
    }
}
