# Notices and attribution

This repository redistributes text and data under the terms below. It ships no audio files.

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
