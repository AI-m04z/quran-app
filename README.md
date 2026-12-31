# Quran app for Android

A working Android app with the full mushaf, per-ayah recitation, the adhkar with their references, prayer times and the Hijri calendar. It ships with the verified data it reads, and it refuses to open if that data does not match the counts and hashes recorded in the repository.

The app is in `android-app/`. The data it reads, and the scripts that build and check it, are in `data/` and `scripts/`.

One rule governs the whole repository: **no religious text is typed by hand or generated.** Every Arabic string in `data/` was copied from a named publisher, and `scripts/verify_data.py` re-checks the numbers on demand.

## Screenshots

Taken from the app itself, at a phone's size (1080 × 2340).

| | |
| --- | --- |
| ![reading screen](docs/screenshots/01-reading.png) | ![adhkar](docs/screenshots/02-adhkar.png) |
| **المصحف** — the Madinah mushaf page by page, with the reader's own zoom and a player bar for the recitation. | **الأذكار** — أذكار الصباح والمساء with the count, the timing, the virtue, the narrator, the grade and the reference on every card. |
| ![prayer times](docs/screenshots/03-prayer.png) | ![settings](docs/screenshots/04-settings.png) |
| **الصلاة** — today's times for the reader's own place, the qibla, and the adhan he chooses. | **الإعدادات** — the reciter, the adhan sounds, the page size, the text size and the theme. |

**Installing it:** [docs/INSTALL.md](docs/INSTALL.md) walks through it in Arabic, including the
warning Android shows and what to do about it.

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
| `android-app/` | The Android app: four screens, a font-size control, no third-party libraries |

## The Android app

Four screens, all reading the verified files bundled in `android-app/app/src/main/assets/`:

- **المصحف** - all 114 surahs. Tap a surah, then tap any ayah to hear it recited (streamed from everyayah.com, one file per ayah).
- **الأذكار** - the 232 ready adhkar, grouped by chapter, each with its Hisn al-Muslim reference and its repeat count.
- **الصلاة** - today's prayer times for Cairo, the next one highlighted with a countdown, and the method it was calculated with.
- **المناسبات** - the upcoming Islamic dates, each marked *expected* or *confirmed*.

**Text size.** A- and A+ in the header change the text size from 85% to 180%, applied to the Quran text and the adhkar, and remembered between launches. The app also honours the phone's own font-size setting, so the two multiply: a user who has already enlarged text system-wide gets that on top. The layout scrolls rather than clipping at the largest size.

### Build the APK

The build needs JDK 17, Android SDK platform 35, build-tools 35.0.0 and Gradle 8.9. No third-party libraries are used, so the build needs no network once the Android Gradle Plugin is cached.

```
cd android-app
echo "sdk.dir=/path/to/android-sdk" > local.properties
gradle assembleRelease     # or assembleDebug
```

The APK lands in `android-app/app/build/outputs/apk/release/app-release.apk`.

### Install it

Download the APK from the releases page on a phone, open it, and allow installing from that source when Android asks. It is signed with the standard Android debug key, so Android will warn that the app is from an unknown developer; that is expected for an app that is not on Play.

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
- **Voice-based recitation teaching.** Listening to a reciter and correcting them needs speech recognition and per-word alignment; it is not in this build.
- **Adhan notifications and reminder scheduling.** The times are shown in the app; there is no background notification yet.
- **A release signing key.** The APK is signed with the debug key so it can be installed directly.

## Dates are not the religious date

The Hijri calendar here is computed with the Umm al-Qura month table. In Egypt the month begins when Dar al-Ifta announces the sighting, which can differ by a day. Every date is labelled *expected*; the app shows the confirmed date once Dar al-Ifta publishes it. Details in [docs/CALENDAR.md](docs/CALENDAR.md).

## Licence

Code: MIT. Data: under the terms of each source, recorded in [NOTICE.md](NOTICE.md) and [docs/SOURCES.md](docs/SOURCES.md).
