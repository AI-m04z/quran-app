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
        public String chapterTitle, chapterAr, title, arabic, reference, repeatText, gradingNote;
        /**
         * When the dhikr is said, in the source's own words, or empty when the source does not say.
         * Nothing is written here by the app.
         */
        public String timing = "";
        /** The source's own narration, where it publishes one. Empty when it does not. */
        public String narration = "";
        /** Chapter 27 publishes a morning wording and an evening wording for the same entry. */
        public String arabicMorning = "", arabicEvening = "";
        /** True when the book gives one wording and it is said at both times. */
        public boolean sharedWording = false;
        /** The chain's narrator, the grade and the book it comes from, or empty when not verified. */
        public String narrator = "", grade = "", gradeRef = "";
        /** The virtue the hadith states, with its own reference, or empty when it states none. */
        public String virtue = "", virtueRef = "";
        /** Where the words come from when they are Qur'an rather than a hadith. */
        public String origin = "";
        /** The number of times it is said, as the source gives it. */
        public int count = 1;

        public Dhikr withArabic(String a) {
            Dhikr k = new Dhikr();
            k.hisn = hisn; k.chapter = chapter; k.chapterTitle = chapterTitle; k.chapterAr = chapterAr;
            k.title = title; k.arabic = a; k.timing = timing; k.narration = narration;
            k.reference = reference; k.repeatText = repeatText; k.gradingNote = gradingNote;
            k.arabicMorning = arabicMorning; k.arabicEvening = arabicEvening;
            k.sharedWording = sharedWording;
            k.narrator = narrator; k.grade = grade; k.gradeRef = gradeRef;
            k.virtue = virtue; k.virtueRef = virtueRef; k.count = count; k.origin = origin;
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
    /** True when the occasions came from a fetched copy rather than the file bundled in the APK. */
    public boolean calendarLive = false;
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
            // When it is said, and the narration, both exactly as the source publishes them. An
            // entry the source leaves silent on either gets an empty string, and the card shows no
            // line at all: no placeholder, no "the source did not say".
            k.timing = arabicOf(o.optJSONArray("instructions"));
            k.narration = arabicOf(o.optJSONArray("narrations"));
            StringBuilder sb = new StringBuilder();
            StringBuilder sbM = new StringBuilder(), sbE = new StringBuilder();
            List<String> items = new ArrayList<>();
            boolean hasEveningWording = false;
            JSONArray rec = o.optJSONArray("recitation");
            if (rec != null) {
                for (int j = 0; j < rec.length(); j++) {
                    String item = rec.getJSONObject(j).optString("arabic");
                    if (j > 0) sb.append("\n\n");
                    sb.append(item);
                    if (k.chapter == 27) items.add(item);
                }
            }
            if (k.chapter == 27) {
                // Where the book gives the two times, it gives them as two recitations in one
                // entry, morning first and evening second: "أصبحنا وأصبح الملك لله..." then
                // "أمسينا وأمسى الملك لله...". The order is what tells them apart, not a keyword:
                // entry 78's two wordings each mention both words ("اللهم بك أصبحنا وبك أمسينا" and
                // the same reversed), so matching on "أصبح" put both of them in both lists.
                if (items.size() >= 2) {
                    sbM.setLength(0);
                    sbE.setLength(0);
                    sbM.append(items.get(0));
                    sbE.append(items.get(1));
                    hasEveningWording = !items.get(0).equals(items.get(1));
                } else if (items.size() == 1) {
                    sbM.setLength(0);
                    sbE.setLength(0);
                    sbM.append(items.get(0));
                    sbE.append(items.get(0));
                }
            }
            k.arabicMorning = sbM.toString();
            k.arabicEvening = sbE.toString();
            k.sharedWording = k.chapter == 27 && !hasEveningWording;
            if (k.chapter == 27 && k.sharedWording && k.timing.isEmpty()) {
                // The book's own chapter title is the statement that these are said at both times.
                // Only when the entry carries no instruction of its own: entry 95 says "إذا أصبحَ",
                // and that is the source's own timing, so it is kept as it is.
                String both = arSections == null ? "" : arSections.optString("27", "");
                if (!both.isEmpty()) k.timing = both;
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
            k.count = o.optInt("repeat", 1);
            k.repeatText = "";
            k.gradingNote = o.optString("grading_note");
            d.adhkar.add(k);
        }

        // The verified takhrij: narrator, grade, virtue, and the decisions taken on the entries that
        // did not hold up. Built by hand from two publishers per entry and written down in
        // data/adhkar/takhrij-ch27.json; the app reads it and shows nothing it does not carry.
        JSONObject takhrij = null;
        try { takhrij = new JSONObject(read(c, "takhrij-ch27.json")); } catch (Exception ignored) { }
        JSONObject takhrijEntries = takhrij == null ? null : takhrij.optJSONObject("entries");
        List<Dhikr> keep = new ArrayList<>();
        Set<String> eveningExcluded = new java.util.HashSet<>();
        for (Dhikr k : d.adhkar) {
            JSONObject t = takhrijEntries == null ? null : takhrijEntries.optJSONObject(String.valueOf(k.hisn));
            if (t != null) {
                if (t.optBoolean("excluded", false)) {
                    d.adhkarExcluded++;
                    continue;   // removed by the owner's decision: it did not verify
                }
                if (t.optBoolean("exclude_evening", false)) eveningExcluded.add(String.valueOf(k.hisn));
                // A JSON null is not a missing field: optString would hand back the word "null"
                // and the card would print it. Read every string through str() instead.
                k.narrator = str(t, "narrator");
                k.grade = str(t, "grade");
                String book = str(t, "book"), num = str(t, "number");
                k.gradeRef = book.isEmpty() ? "" : (book + (num.isEmpty() ? "" : " · " + num));
                k.origin = str(t, "origin");
                k.virtue = str(t, "virtue");
                k.virtueRef = str(t, "virtue_ref");
                if (t.has("count_override")) k.count = t.optInt("count_override", k.count);
                String wording = str(t, "wording");
                if (!wording.isEmpty()) { k.arabic = wording; k.arabicMorning = wording; k.arabicEvening = wording; }
            }
            keep.add(k);
        }
        d.adhkar = keep;

        // The order the reader asked for, in his own words: أذكار الصباح كاملة في قسم لوحدها،
        // وأذكار المساء كاملة في قسم لوحدها، والدعاء للنفس الأول وبعده التحصين. So: the whole
        // morning chapter, the whole evening chapter, the du'as said for oneself, and then
        // everything else (including the du'as said for other people) under التحصين.
        //
        // Chapter 27 publishes the two times as separate recitations inside one entry. Where it
        // gives one wording only, that wording is said at both times, so the entry goes into both
        // lists with the book's own chapter title as its timing line. Where it gives a morning
        // wording and a separate evening one, each list gets its own wording. Nothing is written
        // by the app and nothing is duplicated into a third bucket.
        List<Dhikr> morning = new ArrayList<>(), evening = new ArrayList<>();
        Map<Integer, List<Dhikr>> byChapter = new LinkedHashMap<>();
        for (Dhikr k : d.adhkar) {
            List<Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
        }
        List<Dhikr> chapter27 = byChapter.get(27);
        if (chapter27 != null) {
            for (Dhikr k : chapter27) {
                String m = k.arabicMorning.isEmpty() ? k.arabic : k.arabicMorning;
                Dhikr mk = k.withArabic(m);
                morning.add(mk);
                // The book places one entry in the morning only, in its own instruction
                // ("إذا أصبحَ"). It is not an evening dhikr, so it is not in the evening list.
                if (eveningExcluded.contains(String.valueOf(k.hisn))) continue;
                boolean morningOnly = !k.timing.isEmpty()
                        && plainArabic(k.timing).contains("اصبح")
                        && k.arabicEvening.equals(k.arabicMorning);
                if (morningOnly) continue;
                String e = k.arabicEvening.isEmpty() ? m : k.arabicEvening;
                evening.add(k.withArabic(e));
            }
        }
        if (!morning.isEmpty()) {
            AdhkarGroup g = new AdhkarGroup();
            g.heading = "أذكار الصباح والمساء";
            g.title = "أذكار الصباح";
            g.entries = morning;
            d.adhkarGroups.add(g);
            g = new AdhkarGroup();
            g.title = "أذكار المساء";
            g.entries = evening;
            d.adhkarGroups.add(g);
        }
        // Which chapters are a du'a for someone else, and which are a du'a for oneself: read off
        // the book's own Arabic chapter title, plus a short list of chapters whose title names a
        // situation but whose du'a is said for another person (the deceased, a host, new parents).
        // Both rules are written out in docs/SOURCES.md. The "for someone else" chapters now sit
        // inside التحصين with everything else, because that is the order he asked for.
        int[] forOthers = {4, 47, 49, 54, 55, 56, 57, 58, 59, 60, 71, 73, 78, 79, 86, 87, 89, 90,
                91, 93, 100, 101, 112};
        Set<Integer> others = new java.util.HashSet<>();
        for (int n : forOthers) others.add(n);
        List<AdhkarGroup> self = new ArrayList<>(), rest = new ArrayList<>();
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
            if (isDua && !namesAnother) self.add(g);
            else rest.add(g);
        }
        if (!self.isEmpty()) {
            self.get(0).heading = "الدعاء للنفس";
            d.adhkarGroups.addAll(self);
        }
        if (!rest.isEmpty()) {
            rest.get(0).heading = "التحصين";
            d.adhkarGroups.addAll(rest);
        }

        // The occasions come from the bundled file unless a newer copy has been fetched from the
        // published source; see CalendarSync. A copy that does not parse is ignored, so a bad
        // download can never empty the screen.
        JSONObject cal = null;
        String live = CalendarSync.saved(c);
        if (CalendarSync.usable(live)) {
            try { cal = new JSONObject(live); d.calendarLive = true; } catch (Exception ignored) { }
        }
        if (cal == null) cal = new JSONObject(read(c, "calendar.json"));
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

    /** Joins the Arabic of an array of source items, or "" when the source published none. */
    /** A string field, with a JSON null and a missing field both read as empty. */
    private static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }

    private static String arabicOf(JSONArray arr) {
        if (arr == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            String a = arr.optJSONObject(i) == null ? "" : arr.optJSONObject(i).optString("arabic", "");
            a = a == null ? "" : a.trim();
            if (a.isEmpty()) continue;
            if (b.length() > 0) b.append("\n\n");
            b.append(a);
        }
        return b.toString();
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
