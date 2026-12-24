package com.aim04z.quran;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        /** Chapter 27 publishes a morning wording and an evening wording for the same entry. */
        public String arabicMorning = "", arabicEvening = "";

        public Dhikr withArabic(String a) {
            Dhikr k = new Dhikr();
            k.hisn = hisn; k.chapter = chapter; k.chapterTitle = chapterTitle; k.chapterAr = chapterAr;
            k.title = title; k.arabic = a; k.reason = reason; k.reasonSource = reasonSource;
            k.reference = reference; k.repeatText = repeatText; k.gradingNote = gradingNote;
            k.arabicMorning = arabicMorning; k.arabicEvening = arabicEvening;
            return k;
        }
    }

    /** One block of the adhkar list: an optional heading, then rows that open a set of dhikr. */
    public static class AdhkarGroup {
        public String heading;
        public String title;
        public List<Dhikr> entries;
    }

    /** Arabic letter without its diacritics, so a wording can be recognised in the source text. */
    public static String plainArabic(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u064B' && c <= '\u0652') continue;   // harakat
            if (c == '\u0670' || c == '\u0671') continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';  // alef forms
            if (c == '\u0649') c = '\u064A';                 // alef maqsura
            b.append(c);
        }
        return b.toString();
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
    /** The adhkar screen's order: morning, evening, for yourself, for others, then the rest. */
    public List<AdhkarGroup> adhkarGroups = new ArrayList<>();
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
            StringBuilder sbM = new StringBuilder(), sbE = new StringBuilder();
            JSONArray rec = o.optJSONArray("recitation");
            if (rec != null) {
                for (int j = 0; j < rec.length(); j++) {
                    String item = rec.getJSONObject(j).optString("arabic");
                    if (j > 0) sb.append("\n\n");
                    sb.append(item);
                    if (k.chapter == 27) {
                        String plain = plainArabic(item);
                        boolean isMorning = plain.contains("اصبح");
                        boolean isEvening = plain.contains("امس");
                        if (isMorning || !isEvening) {
                            if (sbM.length() > 0) sbM.append("\n\n");
                            sbM.append(item);
                        }
                        if (isEvening || !isMorning) {
                            if (sbE.length() > 0) sbE.append("\n\n");
                            sbE.append(item);
                        }
                    }
                }
            }
            k.arabicMorning = sbM.toString();
            k.arabicEvening = sbE.toString();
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

        // The order the reader asked for: the morning remembrances first, then the evening ones,
        // then the du'as said for oneself, then the ones said for other people, then the rest of
        // the book. Hisn al-Muslim publishes morning and evening as one chapter, but it gives the
        // two wordings as separate recitations inside each entry ("أصبحنا ..." / "أمسينا ..."), so
        // the split follows the source's own text instead of a guess. An entry with a single
        // wording is used in both lists, which is what the book means by it.
        List<Dhikr> morning = new ArrayList<>(), evening = new ArrayList<>();
        Map<Integer, List<Dhikr>> byChapter = new LinkedHashMap<>();
        for (Dhikr k : d.adhkar) {
            List<Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
            if (k.chapter == 27) {
                if (!k.arabicMorning.isEmpty()) morning.add(k.withArabic(k.arabicMorning));
                if (!k.arabicEvening.isEmpty()) evening.add(k.withArabic(k.arabicEvening));
            }
        }
        // The book publishes morning and evening as one chapter. Where the evening wording really
        // differs, the published text carries it inside a bracket that begins «وإذا أمسى قال», and
        // scripts/build_adhkar_evening.py extracts those sentences verbatim into
        // assets/adhkar-evening.json. Only entries with such a wording get a place in both lists;
        // the rest are said the same morning and evening, so they appear once, under a label that
        // says so. Nothing is duplicated and no evening wording is written by hand.
        Map<Integer, String> eveningText = new java.util.HashMap<>();
        try {
            JSONObject ev = new JSONObject(read(c, "adhkar-evening.json"));
            JSONObject e = ev.optJSONObject("entries");
            if (e != null) {
                java.util.Iterator<String> it = e.keys();
                while (it.hasNext()) {
                    String key = it.next();
                    JSONArray parts = e.optJSONArray(key);
                    StringBuilder b = new StringBuilder();
                    for (int i = 0; parts != null && i < parts.length(); i++) {
                        if (b.length() > 0) b.append("\n\n");
                        b.append(parts.optString(i));
                    }
                    if (b.length() > 0) eveningText.put(Integer.parseInt(key), b.toString());
                }
            }
        } catch (Exception ignored) { }
        List<Dhikr> splitMorning = new ArrayList<>(), splitEvening = new ArrayList<>(), both = new ArrayList<>();
        if (byChapter.containsKey(27)) {
            for (Dhikr k : byChapter.get(27)) {
                String eve = eveningText.get(k.hisn);
                if (eve != null) {
                    splitMorning.add(k);
                    splitEvening.add(k.withArabic(eve));
                } else {
                    both.add(k);
                }
            }
        }
        if (!splitMorning.isEmpty()) {
            AdhkarGroup g = new AdhkarGroup();
            g.heading = "أذكار الصباح والمساء";
            g.title = "أذكار الصباح";
            g.entries = splitMorning;
            d.adhkarGroups.add(g);
            g = new AdhkarGroup();
            g.title = "أذكار المساء";
            g.entries = splitEvening;
            d.adhkarGroups.add(g);
        }
        if (!both.isEmpty()) {
            AdhkarGroup g = new AdhkarGroup();
            g.heading = splitMorning.isEmpty() ? "أذكار الصباح والمساء" : "تقال في الصباح والمساء";
            g.title = splitMorning.isEmpty() ? "أذكار الصباح والمساء" : "أذكار تقال في الصباح والمساء";
            g.entries = both;
            d.adhkarGroups.add(g);
        }
        // Which chapters are a du'a for someone else, and which are a du'a for oneself: read off
        // the book's own Arabic chapter title, plus a short list of chapters whose title names a
        // situation but whose du'a is said for another person (the deceased, a host, new parents).
        // Both rules are written out in docs/SOURCES.md.
        int[] forOthers = {4, 47, 49, 54, 55, 56, 57, 58, 59, 60, 71, 73, 78, 79, 86, 87, 89, 90,
                91, 93, 100, 101, 112};
        Set<Integer> others = new java.util.HashSet<>();
        for (int n : forOthers) others.add(n);
        List<AdhkarGroup> self = new ArrayList<>(), other = new ArrayList<>(), rest = new ArrayList<>();
        for (Map.Entry<Integer, List<Dhikr>> e : byChapter.entrySet()) {
            int n = e.getKey();
            if (n == 27) continue;
            List<Dhikr> l = e.getValue();
            Dhikr first = l.get(0);
            AdhkarGroup g = new AdhkarGroup();
            g.title = (first.chapterAr == null || first.chapterAr.isEmpty())
                    ? "الباب " + n : first.chapterAr;
            g.entries = l;
            String t = first.chapterAr == null ? "" : first.chapterAr;
            boolean namesAnother = others.contains(n) || t.contains("لمن ") || t.contains("للميت")
                    || t.contains("للمريض") || t.contains("للضيف") || t.contains("للمتزوج")
                    || t.contains("للمقيم") || t.contains("للمسافر") || t.contains("لصاحب")
                    || t.contains("لأهل") || t.contains("للكافر") || t.contains("للأولاد");
            boolean isDua = t.startsWith("دعاء") || t.startsWith("الدعاء") || t.startsWith("من أدعية");
            if (namesAnother) other.add(g);
            else if (isDua) self.add(g);
            else rest.add(g);
        }
        if (!self.isEmpty()) {
            self.get(0).heading = "أدعية لنفسك";
            d.adhkarGroups.addAll(self);
        }
        if (!other.isEmpty()) {
            other.get(0).heading = "دعاء لغيرك";
            d.adhkarGroups.addAll(other);
        }
        if (!rest.isEmpty()) {
            rest.get(0).heading = "بقية الأبواب";
            d.adhkarGroups.addAll(rest);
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
