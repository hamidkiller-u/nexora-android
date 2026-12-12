# Development

Current Android release: **2.5.12 / build 222**. See [revision222-fa.md](revision222-fa.md) for release validation and known limits.

## Source layout

- `app/`: Android application, resources, unit tests and instrumentation tests.
- `native/`: native engine source, dependencies and third-party notices. Preserve license and provenance files.
- `gradle/`, `gradlew`, `gradlew.bat` and Gradle configuration: required build infrastructure.
- `scripts/`: release signing, native build, update packaging and website maintenance tools.
- `site/` and `web/`: website source and download/update routing; separate from the installed APK.
- `docs/`: current technical guides and historical validation records. A build number in a report identifies the version tested; it does not describe the current release.

## Build requirements

Use the Gradle wrapper committed in this repository (Gradle 9.6.0), Android Gradle Plugin 9.5.2, JDK 25, Android SDK platform 37 and build-tools 36.0.0. The app requires Android API 24 or later and targets API 37. Release ABIs are `arm64-v8a` and `armeabi-v7a` in one APK.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

On Windows, use `gradlew.bat`. Configure the local SDK through `ANDROID_HOME` or an untracked `local.properties` file.

Signed releases use `scripts/build-release.ps1` with the existing private signing directory outside the repository. Keep the application ID and signing certificate unchanged for compatible upgrades. Never commit private keys, credentials or user configurations. See [SIGNING.md](SIGNING.md).

## Publication

Start shared-site changes from a fresh production snapshot and preserve concurrent Windows changes. Do not deploy a standalone Android site over the shared production Worker. APK releases are hosted on GitHub; build-222 APK and delta packages are served from versioned Cloudflare storage through the shared Worker and served through the existing public download paths.

Release assets contain APK installation packages and source only. CI runs checks without publishing downloadable debug packages. Promotional media generation tools have been removed from this repository.

Older validation reports remain as technical history. Their dates and version-specific limitations must not be treated as current release instructions.
