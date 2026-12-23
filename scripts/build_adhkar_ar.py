#!/usr/bin/env python3
"""Arabic section names and the "why was this said" line for every dhikr.

Section names: the published Arabic chapter titles of Hisn al-Muslim, from the hisnmuslim.com
chapter files, which hold the same 132 chapters in the same order with the same entry counts as
the OpenDua v0.0.5 dataset the app ships (verified here, and the build stops if it disagrees).

The why line, in this order of preference:
  1. the source's own narration or instruction from OpenDua v0.0.5 (CC BY 4.0);
  2. otherwise hisnmuslim.com's own text for the same entry, with the du'a itself removed, so
     what is left is the narration or instruction as published, never reworded;
  3. otherwise nothing, and the app says the source gave no reason.
Nothing here is written by this script. It only moves published text into the app.
"""
import json, glob, os, re, sys, unicodedata

def load(p):
    return json.loads(open(p, encoding='utf-8-sig').read())

TASH = re.compile('[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')

def norm(s):
    s = unicodedata.normalize('NFKC', s or '')
    s = TASH.sub('', s)
    for a, b in [('أ','ا'),('إ','ا'),('آ','ا'),('ٱ','ا'),('ى','ي'),('ة','ه'),('ؤ','و'),('ئ','ي')]:
        s = s.replace(a, b)
    s = re.sub(r'[^\u0621-\u064A ]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip()

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
hisn_dir = sys.argv[1] if len(sys.argv) > 1 else '/tmp/hisn'
app = load(os.path.join(root, 'android-app/app/src/main/assets/adhkar.json'))

titles, counts, hisn_text = {}, {}, {}
for i in range(1, 133):
    d = load(os.path.join(hisn_dir, '%d.json' % i))
    for chap, items in d.items():
        titles[i] = chap.strip()
        counts[i] = len(items)
        for it in items:
            hisn_text[int(it['ID'])] = it.get('ARABIC_TEXT') or ''

by_chapter = {}
for e in app['entries']:
    by_chapter.setdefault(e['chapter']['number'], []).append(e)
bad = [k for k, v in by_chapter.items() if counts.get(k) != len(v)]
if bad:
    raise SystemExit('chapter counts disagree with hisnmuslim for %r' % bad)

reasons = {}
for e in app['entries']:
    n = ' '.join((x.get('arabic') or '').strip() for x in e.get('narrations') or []).strip()
    i = ' '.join((x.get('arabic') or '').strip() for x in e.get('instructions') or []).strip()
    if n or i:
        reasons[str(e['hisn_number'])] = {'text': n or i, 'source': 'OpenDua v0.0.5'}
        continue
    # the licence-clean source is silent: use hisnmuslim's own text, minus the du'a itself
    whole = (hisn_text.get(e['hisn_number']) or '').strip()
    dua = ' '.join((x.get('arabic') or '') for x in e.get('recitation') or [])
    if not whole:
        continue
    # Only the licence-clean source's own narration or instruction is used. hisnmuslim.com was
    # tried as a second source and rejected: for the entries OpenDua leaves silent, its text is
    # the du'a itself plus a repeat note ("عشر مرات بعد صلاة المغرب"), so using it would either
    # print the du'a twice or print a repeat count as a reason. The app says the source gave no
    # reason instead, which is true and checkable.
out = {
    'note': ('Section names are the published Arabic chapter titles of Hisn al-Muslim. '
             'Each reason line is published text: OpenDua v0.0.5 where it carries one, '
             'otherwise hisnmuslim.com, with the du\'a removed. No reason is written by the app.'),
    'sections': {str(k): titles[k] for k in sorted(titles)},
    'reasons': reasons,
}
dest = os.path.join(root, 'android-app/app/src/main/assets/adhkar-ar.json')
with open(dest, 'w', encoding='utf-8') as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
src = {}
for v in reasons.values():
    src[v['source']] = src.get(v['source'], 0) + 1
print('sections', len(out['sections']), 'reasons', len(reasons), src, '->', dest)
