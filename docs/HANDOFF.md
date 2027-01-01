# Handoff

## What exists

A separate native Android project in `northstar-native/` (Kotlin 2.0.21, Compose BOM 2024.12.01,
AGP 8.7.3, minSdk 29, targetSdk 35) with library, reader, annotation engine, Room/DataStore storage,
PdfBox-Android engine, export, timer, presentation mode, settings, donation page and docs. The
original web repository was not modified.

## What changed in this stage

- First successful compile and debug APK of the project.
- Added PDF export on the open session: flattened and text-preserving modes, anonymous metadata
  removal, optional AES-256 password, page-range selection, save-to-device (SAF) and share
  (FileProvider). Export runs on the decrypted `PdfSession`, so source passwords are not kept for
  export; export passwords exist only in the dialog call.
- Added an app-scoped study timer (`TimerController`, `TimerSheet`) with persisted duration,
  start/pause/reset, elapsed/remaining time, reachable from library and reader; survives
  navigation/rotation, ends on process death, no notification.
- Added tests for page ranges and timer, plus an instrumentation smoke test source set.
- Added documentation and CI workflow.

## Architecture decisions

- Single `:app` module with package layers; `AppContainer` manual DI.
- PdfBox-Android behind `PdfEngine`/`PdfSession`; one `Mutex` serializes document access.
- Annotations are stored separately from PDFs in Room as JSON; source PDFs are never rewritten.
- Export runs inside `PdfSession` so encrypted documents never need a stored password.
- Split-view route/state fields exist in the database/repository from an earlier draft but split
  view itself is not implemented; the unused route argument was removed. Do not present these
  fields as a working feature.

## APIs and libraries introduced

`StandardProtectionPolicy` / `AccessPermission` (PdfBox encryption), `PDFRenderer.renderImage`,
`PDImageXObject`, `PDPageContentStream` (append mode), `PdfBox` page import, `FileProvider`,
`ActivityResultContracts.CreateDocument`, `kotlinx-coroutines-test`.

## Tests run

- `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`
  (JDK 17, Android SDK 35) — BUILD SUCCESSFUL.
- JVM unit tests: 32 tests, 0 failures (annotation editing 7, stroke processing 7, gesture math 7,
  formatters 3, page range 3, search snippet 3, timer 2).
- Android lint: 0 errors, 50 warnings (deprecated icons/APIs, unused parameters and similar).
- Release signing: a local upload keystore was generated outside the repository for the signed
  release verification build. The keystore and `keystore.properties` are not in git. Back them up
  or replace them with the project owner's own upload key before a real Play upload.
- No emulator or physical device is available in this environment: nothing has been run on
  Android. Connected instrumentation tests were compiled but not executed.

## Known issues and unverified behavior

- **Not device-tested at all.** APK builds, but rendering, scrolling, gestures, stylus/palm
  rejection, password prompts, SAF import/export, sharing, Room persistence, immersive mode and
  export correctness (PdfBox API behavior at runtime) must be checked on a device/emulator.
- Export runtime is unverified: encryption with 256-bit AES and PNG overlay in append mode are
  implemented but not executed here. Verify exported files in several PDF viewers and with the
  app's own reader (metro: flattened and text-preserving, anonymous metadata, password open).
- PDFBox PDFs may need visual checks for rotated pages in the cursor overlay path.
- Audio notes, split view, page editing/rotation, lasso/shapes/text/tape/ruler/stickers/layers,
  pixel/circular eraser, backup/restore, OCR/smart tools and timer notifications are **not
  implemented** and are not offered in the UI.
- Timer ends when the process dies; no end-of-timer notification.
- Release builds are unsigned until `keystore.properties` is provided locally.
- Lint checks and connected instrumentation tests were not run in this environment (no device).
- Some Compose icon deprecation warnings remain (non-blocking).

## Next stage

1. Run the app on a phone and tablet: import/share/open, encrypted PDF, drawing, palm rejection,
   tabs/autosave, process-death recovery, export/share, timer.
2. Fix runtime issues found, starting with PdfBox export/encryption and overlay rotation.
3. Implement audio notes behind `AudioRecorder`/`AudioPlayer` interfaces with a foreground service
   and media notification, requesting `RECORD_AUDIO` only when recording starts.
4. Implement split view using two `ReaderPane` instances with saved ratio/document state (DB fields
   already exist) and resizable divider.
5. Add page operations and remaining annotation tools, then Play Store preparation.

## How to continue safely

- Keep `main` building; run `:app:assembleDebug :app:testDebugUnitTest` after each change.
- Never store passwords or signing secrets; see `docs/PRIVACY.md` and `docs/RELEASE_CHECKLIST.md`.
- Remove the unused `splitDocumentId`/`splitRatio` fields only through a Room migration once split
  view is either implemented or dropped.
