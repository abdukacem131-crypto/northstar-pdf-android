# Northstar PDF (native Android)

Native Android PDF reader and note-taking app built with Kotlin and Jetpack Compose. It targets
Android 10 (API 29) and newer on phones and tablets. There is no WebView, HTML, CSS, JavaScript,
React or Capacitor in this project; the earlier web app is only a product reference.

## Current status

This repository is under active, staged development. See
[docs/HANDOFF.md](docs/HANDOFF.md) for the exact state, known limitations and next stage, and
[docs/FEATURE_INVENTORY.md](docs/FEATURE_INVENTORY.md) for the review of the old web app.

Implemented and buildable:

- Document library: SAF import, "Open with"/share intake, recent list, folders, favorites, search,
  sorting, trash/restore/permanent delete, import validation and storage checks.
- PDF reader backed by PdfBox-Android: rendering, zoom/pan, page navigation, jump-to-page, fast
  thumbnails, outline, bookmarks, text search with result navigation, paged / vertical / horizontal
  / multi-page overview modes, tabs and reading-state persistence.
- Password-protected PDFs: per-session in-memory password prompt. Passwords are never logged or
  saved and are requested again after a restart or when the reader session ends.
- Handwriting and annotations: fountain, ballpoint, pencil, marker and highlighter pens; color and
  thickness; pressure sensitivity; stroke smoothing; palm rejection and one-finger writing mode;
  stroke eraser; select, move, duplicate and delete; image and GIF insertion (GIFs animate in-app);
  undo and redo; autosave to Room after every change.
- Export: selected/all pages, flattened or text-preserving, anonymous metadata removal, optional
  AES-256 password, save through the system document picker or share through Android's share sheet.
  GIFs export as a static first frame.
- Study timer: app-scoped countdown with configurable duration persisted in settings; survives
  navigation, sheets and rotation; ends when Android kills the process (no notification).
- Presentation mode, immersive full-screen preference, settings with theme/accent/reduced-motion,
  donation and feedback page with copyable wallet number and WhatsApp link.

Not yet implemented (not presented as working in the UI):

- Audio notes (recording, playback, media notification/lock-screen controls).
- Side-by-side split view for two documents.
- Page editing (insert, duplicate, delete, reorder, templates, margins) and page rotation.
- Lasso, shapes, text, tape, ruler, stickers, layers, pixel/circular eraser, cut/copy/paste.
- OCR or AI/smart tools.
- Backup/restore of app data and timer end notifications.
- Release signing / Play Store submission (no keystore is checked in).

## Requirements

- JDK 17
- Android SDK with platform 35 and build-tools 35.0.0
- Android Studio (Ladybug or newer recommended) or the command line

Set `JAVA_HOME` and `ANDROID_HOME` (or create a local `local.properties` with `sdk.dir=...`;
`local.properties` is gitignored). Do not commit machine paths.

## Build and test commands

```bash
# Debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug

# JVM unit tests
./gradlew :app:testDebugUnitTest

# Android lint
./gradlew :app:lintDebug

# Compile instrumentation tests (running them needs a device/emulator)
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest

# Release APK / AAB (requires signing configuration, see docs/RELEASE_CHECKLIST.md)
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

If Gradle cannot find the SDK, export `ANDROID_HOME` or add `sdk.dir` to `local.properties`.

## Project layout

```
app/src/main/kotlin/com/northstar/pdfstudio/
  core/        Pure models and logic (annotations, strokes, gestures, formatting, page ranges)
  data/        Room database, DataStore settings, file store, PdfBox engine/exporter, timer
  domain/      Repository and engine interfaces (PDF, storage, documents, annotations, settings)
  di/          AppContainer (manual dependency provider)
  ui/          Compose screens and ViewModels: library, reader, settings, donate, timer, theme
  navigation/  Routes and NavHost
app/src/test/          JVM unit tests
app/src/androidTest/   On-device instrumentation tests
docs/                  Architecture, contributor, privacy, release and handoff docs
```

## Donation and contact configuration

Donation details are kept in one resource file:
`app/src/main/res/values/donation_config.xml`. It holds the developer name, wallet number shown as
`+01117521881`, the normalized WhatsApp number `+201117521881`, and the "Buy me a coffee — 35 EGP"
text. Change them there, not in Kotlin sources. Donations are optional and there is no payment
processing in the app.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Feature inventory of the old web app](docs/FEATURE_INVENTORY.md)
- [Contributing](docs/CONTRIBUTING.md)
- [Coding conventions](docs/CODING_CONVENTIONS.md)
- [Privacy and permissions](docs/PRIVACY.md)
- [Release checklist](docs/RELEASE_CHECKLIST.md)
- [Handoff](docs/HANDOFF.md)
- [Changelog](CHANGELOG.md)
