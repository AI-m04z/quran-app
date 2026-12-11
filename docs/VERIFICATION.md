# What was checked, and the numbers

Three scripts, all reproducible:

```
python3 scripts/verify_data.py                    # 39 offline checks
python3 scripts/verify_against_second_source.py   # compares the text to an independent copy
python3 scripts/check_audio_hashes.py --sample 20 # downloads ayahs and checks their hashes
```

Each exits non-zero on failure. A failure is a stop, not a warning.

## Quran text

- 6236 ayahs in 114 surahs. Per-surah counts match Tanzil's own metadata for all 114.
- The `.txt` download merges the basmala into the first ayah of 112 surahs; the `.xml` download keeps it in a separate `bismillah` attribute. Rebuilding every ayah from the XML (`basmala` + `text`) reproduces the `.txt` letter for letter on all 6236 ayahs, and the build stops if one disagrees.
- Surah 1's first ayah is the basmala itself; surah 9 carries none.
- 20 ayahs carry no vowel marks: the disconnected letters (الم, حم, يس and so on). Every other ayah carries tashkeel.
- SHA-256 of `quran-uthmani.txt`: `bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8`, recorded in `data/quran/edition.json` and in `data/quran/verification.json`, which is the file the app must assert against at startup.
- Metadata: 30 juz, 604 pages, 15 sajda positions.

### Against a second, independent copy

`scripts/verify_against_second_source.py` fetches the same edition as served by alquran.cloud, strips diacritics and word spacing on both sides, and compares letter by letter.

- 6236 ayahs compared.
- **2 differences, both in 12:39 and 12:41**, and both are the other copy carrying an extra alef maksura: `يَٰصَىٰحِبَىِ` where Tanzil has `يَٰصَٰحِبَىِ`.
- Any difference outside those two fails the script. It is on the list because it was read and explained, not because it was tolerated.

## Recitation audio

- 6236 files, named `SSSAAA.mp3`, one per ayah, each bound to its global ayah number by the surah's own first-ayah offset. A check confirms the file name matches its surah and ayah, and that no file is bound to two ayahs.
- Byte size, MD5 and SHA-256 recorded for each, from Maqra's mirror manifest, which checks every file against everyayah.com's own checksum list.
- 6234 of 6236 match that upstream list. `037152.mp3` and `078040.mp3` do not, and the manifest says so.
- Sampled downloads against the live host: **8 of 8 matched** the recorded size and SHA-256 (seed 471, seed fixed so the sample is reproducible). Run `--sample 20` for a wider check.
- **Host finding:** cdn.islamic.network serves the same ayah with the same byte length but different bytes (66 bytes differ near the end of 4:57). The manifest therefore points at everyayah.com as primary. An app that verifies hashes against the CDN would fail on every ayah.
- What this does not prove: that the recitation matches the text word for word. That needs speech recognition, and it is not claimed here.

## Adhkar

- 267 entries in 132 chapters, matching the Hisn al-Muslim structure. Numbering runs 1 to 267 with no gaps, and every number exists in hisnmuslim.com's independent publication of the same book.
- Every entry carries: its book reference (`Hisn al-Muslim, no. N`), a hash of its own text, a repeat count, and an explicit grading position.
- Text compared against the second edition, after normalizing diacritics: 153 entries match exactly, 49 match once hisnmuslim's instruction prefix is removed, 37 are entries where OpenDua carries an instruction and no recitation, and 28 differ beyond that. 19 of those fall below 0.9 similarity and are listed in `data/adhkar/review-flagged.json`.
- Ship status, counted by the test: **232 ready, 19 needs-review, 16 blocked-missing-citation.**
- Grading: the book carries gradings in its footnotes, but neither OpenDua nor the hisnmuslim.com API publishes them. Every entry therefore has `grading: null` with a note saying why, and the app must not show a grade it does not have.
- 249 of 267 entries have a recording; the rest do not exist upstream yet.

## Calendar

- 48 Hijri months (1447 to 1450 AH), 264 dated occurrences, every one labelled `expected`.
- Three agreements recorded inside `hijri-calendar.json`: 1 Rajab 1448 computed as 2026-12-10, which is what Dar al-Ifta announced; 2 Rajab 1448 computed as 2026-12-11, the date their own site header showed; 1 Ramadan 1448 computed as 2027-02-08, the date Egypt's astronomy institute published as expected.
- No fast is scheduled on an Eid day.
