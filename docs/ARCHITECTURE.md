# Architecture

Northstar PDF is one Gradle module (`:app`) split into packages with one-way dependencies:
`ui → domain ← data`, wired together by `di/AppContainer`. Pure logic sits in `core` so it can be
unit tested without Android.

## Layers

| Layer | Package | Responsibility |
| --- | --- | --- |
| Models & pure logic | `core.model`, `core.annotation`, `core.gesture`, `core.util` | Serializable models, stroke smoothing/pressure, eraser/lasso hit tests, gesture math, page range parsing, formatting |
| Domain contracts | `domain.pdf`, `domain.repository`, `domain.storage` | `PdfEngine`, `PdfSession`, `DocumentRepository`, `AnnotationRepository`, `SettingsRepository`, `DocumentStore` |
| Data | `data.pdf`, `data.db`, `data.file`, `data.settings`, `data.repository`, `data.timer` | PdfBox engine/exporter, Room database and DAOs, local files, DataStore settings, timer controller |
| DI | `di.AppContainer` | Creates one instance of each dependency in `NorthstarApplication` |
| UI | `ui.library`, `ui.reader`, `ui.settings`, `ui.donate`, `ui.timer`, `ui.theme` | Compose screens, small focused composables, ViewModels |

## PDF engine

`PdfEngine` opens and inspects files; `PdfSession` owns an open document and renders, searches,
extracts text and exports. The implementation in `data/pdf` uses PdfBox-Android 2.0.27.0 and guards
the `PDDocument` with a `Mutex` because PdfBox is not thread-safe.

- `PdfBoxEngine` handles loading, password errors and `PdfSession` creation.
- `PdfBoxSession` renders pages with `PDFRenderer`, caches page info, searches text and exports.
- `PdfPageExporter` writes exports:
  - **Flattened**: render each page (rotation applied), draw strokes/images on a bitmap, embed JPEG.
  - **Preserve text**: copy original pages, append a transparent PNG overlay for annotations.
  - **Anonymous**: empty document information, XMP removed, source page metadata/annotations removed.
  - **Password**: AES-256 `StandardProtectionPolicy` (independent of anonymity).
  - GIFs are decoded to their first frame for export.

Passwords are never stored in UI state, Room, DataStore or files. `ReaderViewModel` passes a typed
password directly to `PdfEngine.open`; the open `PdfSession` keeps the decrypted document only in
memory and closes in `onCleared()`.

## Storage

- **Room** (`NorthstarDatabase`, version 1, schema exported to `app/schemas`): documents, folders,
  open tabs, bookmarks, annotations, deleted-page records, close history.
- **Private files** (`LocalDocumentStore`): imported PDFs, media (images/GIFs) and temporary exports
  live in app-private storage. User-supplied file names are never used as paths.
- **DataStore** (`DataStoreSettingsRepository`): `AppSettings` with defaults for forward/backward
  compatibility.
- **SAF**: imports copy one chosen PDF into private storage; exports write to a user-chosen
  `CreateDocument` URI or share a cached file through `FileProvider`.

### Migrations and format compatibility

- Bump `NorthstarDatabase.VERSION` for every schema change and add a `Migration(from, to)`; never
  use `fallbackToDestructiveMigration` in release. Keep exported schemas in `app/schemas` and review
  them in code review.
- Annotations are stored as JSON in Room (`Annotation` sealed interface). New fields must be
  optional/defaulted; new annotation types need a default path in `Mappers.kt` for unknown types.
- `AppSettings` fields always need defaults so existing DataStore files keep working.
- Storage format versions are recorded per document; keep file layouts additive where possible.

## State and persistence

- `ReaderViewModel` owns one reader session: session lifecycle, reading position, zoom, mode, tabs
  and bookmarks, search, annotations, undo/redo, autosave and export.
- Every annotation change calls `savePageNow`, which writes the page's annotations to Room and
  updates `saveStatus` (`SAVING`, `SAVED`, `ERROR`) with monotonic tickets so an older save never
  overwrites a newer status. Failures show a retry action.
- Reading position, zoom and mode are saved with a debounce and flushed on `ON_STOP`.
- Annotations are independent of the original PDF file, which is never modified.
- Export and search jobs are cancellable coroutines; temporary files are cleaned on failure or cancel.

## Gestures and drawing

`PageGestures` runs one pointer loop with `awaitPointerEventScope` so writing, panning, pinch zoom
and taps cannot fight each other. `PageInteraction` decides the mode from settings:
stylus always writes; touch writes only when a pen tool is active and one-finger writing is on;
two fingers pan/pinch; two/three-finger taps run the configured action; palm-sized contacts are
ignored when palm rejection is enabled. `GestureMath` holds zoom/pan math and is unit tested.

## UI

Screens are split into focused files (top bar, tabs, bottom bar, dialogs, sheets, page renderers,
export dialog). Settings drive theme, accent, reduced motion (respects system animator scale),
gesture actions, palm rejection, pressure, smoothing, defaults and timer duration.

## Testing strategy

- JVM unit tests cover pure logic: annotation editing, stroke processing, gesture math, formatters,
  search snippets, page range parsing and timer behavior (`kotlinx-coroutines-test`).
- Instrumentation test source set exists with a package smoke test; UI/instrumented tests need a
  device or emulator.
- PDF rendering, export, SAF flows, stylus behavior and audio require device testing; see
  `docs/RELEASE_CHECKLIST.md` and `docs/HANDOFF.md`.
