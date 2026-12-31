# How a release is built

For whoever picks this up next. There is one workflow, `.github/workflows/release.yml`, and one
rule behind it: **the version comes from the tag, and the built file is read back before anything is
published.**

## What triggers it

- Pushing a tag that starts with `v` (`git push origin v0.5.9`), or
- running the workflow by hand with an existing tag as its input.

Either way it checks out that tag, not the branch, so what is built is what was tagged.

## The steps, in order

1. **Which tag this is.** Reads the tag into `TAG` and the bare version into `VERSION` (the tag
   without its `v`).
2. **JDK 17** and **the Android SDK** (platform 35, build-tools 35.0.0). The SDK step installs the
   packages the build needs because the runner image does not ship a usable `sdkmanager` default.
3. **Decode the release keystore.** The keystore is never in the repository. It arrives as the
   base64 secret `QURAN_KEYSTORE_B64`, is written to the runner's temporary directory, and
   `keystore.properties` points at it. If that file is missing the build fails rather than falling
   back to the debug key: a debug-signed APK cannot be installed over a release one.
4. **Unit tests.** `./gradlew testDebugUnitTest`. 100+ tests, including the ones that pin the bugs
   this app has had: the recitation surviving a page turn, the flip gesture not latching, the
   version comparison, and the offline surah.
5. **Build the release APK.** `./gradlew assembleRelease`.
6. **Prove the APK carries this release's number.** Inside the build, `verifyReleaseVersion` runs as
   a finalizer of `assembleRelease`: it runs `aapt2 dump badging` on the APK that was just built and
   fails the build unless the file reports the version name and code it was stamped with. The build
   log is not evidence; the APK's own manifest is. This exists because 0.5.4 through 0.5.7 all
   shipped reporting themselves as 0.5.4.
7. **Name it, and record its hash.** `quran-app-<version>.apk` and its `.sha256`, the same names a
   local build uses.
8. **Put it on the release page.** Uploads the APK and the hash to the release for that tag. An
   existing release for the tag is updated in place rather than failing.

## Where the version number comes from

`android-app/app/build.gradle`, in this order:

1. `-PversionName=<name>` on the Gradle command line,
2. `GITHUB_REF_NAME` (the tag, on a tag build),
3. `git describe --tags --exact-match HEAD`,
4. `android-app/version.properties`, which is only a fallback so a local build has something sane
   to report.

`versionCode` is derived from the name, never typed: `major * 10000 + minor * 100 + patch`. So 0.5.8
is 508, 0.5.9 is 509, 0.6.0 is 600. It cannot go backwards while the version goes forwards, and two
releases cannot share a code.

## Building locally

    export JAVA_HOME=<jdk17>
    export ANDROID_HOME=<android sdk>
    cd android-app
    ./gradlew testDebugUnitTest          # the whole suite, a few minutes
    ./gradlew assembleDebug              # an installable debug APK

A local `assembleRelease` works too and is signed with the debug key unless
`QURAN_KEYSTORE_PROPERTIES` points at a real `keystore.properties`. It still runs the version gate,
which is a good way to check a stamp before tagging.

## Checking a published APK yourself

    aapt2 dump badging quran-app-0.5.9.apk | head -1
    apksigner verify --print-certs quran-app-0.5.9.apk | grep SHA-256
    sha256sum quran-app-0.5.9.apk    # compare with the .sha256 on the release page

The signing certificate's SHA-256 must be
`bc5377195e5cb51e6277de2af09d5fad9949c9dcaf7259be2083515a06961893`.

## What cannot be changed from this repo alone

`.github/workflows/release.yml` can only be updated by a token with the `workflow` scope. The token
used for release pushes does not have it, which is why the version stamping and the gate live in
`build.gradle` rather than in the workflow file.
