# Feature inventory of the existing web app

The existing repository (`abdukacem131-crypto/northstar-pdf-notebook`) is a React/TypeScript app
packaged with Capacitor. It was read only as a product reference and was not modified, ported or
wrapped. This file records what it contains and how each item maps to the native app.

## Existing features (web app)

- PDF notebook built on PDF.js: open local PDFs, page rendering, zoom, page navigation.
- Annotation store (IndexedDB via `db.ts`) with strokes, shapes, text, images/GIF stickers, tape,
  ruler, lasso, layers, undo/redo, page operations in `pageOps.ts`.
- Pen engine with palm rejection, pressure and stroke smoothing; timer panel (`TimerPanel.tsx`).
- Audio recording attached to pages.
- OCR through Tesseract.js loaded from a CDN; AI helper through browser `LanguageModel` with a
  fallback and MyMemory translation.
- Export helpers in `export.ts` (normal/anonymous/flattened variants) and PDF operations in `pdf.ts`.
- Settings/theme, right-to-left friendly UI, Capacitor Android wrapper.

## Working features (as observed from source and the previous build)

- PDF rendering, navigation, annotation drawing, timer, settings and export logic are implemented
  in TypeScript.
- The earlier Capacitor Android build produced an APK through GitHub Actions.

## Broken, incomplete or platform-limited

- Everything depends on a WebView and browser APIs.
- OCR and AI require a network/CDN or experimental browser APIs; results vary and cannot be
  guaranteed offline.
- Large PDFs and leaked PDF.js/IndexedDB state in the web layer are hard to bound.
- File access relies on Capacitor plugins; "Open with"/share behaviour is limited by the wrapper.
- Password handling and anonymous export claims are harder to verify in a web layer.

## Core data structures worth preserving (concepts, not code)

- Document record: title, source, page count, last page, zoom, mode, folder, favorite.
- Per-page annotations: strokes with pen, color, width, opacity, pressure samples; images/GIFs with
  position/size; layers; page operations.
- Reading state, bookmarks, search, tabs.
- Audio attachments per page; timer duration and state.
- Export options: anonymous, flattened, page selection.

## Native Android replacements

| Web app concept | Native implementation |
| --- | --- |
| PDF.js rendering | PdfBox-Android (`PdfBoxEngine` / `PdfBoxSession`) |
| IndexedDB annotation store | Room database (`NorthstarDatabase`, `AnnotationRepository`) |
| localStorage settings | DataStore (`DataStoreSettingsRepository`) |
| Capacitor filesystem | App-private storage + SAF + `FileProvider` (`LocalDocumentStore`) |
| HTML canvas drawing | Compose `Canvas` + `PointerInputScope` (`PageGestures`, `PageInteraction`, `AnnotationDrawing`) |
| TimerPanel | App-scoped `TimerController` + Compose bottom sheet |
| export.ts | `PdfPageExporter` on PdfBox (normal/flattened/anonymous/password) |
| Tesseract.js OCR | Not implemented; deliberately no fake service |
| browser AI / MyMemory | Not implemented; deliberately no network or mock output |
| WebView wrapper | Removed; 100% native Kotlin/Compose |

## Not reproducible safely or reliably on Android (current stage)

- In-browser AI (`LanguageModel`) and CDN-loaded OCR: Android has no equivalent local model without
  bundling ML Kit/Tesseract, which was not added. No mock version is shown.
- Browser language translation: would send document text to a third party; it needs explicit
  consent and a chosen provider before implementation.
- The web app's CSS/HTML look was not copied; native Material 3 theming is used instead.

## Still missing in the native app (tracked in HANDOFF)

Audio notes, split view, page editing/rotation, lasso/shapes/text/tape/ruler/stickers/layers, OCR and
smart tools, backup/restore, timer end notifications.
