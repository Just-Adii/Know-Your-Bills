# Know Your Bills

A fast, offline personal budgeting app for Android. Logging a spend takes two taps: type the amount, tap a category.

## Features (v0.1)

- **Quick add:** the app opens on a number pad. Tap a category tile to save; notes are optional; inline undo.
- **Monthly income** that carries over each month, with "left this month" always on screen.
- **Category limits:** per-category monthly limit, showing what's left (green → amber → red).
- **Auto-cuts:** recurring deductions (SIPs, rent, subscriptions) taken out on their day. Skip one for a month or change its amount from History.
- **History** grouped by day; edit, delete or skip entries.
- Everything stays on the device (Room/SQLite). No account, no server.

## Tech

Kotlin · Jetpack Compose (Material 3) · Room · WorkManager · AGP 9.5 / Gradle 9.9 · minSdk 26, compileSdk 37.2

## Build

Open the folder in Android Studio and press Run, or from a terminal:

```
gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
gradlew testDebugUnitTest    # unit tests
```

Requires the JDK bundled with Android Studio (JDK 17–25).
