# Kalil Tech Stack & Engineering Conventions (v1)

The definitive stack. Changes require an entry in `specs/###/research.md` and an update
here. Versions: always the latest **stable** release, verified from official sources at
implementation time and pinned in `android/gradle/libs.versions.toml`.

## 1. Stack

| Layer | Choice | Why |
|---|---|---|
| Language | Kotlin (latest stable); bytecode targets JVM 17; build/CI runtime JDK 21 (Robolectric SDK 35+ needs it) | Android standard |
| Build | Gradle Kotlin DSL + version catalog + KSP | Reproducible, typed |
| UI | Jetpack Compose + Material 3 (Expressive components where stable) | Modern native UI |
| Navigation | Navigation Compose (type-safe routes) | Deep links from notifications |
| Architecture | MVVM + Unidirectional Data Flow (ViewModel exposes `StateFlow<UiState>`, UI sends events) | Testable, predictable |
| DI | Hilt | Standard, works with WorkManager/ViewModels |
| Async | Kotlin Coroutines + Flow | — |
| Local DB | Room (SQLite), exported schemas, migrations tested | Source of truth |
| Preferences | DataStore (Proto or Preferences) | — |
| Secrets | DataStore + Google Tink AEAD with Android Keystore key | EncryptedSharedPreferences deprecated |
| Background | WorkManager (sync, backup, AI queue, weekly jobs); AlarmManager exact alarms (reminders) | Reliability |
| Serialization | kotlinx.serialization (JSON) | Backup/sync/AI contracts |
| Network | OkHttp (+ kotlinx.serialization converter); no Retrofit needed for 3 APIs | Small surface |
| Images | System camera (`TakePicture`) + Android `ImageDecoder`/`Bitmap` compression; Coil for display | No CameraX complexity |
| Barcode | ML Kit Barcode Scanning (bundled model, on-device) | Free, offline |
| Food DB | Open Food Facts API | Free |
| AI | Gemini API (Flash, free tier) behind `AiProvider` | $0, vision |
| Health | Health Connect client (steps, weight) | Platform standard |
| Charts | Vico (Compose) | Native Compose charts |
| Widgets | Jetpack Glance | Home-screen widget |
| Fonts | Rubik (bundled TTF/variable) | Hebrew + Latin |
| i18n | Android resources (`values/` en default, `values-iw/` he), `locales_config.xml`, AppCompat per-app locales, `BidiFormatter`, ICU plurals | Proper bilingual + RTL |
| Dev workflow | Spec Kit layout, project skills in `.claude/skills/`, **ponytail** plugin (YAGNI) | Senior-level, verified steps |
| Testing | JUnit 5 + Truth (`:core`), Robolectric + JUnit4 (app unit), Compose UI test, Room MigrationTestHelper, Roborazzi or Paparazzi screenshot tests (light/dark/RTL/200% font) | Logic & UI safety |
| Static analysis | ktlint + detekt + Android Lint (warnings as errors on new code) | Consistency |
| CI/CD | GitHub Actions (ci / dev-build / release) | Free for private repos within limits |
| Distribution | Signed APK via GitHub Releases | No Play Store needed |

## 2. Module & package structure

```text
android/
  core/   app.kalil.core.*      pure Kotlin: domain models, calculators, rules, policies
  app/    app.kalil.*
          data/      entity, dao, repo, migrations, secrets
          domain/    use cases that combine repos + core (thin)
          backup/  sync/  ai/  food/  health/  notify/  work/
          ui/        theme/, components/, <feature>/ (Screen.kt, ViewModel.kt, UiState.kt)
```

Rules: `:core` has no Android imports. UI never touches DAOs directly (ViewModel → use
case/repo). One `UiState` data class per screen; previews for every screen in light,
dark, and RTL.

## 3. Conventions

- **Naming**: `XxxScreen`, `XxxViewModel`, `XxxUiState`, `XxxRepository`, `XxxDao`,
  `XxxWorker`, `XxxEntity`. Domain models in `:core` have no suffix.
- **Time**: store UTC epoch ms + tz offset; compute logical day in `:core`; inject a
  `Clock` everywhere (no `System.currentTimeMillis()` in logic) so tests control time.
- **IDs**: UUID v4 strings generated on device. A save/log creates its id once (kept in SavedStateHandle) so
  repeating it is an upsert, never a duplicate.
- **State (D-54)**: any state with more than two values or more than one writer is a sealed type in `:core` with
  a tested transition function; one writer (Mutex + Room transaction); every trigger (boot, time change, restore,
  settings) calls the same idempotent "recompute from saved state". Install-specific state lives outside Auto
  Backup. Undo carries the inverse of everything the action changed. Alarms only via `AlarmCoordinator`,
  notifications only via `NotificationGate`.
- **Errors**: sealed `Result`-style types at repository boundaries; UI shows friendly
  Hebrew messages; no crashes on network failure.
- **Logging**: a tiny in-app log (ring buffer, exportable from Settings › About) — no
  third-party crash/analytics SDKs.
- **Strings**: all user text in `strings.xml` — English in `values/`, Hebrew in
  `values-iw/`; a unit test enforces key + placeholder parity; lint `HardcodedText` is an
  error; no hard-coded strings in Compose.
- **Feature flags**: simple `BuildConfig`/DataStore flags for unfinished features; `main`
  must always be installable.
- **Commits**: `T0xx: description` during task work; Conventional Commits otherwise.

## 4. Performance budgets

Cold start < 1.5 s · Today render from DB < 300 ms · log action → UI update < 100 ms ·
APK < 30 MB · background sync < 10 s per run · battery: no wakeups outside scheduled
alarms/work.

## 5. Security & privacy

No secrets in git or backups; token scopes minimal (single data repo); network only to
Gemini, Open Food Facts, GitHub; `usesCleartextTraffic=false`; photos stay app-private
except the explicit opt-in sync.
