# Notes

[Watch the 8 second promo](promo/promo.mp4)

Simple Android note app. List, create, edit and delete notes.
Notes are stored locally on the phone with SharedPreferences. No account, no network, no tracking.

## What this proves

![Notes Android app](docs/screenshot.png)

Mobile development: a small offline Android app with local storage, no account, no network and no tracking.

## Build

Requirements: JDK 17 and Android SDK platform 35, build-tools 35.

Open in Android Studio, or build a debug APK with Gradle:

    gradle :app:assembleDebug

Debug APK lands in app/build/outputs/apk/debug/.

Long press a note in the list to delete it.
