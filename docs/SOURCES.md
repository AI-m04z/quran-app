# Sources, terms and what each one permits

Checked 2026-12-11. Costs are listed as money; there is no paid source in this layer.

## 1. Quran text: Tanzil Quran Text (Uthmani), v1.1

- Source: https://tanzil.net/download/ (text), https://tanzil.net/res/text/metadata/quran-data.xml (metadata)
- Licence: Creative Commons Attribution 3.0, with the publisher's own conditions in the copyright block that travels inside the file.
- What it permits: verbatim copies, distribution, and use in any website or application. Public redistribution of the text is allowed.
- What it requires: the text must not be changed; Tanzil must be named as the source; a link to tanzil.net must be present; the copyright notice must be reproduced in copies and in files derived from the text.
- Cost: free.
- Verified: 6236 ayahs, per-surah counts match the publisher's metadata, the `.txt` and `.xml` downloads agree letter for letter on all 6236 ayahs, the notice is intact, and the SHA-256 of the text file is recorded in `data/quran/edition.json`.
- Constraint for the app: never edit an ayah, keep the notice reachable, and link to Tanzil.

## 2. Per-ayah recitation audio: everyayah.com, served by the Islamic Network CDN

- Source: https://everyayah.com/data/Alafasy_128kbps/ and https://cdn.islamic.network/quran/audio/128/ar.alafasy/{ayah}.mp3
- Licence: **none published.** The site has no terms page, no licence file and no robots.txt (checked 2026-12-11). The one explicit statement on the site is in the timings disclaimer, asking for a link back. Maqra, which mirrors the same files, states plainly that it holds no rights and that one set's own info file says "Recitation license: UNKNOWN".
- What it permits: nothing is granted in writing. What the mirrors ask of users: credit the reciter and everyayah.com, link back, keep use non-commercial, do not alter the recordings.
- Cost: free to stream.
- What this repository does: ships URLs, byte sizes and SHA-256 hashes only. No audio file is stored or redistributed.
- Which host the hashes belong to: everyayah.com, and that is the primary URL in the manifest. **cdn.islamic.network serves the same ayah at the same bitrate and the same byte length, but it is not the same file.** On 4:57 (global ayah 550) the everyayah file hashes to `1f1da135...` and the CDN copy to `dacb8764...`, both 531353 bytes, with 66 bytes differing near the end and a different ETag. An app that verifies hashes must therefore use the everyayah URL, or hold a separate hash set for the CDN.
- Blocker: bundling the audio into a published app, or hosting the files, has no written permission. If the app is free, streams from the CDN, credits the reciter and everyayah.com and removes a recording on request, that is the defensible position. Anything beyond that needs a written grant from the reciter or the publisher.
- Verified: 6236 files named `SSSAAA.mp3`, byte sizes and hashes recorded. Two files (`037152.mp3`, `078040.mp3`) do not match everyayah.com's own published MD5 list; every other file does.

## 3. Adhkar: OpenDua v0.0.5 (Hisn al-Muslim edition)

- Source: https://opendua.org/downloads (dataset v0.0.5, released 2026-11-21)
- Licence: CC BY 4.0 for the dataset and the recordings. OpenDua states it claims no rights in the religious text itself.
- What it permits: redistribution, inclusion in an application, and commercial use, with attribution.
- What it requires: "Data: OpenDua. Recitation: Muhammad Jumah for OpenDua."
- Cost: free.
- Verified: 267 entries in 132 chapters; entry numbering 1..267 matches hisnmuslim.com's independent numbering exactly, so the Hisn al-Muslim reference on each entry is checkable.
- Gap: OpenDua publishes no hadith citations, and neither does the hisnmuslim.com API. Every entry carries its book reference ("Hisn al-Muslim, no. N"); none carries a hadith citation. 16 entries that are only a hadith narration are marked `blocked-missing-citation`.
- Audio: 249 of 267 entries have a recording; the rest do not yet exist upstream.

## 4. Cross-check source: hisnmuslim.com API

- Source: https://www.hisnmuslim.com/api/ar/{chapter}.json
- Licence: none published.
- What it is used for: the repeat count of each dhikr, a hash of an independent copy of the Arabic so the two editions can be compared, and the published Arabic chapter titles that name the sections on screen.
- What it is NOT used for, and why: the "why was this said" line. It was tried, on the owner's instruction, as a second source for the entries OpenDua leaves silent. For those entries its published text is the du'a itself plus a repeat note, so using it would either print the du'a twice under a "why" heading or print a repeat count as a reason. Those lines would be plausible and wrong, which is the one thing the adhkar must not be. The app shows the source's reason where OpenDua has one, and says plainly that the source gave no reason where it does not: 79 of the 232 shipped entries carry a reason.
- For the record: no religious text in this app comes from hisnmuslim.com. The section names do, and they are a list of occasions rather than scripture; the sources screen credits them.

