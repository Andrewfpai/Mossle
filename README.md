# Mossle

A personal money tracker for Android, built with Kotlin Multiplatform and Compose Multiplatform (iPhone later).

- **Offline-first.** Every entry, budget and report lives in a SQLite database on the phone. Money is stored as whole fen, never floating point.
- **No server.** The optional Consultant chat calls the Claude API straight from the phone, using an API key you paste in Settings. The key is encrypted with the Android Keystore and never included in backups.
- **Backups.** Save a backup file, export to CSV, or back up to your own WebDAV storage. Backups never contain your Claude key or cloud password.

## Features

- Quick add with a keypad, categories with a large icon set, smart suggestions from past entries
- Edit and delete entries, history with search and filters
- Home card you can mix and match (top and bottom parts), 10-day entry pages
- Reports by month and category
- Consultant chat with saved conversations, sections, memory and Claude usage tracking

## Build

Requires JDK 17 and the Android SDK (API 35).

```
./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug
```

The APK is written to `composeApp/build/outputs/apk/debug/`.

`tools/make_sample_db.py` builds a database of made-up sample entries for trying the app.

## Fonts

Hanken Grotesk and Spectral, under the SIL Open Font License (see `licenses/`).
