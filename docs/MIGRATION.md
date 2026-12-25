# Move to a new copy of Cookies

## From 1.29 or older

Cookies 1.30.0 is signed with a new key. The old one was lost, and Android only updates an app with the key it was first installed with. **Installing 1.30.0 over an older version fails, and so does the update prompt inside the older app.** You have to remove the old app first, which deletes everything in it. Save what you need before that:

1. Open the old Cookies. Go to **Settings → Library & backup → Back up & restore** and export your settings and bookmarks. Save the file in **Downloads**.
2. Open your saved passwords and tap the export arrow at the top. This file is readable by anyone, so delete it once you're done.
3. Note any open tabs you want to keep. Site sign-ins can't be moved. Downloaded files stay on your phone.
4. Uninstall the old Cookies, install 1.30.0 and import both files in the same places.
5. Delete the password file.

From 1.30.0 on, updates install normally again.

## From a test build (1.22.0 or older)

These steps are only for test builds up to 1.22.0.

**Keep your old test app installed.** The stable app has its own Android ID and signing certificate. Android keeps the apps and their data separate. Install the stable APK from [GitHub Releases](https://github.com/Bhasmaasur/Cookies/releases/latest) once, even if the test app offers an update.

### Move bookmarks and settings

1. Open the old Cookies app. In **Settings**, scroll to **Back up & restore** and tap **Export settings & bookmarks**. Include history only if you want to move it. Save the file somewhere private on your phone.
2. Install the **Cookies-1.27.0.apk** download. Tap **Open** when installation finishes. Both icons say Cookies. The new one opens **Settings** to nine folders and shows version 1.27.0 inside **About Cookies**.
3. In the new app, go to **Settings → Library & backup → Import from a backup file**. Choose your file and review which items to import.
4. Check your bookmarks and preferences. Sign in to your sites again. **Passwords, open tabs, site logins, downloaded files and the home photo are excluded.** Review your search, quote and privacy options separately.
5. Keep the old app as long as you need it. The export can contain readable names, email addresses and browsing history. Keep it private and remove unneeded copies.

### After the move

- To select the stable app for links, open **Settings → About Cookies → Make Cookies your default browser**.
- Future versions appear in a small pop-up if automatic checks are on. You can also check under **Settings → About Cookies → Check for updates**.
- To choose colours, open **Settings → Customize**. Pick **Background colour** for the app and **Accent colour** for buttons and highlights.
