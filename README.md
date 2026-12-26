# Notes

https://github.com/user-attachments/assets/88305a2b-f437-4ad0-930e-2a7e8e803b9e

[Watch the 8 second promo](promo/promo.mp4)

Simple Android note app. List, create, edit and delete notes.
Notes are stored locally on the phone with SharedPreferences. No account, no network, no tracking.

## What this proves

![Notes Android app](docs/screenshot.png)

Mobile development: a small offline Android app with local storage, no account, no network and no tracking.

## Build

Requirements: JDK 17, Gradle 8.9, Android SDK platform 35 and build-tools 34.0.0.

Open in Android Studio, or build a debug APK with Gradle:

    gradle :app:assembleDebug

Debug APK lands in app/build/outputs/apk/debug/.

Long press a note in the list to delete it.

## Tests

Run the note editor and storage tests with Robolectric, without a device or emulator:

    gradle :app:testDebugUnitTest

Android CI runs the tests and builds the debug APK on pull requests to `main`
and pushes to `main`. It does not publish the APK.

## Architecture

```mermaid
flowchart TD
    A["Android launches MainActivity.java"] --> B["Show the note list or editor"]
    B --> C["Create, edit or delete a note"]
    C <-->|"Read and save on device"| D["Android SharedPreferences"]
    C --> B
```

## Local setup

```mermaid
flowchart TD
    A["JDK 17 and Android SDK 35 / build-tools 34.0.0"] --> B["Open the project in Android Studio"]
    A --> C["gradle :app:assembleDebug"]
    C --> D["Debug APK in app/build/outputs/apk/debug"]
```
