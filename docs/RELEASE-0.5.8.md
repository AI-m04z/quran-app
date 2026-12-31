# 0.5.8

The release number is now stamped from the tag, and the build proves it before publishing.

## What was wrong

`build.gradle` carried a hand-typed `versionCode` and `versionName`, and the release workflow built
from the tag without touching them. Every tag from v0.5.4 to v0.5.7 therefore shipped the same
number: versionName `0.5.4`, versionCode `6`. The installed app reported itself as 0.5.4, the update
check compared 0.5.4 with the newest tag, and told the reader a newer version existed while he was
already on the newest one.

0.5.7 fixed a different cause — an unreadable version falling back to `"0"` — and did not touch
this one. Both had to go.

## What it does now

- `build.gradle` takes the version from, in order: `-PversionName=<name>`, `GITHUB_REF_NAME` (which
  is the tag on a tag build), `git describe --tags --exact-match HEAD`, and `version.properties` for
  a local build. Nothing is typed by hand for a release.
- `versionCode` is derived from the name: `major * 10000 + minor * 100 + patch`. So 0.5.8 is 508,
  0.5.9 is 509, 0.6.0 is 600. It cannot go backwards while the version goes forwards, and two
  releases can no longer carry the same code.
- A new Gradle task, `verifyReleaseVersion`, runs at the end of every `assembleRelease`. It runs
  `aapt2 dump badging` on the APK that was just built and fails the build unless the file reports
  the version name and code the build was stamped with. The build log is not evidence; the APK's own
  manifest is. The workflow's upload step runs after that build, so a misnumbered APK cannot reach
  the release page.

## Verified

A local build stamped with `-PversionName=0.5.8` reports, read out of the APK itself:

    package: name='com.aim04z.quran' versionCode='508' versionName='0.5.8'

The same read is done in CI on the published file, and the result is in the report for this release.
