# Notices and attribution

This repository redistributes text, data and one audio recording under the terms below. The
only audio file it ships is the adhan recording described near the end.

## Quran text

Tanzil Quran Text (Uthmani, Version 1.1)
Copyright (C) 2007-2026 Tanzil Project
License: Creative Commons Attribution 3.0

This copy of the Quran text is carefully produced, highly verified and continuously monitored by a group of specialists in Tanzil Project.

TERMS OF USE:
- Permission is granted to copy and distribute verbatim copies of this text, but CHANGING IT IS NOT ALLOWED.
- This Quran text can be used in any website or application, provided that its source (Tanzil Project) is clearly indicated, and a link is made to tanzil.net to enable users to keep track of changes.
- This copyright notice shall be included in all verbatim copies of the text, and shall be reproduced appropriately in all files derived from or containing substantial portion of this text.

Source: https://tanzil.net/download/ . Metadata: https://tanzil.net/res/text/metadata/quran-data.xml .

## Fonts

KFGQPC HAFS Uthmanic Script, Version 2.2 (Quran Complex, King Fahd Complex for the Printing of the Holy Quran), `android-app/app/src/main/assets/fonts/uthmanic_hafs.ttf`, sha256 a6e59510dcaf3ec99db49427321a035ed94af555ffc7d27e7f430b5fd5e179f8. Obtained from https://fonts.quran.ws/assets/fonts/uthmanic-hafs-v22.ttf . The Complex publishes the digital copy of the Madinah Mushaf for free use in software and digital publishing (https://qurancomplex.gov.sa/mushaf-printing).

Amiri Quran, `android-app/app/src/main/assets/fonts/amiri_quran.ttf`, sha256 8fa95faaf7bd18b71789f6f57312003e30c5029218a035e5baf613a0222ab82d. Source: https://github.com/aliftype/amiri . Licence: SIL Open Font License 1.1.

One codepoint only: U+06DF (ARABIC SMALL HIGH ROUNDED ZERO). The KFGQPC Hafs build maps it to the dotted-circle glyph, so the app draws that single mark from Amiri Quran, which carries the small circle the printed mushaf shows. Every other character is drawn by KFGQPC Hafs.

## Mushaf page images

The 604 page images in `android-app/app/src/main/assets/pages/` are the digital copy of the
Madinah Mushaf published by the King Fahd Complex for the Printing of the Holy Quran
(https://qurancomplex.gov.sa/mushaf-printing). They are shipped unaltered.

Pages 1 and 2 of the Complex's copy are illuminated medallion plates. The app draws those two
pages itself, in the frame of the ordinary pages, and that frame (`assets/pages/frame.webp`) is
the border of page 3 of the same digital copy with that page's text removed: the plate's own
shape and colour, not a redrawn version. See `docs/pages-1-2.md`.

## Adhkar text and audio

Data and recitation: OpenDua (https://opendua.org), CC BY 4.0. OpenDua states it claims no rights in the religious text itself.
Attribution required: "Data: OpenDua. Recitation: Muhammad Jumah for OpenDua."

## Recitation audio for the Quran

The recitation is the work of the reciter, Mishary Rashid Alafasy. The per-ayah files are published by everyayah.com and served by the Islamic Network CDN. everyayah.com publishes no licence; Maqra (https://github.com/Abdalla-Eldoumani/maqra) mirrored the files and asks users to credit the reciter and everyayah.com, link back, keep use non-commercial, and not alter the recordings.

This repository therefore carries URLs and hashes only. No audio file is included, and none may be bundled into a published app without a written grant.

## Prayer times and calendar

Aladhan (https://aladhan.com) for calculation methods. adhan-js (https://github.com/batoulapps/adhan-js), MIT. hijridate (Umm al-Qura KACST month table), MIT.

## Authority for the Hijri month

Egypt's Dar al-Ifta (https://www.dar-alifta.org) announces the confirmed start of each Hijri month after sighting. Dates computed in this repository are expected dates, not the religious date.

## Adhan audio (bundled)

"The Adhan - Muslim Call to Prayer - Aaqib Azeez.mp3"
File: `android-app/app/src/main/res/raw/adhan.mp3`
sha256 0faa59e2028bbb2f60a670b53ec89ffcf628f3c195b43fb41d9bdbc99000c1b3
Length 1:26, MP3, 44.1 kHz stereo, 133 kbps.
Source: https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3
Uploader: Wikimedia Commons user Atcovi, who published it as their own work and dedicated it to
the public domain under CC0 1.0 Universal (https://creativecommons.org/publicdomain/zero/1.0/).
The recording is credited on the file page to Aaqib Azeez.

CC0 places the recording in the public domain: it may be copied, redistributed and bundled
without conditions. We credit the uploader and the reciter anyway.

What was checked before bundling: the file page's licence metadata reads CC0, the uploader marks
it as own work, and the recording was played back and transcribed to confirm it is a complete
standard adhan (Allahu akbar four times, the two shahadas twice each, hayya ala al-salah twice,
hayya ala al-falah twice, allahu akbar twice, la ilaha illa allah). The hash above is the exact
file in the APK.

What could not be checked: the uploader's own-work claim is theirs to make. There is no separate
chain of custody from the recording studio to Wikimedia Commons. If that is not good enough for a
published release, the alternatives are a recording commissioned or donated directly by a muadhin
with a signed grant, or shipping the app without a bundled adhan and letting the reader choose a
file from their own device.
