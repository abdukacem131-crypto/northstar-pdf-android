# Changelog

All notable changes to Northstar PDF (native) are recorded here. Format follows Keep a Changelog.

## [Unreleased]

### Added

- Native Android project (Kotlin, Jetpack Compose, Room, DataStore, PdfBox-Android) targeting
  Android 10+.
- Document library with SAF import, Open with/share intake, folders, favorites, search, sorting,
  trash/restore, permanent delete and storage validation.
- Reader with paged, vertical, horizontal and multi-page overview modes, zoom/pan, jump to page,
  thumbnails, outline, bookmarks, text search, tabs and reading-state persistence.
- Per-session password prompt for encrypted PDFs (never stored or logged).
- Annotation engine: five pen types, pressure, smoothing, palm rejection, one-finger writing,
  stroke eraser, selection move/duplicate/delete, image and GIF insertion, undo/redo, autosave.
- PDF export: flattened or text-preserving, anonymous metadata removal, optional AES-256 password,
  page ranges, static GIF frame, save-to-device and share.
- Study timer with persisted duration, start/pause/reset and elapsed/remaining display.
- Presentation mode, immersive full-screen preference, light/dark/system themes, accent colors,
  reduced motion, donation/feedback page, settings.
- Unit tests, instrumentation test source set, CI workflow and project documentation.

### Not included yet

- Audio notes, split view, page editing/rotation, lasso/shapes/text/tape/ruler/stickers/layers,
  OCR/AI tools, backup/restore, timer notifications, signed release artifacts.
