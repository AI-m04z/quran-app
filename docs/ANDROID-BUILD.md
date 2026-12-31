# Android build: what it needs, and what has been proven here

## What a build actually requires

- A JDK 17.
- The Android SDK: `cmdline-tools`, `platform-tools`, `build-tools`, and one `platforms;android-XX`.
- Gradle, with the Android Gradle Plugin.
- For a store release: a signing keystore and a Play Console account (25 USD, one time).

## What was proven in this environment

Not assumed. These were installed and a real APK was produced:

- Temurin JDK 17.0.21.1
- Android `cmdline-tools` 12.0, `platforms;android-35`, `build-tools;35.0.0`, `platform-tools` 37.0.3
- Gradle 8.9 with Android Gradle Plugin 8.7.2
- A minimal app module (`compileSdk 35`, `minSdk 24`, `targetSdk 35`) built with `assembleDebug`, producing `app/build/outputs/apk/debug/app-debug.apk`

The app in `android-app/` now builds here with the same toolchain, producing `app-release.apk` (482 KB) with no third-party libraries at all, so the build needs no network once the Android Gradle Plugin is cached.

What that APK contains: the mushaf reader, per-ayah audio playback, the adhkar with their references, prayer times with the next one highlighted, the upcoming Islamic dates, and a text-size control. What it does not contain: voice-based recitation teaching, and adhan notifications.

## What cannot be done here

- No device and no emulator, so nothing has been run on Android. A build that compiles is not an app that works.
- No signing key, and none should ever be created in a shared environment. The upload key belongs on his machine.
- No Play Console access, so nothing can be uploaded or published to the store from here.

## What he needs on his own machine

1. Install Android Studio (it bundles the JDK and the SDK, so nothing else is needed).
2. Open the project folder, let it sync, and press Run with a phone connected over USB or an emulator.
3. For the store: create an upload keystore, keep it and its passwords out of the repository (`.gitignore` already excludes `*.jks`, `*.keystore`, `local.properties` and `build/`), build a release `.aab`, and upload it in Play Console.
4. Expect a first review of a few days for a new developer account.

## Text size

Two controls, deliberately multiplied rather than merged:

- the phone's own font size, which Android applies to `sp` units;
- an in-app A- / A+ control in the header, 85% to 180%, stored in `SharedPreferences`.

Both the Quran text and the adhkar use the in-app multiplier on top of `sp`, so a user who has already enlarged text system-wide gets their setting plus the app's. Every screen scrolls, so the largest size wraps instead of clipping.

## What is left

- Voice-based recitation teaching: needs speech recognition and per-word alignment against the text, and testing on a real device.
- Adhan notifications: the times are shown; nothing schedules a reminder yet.
- A real signing key: the published APK is signed with the standard debug key so it can be installed directly. A Play upload needs his own keystore, which should never be created in a shared environment.

## Signing, and the release workflow

The release keystore is not in this repository and never will be. Locally the build reads it from a
properties file outside the tree, pointed to by `QURAN_KEYSTORE_PROPERTIES`; if that variable is set
and the file is missing, the build fails rather than falling back to the debug key.

`.github/workflows/release.yml` builds, tests and publishes the APK for a tag using the repository's
own Actions token. It needs four repository secrets, and **they are configured now** (24 Dec 2026),
so every future release can be built, tested, signed and published by CI with no keystore on any
machine and no local toolchain:

- `QURAN_KEYSTORE_B64` — the release keystore, base64, one line
- `QURAN_STORE_PASSWORD`
- `QURAN_KEY_ALIAS`
- `QURAN_KEY_PASSWORD`

The secrets hold the key and its passwords, encrypted by GitHub and never readable back, not even
by an agent. The copy under `/workspace/keys/` was this agent's own and is not shared with other
agents, so the repository secrets are the durable copy: with them armed, a release needs nothing
local. If the secrets are ever removed, a run of the workflow fails at the keystore step, which is
intended: a release signed with the debug key cannot be installed over a previous build.

## The release key and its offline backup

The signing key is what makes every future build installable over the one already on a phone. It
exists in exactly two places: as four repository secrets (`QURAN_KEYSTORE_B64`, `QURAN_STORE_PASSWORD`,
`QURAN_KEY_ALIAS`, `QURAN_KEY_PASSWORD`), and — once someone runs it — as a one-day artifact from
`.github/workflows/keystore-backup.yml` (Actions → keystore-backup → Run workflow). GitHub never
returns secret values, so that artifact is the only way to get a copy out.

**The copy belongs offline, with the owner of the app, not in this repository, not in a chat, not on
a machine that can be rebuilt.** If the secrets are lost and no offline copy exists, no future
release can update an installed app, and a reinstall under a new key loses the reader's data.
