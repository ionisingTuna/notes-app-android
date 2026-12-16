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
