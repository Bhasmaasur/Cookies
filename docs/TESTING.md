# Release checks for Cookies

See the [2.5.1 verification record](RELEASE.md#verification) for completed automated checks. Copy this checklist for each candidate and treat unchecked items as pending. Use test accounts and public test data. Record phone model, Android and WebView versions, commit and outcome for every device run.

## Build and distribution

- [ ] GitHub Actions completes the Android build, unit and UI tests, page tests, and lint. Review failures before release.
- [ ] Verify the production APK with Android Build Tools. Review package ID, version name and code, supported processors and signing certificate. Confirm the APK has no debug flag.
- [ ] Confirm that the signed APK, source, licenses, native dependency source and build instructions correspond to the same revision.
- [ ] Check the published source for private files and verify the privacy guide against actual requests.
- [ ] Review the public issue template. Enable private reporting in the security settings once the repository is public and check that the reporting form is available.

## Real phone tests

- [ ] Test an ARM phone running Android 10 and a current Android phone. Include an ARM64 device with 16 KB pages if available. Verify launch, keyboard, rotation, light and dark themes, and relaunch.
- [ ] Export settings and bookmarks, install Cookies fresh and import the file. Confirm site sign-ins and passwords aren't in it.
- [ ] Load a search, two ordinary websites, a PDF, and a page with video. Try back, forward, tab groups, a bookmark, opening an external link, and a download with pause and resume.
- [ ] Check that suggestions, early connections and quotes start on. Turn them off and reopen Cookies to confirm each saved choice. Check that automatic update checks start on and an existing opt-out stays off.
- [ ] Open each of the eight Settings folders, and of the six folders in Shields, and return with both Android Back and the toolbar arrow. Check large text and small screens.
- [ ] Update from 1.30.0 with a saved accent and background. Confirm both colours still appear, including after importing a backup.
- [ ] Test hue and shade drags in both mixers. Try black, white, matching colours and a pasted six-digit code. Confirm Back and Cancel discard changes, then check Apply after reopening the app.
- [ ] Try portrait, landscape, the keyboard and screen reader adjustments. Verify text remains readable. Check Default returns the background to the theme and preserves any home photo.
- [ ] Play audio or a video with sound, switch tabs, leave Cookies and lock the screen. Confirm pause and resume still work. Check for a floating video on supported phones and sites. Confirm a muted preview stays silent and there is no background play setting.
- [ ] Upload a file of 500 MB or more to GitHub or a cloud drive. Meanwhile open another tab, then another app, then turn off the screen for a few minutes. Confirm it keeps its speed and finishes. Do the same with a download.
- [ ] Open 30 tabs or more: some in the background from a results page, some from links that open a new tab, some as windows. Go through them and use the app for ten minutes. Confirm it stays open, and that a sleeping tab loads again with its history. Repeat on a phone with 4 GB of memory or less.
- [ ] Turn off the internet, open a page and tap **Play while you wait**. Check that birds, dinosaurs and jumps are smooth, in portrait and landscape, and that the page opens once you're back online.
- [ ] Compare tapping a switch with opening, holding, moving and closing tabs. Expect gentle feedback without stacked pulses. Turn off haptic feedback in Customize and repeat.
- [ ] Confirm the app asks before a normal download. Test the optional clean-link action alongside exact copy.
- [ ] Use private tabs, close them and start a new session. Confirm they show no normal suggestions, previews or restored site data. Verify the unavailable message on an unsupported WebView.
- [ ] Sign in to a site in a normal tab. In a private tab, download a file from it and paste a link to it in **Download from a link**. Confirm the site treats both as a visitor who isn’t signed in, and that the notification and the Downloads page outside private tabs say only “Private download”. Close the private tabs meanwhile: the download goes on.
- [ ] Tap a link that starts a download, one that opens nothing, and a slow one. Confirm the address bar keeps the page that’s open until the new one is.
- [ ] Clear data and restart immediately. Confirm history and previous searches stay cleared. Check that saved bookmarks and explicit downloads remain available.
- [ ] Install Cookies on a phone with a screen lock. Confirm the home page offers the lock once, and never again after **Not now**.
- [ ] Test app lock, access to the saved-password list and the website permission prompts with dummy data. Test optional Tor and media controls. Confirm graceful behavior when offline.

## Personalization and public pages

- [ ] Set a pale System background and switch to Night. Confirm a black background without a flash. Mix a Night colour, go back to System and check both choices after reopening.
- [ ] On Android 14 or older, change the wallpaper or the phone's colours and open Cookies right away, a few times. Confirm it stays open and a page loads.
- [ ] Try the icons in **Customize → App icon** on Android 10 and Android 13 or later. Check the launcher, browser, recent apps, website links, shares and an in-place upgrade.
- [ ] Check home readings offline on several opens, including at large text sizes. Confirm no content appears in private tabs.
- [ ] Try supported test accounts, a missing picture, a second address and a gallery override. Check that using initials stops syncing.
- [ ] Browse a public Instagram profile. Check the floating sign-up promotion with Shields on and off. Confirm intentional sign-in, forms and post links still work.

## Download from a link

- [ ] Paste a GIF, a photo, a PDF, an archive and a link with no suffix. Check the file names and formats in Downloads → Cookies. Open the GIF in a viewer that supports animation.
- [ ] Paste a page with a video and other files. Filter images and PDFs. Check the image count before saving. Switch to Video & audio, then back to Files.
- [ ] Change the pasted address while the old page is loading. Check that the old results stay hidden.

## Grabber

- [ ] Scan a page with repeated file links, several picture sizes, a video in two resolutions and different files with similar names. Confirm each recommendation, select a smaller version and scan again.
- [ ] Try each sort and filter. Search by name, format, site and resolution. Choose **Select best** with a filter active, change it with **−** and **+**, review the selected items and check the saved files. On an image search page, check that duplicates are combined and originals can be saved.
- [ ] Return from a version preview. Check selection, scroll position and file size changes as previews load.

## Updating

- [ ] Check for a release on return and during a minute of normal browsing. Verify quick app switching, network recovery, a server-requested delay and an unobstructed screen.
- [ ] Upgrade from the previous release and confirm the browser keeps its data. Check a fresh install and a phone that previously had automatic checks explicitly disabled.
- [ ] With a newer stable version on a controlled test channel, verify the prompt on the home page and a restored tab. Try opening the menu, typing and playing video. Verify that the prompt waits. Check private tabs, Tor, the app lock and picture-in-picture mode.
- [ ] Choose Later. Reopen the app and check that reminders wait 24 hours for that version. Check manually during the pause. Test a newer version, a network failure and the retry interval.
- [ ] Verify behavior before the first public release, when offline, and when the installed version is current.
- [ ] On a controlled test channel, install two consecutive builds with the same ID and certificate. Confirm the initial prompt, download progress, cancel, retry, insufficient storage, source permission, Android confirmation and preservation of settings.
- [ ] Check that an older build or an APK with a different signer is never offered for installation. Confirm automatic checks do not download files or interrupt private tabs.
- [ ] Confirm the public latest-release API lists the correct tag, asset name, byte count and SHA-256 digest. Check the APK and source links without logging in.

## Performance comparisons

Use one phone, identical pages, stable Wi-Fi and equal thermal conditions. Record browser and WebView versions. Run nine cold launches and nine warm page opens for each browser. Compare medians and the slowest run. Measure memory with ten tabs, battery over a fixed video session, and completed download time using the same server and file. Record page failures separately. Avoid ranking claims until measured results are reproducible.

| Measure | Cookies | Brave | Chrome |
| --- | --- | --- | --- |
| Cold start to usable search field | Pending | Pending | Pending |
| Page open to first meaningful content | Pending | Pending | Pending |
| Memory with ten tabs | Pending | Pending | Pending |
| Fixed download with successful checksum | Pending | Pending | Pending |
| Battery during 30 minutes of playback | Pending | Pending | Pending |
