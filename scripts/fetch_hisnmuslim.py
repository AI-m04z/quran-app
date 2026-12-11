#!/usr/bin/env python3
"""Fetch the Hisn al-Muslim numbering and repeat counts from hisnmuslim.com.

The site's public JSON API publishes, per entry: the Arabic text, the number of
times the dhikr is repeated, and an audio URL. It does not publish hadith
citations, and neither does OpenDua, so this file is used for two things only:

  1. the repeat count shown next to each dhikr (a factual attribute), and
  2. a second, independent copy of the Arabic to compare OpenDua against.

The comparison result is written to data/adhkar/hisnmuslim-crosscheck.json.
Nothing from this script is shipped as text; OpenDua is the shipped text.
"""
import concurrent.futures
import difflib
import hashlib
import json
import os
import re
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "data", "adhkar", "hisnmuslim-crosscheck.json")
FLAGS = os.path.join(ROOT, "data", "adhkar", "review-flagged.json")
OPENDUA = os.path.join(ROOT, "data", "adhkar", "opendua-v0.0.5.json")
BASE = "https://www.hisnmuslim.com/api/ar/{}.json"
CHAPTERS = range(1, 133)


def norm(text):
    text = re.sub(
        "[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u0653-\u0655\u06E9\u06DE\u200f\u200e]",
        "", text)
    for ch in ("\u0671", "\u0622", "\u0623", "\u0625", "\u0621"):
        text = text.replace(ch, "\u0627")
    text = re.sub("[^\u0621-\u063A\u0641-\u064A\u0627\\s]", "", text)
    return re.sub(r"\s+", " ", text).strip()


UA = "Mozilla/5.0 (compatible; quran-app data fetch)"


def fetch(chapter):
    req = urllib.request.Request(BASE.format(chapter), headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8-sig"))


def main():
    items = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        for data in pool.map(fetch, CHAPTERS):
            for chapter_title, entries in data.items():
                for e in entries:
                    text = norm(e.get("ARABIC_TEXT") or "")
                    items[e["ID"]] = {
                        "chapter": chapter_title,
                        "repeat": e.get("REPEAT"),
                        "normalized_chars": len(text),
                        "normalized_sha256": hashlib.sha256(text.encode()).hexdigest(),
                        "_text": text,
                    }
    # Compare against OpenDua here, so the unlicensed text never lands in a file
    # that could be committed. Only hashes, counts and numbers are written.
    od = json.load(open(OPENDUA, encoding="utf-8"))
    flagged = []
    for e in od["entries"]:
        number = int(e["sourceReference"])
        mine = []
        groups = [v.get("steps", []) for v in e.get("variations", [])]
        if e.get("steps"):
            groups.append(e["steps"])
        for steps in groups:
            for st in steps:
                if st.get("type") == "recitation":
                    for it in st.get("items", []):
                        mine.append((it.get("dua") or {}).get("arabic", ""))
        a = norm(" ".join(x for x in mine if x))
        theirs = items.get(number, {}).get("_text", "")
        if a and theirs and a != theirs and a not in theirs and theirs not in a:
            ratio = round(difflib.SequenceMatcher(None, a, theirs).ratio(), 3)
            if ratio < 0.9:
                flagged.append({
                    "hisn_number": number,
                    "slug": e["slug"],
                    "similarity": ratio,
                    "opendua_chars": len(a),
                    "hisnmuslim_chars": len(theirs),
                    "reason": "OpenDua and hisnmuslim.com differ in wording, or split instruction from recitation differently. Needs a human read before it is called verified.",
                })
    payload = {
        "source": "https://www.hisnmuslim.com/api/ar/{chapter}.json",
        "fetched_for": "Hisn al-Muslim entry numbering, repeat counts, and a hash of a second, independent copy of the Arabic for comparison",
        "text_policy": "The text itself is deliberately not stored here: hisnmuslim.com publishes no licence, so this repo keeps only a hash and a length, which is enough to re-run the comparison but is not a copy of their content.",
        "entry_count": len(items),
        "entries": {str(k): {kk: vv for kk, vv in v.items() if kk != "_text"} for k, v in sorted(items.items())},
    }
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=1)
    with open(FLAGS, "w", encoding="utf-8") as f:
        json.dump({
            "note": "Entries where two independent editions of Hisn al-Muslim disagree on the Arabic beyond a 0.9 similarity. Not to be called verified until a person reads them.",
            "count": len(flagged),
            "entries": flagged,
        }, f, ensure_ascii=False, indent=1)
    print(f"wrote {OUT}: {len(items)} entries, ids {min(items)}..{max(items)}")
    print(f"wrote {FLAGS}: {len(flagged)} flagged")


if __name__ == "__main__":
    main()
