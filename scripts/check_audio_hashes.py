#!/usr/bin/env python3
"""Download a sample of ayah recordings and check them against the manifest.

This proves the file served for an ayah is the file the manifest describes. It
does not prove the recitation matches the text word for word; that would need
speech recognition, and it is stated as a limit rather than claimed as a pass.

    python3 scripts/check_audio_hashes.py --sample 20
"""
import argparse
import hashlib
import json
import os
import random
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sample", type=int, default=20)
    ap.add_argument("--seed", type=int, default=471)
    args = ap.parse_args()

    man = json.load(open(os.path.join(ROOT, "data", "audio",
                                      "manifest-mishari-alafasy-128kbps.json"), encoding="utf-8"))
    keys = sorted(man["ayahs"], key=int)
    pick = random.Random(args.seed).sample(keys, min(args.sample, len(keys)))
    pick.sort(key=int)
    bad = 0
    for key in pick:
        v = man["ayahs"][key]
        req = urllib.request.Request(v["url"], headers={"User-Agent": "quran-app verify"})
        with urllib.request.urlopen(req, timeout=60) as r:
            blob = r.read()
        digest = hashlib.sha256(blob).hexdigest()
        ok = digest == v["sha256"] and len(blob) == v["bytes"]
        bad += 0 if ok else 1
        print(f"{'OK  ' if ok else 'FAIL'} {v['file']}  surah {v['surah']}:{v['ayah']}  "
              f"{len(blob)} bytes  sha256 {digest[:16]}")
    print(f"\n{len(pick) - bad}/{len(pick)} sampled files match the manifest")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
