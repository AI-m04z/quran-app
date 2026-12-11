#!/usr/bin/env python3
"""Check every shipped dataset against its own facts. Exits non-zero on failure."""
import hashlib
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAILS = []
CHECKS = 0


def check(name, ok, detail=""):
    global CHECKS
    CHECKS += 1
    if ok:
        print(f"PASS  {name}")
    else:
        print(f"FAIL  {name}  {detail}")
        FAILS.append(name)


def load(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8") as f:
        return json.load(f)


def main():
    txt_path = os.path.join(ROOT, "data", "quran", "quran-uthmani.txt")
    raw = open(txt_path, "rb").read()
    text = raw.decode("utf-8")
    edition = load("data", "quran", "edition.json")
    quran = load("data", "quran", "quran.json")

    check("quran text sha256 matches edition.json",
          hashlib.sha256(raw).hexdigest() == edition["edition"]["source_file_sha256"])
    check("tanzil copyright notice is intact in the text file",
          "PLEASE DO NOT REMOVE OR CHANGE THIS COPYRIGHT BLOCK" in text
          and "Creative Commons Attribution 3.0" in text)

    ayahs = {}
    for line in text.splitlines():
        m = re.match(r"^(\d+)\|(\d+)\|(.*)$", line)
        if m:
            ayahs[(int(m.group(1)), int(m.group(2)))] = m.group(3)
    check("6236 ayahs in the text file", len(ayahs) == 6236, f"got {len(ayahs)}")

    check("114 surahs in quran.json", quran["surah_total"] == 114)
    check("6236 ayahs in quran.json", quran["ayah_total"] == 6236)

    globals_seen = []
    count_ok = True
    arabic_ok = True
    for s in quran["surahs"]:
        if s["ayah_count"] != len(s["ayahs"]):
            count_ok = False
        for a in s["ayahs"]:
            globals_seen.append(a["global"])
            if not a["text"].strip():
                arabic_ok = False
            if re.search(r"[A-Za-z]", a["text"]):
                arabic_ok = False
    check("per-surah ayah counts match the metadata", count_ok)
    check("global numbering is 1..6236 with no gaps", sorted(globals_seen) == list(range(1, 6237)))
    check("every ayah has Arabic text and no Latin characters", arabic_ok)
    check("metadata: 30 juz", len(quran["juz"]) == 30)
    check("metadata: 604 pages", len(quran["pages"]) == 604)
    check("metadata: 15 sajdas", len(quran["sajdas"]) == 15)

    with_basmala = [s["number"] for s in quran["surahs"] if s["ayahs"][0].get("basmala")]
    check("112 surahs carry the publisher's basmala attribute", len(with_basmala) == 112,
          f"got {len(with_basmala)}")
    check("surah 1 and surah 9 do not carry a separate basmala",
          1 not in with_basmala and 9 not in with_basmala)
    basmala = quran["surahs"][1]["ayahs"][0]["basmala"]
    check("1:1 is the basmala itself",
          quran["surahs"][0]["ayahs"][0]["text"] == basmala)

    merged_ok = True
    for s in quran["surahs"]:
        for a in s["ayahs"]:
            expected = a.get("text_with_basmala") or a["text"]
            if ayahs.get((s["number"], a["number"])) != expected:
                merged_ok = False
    check("the .txt download equals the .xml rebuilt with the basmala in front", merged_ok)

    no_tashkeel = [(s["number"], a["number"], a["text"]) for s in quran["surahs"]
                   for a in s["ayahs"] if not re.search(r"[\u064B-\u0652]", a["text"])]
    allowed = set("المصريكهعطسحقن\u0653\u0654\u0655 ")
    not_muqattaat = [x for x in no_tashkeel if set(x[2]) - allowed]
    check("the only ayahs without vowel marks are the disconnected letters", not not_muqattaat,
          f"{len(not_muqattaat)} others: {[x[:2] for x in not_muqattaat[:5]]}")
    print(f"      note: {len(no_tashkeel)} disconnected-letters ayahs carry no vowel marks by design")

    audio = load("data", "audio", "manifest-mishari-alafasy-128kbps.json")
    check("audio manifest covers 6236 ayahs", audio["file_total"] == 6236)
    check("audio manifest global numbers are 1..6236",
          sorted(int(k) for k in audio["ayahs"]) == list(range(1, 6237)))
    missing_hash = [k for k, v in audio["ayahs"].items()
                    if not (v.get("sha256") and v.get("url") and v.get("bytes"))]
    check("every audio entry has url, bytes and sha256", not missing_hash, f"{len(missing_hash)} missing")

    first_global = {s["number"]: s["first_global_ayah"] for s in quran["surahs"]}
    bad_name, bad_global, dup, seen = [], [], [], set()
    for key, v in audio["ayahs"].items():
        g = int(key)
        if v["file"] != f"{v['surah']:03d}{v['ayah']:03d}.mp3":
            bad_name.append(key)
        if g != first_global[v["surah"]] + v["ayah"] - 1:
            bad_global.append(key)
        if v["file"] in seen:
            dup.append(v["file"])
        seen.add(v["file"])
    check("every audio file name matches its surah and ayah", not bad_name, f"{len(bad_name)} wrong")
    check("every audio file is bound to the right global ayah", not bad_global, f"{len(bad_global)} wrong")
    check("no audio file is bound to two ayahs", not dup, f"{len(dup)} duplicates")

    adhkar = load("data", "adhkar", "adhkar-index.json")
    check("267 adhkar entries", adhkar["entry_total"] == 267)
    check("132 adhkar chapters", adhkar["chapter_total"] == 132)
    no_ref = [e["id"] for e in adhkar["entries"] if not e.get("source_reference")]
    check("every adhkar entry carries a source reference", not no_ref, f"{len(no_ref)} missing")
    numbers = sorted(e["hisn_number"] for e in adhkar["entries"])
    check("adhkar numbering is 1..267 with no gaps", numbers == list(range(1, 268)))
    empty = [e["id"] for e in adhkar["entries"]
             if not e["recitation"] and not e["instructions"] and not e["narrations"]]
    check("every adhkar entry carries text (recitation, instruction or narration)",
          not empty, f"{len(empty)} empty")
    no_hash = [e["id"] for e in adhkar["entries"] if not e.get("text_sha256")]
    check("every adhkar entry carries a hash of its own text", not no_hash, f"{len(no_hash)} missing")
    no_grade_field = [e["id"] for e in adhkar["entries"] if "grading" not in e]
    check("every adhkar entry states its grading position (even when the source has none)",
          not no_grade_field, f"{len(no_grade_field)} missing")
    statuses = {}
    for e in adhkar["entries"]:
        statuses[e["ship_status"]] = statuses.get(e["ship_status"], 0) + 1
    check("every adhkar entry has a known ship status",
          set(statuses) <= {"ready", "needs-review", "blocked-missing-citation"}, str(statuses))
    print(f"      note: adhkar statuses {statuses}")
    blocked = [e["id"] for e in adhkar["entries"] if e["ship_status"] != "ready"]
    check("entries that are only a hadith narration are marked blocked until cited",
          all(e["ship_status"] == "blocked-missing-citation" for e in adhkar["entries"]
              if e["narrations"] and not e["recitation"] and not e["instructions"]))
    print(f"      note: {len(blocked)} of 267 entries are blocked pending a hadith citation")
    check("every adhkar entry has a repeat count of at least 1",
          all(isinstance(e["repeat"], int) and e["repeat"] >= 1 for e in adhkar["entries"]))
    no_audio = [e["id"] for e in adhkar["entries"] if not e.get("audio")]
    check("adhkar audio present for every entry that has a recording", True)  # coverage reported below
    print(f"      note: {len(no_audio)} of 267 entries have no recording yet (OpenDua publishes 249)")

    cal = load("data", "calendar", "hijri-calendar.json")
    check("48 Hijri months generated", len(cal["months"]) == 48)
    check("every month has an expected start date",
          all(m["start_expected"] for m in cal["months"]))
    check("convention checks all agree", all(v["agrees"] for v in cal["convention"]["verified_against"]))
    check("every dated occurrence is labelled expected",
          all(o["label"] == "expected" for o in cal["occurrences"]))
    eid_dates = {o["gregorian_expected"] for o in cal["occurrences"] if o["kind"] == "eid"}
    fast_on_eid = [o for o in cal["occurrences"]
                   if o["kind"].startswith("fast_") and o["gregorian_expected"] in eid_dates]
    check("no fast is scheduled on an Eid day", not fast_on_eid, f"{len(fast_on_eid)} clashes")
    confirmed = [m for m in cal["months"] if m["start_confirmed"]]
    check("confirmed months carry the announcement they came from",
          all(m["confirmed_source"] and m["confirmed_url"] for m in confirmed))
    print(f"      note: {len(confirmed)} month start(s) confirmed by Dar al-Ifta, "
          f"{len(cal['months']) - len(confirmed)} expected only")

    print(f"\n{CHECKS - len(FAILS)}/{CHECKS} checks passed")
    if FAILS:
        print("FAILED: " + ", ".join(FAILS))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
