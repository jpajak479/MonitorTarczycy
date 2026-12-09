[Polski](README.md) · **English**

# Monitor tarczycy (Thyroid Monitor)

A personal Android app for tracking the daily dose of levothyroxine (thyroid medication, dosed in µg). One tap on the home
screen widget records that the pill has been taken. No account and no internet permission; entries are stored on the phone (SQLite). If Android system backup is enabled on the phone, it may include this data.

- **Download (APK, Android 10+):** [monitor-tarczycy.apk](monitor-tarczycy.apk). You need to allow installation from unknown sources; this is a debug build, not published on Google Play.
- **Presentation (in Polish):** [docs/prezentacja.pdf](docs/prezentacja.pdf)
- **[Tutorial (3D animation, about 1.5 min, in Polish)](#tutorial)**: also built into the app, works offline; [interactive version](https://jpajak479.pl/monitortarczycy/)
- Author: Jan Pająk. The app is not a medical device and gives no health advice.

<p align="center">
  <img src="docs/screeny/03_kalendarz.png" width="230" alt="Calendar, dark mode">
  <img src="docs/screeny/05_jasny.png" width="230" alt="Calendar, light mode">
  <img src="docs/screeny/01_poradnik.png" width="230" alt="In-app tutorial">
</p>

## Tutorial
<p align="center">
  <img src="docs/poradnik.webp" width="720" alt="Animated 3D tutorial: installation, widget, calendar and PDF report">
</p>

A recording of the tutorial built into the app (in Polish); times and doses are sample data.

## Features
- **1×1 ring widget:** the first tap records the dose with the time, the next one opens the calendar. For 10 seconds after
  recording, the ring offers an undo.
- **Month calendar:** days with an entry in green, missed days in red, a list of entries with time and dose.
- **Manual entry** for a day you forgot to record.
- **PDF report** for a chosen date range, saved to Downloads (shows the dose of each day, not the current one).
- Light and dark mode, widget reset at midnight (exact alarm), tutorial on first launch.
- The user interface is in Polish only.

## Design decisions
- **No AndroidX or Compose**, plain `Activity` and views: the APK is about 2.7 MB, and the widget (`RemoteViews`) cannot use Compose anyway.
- **One entry per day**; the drug and dose are stored with the entry, because the dose changes over time and the report must show the one from that day.
- **Missed days are counted from the first entry** (or the setup day), so days before installation are not red.
- **Exact alarm at midnight** (`USE_EXACT_ALARM`): the app is not on Google Play, and an inexact alarm could fire late, leaving yesterday's state on the widget at 3 a.m.
- **Decimal comma in the dose:** the default `numberDecimal` filter depends on the locale and dropped the comma (62,5 was saved as 625), hence a custom `EditText.acceptDose()` in `Store.kt`.
- **Minimum Android 10 (API 29):** from this version, saving to Downloads through MediaStore needs no permissions.
- The identifier `pl.janek.monitorft4` keeps the old name, because changing it would create a new app and lose entries on update.

## Building
Requirements: JDK 17+, Android SDK (path in `local.properties`: `sdk.dir=...`).

```bash
./gradlew assembleDebug lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Structure
- `app/src/main/java/pl/janek/monitorft4/`: `Store.kt` (SQLite, settings), `DoseWidget.kt` (widget), `MainActivity.kt` (calendar),
  `SetupActivity.kt` (setup), `Report.kt` (PDF), `TutorialActivity.kt` (tutorial in a WebView).
- `app/src/main/assets/poradnik/`: the Three.js tutorial shown in the app.
- `docs/`: presentation, screenshots and the tutorial recording.
- `monitor-tarczycy.apk`: the ready-to-install app.

## Status
Version 1.0. Tested on an Android 15 emulator: setup, widget, night mode, midnight reset, calendar, manual entry, PDF report.
Not yet tested: a physical phone, phone restart, vendor battery saving (Xiaomi, Samsung), Android 10–14.
Ideas for later: a reminder when the dose has not been taken; a pill counter.
