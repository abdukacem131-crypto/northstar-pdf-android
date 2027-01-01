# Contributing

## Branching and commits

- `main` must always build and pass unit tests. Direct pushes to `main` are limited to release
  commits tagged by the maintainer.
- Create a feature branch for any significant change: `feat/audio-notes`, `fix/export-cancel`,
  `docs/play-checklist`.
- Keep commits small and focused. Use imperative subjects, for example
  `Add page range validation to export` or `Fix tab order after closing active tab`.
- Open a pull request describing what changed, why, how it was tested, and device coverage
  (phone/tablet, portrait/landscape, API level). At least one review is expected before merging.
- Do not commit build output, `local.properties`, `keystore.properties`, keystores, `.env` files or
  secrets. `.gitignore` covers these; if you spot a leak, rotate the credential and report it.

## Local workflow

1. Install JDK 17 and Android SDK platform 35 + build-tools 35.0.0.
2. Export `JAVA_HOME` and `ANDROID_HOME` (or add a local `local.properties`).
3. Build and test before opening a PR:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

4. For UI or device work also run on a device/emulator:

```bash
./gradlew :app:connectedDebugAndroidTest
```

5. Add focused unit tests for pure logic (core package) and manual test notes for device-only
   behavior in the PR. Never mark a feature complete because it compiles.

## Code review expectations

- Keep one concern per file; UI composables should stay small and receive callbacks/state.
- Put PDF library calls behind `PdfEngine`/`PdfSession` or `DocumentStore`. UI must not import PdfBox
  or Android storage APIs directly.
- Never store or log passwords. Passwords are only passed in memory for the current call/session.
- Any settings field must be read by real behavior; remove or wire it instead of leaving it cosmetic.
- Anonymous export must remove metadata; it must not be described as encryption.
- Changing a Room entity requires a version bump, a migration and schema review. Changing settings
  requires defaults and a note in the changelog.
- New permissions or third-party SDKs need a privacy note and update to `docs/PRIVACY.md`.

## Ownership boundaries (proposed for a growing team)

| Area | Packages / files | Owner role |
| --- | --- | --- |
| PDF engine & export | `domain/pdf`, `data/pdf` | PDF/engine maintainer |
| Reader UI & gestures | `ui/reader` | Reader/editor maintainer |
| Library & storage | `ui/library`, `data/file`, `data/db`, `domain/storage` | Storage/library maintainer |
| Settings, timer, donation | `ui/settings`, `ui/timer`, `ui/donate`, `data/settings`, `data/timer`, `donation_config.xml` | App shell maintainer |
| Release & CI | `app/build.gradle.kts`, `.github/`, `docs/RELEASE_CHECKLIST.md` | Release maintainer |

These are boundaries for review responsibility, not access restrictions.

## Reporting issues

Include app version, Android version, device model, tablet/phone, whether the PDF was encrypted,
and reproduction steps. Do not attach confidential documents or passwords.
