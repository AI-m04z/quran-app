# 0.5.4

The release that puts the research into the app. Every entry in أذكار الصباح والمساء now shows
what the hadith actually says and who graded it, and every entry that did not hold up is gone.

## What the reader sees

Each card carries, in this order:

- the du'a as the source prints it
- how many times it is said, where the source gives a number (`تُقال ١٠٠ مرة`)
- when it is said, where the source states a time
- the virtue the hadith promises, with its own reference (`فضله · ... (صحيح البخاري ٣٢٩٣)`)
- the narrator (`الراوي · أبو هريرة`)
- the grade with the book it comes from (`الدرجة · صحيح · صحيح البخاري ٣٢٩٣`)
- the reference in the book (`حصن المسلم · رقم ٩١`)

A line appears only when the verified record carries it. There is no placeholder, no «المصدر
ماذكرش», and no line written by the app itself.

## What was removed

| entry | why |
| --- | --- |
| 80 | ضعيف (الألباني: إسناده ضعيف، ضعيف أبي داود ٥١٠٩) |
| 89 | ضعيف (الألباني: إسناده ضعيف، ضعيف ابن ماجه ٣٠٣) |
| 81 | الحكم مختلف فيه: ضعيف عند الألباني، حسن عند ابن باز، وشعيب الأرناؤوط نبّه على عبدالله بن عنبسة. لم يتحقق من مصدرين متفقين |
| 90 (evening only) | صيغة المساء شاذة؛ صيغة الصباح باقية |
| 5، 19، 162 | المصدر يقطع النص بعلامة اختصار (...) فلا يُنسب إلى النبي ﷺ |

## What was corrected

- **87** stays, and the «ثلاث مرات» goes: the count came from a narration the muhaddithin called
  منكر. The du'a itself is صحيح.
- **83** stays without «صادقًا كان بها أو كاذبًا»: that addition is the منكرة part of the chain.
- **98** ships the wording that is actually established: «اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ
  مُحَمَّدٍ» (مسلم ٤٠٨), not the wording the book printed.

## The lists

أذكار الصباح ٢١، وأذكار المساء ١٩.

The count changed twice during this work. It was ٢٢ و٢٠ when entry 81 was still in; 81 came out
once its grading was read in full, so the shipped numbers are ٢١ و١٩.

## Where the record lives

`data/adhkar/takhrij-ch27.json` holds one entry per dhikr: narrator, muhaddith, book, number,
grade, the second source, the virtue with its reference, and the decision taken on it. The app
reads the same file from `assets/` and shows only what it holds. The full table with the links is
in `docs/research/ch27-isnad-status.md`.
