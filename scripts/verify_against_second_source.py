#!/usr/bin/env python3
"""Compare the shipped Quran text against a second, independent copy.

The shipped text is Tanzil's Uthmani edition. This script fetches the same
edition as served by alquran.cloud, normalizes both sides, and fails on any
difference that is not on the documented list below.

A difference is a finding, not a footnote: the exit code is non-zero, and the
offending ayahs are printed with both readings. Word spacing is normalized away
on both sides, so only a difference in letters can fail this check.
"""
import json
import os
import re
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
URL = "https://api.alquran.cloud/v1/quran/quran-uthmani"
CACHE = "/tmp/alquran-cloud-quran-uthmani.json"

# Ayahs where the two publications differ, each one read and recorded.
# Anything outside this list is a hard failure.
KNOWN = {
    (12, 39): "the other copy writes an extra alef maksura: 'يَٰصَىٰحِبَىِ' against Tanzil's 'يَٰصَٰحِبَىِ'",
    (12, 41): "the same extra alef maksura as 12:39",
}


def norm(text):
    text = re.sub(
        "[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u0653-\u0655\u200f\u200e]",
        "", text)
    text = text.replace("\u0621\u0627", "\u0627")
    for ch in ("\u0671", "\u0622", "\u0623", "\u0625", "\u0621"):
        text = text.replace(ch, "\u0627")
    text = re.sub("[^\u0621-\u063A\u0641-\u064A\u0627]", "", text)
    return text


def fetch():
    if os.path.exists(CACHE):
        return json.load(open(CACHE, encoding="utf-8"))
    req = urllib.request.Request(URL, headers={"User-Agent": "quran-app verify"})
    with urllib.request.urlopen(req, timeout=60) as r:
        data = json.loads(r.read().decode("utf-8"))
    json.dump(data, open(CACHE, "w", encoding="utf-8"), ensure_ascii=False)
    return data


def main():
    shipped = json.load(open(os.path.join(ROOT, "data", "quran", "quran.json"), encoding="utf-8"))
    other = fetch()
    theirs = {(s["number"], a["numberInSurah"]): a["text"]
              for s in other["data"]["surahs"] for a in s["ayahs"]}
    basmala = norm(shipped["surahs"][1]["ayahs"][0]["basmala"])

    compared = 0
    diffs = []
    for s in shipped["surahs"]:
        for a in s["ayahs"]:
            key = (s["number"], a["number"])
            mine = norm(a["text"])
            theirs_text = norm(theirs[key])
            if theirs_text.startswith(basmala) and not mine.startswith(basmala):
                theirs_text = theirs_text[len(basmala):]
            compared += 1
            if mine != theirs_text:
                diffs.append((key, mine, theirs_text))

    unexpected = [d for d in diffs if d[0] not in KNOWN]
    print(f"compared {compared} ayahs against alquran.cloud's independent copy")
    print(f"differences: {len(diffs)}, of which documented: {len(diffs) - len(unexpected)}, "
          f"unexpected: {len(unexpected)}")
    for key, mine, other_text in diffs:
        mark = "known" if key in KNOWN else "UNEXPECTED"
        print(f"  {mark:10} {key[0]}:{key[1]}  ours={mine[:70]!r}  theirs={other_text[:70]!r}")
        if key in KNOWN:
            print(f"             reason: {KNOWN[key]}")
    if unexpected:
        print("\nFAIL: the two copies disagree somewhere that has not been read and explained")
        return 1
    print("\nPASS: every difference is on the documented list")
    return 0


if __name__ == "__main__":
    sys.exit(main())
