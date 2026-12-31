# Page plates: what a smaller APK would cost

Measured on 2025-12-31 over a random sample of 20 of the 604 plates (1080 px wide, WebP), then
scaled to the book.

| variant | per page | all 604 plates | against today | APK (84.3 MB today) |
| --- | --- | --- | --- | --- |
| as shipped | 113 KB | 68 MB | — | 84 MB |
| re-encode q70 | 111 KB | 65 MB | 2% smaller | 84 MB |
| re-encode q50 | 96 KB | 58 MB | 15% smaller | 74 MB |
| 900 px wide, q70 | 92 KB | 55 MB | 18% smaller | 71 MB |
| 810 px wide, q70 | 84 KB | 51 MB | 25% smaller | 67 MB |

q50 measured 39.2 dB PSNR against the original (min 38.7), which is visually clean on screen but is
already the point where the strokes soften.

**A third of the APK is not reachable this way.** Cutting 28 MB means the plates would have to fall
to about 66 KB a page, which needs roughly 720 px wide or lower, and that is upscaled back to a
1080-wide screen: the Arabic gets soft at the size people read it. The plates are the largest thing
in the APK (68 MB of 84 MB) but they are already near the floor for their resolution.

If the size matters more than the sharpness, the honest options are, in order of how little they
cost the reader:

1. 810 px plates, q70: 67 MB APK, 20% smaller, text slightly soft on a 1080-wide screen.
2. Ship plates for only part of the mushaf and fetch the rest on first view: the APK drops a lot,
   but the app is no longer whole offline, which is the point of the plates.
3. Leave the plates and take the smaller wins elsewhere: the tafsir pack is 4.6 MB, `quran.json`
   1.6 MB, the adhkar 0.6 MB. Together under 7 MB.

None of these is applied. The numbers are here so the decision can be made with them in view.
