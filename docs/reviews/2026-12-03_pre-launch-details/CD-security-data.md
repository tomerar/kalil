# Kalil pre-launch review — Part D (security & privacy) + Part C (data integrity & core logic)

Read-only review of /home/user/kalil at HEAD (v1.8.0). Nothing was edited, built or committed. Paths are relative to
`android/app/src/main/kotlin/app/kalil/` (app) or `android/core/src/main/kotlin/app/kalil/core/` (core) unless they
start with `android/` or the repo root.

Severity: Critical = data loss, security hole, or crash on a main flow · High = main flow broken for many users ·
Medium · Low.

---

## Part D — Security & privacy

### D-1 · Critical · The daily app for real users is signed with a public key — PROVEN
- **Evidence**
  - `android/app/build.gradle.kts:89-93`: `getByName("debug") { storeFile = file("alpha-debug.keystore"); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android" }`
  - `android/app/build.gradle.kts:123-128`: `if (channel == "beta") applicationIdSuffix = ".beta"` / `signingConfig = if (hasReleaseKey && channel != "beta") … else signingConfigs.getByName("debug")`. The beta build is **always** signed with the committed key.
  - `git ls-files` lists `android/app/alpha-debug.keystore`, and `.gitignore` whitelists it (`!android/app/alpha-debug.keystore`). The repo `github.com/tomerar/kalil` is public.
  - `.github/workflows/beta-build.yml:4-5,52-55` publishes that APK as the repo's "Latest" release (`kalil-beta.apk`), which is what new users will install.
- **Impact**: anyone can build an APK with the id `app.kalil.beta`, sign it with the public key and spread it as a "Kalil update" (a link, a Telegram file or a fake release mirror). Android installs it over the real app because the signatures match. The fake app then owns the whole Room DB: weights, meals, photos, medication tables and the encrypted GitHub token, which it can decrypt because the Keystore key belongs to the same app id. D-43 accepted this risk for one owner. For strangers it is a security hole. The debug variant `app.kalil.dev` has the same problem and is also `debuggable`.
- **Fix**: before the public launch, make a real release key (kept only in CI secrets) and a new app id for the public channel, such as `app.kalil`. Keep `app.kalil.beta` on the old key for the owner only, or move him over once with Backup › Restore. Never publish APKs signed with the committed key as "Latest". **Effort M** (key + CI + a one-time move with Backup/Restore).

### D-2 · High · The GitHub sync pushes health data to any repo the token can write. It never checks that the repo is private — PROVEN
- **Evidence**
  - `sync/GitHubClient.kt:60`: `private val api = "${baseUrl.trimEnd('/')}/repos/$repo"`. There is no `GET /repos/{repo}` and no check of `"private"`. A grep for `"private"|isPrivate|visibility` under `sync/`, `ui/settings`, `ui/onboarding` finds only the pre-filled "create repo" link (`ui/settings/ClaudeSyncSettings.kt:400`, `…&visibility=private`).
  - `sync/GitHubClient.kt:180-192` `bootstrap()` writes the first commit into an empty repo whatever its visibility.
  - `sync/DataRepoExporter.kt:237-256` exports `profile.json` (sex, birth year, height, targets), `days/*.json` (every meal), `state/now.json`, `summaries/latest.md` (weights) and, if `sharePhotosWithClaude` is on, the food photos.
  - `PRIVACY.md` says the data goes to "A private GitHub repository you create and own".
- **Impact**: a user who types an existing public repo, or who later makes the repo public, publishes their weight history and meals to the world with no warning. A mistyped repo that the token can also write is just as bad.
- **Fix**: before every push (cache the answer for a day), call `GET /repos/{owner}/{repo}`. Refuse and show a clear error when `private != true`. Optionally, refuse a repo that is not empty and lacks Kalil's README marker. Add a unit test with MockWebServer. **Effort S**.

