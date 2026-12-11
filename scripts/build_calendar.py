#!/usr/bin/env python3
"""Build the Hijri calendar layer: expected month starts and notable days.

Every date this script writes is a CALCULATION. In Egypt the start of a Hijri
month is set by sighting and announced by Dar al-Ifta, and a calculation can be
a day away from the announcement. So each date is labelled "expected". The only
dates labelled "confirmed" are months Dar al-Ifta has actually announced, and
each carries the source of that announcement.

Convention: Umm al-Qura (KACST) month table as implemented by hijridate 2.3.0.
It is named here because a calculation is only honest if you say which one.
"""
import json
import os
from hijridate import Hijri

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
YEARS = range(1447, 1451)

MONTHS = [
    (1, "محرم", "Muharram"),
    (2, "صفر", "Safar"),
    (3, "ربيع الأول", "Rabi al-Awwal"),
    (4, "ربيع الآخر", "Rabi al-Thani"),
    (5, "جمادى الأولى", "Jumada al-Ula"),
    (6, "جمادى الآخرة", "Jumada al-Akhirah"),
    (7, "رجب", "Rajab"),
    (8, "شعبان", "Sha'ban"),
    (9, "رمضان", "Ramadan"),
    (10, "شوال", "Shawwal"),
    (11, "ذو القعدة", "Dhul-Qa'dah"),
    (12, "ذو الحجة", "Dhul-Hijjah"),
]

# Month starts Dar al-Ifta has announced, with the announcement. Grows as they
# publish; only these override the calculation.
CONFIRMED = {
    "1448-07": {
        "start": "2026-12-10",
        "source": "Egypt's Dar al-Ifta announced that Thursday 10 December 2026 is 1 Rajab 1448, after sighting on the evening of Wednesday 9 December 2026 (29 Jumada al-Akhirah).",
        "url": "https://www.cairo.gov.eg/en/news/2026/december/10/b8d94605b4c7430a9c7d55c4eb8c2163",
    },
}

IFTAR_URL = "https://www.dar-alifta.org/ar/fatwa/details/12497"
WHITE_DAYS_URL = "https://www.dar-alifta.org/ar/fatwa/details/12420"
MON_THU_URL = "https://www.dar-alifta.org/ar/fatwa/details/19840"
ASHURA_URL = "https://www.dar-alifta.org/ar/fatwa/details/21972"
ARAFAH_URL = "https://www.dar-alifta.org/ar/Fatwa/Details/17228"

