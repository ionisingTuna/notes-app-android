# Notes

Simple offline Android note app. No account, no network, no tracking.
Notes are stored locally on the phone with SharedPreferences.

## Features

- Create, edit and delete notes, autosaved as you type
- Search by title or body
- Pin important notes to the top
- Created and edited timestamps, word count
- Undo delete
- Share or export a note as plain text
- Empty states for no notes and no search results
- Accessible labels and 48dp touch targets

Long press a note in the list for pin, share and delete.

## Build

Requirements: JDK 17 and Android SDK platform 35, build-tools 35.

Open in Android Studio, or build a debug APK with Gradle:

    gradle :app:assembleDebug

Debug APK lands in app/build/outputs/apk/debug/.

## Updating the installed app

Installing a new APK updates the old app in place, keeping notes, when all
three match: package `dev.mannion.notes`, the same signing certificate, and
a higher `versionCode`. So on every APK handed out:

1. Bump `versionCode` (and `versionName`) in `app/build.gradle.kts` and
   `app/src/main/AndroidManifest.xml`.
2. Sign with the stable keystore, never a fresh debug key. Copy
   `keystore.properties.example` to `keystore.properties` (gitignored) and
   point `storeFile` at the keystore kept outside this repo, or set the
   `NOTES_KEYSTORE_FILE`, `NOTES_KEYSTORE_PASSWORD`, `NOTES_KEY_ALIAS` and
   `NOTES_KEY_PASSWORD` environment variables. Debug and release builds both
   use this certificate.
3. Verify before handing out:
   `apksigner verify --print-certs <apk>` and check the certificate SHA-256
   matches the previous APK, plus `aapt2 dump badging <apk>` for package
   and versionCode.

Never commit the keystore or `keystore.properties`, and keep a private
backup of the keystore. If it is lost or changed, Android refuses the update
and the old app must be uninstalled once (losing its notes) before the new
one installs.