## 5. Prayer times

- Method data: Aladhan, https://api.aladhan.com/v1/methods , free and keyless. Used to record the Egyptian method parameters (Fajr 19.5, Isha 17.5).
- Calculation: adhan-js, https://github.com/batoulapps/adhan-js , MIT. Runs on the device, so the adhan does not depend on a network call.
- Cost: free.

## 6. Hijri calendar

- Conversion: hijridate 2.3.0, MIT, implementing the Umm al-Qura (KACST) month table, valid 1924 to 2077.
- Authority: Egypt's Dar al-Ifta, https://www.dar-alifta.org . No public API, no terms page, no robots.txt. Used as a link target and, at most once a day, as a source for the confirmed current Hijri date, which their pages carry in the header. Details and the reading policy are in [CALENDAR.md](CALENDAR.md).

## 7. Word-level timings (not included yet)

- cpfair/quran-align, https://github.com/cpfair/quran-align : code MIT, generated timing data CC BY 4.0. It gives per-word start and end times for a reciter's per-ayah files, which is what a "follow the words while listening" feature needs. It is not in this layer yet.

## ترتيب الأذكار

قايمة الأذكار بقت بترتيب: أذكار الصباح والمساء، بعدها أدعية لنفسك، بعدها دعاء لغيرك،
بعدها بقية الأبواب. القاعدتين اللي اتقسّمت بيهم الأبواب مكتوبين هنا عشان أي حد يقدر
يراجعهم أو يغيّرهم:

1. **دعاء لغيرك** = باب عنوانه العربي بيسّم حد تاني كالمستفيد من الدعاء: فيه «لمن »،
   «للميت»، «للمريض»، «للضيف»، «للمتزوج»، «للمقيم»، «للمسافر»، «لصاحب»، «لأهل»،
   «للكافر»، «للأولاد». وكمان قايمة أبواب عنوانها بيوصف موقف لكن الدعاء فيها لحد تاني:
   4، 47، 49، 54، 55، 56، 57، 58، 59، 60، 71، 73، 78، 79، 86، 87، 89، 90، 91، 93،
   100، 101، 112.
2. **أدعية لنفسك** = باب عنوانه العربي يبدأ بـ «دعاء» أو «الدعاء» أو «من أدعية» ومش من
   الباب اللي فوق.
3. **بقية الأبواب** = أي باب تاني، بترتيب الكتاب.

باب ٢٧ (أذكار الصباح والمساء) بيتعرض زي ما الكتاب حاطه: باب واحد. المصدر بيدي الصيغة
المسائية جوه قوس على ٤ أذكار بس («وإذا أمسى قال: ...»)، فمفيش قايمة مسائية منفصلة
اتعملت بصياغة من عندنا.

### الصيغة المسائية: من فين جت

`scripts/build_adhkar_evening.py` بيقرأ `scripts/data/hisn-27.json` (باب ٢٧ من hisnmuslim.com)
وبيطلّع كل جملة مسائية مكتوبة في المصدر جوه قوس بيبدأ بـ «وإذا أمسى قال»، وينسخها زي ما هي في
`assets/adhkar-evening.json`. مفيش جملة مكتوبة بإيدينا.

النتيجة: ٣ أذكار ليها صيغة مسائية كاملة في المصدر (٧٧، ٧٨، ٨٩)، و٣ المصدر نفسه مختصرهم
بـ «...» (٨٠، ٨١، ٩٠) فمش بيتعرضوا كنص لوحدهم، وباقي الباب بيتعرض مرة واحدة تحت عنوان
«تقال في الصباح والمساء».


## أذكار الصباح والمساء: ما نُشر في 0.5.3

**النص.** من OpenDua v0.0.5 (CC BY 4.0)، وهو نفس المصدر اللي التطبيق بياخد منه الكتاب كله.
الباب ٢٧ فيه ٢٤ ذكر. ستة منهم (٧٧، ٧٨، ٨٠، ٨١، ٨٩، ٩٠) المصدر بينشر لهم صيغتين منفصلتين،
صباح ومساء، كتلاوتين في نفس الذكر؛ التطبيق بيعرض كل صيغة في قايمتها. الباقي ليه صيغة واحدة،
فبيظهر في القايمتين، وسطر «وقت القول» عليه هو عنوان الباب نفسه كما نشره المصدر:
«أذكار الصباح والمساء». ذكر واحد (٩٥) المصدر بيقول في تعليماته «إذا أصبحَ»، فمكانه الصباح
ومش في قايمة المساء.