DAYS = [
    {
        "id": "hijri-new-year", "name_ar": "غرة المحرم", "name_en": "First of Muharram",
        "recurrence": "hijri", "month": 1, "day": 1, "kind": "new_year", "lead_days": 7,
        "description": "The first day of the Hijri year.",
        "source": None, "verified": True,
    },
    {
        "id": "tasua", "name_ar": "تاسوعاء", "name_en": "Tasu'a (9 Muharram)",
        "recurrence": "hijri", "month": 1, "day": 9, "kind": "fast_recommended", "lead_days": 2,
        "description": "A recommended fast. Dar al-Ifta says the most complete practice is to fast the ninth, tenth and eleventh of Muharram.",
        "source": ASHURA_URL, "verified": True,
    },
    {
        "id": "ashura", "name_ar": "عاشوراء", "name_en": "Ashura (10 Muharram)",
        "recurrence": "hijri", "month": 1, "day": 10, "kind": "fast_recommended", "lead_days": 2,
        "description": "A recommended fast; fasting it alone is permitted according to Dar al-Ifta.",
        "source": ASHURA_URL, "verified": True,
    },
    {
        "id": "rajab-start", "name_ar": "غرة رجب", "name_en": "First of Rajab",
        "recurrence": "hijri", "month": 7, "day": 1, "kind": "season", "lead_days": 7,
        "description": "The first day of Rajab, one of the four sacred months.",
        "source": None, "verified": True,
    },
    {
        "id": "isra-miraj", "name_ar": "الإسراء والمعراج", "name_en": "Isra and Mi'raj (27 Rajab, as commonly observed)",
        "recurrence": "hijri", "month": 7, "day": 27, "kind": "night", "lead_days": 3,
        "description": None,
        "note": "Observed by many on 27 Rajab. The date is not fixed by an authenticated text, so the app shows the date only, with no claim about the night.",
        "source": None, "verified": False,
    },
    {
        "id": "mid-shaban", "name_ar": "ليلة النصف من شعبان", "name_en": "Mid-Sha'ban (15 Sha'ban)",
        "recurrence": "hijri", "month": 8, "day": 15, "kind": "night", "lead_days": 3,
        "description": None,
        "note": "Observed by many. No virtue text is shipped for it in this build.",
        "source": None, "verified": False,
    },
    {
        "id": "ramadan-start", "name_ar": "أول رمضان", "name_en": "First of Ramadan",
        "recurrence": "hijri", "month": 9, "day": 1, "kind": "fast_obligatory", "lead_days": 14,
        "description": "The first day of fasting in Ramadan.",
        "source": "Qur'an 2:185", "verified": True,
    },
    {
        "id": "laylat-al-qadr", "name_ar": "ليلة القدر (المرجّحة)", "name_en": "Laylat al-Qadr (27 Ramadan, the most commonly expected night)",
        "recurrence": "hijri", "month": 9, "day": 27, "kind": "night", "lead_days": 3,
        "description": None,
        "note": "The night is not fixed to one date. The app shows the commonly expected night and says so; it never states it as certain.",
        "source": None, "verified": False,
    },
    {
        "id": "eid-fitr", "name_ar": "عيد الفطر", "name_en": "Eid al-Fitr (1 Shawwal)",
        "recurrence": "hijri", "month": 10, "day": 1, "kind": "eid", "lead_days": 3,
        "description": "The first day of Shawwal. Fasting on it is not allowed.",
        "source": None, "verified": True,
    },
    {
        "id": "six-of-shawwal", "name_ar": "الست من شوال", "name_en": "Six days of Shawwal",
        "recurrence": "hijri_range", "month": 10, "from": 2, "to": 7, "kind": "fast_recommended", "lead_days": 1,
        "description": "Six recommended fasts within Shawwal. They do not have to be consecutive; Dar al-Ifta allows spreading them over the month.",
        "source": IFTAR_URL, "verified": True,
    },
    {
        "id": "arafah", "name_ar": "يوم عرفة", "name_en": "Day of Arafah (9 Dhul-Hijjah)",
        "recurrence": "hijri", "month": 12, "day": 9, "kind": "fast_recommended", "lead_days": 2,
        "description": "A recommended fast for those not standing at Arafah in Hajj.",
        "source": ARAFAH_URL, "verified": True,
    },
    {
        "id": "eid-adha", "name_ar": "عيد الأضحى", "name_en": "Eid al-Adha (10 Dhul-Hijjah)",
        "recurrence": "hijri", "month": 12, "day": 10, "kind": "eid", "lead_days": 3,
        "description": "The first day of Eid al-Adha. Fasting on it is not allowed.",
        "source": None, "verified": True,
    },
    {
        "id": "tashreeq", "name_ar": "أيام التشريق", "name_en": "Days of Tashreeq (11-13 Dhul-Hijjah)",
        "recurrence": "hijri_range", "month": 12, "from": 11, "to": 13, "kind": "fast_forbidden", "lead_days": 1,
        "description": "Fasting on these days is not allowed.",
        "source": None, "verified": True,
    },
    {
        "id": "first-ten-dhul-hijjah", "name_ar": "عشر ذي الحجة", "name_en": "First ten days of Dhul-Hijjah",
        "recurrence": "hijri_range", "month": 12, "from": 1, "to": 10, "kind": "season", "lead_days": 7,
        "description": "The first ten days of Dhul-Hijjah.",
        "source": None, "verified": True,
    },
    {
        "id": "white-days", "name_ar": "الأيام البيض", "name_en": "White days (13-15 of each Hijri month)",
        "recurrence": "monthly", "days": [13, 14, 15], "kind": "fast_recommended", "lead_days": 1,
        "description": "The 13th, 14th and 15th of each Hijri month; Dar al-Ifta defines the white days as these three.",
        "source": WHITE_DAYS_URL, "verified": True,
    },
    {
        "id": "monday-thursday", "name_ar": "صيام الاثنين والخميس", "name_en": "Fasting on Mondays and Thursdays",
        "recurrence": "weekly", "weekdays": ["Monday", "Thursday"], "kind": "fast_recommended", "lead_days": 1,
        "description": "Weekly recommended fasts, calculated on the Gregorian week, not on the Hijri calendar.",
        "source": MON_THU_URL, "verified": True,
    },
]

CALC_NOTE = (
    "Computed with the Umm al-Qura (KACST) month table as implemented by hijridate 2.3.0. "
    "A calculation is not the religious date: in Egypt the month starts when Dar al-Ifta "
    "announces the sighting, and that can differ from this by a day."
)


def hijri_to_iso(y, m, d):
    try:
        return Hijri(y, m, d).to_gregorian().isoformat()
    except ValueError:
        return None


def month_length(y, m):
    return Hijri(y, m, 1).month_length()


def build_months():
    out = []
    for y in YEARS:
        for num, ar, en in MONTHS:
            key = f"{y}-{num:02d}"
            expected = hijri_to_iso(y, num, 1)
            conf = CONFIRMED.get(key)
            out.append({
                "hijri_year": y,
                "hijri_month": num,
                "key": key,
                "name_ar": ar,
                "name_en": en,
                "length_expected_days": month_length(y, num),
                "start_expected": expected,
                "start_confirmed": conf["start"] if conf else None,
                "confirmed_source": conf["source"] if conf else None,
                "confirmed_url": conf["url"] if conf else None,
                "statement_url": "https://www.dar-alifta.org/en/media/press-releases",
            })
    return out