### D-3 · High · The instructions bundled for every user name the owner and force Hebrew and Bangkok time — PROVEN
- **Evidence**
  - `android/buildSrc/src/main/kotlin/ClaudeInstructions.kt:31-50` copies everything between `<!-- compact:start -->` and `<!-- compact:end -->` from `skills/kalil-meal/SKILL.md` into the `kalil-instructions.txt` asset.
  - `skills/kalil-meal/SKILL.md:6-9` (inside the first compact part): `Tomer tracks food in his Android app **Kalil** (Hebrew UI, Bangkok time).`
  - Line 18: `**One short Hebrew line**`, and `name` must be Hebrew (line 48).
  - `claude/ClaudeInstructions.kt:22-26`: Snap copies this text onto the clipboard, and the user pastes it into Claude.
- **Impact**: every new user's Claude chat starts with "Tomer … Bangkok time". Claude answers in Hebrew and writes item names in Hebrew to English users. It may also reason about time in Asia/Bangkok, while the `time` field drives `minuteOfDay` and the "counts as yesterday" rule. The text also leaks the owner's first name and location to every install.
- **Fix**: make the compact part generic ("The user tracks food in the Kalil app…; answer in the language the user writes in; `time` is the user's local clock"). Fill in the language from the app's locale when copying, or keep separate EN and HE assets. Update the `ClaudeInstructions` golden test. **Effort S**.

### D-4 · Medium · Crash reports and the downgrade DB export go to the shared `Download/Kalil` folder — PROVEN (content risk SUSPECTED)
- **Evidence**
  - `diagnostics/CrashLog.kt:41,99-108` attaches `logcat -d -t 400 --pid=<self>` to each report.
  - `diagnostics/CrashLog.kt:110-121` writes each report to `MediaStore.Downloads` under `Download/Kalil`.
  - `data/DatabaseVersionGuard.kt:25-29` writes the **whole SQLite DB** (with the medication tables) to the same folder.
  - Redaction (`core/security/Redaction.kt:6-13`) masks only tokens, keys and the medication names typed into the module.
- **Impact**: the files survive an uninstall, while PRIVACY.md says "Uninstalling Kalil deletes its app data". On Android 10 (minSdk 29), and for apps with All-files access, other apps can read them. Exception messages can contain user text, such as a food name or a typed number, and that text is not masked.
- **Fix**: keep reports in app storage and share them through the share sheet with the FileProvider, which `file_paths.xml` already defines for `cache/summary`. Or at least say in PRIVACY.md that these files stay after uninstall. Exporting the DB on downgrade is justified, but it should go to the user-chosen SAF backup folder, not to Downloads. **Effort S**.
- **To confirm the content risk**: run a forced crash on a beta build and read the report.

### D-5 · Low · Any app can trigger internal actions through the exported `MainActivity` — PROVEN
- **Evidence**
  - `AndroidManifest.xml:49-63`: `MainActivity` is `exported="true"` (LAUNCHER + SEND).
  - `MainActivity.kt:66-102` `handle()` acts on any action in an explicit intent, not only the filtered ones. `ClaudeNotifier.ACTION_OPEN_FEED` plus `EXTRA_MESSAGE_ID` calls `claudeActions.opened(id)`, which moves the message to `READ/ACTED` (`claude/ClaudeActions.kt:214-218`). `ACTION_OPEN_SETTINGS` plus `EXTRA_MED_SUMMARY` opens the medication visit summary.
