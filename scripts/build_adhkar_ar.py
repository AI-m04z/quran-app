#!/usr/bin/env python3
"""Builds the Arabic section names and the source's own context lines for the adhkar.

Section names: the published Arabic chapter titles of Hisn al-Muslim, taken from the
hisnmuslim.com API chapter files, which are the same 132 chapters in the same order as the
OpenDua v0.0.5 dataset the app ships (verified: every chapter holds the same number of entries).

Context line ("why"): the source's own narration or instruction for that entry, verbatim.
Nothing is written by this script and nothing is paraphrased. Where the source carries neither,
the entry gets no line and the app says so in Arabic instead of inventing a reason.
"""
import json, glob, sys, os

def load(p):
    return json.loads(open(p, encoding='utf-8-sig').read())

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
hisn_dir = sys.argv[1] if len(sys.argv) > 1 else '/tmp/hisn'
app = load(os.path.join(root, 'android-app/app/src/main/assets/adhkar.json'))

titles, counts = {}, {}
for i in range(1, 133):
    d = load(os.path.join(hisn_dir, '%d.json' % i))
    for chap, items in d.items():
        titles[i] = chap.strip()
        counts[i] = len(items)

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
    line = n or i
    if line:
        reasons[str(e['hisn_number'])] = line

out = {
    'note': ('Section names are the published Arabic chapter titles of Hisn al-Muslim. '
             'Each reason line is the source\'s own narration or instruction, verbatim; '
             'no reason is written by the app.'),
    'sections': {str(k): titles[k] for k in sorted(titles)},
    'reasons': reasons,
}
dest = os.path.join(root, 'android-app/app/src/main/assets/adhkar-ar.json')
with open(dest, 'w', encoding='utf-8') as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
print('sections', len(out['sections']), 'reasons', len(reasons), '->', dest)
