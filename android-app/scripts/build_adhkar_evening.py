"""The evening wording of the morning/evening adhkar, taken from the source's own brackets.

Hisn al-Muslim publishes morning and evening as one chapter. Where the evening wording differs,
the published Arabic text carries it inline in a bracket: "[وإذا أمسى قال: ...]". This script
extracts exactly those sentences, verbatim, and writes them out per entry. It invents nothing:
an entry with no such bracket is left out, and the app shows it once, labelled as said in both.

Source: hisnmuslim.com chapter 27, saved at scripts/data/hisn-27.json
"""
import json, re, os

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, 'data', 'hisn-27.json')
OUT = os.path.join(HERE, '..', 'app', 'src', 'main', 'assets', 'adhkar-evening.json')

def clean(s):
    s = s.strip()
    s = re.sub(r'^\[|\]$', '', s).strip()
    s = re.sub(r'^\(\(|\)\)$', '', s).strip()
    s = re.sub(r'^و?إذا\s+أمسى\s+قال\s*:\s*', '', s).strip()
    s = re.sub(r'^قال\s*:\s*', '', s).strip()
    return s

def main():
    raw = json.load(open(SRC, encoding='utf-8-sig'))
    chapter = raw['أذكار الصباح والمساء']
    out = {}
    skipped = {}
    for item in chapter:
        text = item['ARABIC_TEXT']
        parts = []
        for b in re.findall(r'\[[^\]]*\]', text):
            if 'أمسى' in b or 'أمسيت' in b:
                c = clean(b)
                if c:
                    parts.append(c)
        # the published text abbreviates some of these with "..." — it is not the full du'a, so
        # it is not shown as one; those entries stay in the "said in both" list instead.
        parts = [p for p in parts if not p.rstrip().endswith('...')]
        if parts:
            out[str(item['ID'])] = parts
        elif re.search(r'\[[^\]]*أمسى', text):
            skipped[str(item['ID'])] = 'the source gives this one abbreviated with "..."' 
    data = {
        'source': 'hisnmuslim.com, chapter 27 (أذكار الصباح والمساء)',
        'url': 'https://www.hisnmuslim.com/api/ar/27.json',
        'note': 'The evening wording exactly as the published text carries it, inside the bracket '
                'that begins «وإذا أمسى قال». Entries with no such bracket are not listed here: '
                'they are said the same morning and evening and the app shows them once, labelled.',
        'skipped': skipped,
        'entries': out,
    }
    with open(OUT, 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
    print('entries with a separate evening wording:', len(out), '->', sorted(out, key=int))
    for k in sorted(out, key=int):
        print(' ', k, out[k][0][:70])

if __name__ == '__main__':
    main()