- **Impact**: a hostile app can mark Claude messages as acted (this skews the companion's stats) or bring medical screens to the front. It cannot read any data.
- **Fix**: send notification and widget intents through a non-exported trampoline activity, or attach a per-install random token extra and check it. Handle only `SEND` and `MAIN` from outside. **Effort S**.

### D-6 · Low · The share and clipboard parser can freeze the main thread on crafted text — PROVEN on desktop JVM (ANR on a phone SUSPECTED)
- **Evidence**
  - `core/claude/ClaudeMealParser.kt:132-134,152-160` calls `objectAround()` for every `"kalil":"meal"` match. `objectAround` (lines 222-240) scans to the end of the text when the `{` never closes, so the total work is O(matches × length).
  - `ui/claudemeal/ClaudeMealViewModel.kt:262-276` runs `parseAll` on `viewModelScope` (Main) over at most 100,000 chars, and runs it twice when nothing parses (`candidates` and then `parse`).
  - `ui/claudemeal/ClaudeClipboard.kt:102-103` parses the **whole** clipboard with no length cap.
  - Measured: for `"{" + "\"kalil\":\"meal\"," × 6,667` (100k chars), one pass takes 909 ms on a desktop JIT. The share path does two passes, and a phone is several times slower, so an ANR is likely. The clipboard path has no cap at all.
- **Fix**: cap the clipboard text as well, at the same 100k. Run the parsing on `Dispatchers.Default`. In `objectAround`, stop once a scan reaches the end, because every later start will also fail. **Effort S**.
- **Checked and fine**: kotlinx-serialization 1.12 rejects nesting above 400. I verified this with the real jar: depths of 1,000, 5,000 and 49,000 throw `JsonDecodingException`, which `decode()` catches.

### D-7 · Low · Macro values from Claude have no upper bound — PROVEN
- **Evidence**: `core/food/NutritionValidator.kt:69-77` rejects non-finite and negative values and kcal above 2,500, but `proteinG`, `carbsG` and `fatG` can be any finite number. For example, `"proteinG": 1e300` is kept and only flagged `MACRO_MISMATCH`.
- **Impact**: after the user confirms the review, the stored day totals and Claude's day files are garbage (`toInt()` saturates). The review screen does show the value, but users don't look closely.
- **Fix**: cap each macro (for example ≤ 1,000 g) and drop items whose macro kcal exceeds 2 × `MAX_KCAL_PER_ITEM`. **Effort S**.

### D-8 · Low · Medication links open with any scheme — PROVEN
- **Evidence**: `ui/med/MedicationForm.kt:311`: `internal fun withScheme(url: String) = if (url.contains("://")) url else "https://$url"`. `file://`, `content://` and `intent://` pass through unchanged to `LocalUriHandler.openUri` (`ui/today/MedicationCard.kt:318`, `ui/med/SideEffects.kt:249`).
- **Impact**: the user types these links, and they can come back through a restored backup. `runCatching` stops crashes. The risk is small, but only web links should open.
- **Fix**: allow only `http` and `https` and show anything else as plain text. **Effort S**.

### D-9 · Low · Gemini remnants — PROVEN
- **Evidence**: `data/settings/SettingsStore.kt:22,158,169,533,564` still stores `gemini_model` and it travels in backups. `ui/handoff/SystemHandoff.kt:114-116` `aiKeyPage()` (aistudio.google.com) has no callers. No network code calls Gemini, and the retired key is removed (`data/secrets/SecretStore.kt:59-61,75`).
- **Fix**: remove the dead code and drop the setting while keeping old backups readable. **Effort S**.

### D-10 · Info · The public repo holds personal context, but no secrets
- **Secrets**: `git log --all -p -S` for `ghp_`, `github_pat_`, `AIza`, `gho_`, `sk-ant` and `BEGIN PRIVATE KEY` finds only test fixtures and docs examples. Git history adds no key files except `alpha-debug.keystore`. Commit authors are noreply addresses. I found no emails or phone numbers.
- **Personal context in the public repo**:
  - The owner's first name, his weight-gain history and eating struggles (`docs/product-brief.md:4-13`, `CLAUDE.md` "Owner context").
  - His time zone (`skills/kalil-meal/SKILL.md:9`, `ops/claude-review-prompt.md:4`).
  - His device (OnePlus 10T).
  - The private data repo's name, `tomerar/kalil-data` (`ops/claude-review-prompt.md:4`; also the Compose preview in `ui/settings/ClaudeSyncSettings.kt:330`, which is not used at runtime).
  - Spec 009 is explicitly generic. Its only weight examples ("92,4 kg") are QA examples.
- **No hard-coded data repo**: `SettingsStore.dataRepo` defaults to `null` (line 31).
- **Hard-coded update links**: `ClaudeApp.UPDATE_URL` and `SystemHandoff.kt:110` point to `github.com/tomerar/kalil/releases/latest`. That is fine only if this repo stays the distribution point (see D-1).
- **Owner's call before launch**: whether this personal context stays public.

### D-11 · Info · What Android Auto Backup carries
- **Evidence**: `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` include the whole Room DB, **with the medication tables** (owner decision NC-3 (a), `specs/009…/spec.md:308`), and the settings DataStore.
- **Excluded**: the encrypted secrets DataStore, the Keystore-wrapped Tink keyset (`kalil_secrets_keyset.xml`), `photos/`, `crash/`, `restore-pending/` and the alarm ledger. The exclusion paths match the real files (`preferencesDataStoreFile("secrets")` → `files/datastore/secrets.preferences_pb`).
- **After a restore**: the ciphertext and the keyset both stay behind, and `di/SecretsModule.kt:33-53` resets an unusable keyset instead of crashing. The behaviour is correct, and PRIVACY.md discloses it.
- **Backup folder**: the SAF backup JSON in `Documents/Kalil` is plaintext and holds the medication data as well.

---

## Part C — Data integrity & core logic

### C-1 · High (for users other than the owner) · The fixed 1,500 kcal floor can set a "loss" target above maintenance — PROVEN (arithmetic)
- **Evidence**
  - `core/target/TargetCalculator.kt:60`: `const val DEFAULT_FLOOR_KCAL = 1500`.
  - `data/entity/ProfileEntities.kt:28`: `calorieFloorKcal: Int = 1500`. No UI sets it; it is only read (`ui/today/TodayViewModel.kt:890`).
  - `TargetCalculator.compute` returns `max(raw, floor)` (lines 101-103), and `AdaptiveTdee.safeTarget` re-applies the floor (line 98).
- **Repro**: female, 52 kg, 155 cm, 65 years, SEDENTARY. BMR = 520 + 968.75 − 325 − 161 = 1,002.75. TDEE = 1,203. The target is 1,500 (`Limit.FLOOR`, `deficitKcal` 0), which is a **surplus of about 300 kcal/day in LOSS mode** (≈ +0.27 kg/week). The weekly update can never go below 1,500, so the user gains weight while following the app.
- **Tests**: `TargetCalculatorTest` has no case where the floor is above TDEE.
- **Fix**:
  - Make the floor depend on sex (common practice: 1,200 for women, 1,500 for men).
  - Never let the floor exceed TDEE in LOSS mode. Cap it at TDEE and show the "your target equals maintenance" copy.
  - Add tests.
  - D-07/D-22 were decided for the owner. Re-decide them for everyone.
- **Effort S/M**.

### C-2 · Medium · The weekly adaptive update has no minimum weigh-in span, and upward moves are not clamped — PROVEN (arithmetic; no test covers it)
- **Evidence**
  - `core/target/AdaptiveTdee.kt:127-140`: the only gate is `inWindow.size < 2`. Then `span = DAYS.between(first, last)` can be 1, and `observed = avg(kcal) − trendChange × 7700 / span`.
  - Lines 91-92: `val safe = maxOf(clamped, wanted.takeIf { clamped < it } ?: clamped)` lets any upward move through unclamped (reason `PACE`).
- **Repro**:
  - Setup: a user with 14+ logged days (≥ 10 complete) whose first two weigh-ins are on the last two days of the window, 90.0 then 88.1 kg (−1.9, under the 2 kg outlier rule). Previous estimate 2,400, previous target 1,900, average intake 1,900, goal 80, pace 0.5.
  - Trend: 90 → 89.81 (EWMA), so `trendChange` = −0.19.
  - Calculation: observed = 1,900 + 0.19 × 7,700 / 1 = 3,363. Estimate = 0.7 × 2,400 + 0.3 × 3,363 = 2,689. Wanted = 2,689 − 550 = 2,139.
  - Result: the target jumps **+239 kcal** because of one day of water loss. A heavier user (a bigger 1 % cap) or a larger swing pushes it further. The same swing upward lowers the target by the full −150.
- **Fix**: require at least 2 real (non-interpolated, non-outlier) weigh-ins at least 7 days apart, plus a minimum span, before updating; otherwise return `NotEnoughData`. Consider clamping upward moves too; the pace rule only needs to stop the deficit from *growing*. Add tests (`AdaptiveTdeeTest` has none for a short span). **Effort S**.

### C-3 · Low · The Claude feed "Edit" dialog turns a decimal comma into a 10× value — PROVEN
- **Evidence**: `ui/claude/ClaudeFeedScreen.kt:468`: `onChange(v.filter { it.isDigit() || it == '.' })`. The comma is silently dropped, so "12,5" g of fat becomes 125. Every other number field keeps `','` and converts it (for example `ui/components/ItemEditor.kt:225`, `ui/edit/EditEntryViewModel.kt:756`). Lines 429-437 use `toDoubleOrNull()` without `replace(',', '.')`. The dialog state is `remember` (lines 423-428), so edits are lost on rotation or process death.
- **Impact**: wrong macros or grams for users whose keyboard types a comma. The validator caps kcal at 2,500 and grams at 2,000, which limits the damage.
- **Fix**: reuse the shared number-field filter and `String.num()`, and use `rememberSaveable`. **Effort S**.

### C-4 · Low · Health Connect weigh-ins that differ from the trend by more than 2 kg are ignored until the user types one — PROVEN
- **Evidence**: `core/trend/WeightTrend.kt:35-38` compares each point with the trend of accepted points only, and `domain/ConfirmedWeights.kt:15-17` treats only `MANUAL` weigh-ins as confirmed. A smart scale that reads 2-3 kg above the onboarding value marks every import as an outlier, and the trend stays frozen. Progress only shows a gray line (`progress_unconfirmed`, `ui/progress/ProgressScreen.kt:215-221`).
- **Fix**: once 3 or more consecutive imports agree with each other, accept them. Or show a "Use these weigh-ins" button. **Effort S/M**.

### C-5 · Low · Importing a backup file can crash or run out of memory on bad input — PROVEN by code
- **Evidence**
  - `ui/settings/BackupSettingsViewModel.kt:303-321`: `openInputStream(source)?.use { String(it.readBytes()) }` reads any file the user picks fully into memory, and only `BackupException` and `IOException` are caught. Picking a large video by mistake throws an `OutOfMemoryError`, which crashes the app.
  - `backup/BackupSerializer.kt:150`: `root["formatVersion"]?.jsonPrimitive?.intOrNull`. `jsonPrimitive` throws `IllegalArgumentException` when the value is an object or array, and that exception is not a `BackupException`, so `viewModelScope` crashes.
- **Fix**: check the size first (for example ≤ 200 MB, or the expected maximum) and use `(root["formatVersion"] as? JsonPrimitive)`, as `peek()` already does. Wrap any `RuntimeException` from parsing into `BackupException(INVALID_DATA)`. **Effort S**.

### C-6 · Info · Concurrency, the main thread and input parsing — checked and fine
- No `runBlocking` and no `allowMainThreadQueries` in app code. No destructive migration (`data/KalilDatabase.kt:51` documents why).
- `DataMutex` (`backup/DataMutex.kt`) is applied correctly: timeout, never leaked on cancellation, and kept outside Room transactions.
- Notification receivers use `goAsync`. Claude accept and open paths re-check inside the transaction (`claude/ClaudeActions.kt:111-113`).
- Only `DatabaseVersionGuard` opens the DB read-only on the main thread, up to 3 times at start (`MainActivity.kt:124,183`, `KalilApplication.kt:69`). That is cheap but avoidable.
- UI number parsing uses `toXxxOrNull` throughout and converts commas almost everywhere (the exception is C-3).
- Divisions in `:core` check for zero (FluidPace, TodayRules, PortionMath, WorkoutStats, ClaudeUpdate).

---

## Things that work well
- **Share target hardening**:
  - Only `text/plain` is accepted, and `EXTRA_STREAM` is never read, so a hostile app cannot make Kalil open its private files through a shared URI.
  - The text extraction is wrapped in `runCatching`.
  - Only the last 100k chars are kept, in `SavedStateHandle`, so the text survives process death.
  - Kotlinx's 400-level nesting limit catches deep JSON (verified).
  - NaN, Infinity, negative and out-of-range kcal and grams are dropped (`NutritionValidator`).
  - Blocks with `v` > 1 are refused. Text containing the instructions is never imported.
  - Nothing is saved without the review screen.
- **Clipboard**: the banner skips clips marked sensitive and reads only `text/*` (`ClaudeClipboard.kt:110-112`).
- **Secrets**: AES-256-GCM through Tink, with a key wrapped by the Android Keystore, the key name used as associated data, and a decrypt failure treated as "not set". Both the secrets file and the keyset are excluded from cloud backup and device transfer. `KLog` is the only logger and redacts tokens; `CrashLog` also masks medication names.
- **Network**: `usesCleartextTraffic="false"` (targetSdk 37). OkHttp has connect, read and call timeouts (`di/NetworkModule.kt:20-24`). The Open Food Facts lookup sends only the barcode, with a generic User-Agent.
- **Medication data**: kept out of the GitHub repo by `BackupScope.REPO` (`sync/DataRepoExporter.kt:274-282`). Medication notifications use `VISIBILITY_PRIVATE` with a public version.
- **Exported components**: all receivers are non-exported. The widgets and the QS tile are exported only as the framework requires. The Health Connect rationale alias is protected by `START_VIEW_PERMISSION_USAGE`. The FileProvider is not exported and exposes only `cache/capture/` and `cache/summary/`.
- **Core math**: well tested; DST-aware logical days; most divisions checked for zero.

---

## Summary
| ID | Sev | Status | Title |
|---|---|---|---|
| D-1 | Critical | PROVEN | Beta/daily APK signed with the public committed key → a malicious "update" can take over all health data |
| D-2 | High | PROVEN | GitHub sync never checks the repo is private; health data can go to a public repo |
| D-3 | High | PROVEN | Bundled Claude instructions say "Tomer … Hebrew UI, Bangkok time" for every user |
| C-1 | High | PROVEN | Fixed 1,500 kcal floor → target above TDEE in loss mode for small/older women |
| C-2 | Medium | PROVEN (math) | Adaptive update with a 1-day weigh-in span; upward moves unclamped |
| D-4 | Medium | PROVEN / content SUSPECTED | Crash reports + DB export in public Download, kept after uninstall |
| D-5 | Low | PROVEN | Exported MainActivity runs internal actions for any caller |
| D-6 | Low | PROVEN (JVM) | Quadratic scan on main thread → ANR from crafted share/clipboard |
| D-7 | Low | PROVEN | Macros unbounded in the validator |
| D-8 | Low | PROVEN | `withScheme` opens any scheme |
| D-9 | Low | PROVEN | Gemini remnants (setting, dead `aiKeyPage`) |
| C-3 | Low | PROVEN | Claude feed edit dialog drops the decimal comma (12,5 → 125) |
| C-4 | Low | PROVEN | Off-trend Health Connect weigh-ins ignored until a manual one |
| C-5 | Low | PROVEN | Backup import: OOM on a huge file; `jsonPrimitive` throws a non-BackupException |
| D-10/D-11/C-6 | Info | — | No secrets in history; personal context in public docs; Auto Backup scope correct; concurrency OK |
