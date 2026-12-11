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

So an installable debug APK can be built here. What is missing is the app itself: no UI, no screens, no player, no notifications have been written yet.

## What cannot be done here

- No device and no emulator, so nothing has been run on Android. A build that compiles is not an app that works.
- No signing key, and none should ever be created in a shared environment. The upload key belongs on his machine.
- No Play Console access, so nothing can be uploaded or published to the store from here.

## What he needs on his own machine

1. Install Android Studio (it bundles the JDK and the SDK, so nothing else is needed).
2. Open the project folder, let it sync, and press Run with a phone connected over USB or an emulator.
3. For the store: create an upload keystore, keep it and its passwords out of the repository (`.gitignore` already excludes `*.jks`, `*.keystore`, `local.properties` and `build/`), build a release `.aab`, and upload it in Play Console.
4. Expect a first review of a few days for a new developer account.

## Order of work for the app

The data layer is done. The app is the next piece, and the order that avoids rework is: mushaf reader on the verified text, then per-ayah audio playback against the manifest, then adhkar, then prayer times and the adhan, then the Hijri reminders, and last the voice practice, because that is the part that needs the most testing on a real device.
