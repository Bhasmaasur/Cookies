# Building and releasing Cookies

## A first release without a command line

1. The project lives at **Bhasmaasur/Cookies**. Use a private repository while preparing the first build. Confirm that the root contains `gradlew`, `app`, `signing` and `.github/workflows/android.yml`. A ZIP uploaded as a single file will not start a build.
2. Open **Actions → Build Cookies**. Select a successful run for the checked default branch. A push to main or master starts a run. **Run workflow** can start one manually. If a step fails, keep the release unpublished and review the failed step and test reports.
3. Download **Cookies-owner-kit** from that run. Extract it on a trusted computer with Java 17 or newer. This kit contains an unsigned APK, a copy of the matching source, and a desktop signing tool. It contains no owner key.
4. Check that the kit came from your reviewed revision before opening any program in it. You can disconnect from the internet. Open **Sign Cookies.jar**, choose the separate private signing backup ZIP, and enter the password from the recovery record. It reads the key in memory and checks the public certificate. Keep the backup and recovery record out of GitHub, including Actions and issue attachments.
5. The tool creates a **Ready** folder with a version number. Test that signed APK on real hardware and complete the [release checks](TESTING.md). Never distribute the unsigned APK, the debug build, the owner kit or a file from an untrusted build.
6. After testing, confirm rights and required notices for all components and review [third-party distribution notes](../licenses/THIRD_PARTY.md). Confirm public visibility with the owner. GitHub’s public latest-release endpoint must be accessible before in-app updates can work.
7. In **Releases → Draft a new release**, create tag **v1.21.1** on the exact commit recorded in the kit’s revision file. Use [these release notes](RELEASE.md). Upload the three files from the Ready folder. The signed app must be named **Cookies-1.21.1.apk**. Keep the release as a draft until all checks pass. For a stable release, leave pre-release off and mark the release as latest.
8. Check the public download, checksum, signing certificate, source archive and in-app update behavior. The first release should report that it is current. Only a later release can exercise the upgrade flow against this public endpoint.

If the signing helper cannot be opened by double-click, use a terminal in the extracted kit folder with Java 17 or newer.

```sh
java -jar "Sign Cookies.jar"
```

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

## Future updates

Increase both versionCode and the three-part versionName in app/build.gradle.kts. Build from a reviewed commit. Keep the application ID, signing key, GitHub project name, tag format and APK filename pattern stable. Do not replace an existing version with different bytes. If a published release needs a fix, publish a newer signed version.

The checker reads [GitHub’s latest release metadata](https://docs.github.com/en/rest/releases/releases#get-the-latest-release). Drafts, pre-releases, missing digests, unexpected filenames, unsupported redirects and non-increasing versions are rejected or ignored. Downloads are limited to 256 MiB. The package is parsed on-device and its single signer must match the installed app. Android makes the final installation decision. This delivery path is for direct GitHub distribution. Review the install permission and delivery method separately before any store submission.

[Android signing guidance](https://developer.android.com/studio/publish/app-signing) · [Other distribution methods](https://developer.android.com/distribute/marketing-tools/alternative-distribution)
