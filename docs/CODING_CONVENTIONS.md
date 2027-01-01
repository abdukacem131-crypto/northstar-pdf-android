# Coding conventions

- Language: Kotlin, official code style (`kotlin.code.style=official`). Keep lines under roughly
  120 characters where practical.
- Compose: small `@Composable` functions with descriptive names; hoist state unless it is purely
  visual; pass callbacks instead of ViewModels to leaf composables where possible.
- ViewModels expose immutable `StateFlow` state and events through `SharedFlow`; never expose
  mutable state. Use `collectAsStateWithLifecycle` in Compose.
- Layers: `ui` depends on `domain`/`core`; `data` implements `domain`; `core` has no Android UI or
  PdfBox imports (only pure Kotlin/JVM logic). Keep PDF library types out of UI code.
- Dependencies: constructor injection through `AppContainer`; no service locator lookups in UI.
- Coroutines: use `viewModelScope`/application scope, `Dispatchers.IO` for files and
  `Dispatchers.Default` for CPU work. Cancellable loops must call `ensureActive()`. Re-throw
  `CancellationException` after cleanup.
- Errors: map failures to short, non-technical user messages. Never include file paths, passwords
  or stack traces in user-facing text or logs.
- Models: serializable models use `kotlinx.serialization`. Add new fields with defaults. Keep
  `@Serializable` on sealed annotations with the class discriminator `type`.
- Password handling: never put a password in `UiState`, `SavedStateHandle`, Room, DataStore, files,
  export options that outlive the call, or logs. Do not use `rememberSaveable` for password fields.
- Naming: classes in PascalCase, functions in camelCase, constants in UPPER_SNAKE_CASE. Name
  functions by behavior (`startExport`, `eraseStrokesNear`), not by mechanism.
- Comments: only for non-obvious behavior, invariants or safety reasoning (for example why a mutex
  is held or why a password is not in state).
- Tests: pure logic in `app/src/test` with JUnit4 and `kotlinx-coroutines-test`; device tests in
  `app/src/androidTest`. Test edge cases and failure states, not just the happy path.
- Accessibility: every icon-only control needs a `contentDescription`; touch targets at least
  48dp; do not rely on color alone; keep text contrast accessible.
- Resources: user-visible configuration that may change (donation details) lives in
  `res/values/*.xml`, not hardcoded across Kotlin files.
- Formatting checks: run `./gradlew :app:lintDebug` and `./gradlew :app:testDebugUnitTest` before
  opening a pull request. Android Studio's Kotlin formatter is the shared formatting baseline.