**الخمس الموقوفة اللي دخلت.** ٧٧ و٨٠ و٨١ و٨٩ و٩٠ كانوا في `data/adhkar/review-flagged.json`
لأن نسختين من الكتاب مختلفين فيهم بأكثر من ٠٫٩ تشابه. اتقروا واحد واحد في ٢٤ ديسمبر ٢٠٢٦:
الاختلاف في كل واحد إن hisnmuslim.com بيطبع نص المساء مختصرًا بنقط «[وإذا أمسى قال: ...]»،
وOpenDua فيه الصيغتين كاملتين. يعني ده اختصار في نسخة، مش خلاف في النص، فدخلوا على نص OpenDua
الكامل. القرار والسببه مكتوبين في نفس الملف جنب كل ذكر. الأربعتاشر الباقيين لسه موقوفين لحد ما
حد يقراهم.

**الرواية والإسناد: مش موجودة، فمش متنشورة.** المصدرين اللي اتفحصوا مالهمش إسناد:

- OpenDua v0.0.5: عنده رواية عربية لـ٣٨ ذكر من ٢٦٧، وتعليمات عربية لـ٤٧. للباب ٢٧ مفيهوش ولا
  واحدة. اللي عنده بيتعرض على الكارت زي ما هو.
- hisnmuslim.com (واجهة `/api/ar/<chapter>.json`): كل عنصر فيه ست خانات بس — ID، ARABIC_TEXT،
  LANGUAGE_ARABIC_TRANSLATED_TEXT، TRANSLATED_TEXT، REPEAT، AUDIO. اتفحصت الفصول ١ و٢٧ و٣٤
  و١٠٠: صفر «رواه»، صفر «عن»، صفر «قال رسول». مفيش إسناد ولا تخريج ولا درجة في اللي بينشروه.

فالكارت في 0.5.3 فيه الذكر، وسطر وقت القول لما المصدر يقول، والرواية لما المصدر ينشرها،
والتكرار، والمرجع. ولا سطر بيتكتب من التطبيق، ولا درجة حديث بتتقال من غير مصدر بينشرها.
**hisnmuslim.com مش داخل في التطبيق:** ملف `assets/adhkar-evening.json` اللي كان فيه جمل منهم
اتشال في 0.5.3، ومفيش أي نص منهم في الـAPK.

**المناسبات من النت.** التطبيق بيقرا `data/calendar/hijri-calendar.json` من نفس المستودع
(`raw.githubusercontent.com`)، وبيحفظ آخر نسخة مقبولة على الجهاز. الملف بيترفض لو مش ملف التقويم
(مفيش مناسبات، أو مناسبة بلا اسم أو بلا تاريخ)، فالنسخة اللي جوه التطبيق بتفضل شغالة. التواريخ
نفسها لسه محسوبة بأم القرى وموسومة «متوقع» لحد ما دار الإفتاء تعلن.

## 0.5.4 — the takhrij of أذكار الصباح والمساء

Every entry in chapter 27 was checked against two publishers: the Encyclopedia page for the
hadith on dorar.net (which prints the muhaddith, the grade, the book and the number) and the
hadith's own record on sunnah.com or the printed collection. The per-entry result is in
`docs/research/ch27-isnad-status.md`; the machine-readable form the app reads is
`data/adhkar/takhrij-ch27.json`.

Pages used: dorar.net/h/Mk8kvN4p (78), /h/STB9QMQ4 (80), /h/OlXbDdU5 (83), /h/I5wiCmSV (92, 93),
/h/3occ9IPS (90), /h/g1qjT5BF (88), /h/7zOUK5Uc (87), /h/Cacuci2m and /h/TyJiEbtu and
/h/l6vOujM8 (81). Second sources: sunnah.com abudawud 5068, 5069, 5070, 5073, 5074, 5081, 5084,
5090, 1503; bukhari 3293, 6307; tirmidhi 3388, 3390, 3392, 3437, 2623; muslim 34, 2692, 408;
ibnmajah 925.

hisnmuslim.com publishes the text, the repeat count and the audio, and no isnad and no grade; the
API returns ID, ARABIC_TEXT, TRANSLATED, REPEAT and AUDIO only. It is the source of the wording
and the order, never of the grading.
