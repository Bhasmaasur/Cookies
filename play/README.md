# Cookies Browser for Google Play

The Google Play edition installs independently as `io.github.bhasmaasur.cookies.browser.play`. It has separate app data and cannot update the original GitHub installation. Use the backup feature to transfer bookmarks and settings if needed. Website logins and passwords do not transfer with the backup.

## Preparing a release

Use the Cookies Play bundle workflow on this branch. The raw Gradle output needs one further step to replace the five 4 KB WebP libraries inside FFmpeg. For a local release on Linux with the Android SDK, Java 17, CMake, Ninja and the NDK available, run the following from the repository root.

```sh
bash gradlew -Pplay :app:bundleRelease
bash tools/build-play-webp.sh
python3 tools/prepare-play-bundle.py app/build/outputs/bundle/release/app-release.aab play-webp Cookies-play-unsigned.aab
python3 tools/check-play.py Cookies-play-unsigned.aab
bash gradlew -Pplay :app:lintRelease
```

The assembler checks all ARM64 libraries inside the Python and FFmpeg archives. It includes the notices for [libwebp 1.6.0](https://github.com/webmproject/libwebp/tree/4fa21912338357f89e4fd51cf2368325b59e9bd9) in the bundle.

For the first 2.5.0 candidate, the inputs are the [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52903768923) and [WebP build](https://github.com/Bhasmaasur/Cookies/actions/runs/52904610802). The first Android build alone is incomplete. Its raw artifact must go through the assembler before signing. Future Play builds perform this step in the workflow.

The GitHub workflow checks the release target, package name, absence of the APK installer permission and update provider, and alignment of arm64 ELF load segments. Wait for lint to pass as well. The Play edition ignores the GitHub keystore and disables both external updaters. App and bundled media engine updates go through Google Play.

Keep the upload key private and outside the repository. The Play workflow can sign for you: add the keystore as the Actions secret `PLAY_UPLOAD_KEYSTORE` (its base64 text), its password as `PLAY_UPLOAD_PASSWORD`, and `PLAY_UPLOAD_KEY_PASSWORD` only if the key has a different password. The signed bundle is then saved as the `Cookies-Play-signed` artifact. Otherwise, sign the checked bundle with the dedicated Play upload key using JDK jarsigner, verify the signature and compare its public certificate to your backup. Use a higher version code for every subsequent upload. Archive the source revision and R8 mapping for each release.

## The update popup

When a newer version is on Google Play, Google Play's own popup offers it inside Cookies, at a quiet moment. The download runs while you browse, and Cookies asks before it restarts. “No thanks” and “Later” hold for a day. It uses Google's [in-app updates library](https://developer.android.com/guide/playcore/in-app-updates) under the [Play Core terms](https://developer.android.com/guide/playcore#license). Only builds with `-Pplay` contain it: its code is in `app/src/play/java`, and every other build gets the empty stand-in from `app/src/direct/java`.

Google Play only offers an update to a copy that came from Google Play, on an account that has the app, and when the new version code is higher. So a version with the popup can first show it for the version after it. To see it earlier, use [internal app sharing](https://developer.android.com/guide/playcore/in-app-updates/test): install one version from its sharing link, upload a second with a higher version code, open that link without installing, then open Cookies.

```sh
bash gradlew -Pplay :app:testDebugUnitTest --tests '*PlayUpdatePromptTest'
```

## Play Console preparation

- Use the [listing draft](listing.txt) and the [privacy policy](PRIVACY.md). Check the support address and confirm how you handle support requests. Add the policy URL to the Play Console privacy field.
- Use the [app icon](../fastlane/metadata/android/en-US/images/icon.png). Capture current phone screenshots using clean tabs and no personal information. Avoid third-party logos or content you cannot redistribute.
- No Cookies login is required. Complete the content rating, audience, ads, Data safety and other applicable declarations based on the actual release. Review external requests made by suggestions, early connections, filter updates, quotes, profile images and optional features. The absence of developer analytics alone does not settle these answers.
- Verify media download and playback behavior against site terms and content rights. Use only media you own or have permission to use in tests and review videos. Check third-party notices and corresponding source availability.
- For the data sync declaration, record a user starting a large download and a file upload from a test page. Show the ongoing notification, progress after leaving the app, and completion or cancellation. Explain the impact of interruption on the transfer.
- For media playback, record a user starting permitted media, entering the background, controlling playback from the notification, then stopping it. Explain that interruption would stop the audio the user selected.
- Check the [phone test checklist](../docs/TESTING.md), replacing the external updater tests with the Play checks below.

## Closed test

1. Confirm the Play installation can coexist with the GitHub build. From Settings → About, open the privacy policy and the Play listing. There should be no alert about an update from GitHub, prompt to allow installs, or separate media engine update button.
2. Try regular and private browsing, search, bookmarks, Shields, reading, PDF saving and switching between apps. Check that clearing data removes the records you selected.
3. Try a permitted file download, a paused and resumed transfer, background playback, switching networks and relaunching after the phone is locked. Include Android 16 and an arm64 phone or emulator with 16 KB pages.
4. With a newer version in the closed test, open the older one from the home screen. Google Play's popup should offer the update. Try “No thanks”, then accept it a day later, keep browsing while it downloads, and restart when Cookies asks. Your tabs should come back. Nothing should ask in a private tab, with Tor on or during a video.
5. Ask testers to report the phone model, Android and WebView versions, steps, expected result and actual result. Never request private URLs, credentials or personal screenshots.
6. Keep a dated record of real feedback, fixes and retests. New personal accounts need 12 or more people continuously opted in for at least 14 days before applying for production access. Invite a few extra people in case someone leaves. The clock starts from qualifying opt-ins, not the account registration date.

[Play testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465) · [Foreground service declarations](https://support.google.com/googleplay/android-developer/answer/13392821) · [User data](https://support.google.com/googleplay/android-developer/answer/10144311)
