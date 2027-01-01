# Release checklist

Use this before every Play Store upload. Nothing here creates an account, a key or a Play listing.

## Identity and versions

- [ ] Application ID: `com.northstar.pdfstudio` (debug builds add `.debug`).
- [ ] `versionCode` increased by 1 for every upload; `versionName` follows semver (`0.1.0` today).
- [ ] `minSdk = 29` (Android 10), `targetSdk = 35`; confirm current Play target-SDK requirement.
- [ ] Update `CHANGELOG.md` and tag the release commit (`v0.1.0`).

## Signing (keys never go in git)

1. Create an upload keystore outside the repository (or in an ignored `signing/` folder):
   `keytool -genkeypair -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload`
2. Create `keystore.properties` in the repository root (gitignored):
   ```properties
   storeFile=../signing/upload-keystore.jks
   storePassword=...
   keyAlias=upload
   keyPassword=...
   ```
   `storeFile` is resolved relative to the repository root.
3. Build:
   ```bash
   ./gradlew clean :app:assembleRelease :app:bundleRelease
   ```
   Outputs: `app/build/outputs/apk/release/app-release.apk` and
   `app/build/outputs/bundle/release/app-release.aab`. Without `keystore.properties` these outputs are
   unsigned and must not be uploaded.
4. Back up the keystore and passwords in at least two secure places (password manager + offline
   copy). Losing the upload key means a Play App Signing reset request.
5. Verify the signature: `apksigner verify --print-certs app-release.apk` (build-tools).

## Before building

- [ ] `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passes.
- [ ] Run the device checklist in `docs/HANDOFF.md` on a phone and a tablet (portrait + landscape),
      including encrypted PDFs, export, process death and storage-full behavior.
- [ ] `./gradlew :app:assembleDebugAndroidTest` compiles; run connected tests if a device is available.
- [ ] No secrets, keystores, `local.properties` or build output in `git status`.
- [ ] Room schema exports in `app/schemas` are committed and migrations reviewed.

## Play Console

- [ ] App name: Northstar PDF. Category: Productivity (or Education if positioned for study).
- [ ] Store listing: short/full description, app icon, feature graphic, at least 4 phone
      screenshots and tablet screenshots if targeting tablets.
- [ ] Privacy policy URL published (base on `docs/PRIVACY.md`).
- [ ] Data safety form: no data collected or shared; data stays on device; no account.
- [ ] Permissions declaration: app requests no runtime permissions today. If audio notes or timer
      notifications are added, declare microphone/notification use and update privacy docs.
- [ ] Content rating questionnaire, audience, ads = no, in-app purchases = no (donations are
      outside the app).
- [ ] Testing track: internal testing first with the signed AAB, then closed testing, then
      production. Add release notes from `CHANGELOG.md`.
- [ ] Supported devices: phones and tablets, Android 10+ (API 29+). Review the device catalogue for
      excluded devices.
- [ ] PDF behavior disclosure: exports can remove metadata (anonymous) and can add a password
      (AES-256); flattened exports rasterize pages; GIFs export as a static frame.
- [ ] Sharing behavior: exports are shared through the Android share sheet with read permission on
      a cache file via `FileProvider`.
- [ ] Accessibility: TalkBack pass over library, reader, export dialog and timer; large text and
      reduced motion checked.

## Updating the app

- [ ] Increase `versionCode` and `versionName` in `app/build.gradle.kts`.
- [ ] Add changelog entry and release notes.
- [ ] If Room schema changed: bump database version, add `Migration`, test upgrade from the previous
      release build, commit new schema JSON.
- [ ] Re-run signing, tests and upload the new AAB to the chosen track.
