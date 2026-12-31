# 0.5.9

Three of the four development items. The fourth is measured and written down, not shipped, because
it cannot be done without making the Arabic harder to read.

## 1. Tests for the version comparison and the update check

`UpdateCheckTest`, 10 tests, no device and no network: how versions compare (0.5.10 against 0.5.9,
a `v` prefix, a missing component, nonsense, null), when a newer tag is offered, and the two ways
the update notice has been wrong:

- an unreadable installed version must never read as `"0"`, because zero is older than every
  release and the newest build then offers an update to itself;
- `"0"`, `"0.0.0"` and blank strings are not versions at all.

`UpdateCheck.known()` now rejects those, `newerTag()` returns null without a usable installed
version, and `check()` does nothing rather than guess. The version-code arithmetic a release depends
on (`major*10000 + minor*100 + patch`) is pinned there too, so a change on either side of the
build/repo boundary is caught.

## 2. Al-Fatiha plays with no network

The seven ayahs ship inside the app (`assets/recitation/Alafasy_128kbps/`), 779 KB together. The
first play copies the ayah into the cache and plays it from there; nothing is fetched. Other surahs
behave as before: streamed, then kept on the device.

`OfflineRecitationTest` checks that every ayah is present and is a real MP3 of plausible size, and
that a play takes its bytes from the app: only the local copy is registered with the player, so a
network attempt would fail to prepare.

## 3. The plates: measured, not recompressed

See `docs/PLATE-SIZE.md`. The short version: the plates are 68 MB of an 84 MB APK and are already
near their floor. A legible re-encode saves 15% (q50); reaching a third of the APK needs roughly
720 px wide plates, which are upscaled back to a 1080-wide screen and go soft. Nothing was changed.

## 4. How a release is built

`docs/BUILD.md`: the trigger, the eight steps of the workflow, where the version number comes from,
how to build locally, and how to check a published APK yourself.