def build_occurrences():
    out = []
    for y in YEARS:
        for d in DAYS:
            rec = d["recurrence"]
            pairs = []
            if rec == "hijri":
                pairs = [(d["month"], d["day"])]
            elif rec == "hijri_range":
                pairs = [(d["month"], x) for x in range(d["from"], d["to"] + 1)]
            elif rec == "monthly":
                pairs = [(m, x) for m in range(1, 13) for x in d["days"]]
            elif rec == "weekly":
                continue
            for m, day in pairs:
                iso = hijri_to_iso(y, m, day)
                if not iso:
                    continue
                key = f"{y}-{m:02d}"
                conf = CONFIRMED.get(key)
                out.append({
                    "day_id": d["id"],
                    "name_ar": d["name_ar"],
                    "name_en": d["name_en"],
                    "kind": d["kind"],
                    "hijri": f"{y}-{m:02d}-{day:02d}",
                    "hijri_text": f"{day} {dict((n, en) for n, ar, en in MONTHS)[m]} {y}",
                    "gregorian_expected": iso,
                    "label": "expected",
                    "month_start_expected": hijri_to_iso(y, m, 1),
                    "month_start_confirmed": conf["start"] if conf else None,
                    "notify_days_before": d["lead_days"],
                })
    out.sort(key=lambda o: (o["gregorian_expected"], o["day_id"]))
    return out


def main():
    months = build_months()
    occurrences = build_occurrences()
    doc = {
        "convention": {
            "id": "umm-al-qura-kacst-hijridate-2.3.0",
            "description": CALC_NOTE,
            "range_covered": f"{YEARS[0]}-{YEARS[-1]} AH",
            "verified_against": [
                {
                    "claim": "1 Rajab 1448 = 2026-12-10",
                    "computation": hijri_to_iso(1448, 7, 1),
                    "authority": "Egypt's Dar al-Ifta announcement, 9 December 2026",
                    "url": CONFIRMED["1448-07"]["url"],
                    "agrees": hijri_to_iso(1448, 7, 1) == CONFIRMED["1448-07"]["start"],
                },
                {
                    "claim": "Dar al-Ifta's own site header on 2026-12-11 shows 2 Rajab 1448",
                    "computation": hijri_to_iso(1448, 7, 2),
                    "authority": "https://www.dar-alifta.org/en/service/lunar-months-moon-sighting",
                    "agrees": hijri_to_iso(1448, 7, 2) == "2026-12-11",
                },
                {
                    "claim": "Egyptian astronomy institute expectation: 1 Ramadan 1448 = 2027-02-08 (sighting on the evening of 7 February 2027)",
                    "computation": hijri_to_iso(1448, 9, 1),
                    "authority": "National Research Institute of Astronomy and Geophysics, reported 29 November 2026",
                    "url": "https://www.elwatannews.com/news/details/8406571",
                    "agrees": hijri_to_iso(1448, 9, 1) == "2027-02-08",
                },
            ],
            "labelling": {
                "expected": "A calculated date. Shown with the word 'expected' (متوقع).",
                "confirmed": "A date Dar al-Ifta has announced after sighting. Replaces the calculation in the app.",
            },
        },
        "authority": {
            "name_ar": "دار الإفتاء المصرية",
            "name_en": "Egypt's Dar al-Ifta",
            "role": "Determines the beginning and end of each Hijri month in Egypt by sighting, through committees across the country, and announces the result.",
            "service_page": "https://www.dar-alifta.org/en/service/lunar-months-moon-sighting",
            "statements_page": "https://www.dar-alifta.org/en/media/press-releases",
            "statements_page_ar": "https://www.dar-alifta.org/ar/media/press-releases",
            "readable": True,
            "how_to_read": "Their pages are server-rendered and carry the confirmed current Hijri date in the page header as two spans after the labels 'Hijri Date' and 'Gregorian Date'.",
            "no_public_api": True,
            "terms_found": False,
            "robots_found": False,
            "reading_policy": "Read the header date at most once a day, cache it, never scrape the statement archive, and always offer the link. The statement, not the app, is the authority.",
        },
        "months": months,
        "days": DAYS,
        "occurrences": occurrences,
        "weekly_rule": next(d for d in DAYS if d["recurrence"] == "weekly"),
    }
    out = os.path.join(ROOT, "data", "calendar", "hijri-calendar.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
    print(f"wrote {out}: {len(months)} months, {len(occurrences)} dated occurrences, {len(DAYS)} rules")


if __name__ == "__main__":
    main()
