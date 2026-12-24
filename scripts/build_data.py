#!/usr/bin/env python3
"""Build the app-facing JSON files from the verbatim sources kept in data/.

Every Arabic string in the output is copied from a file in data/ that came from
a named upstream source. This script only restructures; it never retypes or
corrects a single letter. Run it after replacing any source file, then run
scripts/verify_data.py.
"""
import hashlib
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def path(*parts):
    return os.path.join(ROOT, *parts)


QURAN_TXT = path("data", "quran", "quran-uthmani.txt")
QURAN_META = path("data", "quran", "quran-data.xml")
QURAN_XML = path("data", "quran", "quran-uthmani.xml")
MAQRA = path("data", "audio", "maqra-mishari-alafasy-128kbps.json")
OPENDUA = path("data", "adhkar", "opendua-v0.0.5.json")
HISN = path("data", "adhkar", "hisnmuslim-crosscheck.json")

CDN = "https://cdn.islamic.network/quran/audio/128/ar.alafasy/{n}.mp3"
EVERYAYAH = "https://everyayah.com/data/Alafasy_128kbps/{s:03d}{a:03d}.mp3"


def sha256_file(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def read_quran_text():
    """Read the publisher's own two formats.

    The .txt download merges the basmala into the first ayah of every surah
    except 9. The .xml download keeps it in a separate bismillah attribute on
    that ayah. The XML is therefore the structural source: text without the
    basmala, plus the basmala where the publisher attaches one. Both files are
    kept in the repo so the two can be compared.
    """
    raw = open(QURAN_TXT, encoding="utf-8").read()
    notice = [l.lstrip("# ").rstrip() for l in raw.splitlines() if l.startswith("#")]
    merged = {}
    for line in raw.splitlines():
        m = re.match(r"^(\d+)\|(\d+)\|(.*)$", line)
        if m:
            merged[(int(m.group(1)), int(m.group(2)))] = m.group(3)
    xml = open(QURAN_XML, encoding="utf-8").read()
    ayahs, basmala = {}, {}
    for block in re.findall(r'<sura index="(\d+)"[^>]*>(.*?)</sura>', xml, re.S):
        sura = int(block[0])
        for aya in re.finditer(r'<aya index="(\d+)" text="([^"]*)"(?: bismillah="([^"]*)")?\s*/>', block[1]):
            n = int(aya.group(1))
            ayahs[(sura, n)] = aya.group(2)
            if aya.group(3):
                basmala[sura] = aya.group(3)
    return raw, notice, ayahs, basmala, merged


def read_meta():
    xml = open(QURAN_META, encoding="utf-8").read()

    def rows(tag):
        return [dict(re.findall(r'(\w+)="([^"]*)"', m)) for m in re.findall(rf"<{tag} [^>]*/>", xml)]

    return {
        "suras": rows("sura"),
        "juz": rows("juz"),
        "pages": rows("page"),
        "sajdas": rows("sajda"),
        "hizbs": rows("hizb"),
    }


def build_quran():
    raw, notice, ayahs, basmala, merged = read_quran_text()
    meta = read_meta()
    suras = []
    for s in meta["suras"]:
        number = int(s["index"])
        start = int(s["start"])
        count = int(s["ayas"])
        items = []
        for a in range(1, count + 1):
            text = ayahs.get((number, a))
            if text is None:
                raise SystemExit(f"missing ayah {number}:{a}")
            item = {"number": a, "global": start + a, "text": text}
            if a == 1 and number in basmala:
                item["basmala"] = basmala[number]
                item["text_with_basmala"] = basmala[number] + " " + text
                if merged.get((number, a)) != item["text_with_basmala"]:
                    raise SystemExit(f"txt and xml disagree on {number}:1")
            elif merged.get((number, a)) != text:
                raise SystemExit(f"txt and xml disagree on {number}:{a}")
            items.append(item)
        suras.append({
            "number": number,
            "name_arabic": s["name"],
            "name_transliteration": s["tname"],
            "name_english": s["ename"],
            "revelation": s["type"],
            "revelation_order": int(s["order"]),
            "rukus": int(s["rukus"]),
            "ayah_count": count,
            "first_global_ayah": start + 1,
            "ayahs": items,
        })
    doc = {
        "edition": {
            "id": "tanzil-uthmani-1.1",
            "title": "Tanzil Quran Text (Uthmani, Version 1.1)",
            "source_url": "https://tanzil.net/download/",
            "metadata_url": "https://tanzil.net/res/text/metadata/quran-data.xml",
            "licence": "Creative Commons Attribution 3.0, verbatim only: changing the text is not allowed",
            "copyright_notice": notice,
            "source_file": "data/quran/quran-uthmani.txt",
            "source_file_sha256": sha256_file(QURAN_TXT),
        },
        "ayah_total": sum(s["ayah_count"] for s in suras),
        "surah_total": len(suras),
        "basmala_note": (
            "In the publisher's .txt download the basmala is merged into the first ayah of every "
            "surah except 9; in the .xml download it sits in a separate bismillah attribute on that "
            "ayah, and both files agree letter for letter (checked at build time). The app shows "
            "each ayah as 'text' and renders the basmala from the 'basmala' field, which is the "
            "publisher's own string, never typed in. Audio files for a first ayah may include the "
            "basmala, so 'text_with_basmala' is kept for word timing."
        ),
        "juz": meta["juz"],
        "pages": meta["pages"],
        "sajdas": meta["sajdas"],
        "hizbs": meta["hizbs"],
        "surahs": suras,
    }
    out = path("data", "quran", "quran.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, separators=(",", ":"))
    edition = {
        "edition": doc["edition"],
        "ayah_total": doc["ayah_total"],
        "surah_total": doc["surah_total"],
        "juz_total": len(doc["juz"]),
        "page_total": len(doc["pages"]),
        "sajda_total": len(doc["sajdas"]),
        "basmala_note": doc["basmala_note"],
    }
    with open(path("data", "quran", "edition.json"), "w", encoding="utf-8") as f:
        json.dump(edition, f, ensure_ascii=False, indent=1)
    print(f"quran.json: {doc['surah_total']} surahs, {doc['ayah_total']} ayahs")
    return doc


def build_audio(quran):
    m = json.load(open(MAQRA, encoding="utf-8"))
    col = {c: i for i, c in enumerate(m["columns"])}
    starts = {s["number"]: s["first_global_ayah"] - 1 for s in quran["surahs"]}
    files = {}
    for row in m["files"]:
        name = row[col["name"]]
        mm = re.match(r"^(\d{3})(\d{3})\.mp3$", name)
        if not mm:
            continue
        s, a = int(mm.group(1)), int(mm.group(2))
        if a == 0:
            continue
        global_n = starts[s] + a
        files[global_n] = {
            "surah": s,
            "ayah": a,
            "file": name,
            "bytes": row[col["bytes"]],
            "md5": row[col["md5"]],
            "sha256": row[col["sha256"]],
            "md5_state": row[col["md5_state"]],
            "url": EVERYAYAH.format(s=s, a=a),
            "url_alternate": CDN.format(n=global_n),
        }
    doc = {
        "reciter": {
            "name": "Mishari Rashid Alafasy",
            "slug": "mishari-alafasy-128kbps",
            "bitrate": "128 kbps",
            "upstream": m["source_url"],
            "upstream_mirrored_at": m["mirrored_at"],
        },
        "hashes_from": "https://github.com/Abdalla-Eldoumani/maqra (manifests/audio/mishari-alafasy-128kbps.json)",
        "hash_host_note": (
            "The hashes above are of the files everyayah.com serves, which is why the primary URL "
            "points there. cdn.islamic.network serves the same ayah at the same bitrate and the same "
            "byte length, but 66 bytes differ near the end of the file and its ETag differs, so the "
            "same hash does not verify against the CDN copy. Checked on 4:57 (global 550) on "
            "2026-12-11: everyayah sha256 1f1da135..., CDN sha256 dacb8764..., both 531353 bytes."
        ),
        "licence_note": (
            "The recitation is the reciter's work. Neither everyayah.com nor cdn.islamic.network "
            "publishes a written redistribution licence; see docs/SOURCES.md. Ship as streaming URLs "
            "with attribution and a removal-on-request policy, not as bundled files, until a written "
            "grant exists."
        ),
        "file_total": len(files),
        "ayahs": files,
    }
    out = path("data", "audio", "manifest-mishari-alafasy-128kbps.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
    print(f"audio manifest: {len(files)} ayah files")
    return doc


def build_adhkar():
    od = json.load(open(OPENDUA, encoding="utf-8"))
    hisn = json.load(open(HISN, encoding="utf-8"))["entries"]
    flags_path = path("data", "adhkar", "review-flagged.json")
    flagged_numbers = set()
    if os.path.exists(flags_path):
        flagged_numbers = {x["hisn_number"] for x in json.load(open(flags_path, encoding="utf-8"))["entries"]
                           if not x.get("resolved")}
    chapters = {c["id"]: c for c in od["chapters"]}
    reciters = {r["id"]: r for r in od.get("reciters", [])}
    index = []
    for e in od["entries"]:
        number = int(e["sourceReference"])
        recitation, instructions, narrations, audio = [], [], [], []
        step_groups = [v.get("steps", []) for v in e.get("variations", [])]
        if e.get("steps"):
            step_groups.append(e["steps"])
        for steps in step_groups:
            for st in steps:
                if st.get("type") == "recitation":
                    for it in st.get("items", []):
                        dua = it.get("dua") or {}
                        recitation.append({
                            "arabic": dua.get("arabic", ""),
                            "transliteration": dua.get("transliteration", ""),
                            "translation": dua.get("translation", ""),
                        })
                    for rec in st.get("recordings", []):
                        audio.append({
                            "url": rec["url"],
                            "duration_seconds": rec.get("durationSeconds"),
                            "reciter": reciters.get(rec.get("reciterId"), {}).get("name", ""),
                        })
                elif st.get("type") == "instruction":
                    instructions.append({
                        "arabic": st.get("arabic", ""),
                        "translation": st.get("translation", ""),
                    })
                elif st.get("type") == "narration":
                    narrations.append({
                        "arabic": st.get("arabic", ""),
                        "translation": st.get("text", ""),
                    })
        is_narration = e.get("type") == "narration"
        chapter = chapters.get(e["chapterId"], {})
        h = hisn.get(str(number), {})
        blob = "\u0001".join(
            [r["arabic"] for r in recitation] + [i["arabic"] for i in instructions]
            + [n["arabic"] for n in narrations])
        # The source itself abbreviates a few du'as with "...". A card that ends mid-sentence is
        # not a complete du'a, and completing it from memory is not allowed, so those entries are
        # held back until a source that publishes the full wording is found.
        abbreviated = any("..." in (r.get("arabic") or "") or "\u2026" in (r.get("arabic") or "")
                          for r in recitation)
        index.append({
            "id": e["id"],
            "hisn_number": number,
            "chapter": {"number": chapter.get("number"), "title": chapter.get("title")},
            "title": e["title"],
            "slug": e["slug"],
            "tags": e.get("tags", []),
            "repeat": h.get("repeat") or 1,
            "recitation": recitation,
            "instructions": instructions,
            "narrations": narrations,
            "text_sha256": hashlib.sha256(blob.encode("utf-8")).hexdigest(),
            "grading": None,
            "grading_note": (
                "Hisn al-Muslim carries a grading for many entries in the book's footnotes. Neither "
                "OpenDua v0.0.5 nor the hisnmuslim.com API publishes those gradings, so none is shown "
                "here. The app must not display a grade it does not have."
            ),
            "ship_status": ("blocked-source-abbreviated" if abbreviated
                            else "blocked-missing-citation" if is_narration
                            else "needs-review" if number in flagged_numbers
                            else "ready"),
            "audio": audio,
            "source_reference": f"Hisn al-Muslim, no. {number}",
            "hadith_citations": [],
            "hadith_citations_note": (
                "Neither OpenDua v0.0.5 nor the hisnmuslim.com API publishes hadith citations. "
                "The book-level reference above is verified; the hadith citation is not present in "
                "any licence-clean dataset checked, so it is left empty rather than guessed."
            ),
        })
    doc = {
        "source": {
            "name": "OpenDua v0.0.5 (Hisn al-Muslim edition)",
            "url": "https://opendua.org/downloads",
            "licence": "CC BY 4.0 (data and audio); OpenDua claims no rights in the religious text itself",
            "attribution": "Data: OpenDua (opendua.org). Recitation: Muhammad Jumah for OpenDua.",
            "downloaded": "2026-12-11",
        },
        "entry_total": len(index),
        "chapter_total": len(od["chapters"]),
        "entries": index,
    }
    with open(path("data", "adhkar", "adhkar-index.json"), "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
    from collections import Counter
    counts = Counter(e["ship_status"] for e in index)
    print(f"adhkar index: {len(index)} entries, statuses {dict(counts)}")
    return doc
    return doc


def norm(text):
    text = re.sub(
        "[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u0653-\u0655\u06E9\u06DE\u200f\u200e]",
        "", text)
    for ch in ("\u0671", "\u0622", "\u0623", "\u0625", "\u0621"):
        text = text.replace(ch, "\u0627")
    text = re.sub("[^\u0621-\u063A\u0641-\u064A\u0627\\s]", "", text)
    return re.sub(r"\s+", " ", text).strip()


def write_contract(quran, audio, adhkar):
    doc = {
        "edition": quran["edition"]["id"],
        "text_sha256": quran["edition"]["source_file_sha256"],
        "expected": {
            "surahs": quran["surah_total"],
            "ayahs": quran["ayah_total"],
            "juz": len(quran["juz"]),
            "pages": len(quran["pages"]),
            "sajdas": len(quran["sajdas"]),
            "audio_files": audio["file_total"],
            "adhkar_entries": adhkar["entry_total"],
            "adhkar_chapters": adhkar["chapter_total"],
        },
        "app_contract": (
            "The app must assert every number above, and the hash of the text it ships, before it "
            "renders a single ayah. If any value differs, it must refuse to show the mushaf and say "
            "the data failed its check. A missing check is worse than a crash: a wrong ayah is not "
            "recoverable by an update."
        ),
    }
    out = path("data", "quran", "verification.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
    print(f"verification.json: {doc['expected']}")


def main():
    quran = build_quran()
    audio = build_audio(quran)
    adhkar = build_adhkar()
    write_contract(quran, audio, adhkar)


if __name__ == "__main__":
    main()
