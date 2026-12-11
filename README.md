# Quran app for Android: verified data layer

The content layer for an Android Quran app: the mushaf text, per-ayah recitation references, the adhkar collection, prayer-time settings and the Hijri calendar for reminders.

The Android app itself is not in this repository yet. What is here is the part everything else depends on, checked and reproducible.

One rule governs the whole repository: **no religious text is typed by hand or generated.** Every Arabic string in `data/` was copied from a named publisher, and `scripts/verify_data.py` re-checks the numbers on demand.

## What is here

| Path | What it is |
| --- | --- |
| `data/quran/quran-uthmani.txt` | Tanzil Quran Text, Uthmani, v1.1, exactly as downloaded, copyright block intact |
| `data/quran/quran-uthmani.xml` | The same edition in Tanzil's XML, where the basmala is a separate attribute instead of being merged into the first ayah |
| `data/quran/quran-data.xml` | Tanzil metadata: 114 surahs, 30 juz, 604 pages, 15 sajdas |
| `data/quran/quran.json` | Generated: 114 surahs, 6236 ayahs, with `text`, `basmala` and `text_with_basmala` |
| `data/audio/manifest-mishari-alafasy-128kbps.json` | Generated: 6236 ayah audio URLs with byte size, MD5 and SHA-256. No audio files |
| `data/adhkar/opendua-v0.0.5.json` | OpenDua v0.0.5 (Hisn al-Muslim), verbatim, CC BY 4.0 |
| `data/adhkar/adhkar-index.json` | Generated: 267 entries with chapter, repeat count, text, audio URL and the Hisn al-Muslim reference |
| `data/adhkar/review-flagged.json` | The entries where two editions of Hisn al-Muslim disagree and a person should read them |
| `data/quran/verification.json` | The contract the app must assert at startup: counts and the text hash, or it refuses to show the mushaf |
| `data/calendar/hijri-calendar.json` | Generated: 48 Hijri months and 264 dated occurrences, every one labelled *expected* |
| `data/prayer/config.json` | The Egyptian calculation method, and why it is computed on the device |

## Build and check

```
pip install -r requirements.txt
python3 scripts/build_data.py       # quran.json, audio manifest, adhkar index
python3 scripts/build_calendar.py   # hijri-calendar.json
python3 scripts/verify_data.py                    # 39 checks, exits non-zero on any failure
python3 scripts/verify_against_second_source.py   # letter-by-letter check against an independent copy
python3 scripts/check_audio_hashes.py --sample 20 # downloads ayahs and checks their hashes
```

`scripts/fetch_hisnmuslim.py` refreshes the repeat counts and the cross-check hashes from hisnmuslim.com. It is only needed when that source changes.

## Sources and terms

Every dataset, its licence, what it permits, and what is still blocked is in [docs/SOURCES.md](docs/SOURCES.md). Short version:

- Quran text: Tanzil, CC BY 3.0, verbatim only, attribution and a link to tanzil.net required.
- Adhkar: OpenDua, CC BY 4.0, attribution required.
- Recitation audio: no written licence exists. The repository carries URLs and hashes, not files.
- Prayer times and calendar: computed on the device with MIT-licensed libraries.

What was checked, and the exact numbers, is in [docs/VERIFICATION.md](docs/VERIFICATION.md).

## Not here on purpose

- **Audio files.** everyayah.com publishes no licence, so the recordings are streamed and credited, never bundled.
- **Translations and tafsir.** They are separately copyrighted and none was needed for this layer.
- **Hadith citations for the adhkar.** No licence-clean dataset publishes them. 16 entries that are only a hadith narration are marked `blocked-missing-citation` rather than shipped without a reference.
- **The Android UI.** See [docs/ANDROID-BUILD.md](docs/ANDROID-BUILD.md) for what the build needs and what has already been proven to work.

## Dates are not the religious date

The Hijri calendar here is computed with the Umm al-Qura month table. In Egypt the month begins when Dar al-Ifta announces the sighting, which can differ by a day. Every date is labelled *expected*; the app shows the confirmed date once Dar al-Ifta publishes it. Details in [docs/CALENDAR.md](docs/CALENDAR.md).

## Licence

Code: MIT. Data: under the terms of each source, recorded in [NOTICE.md](NOTICE.md) and [docs/SOURCES.md](docs/SOURCES.md).
