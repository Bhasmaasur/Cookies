# Building and releasing Cookies

## Build from the right revision

For Cookies 2.5.0, use [tag v2.5.0](https://github.com/Bhasmaasur/Cookies/tree/v2.5.0) or the [matching source ZIP](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.0/Cookies-2.5.0-source.zip). The [release record](RELEASE.md#verification) lists the original build and file checksums. For a development build, use the branch you are working on.

To test local changes on a phone, build `:app:assembleDebug`. Its ID ends in `.debug` and it can be installed alongside the signed app. The in-app updater is disabled in debug builds. The official signing key is never needed to build or test a change.

## What is where

| Folder | Contents |
| --- | --- |
| [app](../app) | The Android app and its tests |
| [docs](.) | Guides, with their pictures in [images](images) |
| [fastlane](../fastlane/metadata/android/en-US) | Store description, screenshots and short release notes |
| [licenses](../licenses) | Notices and licence texts of the components Cookies uses |
| [signing](../signing) | The public certificate and the offline signing tool. No private key. |
| [tools](../tools) | Project checks, page tests and the scripts that draw the icons |

## Local build

Use JDK 17, Android SDK platform 37.0 and Android SDK Build Tools 35.0.0. Set ANDROID_HOME or use a private local.properties file. The SDK Manager package name is `platforms;android-37.0`. If the older build tools expect `android-37`, follow the directory link step in the [build workflow](../.github/workflows/android.yml). The wrapper pins Gradle 8.14.3. The original project uses Android Gradle Plugin 8.11.1 with the compile SDK support warning suppressed.

```sh
python3 tools/check-project.py
bash tools/test-updater.sh
bash gradlew --max-workers=2 :app:testDebugUnitTest
(cd tools/page-script-tests && npm install --ignore-scripts --no-package-lock && npm test)
bash gradlew --max-workers=2 :app:assembleRelease :app:lintRelease :signing:kit
```

The Android tests download Robolectric runtimes unless ROBOLECTRIC_DEPENDENCY_DIR is set to an existing offline directory. A local release build is unsigned by default. For local signing, a private keystore.properties may specify storeFile and storePassword for the Cookies PKCS12, alias cookies. Keep the keystore outside your working tree. Local builds validate the release certificate before using the key. Prefer the offline kit to storing passwords in text files.

## Ready at the first start

Android runs an app's code slowly until it has compiled it, which it does on a night on the charger. The lists in [baselineProfiles](../app/src/main/baselineProfiles) name the code to compile while the app is installed. Android 15 and newer read them from the APK, where `readyReleaseAtInstall` in [the build file](../app/build.gradle.kts) puts them. Older versions get them at the first start. After larger changes, make new lists with [tools/profile](../tools/profile/make.py).

## FFmpeg

The FFmpeg that joins, cuts and converts downloads is in [jniLibs](../app/src/main/jniLibs). It's built from source with [build-ffmpeg.sh](../tools/build-ffmpeg.sh), with only the formats Cookies uses. When FFmpeg publishes a newer 7.1, change its tag and commit in the script, build it on Linux for both kinds of phone, and renew the checksums:

```sh
sudo apt-get install nasm meson ninja-build pkg-config cmake
for cpu in arm64-v8a armeabi-v7a; do ANDROID_NDK=/path/to/ndk/27 bash tools/build-ffmpeg.sh $cpu app/src/main/jniLibs/$cpu; done
(cd app/src/main/jniLibs && sha256sum */*.so) > tools/ffmpeg.sha256
```

Then change the version in [THIRD_PARTY.md](../licenses/THIRD_PARTY.md), and try joining, music, covers, subtitles and cutting on a phone.

## F-Droid build

Pass `-Pfdroid` to build the version meant for F-Droid. It has every feature of the GitHub version. The only difference is that update checks start off and ask first. The [F-Droid guide](FDROID.md) has the full steps.

```sh
bash gradlew --max-workers=2 :app:assembleRelease -Pfdroid
```

## Publishing a new version

These steps are for the release maintainer. Keep the tag and files of a published version unchanged. Use the signing key that 1.30.0 and later have.

1. Increase both the version code and version name. Keep the simulated release in [UpdatePromptTest](../app/src/test/java/app/cookies/browser/ui/UpdatePromptTest.kt) newer than the version under test so the dialog can appear. Review the changes, release notes and [third-party sources and notices](../licenses/THIRD_PARTY.md). Push the reviewed revision to the default branch.
2. Open **Actions → Build Cookies**. Check both jobs for that exact revision. Download **Cookies-owner-kit** only from a trusted default-branch run. The kit contains the unsigned APK, corresponding project ZIP and desktop signing tool. It has no private key.
3. Check the revision in the kit against the commit you reviewed. Extract the kit on a trusted computer with Java 17 or newer. Disconnect from the internet before signing. Open **Sign Cookies.jar** or run `java -jar "Sign Cookies.jar"` in the kit folder.
4. Select the separate private backup ZIP and enter the password from the recovery record. The tool checks the signing certificate. Keep the backup, recovery record and passwords out of the repository, Actions, releases and issue reports.
5. Test the signed APK in the versioned **Ready** folder. Complete the [release checklist](TESTING.md) and check the corresponding sources and notices before distributing it. Never attach a debug or unsigned APK, signing backup or owner kit to a release.
6. Under **Releases → Draft a new release**, tag the exact revision from `revision.txt`. For a version `X.Y.Z`, use tag `vX.Y.Z` and attach `Cookies-X.Y.Z.apk`, `Cookies-X.Y.Z-source.zip` and `SHA256SUMS.txt` from the Ready folder. Update the README, the download button and the verification record to match.
7. Select **Pre-release** for testing. For a reviewed stable release, clear that option and mark the release as latest. Confirm the signed APK and source downloads without signing in. Verify the checksums and signer, then test the update from a phone running the previous stable version.

## Verifying public downloads

[Verify public downloads](https://github.com/Bhasmaasur/Cookies/actions/workflows/public-downloads.yml) runs when a release is published. To repeat the check, open **Actions → Verify public downloads → Run workflow** and enter the release tag. The check downloads the three files without signing in, compares the file checksums and verifies the APK signer, app ID and version. It never installs the app or changes the release.

## How the updater finds releases

Keep the application ID, signing key, GitHub project name, tag format and APK filename pattern stable. Do not replace an existing version with different bytes. If a published release needs a fix, publish a newer signed version.

The checker reads [GitHub’s latest release metadata](https://docs.github.com/en/rest/releases/releases#get-the-latest-release). Drafts, pre-releases, missing digests, unexpected filenames, unsupported redirects and non-increasing versions are rejected or ignored. Downloads are limited to 256 MiB. The package is parsed on-device and its single signer must match the installed app. Android makes the final installation decision. This delivery path is for direct GitHub distribution. Review the install permission and delivery method separately before any store submission.

[Android signing guidance](https://developer.android.com/studio/publish/app-signing) · [Other distribution methods](https://developer.android.com/distribute/marketing-tools/alternative-distribution)
