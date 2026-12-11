# Pages 1 and 2

The Madinah Mushaf's first two pages are not framed pages: they are two opening
medallion plates. Pages 3–604 in this app are the Quran Complex's own artwork,
untouched.

## Standing decision: these two pages are ordinary pages

The user's decision (11 Dec 2026, stated twice): pages 1 and 2 must look like
every other page in the app, with just the rectangular frame. The Complex's
illuminated opening plates, the white medallion on a green field and the ornate
surah cartouche, must **never** be drawn for them. In the code this is
`MainActivity.isPlainPage()`; those pages are composed, not drawn from their
plate. Do not let the plate reconstruction bring the medallion back.

Pages 1 and 2 here are **composed by this app**, not by the Complex:

- The frame is drawn by the app (`MainActivity.drawPlateFrame`): a pale green
  band, colour `#C0E2C9` and 70 px wide, on the same lines as plate 3 of the
  Complex's digital copy (x 0–70 and 1010–1080, y 73–143 and 1657–1727) round a
  white field. It is drawn rather than copied so no plate artwork is modified,
  and its outer edge is straight where the print has a slight scallop.
- The text is al-Fatiha (page 1) and al-Baqarah 1–5 (page 2), from the same
  Tanzil text the rest of the app uses, shaped with the KFGQPC Uthmanic Hafs
  font. The glyph size is chosen per page so the text fills the frame the way a
  printed page fills it: these two pages hold far fewer words than a printed
  page, so their glyphs are larger than the plates'.
- Line breaks inside these two pages are ours. The 604 page breaks themselves
  are Tanzil's.

So: the text is Tanzil's, the frame and the layout of these two pages are ours.
The 602 framed plates are not altered in any way.

## Text mode

Text mode is a reconstruction of the plate, not a separate reader view. It
draws the same frame, the same header row (surah name at the left, juz at the
right) and the same ayah text for that page. Every line is drawn on its own and
stretched by the small amount it falls short, so lines reach both margins the
way the printed page's do; the last line of the page, and a short line such as
the basmala, is centred instead of stretched. Arabic letters join inside a word
and never across a space, so drawing a line on its own keeps the shaping the
font intends.
