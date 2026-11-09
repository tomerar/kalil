# 004 Goldfish review (builder run, T452), 2026-11-10

EGM `egm-review`, preset **uninterrupted**, target `specs/004-logging-power/tasks.md`. EGM was cloned to a temp folder
outside the repo (plugins can't be installed in this session; T450 fallback). Each reviewer was a fresh subagent that
first read its persona file (`agents/<persona>.md`) and the standards it points to. They received only the target, the
range and the GoldfishContext: spec.md, gaps.md, research.md, the state-machine review, **G1–G30 as binding**, the
contracts, stack.md, decisions.md and the constitution. The comprehension stage read the document alone.

Stages run: 5 Zoom-out + Inventive catalyst · 6 Comprehension · 7 Critic (design, structural, style) · 9
Implementation readiness + Codebase details · 8 Intermediate zoom-out, on the revised file. Raw stage outputs are kept
outside the repo.

Totals: **4 BLOCKER** (two of them the same root, see B1), **27 MAJOR**, **~25 NIT**. After de-duplication: 3 distinct
BLOCKERs and 15 distinct MAJORs. Every one is resolved below, inside the constitution and D-01…D-59. tasks.md was
rewritten as the single source (B0), and each resolution is logged in `ops/questions.md`.

## Consolidated actions

| # | Priority | Finding (raised by) | Resolution (binding for the builder) |
|---|---|---|---|
| B0 | 🔴 | tasks.md contradicts G1–G30: splits, T410b and T447b missing, partial v3 list, stale T433/T437/T440/T441/T413 bodies, wrong order, D-55 range (comprehension, structural, style, zoom-out, readiness, design) | Rewrite tasks.md now, before T410 is committed. Add every split as a checkbox (T433a/b, T446a–c, T447a–c, T414a–e, T420a/b, T448a–c) plus T410b and T447b. Order the list exactly as G30 runs it; T410/T410b move into Phase 20.4 and T419 gets its own section. Each stale body is replaced by its G-number. Add a glossary and English glosses for the Hebrew labels; cite D-01…D-59. The core drinks task is renamed **T414core**, so T414a is unambiguous. |
| B1 | 🔴 | G8's push cursor needs a per-row sequence; G5 has no such column; a counter file can't commit with the Room write (inventive, readiness, design) | Push uses a **DB-derived monotonic write clock**: every repository write stamps `updatedAt = max(now, maxUpdatedAtInDb + 1)`. The high-water mark is read from the DB at the first write of the process, then kept in memory. The push cursor stays "updatedAt > lastPushed", now immune to clock jumps (G8's test: clock back 2 h after an edit, the edit is still pushed). Merge stays last-write-wins (G8). No schema column, no separate counter, and it is atomic because the stamp lives in the written row. `lastPushed*` lives in the device-local store (G4) and resets on every restore/adopt (SM-D-07). |
| B2 | 🔴 | T433 refuses "another app id/device", contradicting G2/G3 (style) | T433a = the G3 decision table + G4 device-local store; T433b = G2 per-app file names. No cross-app refusal. |
| B3 | 🟡 | Early v3 vs. the schema freeze vs. T455's "fold in now" (inventive, readiness, design, zoom-out) | **No APK with schema 3 leaves the branch before T419** (no alpha, beta or chat APK). T455's cut-off: feedback in `ops/feedback.md` before T417 starts goes into 1.4.0; later feedback goes to 1.4.1. A column found missing after the freeze is a 3→4 migration task, never an edit to v3. |
| B4 | 🟡 | Every food-write path re-implements the side effects (inventive) | All food mutations go through FoodRepository functions that run the side-effect steps in one `withTransaction`: fast recompute, drink link, library deltas, fingerprint, Undo snapshot. After commit they call `AlarmCoordinator.recompute()` and refresh widgets. An architecture test fails if a `food_entry`/`food_item` DAO write is called outside FoodRepository, LibraryRepository or restore. This lands in T439, before T440. |
| B5 | 🟡 | Lock order omits the Room transaction → AB/BA deadlock (design) | Never take a coroutine Mutex inside `withTransaction`. The fast recompute is a pure `:core` function called inside the food-write transaction. Fast-log writes are serialized by Room transactions, so there is no separate fast Mutex. Order: DataMutex → (transaction) → AlarmCoordinator mutex, and the coordinator runs only after commit. F28 case: log a meal while the fasting alarm fires. |
| B6 | 🟡 | G3 "real upgrade" = lastUpdateTime > firstInstallTime also matches later updates of a fresh 1.4 install (design) | Real upgrade ⇔ no `installId` exists yet **and** a legacy DataStore key (≤ 1.3) is present. The blocking choice's answer is persisted. F28: fresh 1.4 install → Keep separate → update → still separate. |
| B7 | 🟡 | In-memory Undo vs. the notification "בטל" that stays 10 min (readiness) | The notification PendingIntent carries the row id and kind. The receiver performs the inverse (soft delete of that water entry and its linked food) idempotently, with no in-memory state. F28 interruption case. |
| B8 | 🟡 | Planned (future) entries have no trigger when their time comes (readiness) | AlarmPlan gets a PLANNED_ENTRY channel at the next `loggedAt > now`. It recomputes the fast and the reminder conditions. Library learn happens at log time (the owner confirmed the food). MealTimeLearner ignores entries with `loggedAt > createdAt`. F28c case. |
| B9 | 🟡 | Fast threshold setting has no storage (readiness) | DataStore `fastBreakKcal` (Int, default 20, 0 = strict), in `PortableSettings` (backup v2), in Settings › Habits (HabitSettings). |
| B10 | 🟡 | T453 unbounded, with no per-item acceptance (comprehension, readiness) | After T451, T453 lists one line per ID (file, change, regression test, or "obsolete: D-52"), in tasks.md under T453. |
| B11 | 🟡 | No file boundaries, Create/Modify, or reuse of existing code (readiness, zoom-out, codebase) | Phase 20.5 tasks name Files and Modify/Create. Reuse: **NotificationGate** is built on `QuietHours`, replaces `MessageDeliveryPolicy.isQuiet/quietEnd` and the per-file quietEnd copies. **AlarmLedger** = `ReminderLog` generalised and moved to the device-local store (also fixes `reminder_log` travelling in Auto Backup). **Device-local store** = `SyncAdoption` generalised. **FastLogState** is the persisted row's lifecycle; `FastState`/`FastingStateMachine` stay as the derived display state. **PortionMath** is extended. **UndoEvent** (food/UndoEvents.kt) is extended. |
| B12 | 🟡 | STALE is not a stored state (codebase) | STALE = derived predicate (state ∈ {NEW, NOTIFIED, READ}, a proposal for an entry, `isStale()` true). A sweep (daily checks and app open) writes EXPIRED 24 h after deliverAt (G24). |
| B13 | 🟡 | 1.3 Claude meals stay TEXT (codebase) | No backfill: pre-1.4 Claude meals stay TEXT with no ref. The legacy fingerprint set is read for 24 h after the upgrade (G9). F05 case. |
| B14 | 🟡 | `@Relation` needs a POJO and a tombstone filter (codebase) | New `EntryWithItemsRow` (@Embedded + @Relation) mapped to `EntryWithItems`, deleted items filtered after load; test "a deleted item is hidden". |
| B15 | 🟡 | T447b after the code it specifies (readiness) | T447b moves right after T410b (QA cases first, G28). |
| B16 | 🟡 | G6, G25, G26 have no owner (design) | G6 → T410 (downgrade guard), G25 → T418, G26 → T438. |
| B17 | 🟡 | HoldUntil not durable across reboot (inventive) | Held notifications are AlarmLedger entries re-armed by `recompute()`; the TTL counts from quietEnd; F28 case "Claude message held across a 03:00 reboot → delivered once after quietEnd". |
| B18 | 🟢 | Re-stamp in a DST gap (readiness) | `ZonedDateTime.of` (gap → forward, overlap → earlier offset); F28c case. |
| B19 | 🟢 | Jaccard names not normalised (readiness) | Normalise names before Jaccard: trim, lowercase, collapse whitespace, strip niqqud and punctuation. |
| B20 | 🟢 | Lock timeout outcome (design) | Backup/push → Failure → WorkManager retry; restore keeps `restore_pending` and resumes; a supportive banner. |
| B21 | 🟢 | T454 token source (readiness, design) | Session GitHub credentials only (proxy/MCP); never written to the repo or to ops. If uploads are blocked: chat file + README states version/date. |
| B22 | 🟢 | T420a done before its slot (codebase) | Accepted order exception: T420a (parser only) was done with DR-20 because the same test file needed it. Logged. |
| — | 🟢 | Title, wrapping, "clear banner", "Chronometer counts", code detail in bodies, heading depth | Fixed in the rewrite where cheap; invariants plus SM-IDs replace copied code snippets. |

## Traceability (raw → consolidated)
- Comprehension 1–10 → B0, B3, B10, B0 (glossary, glosses, order).
- Structural S1–S3 + NITs → B0.
- Style Y1 → B2, B0; Y2 → B0; Y3 → B0 (G27 scopes); Y4 → B3; Y5 → B0; NITs → B0.
- Zoom-out 1 → B0; 2 → B11; 3 → B11; 4 → B11; 5 → B0; 6 → B3.
- Inventive I1 → B1; I2 → B3; I3 → B4; I4 → B17.
- Design 1 → B1; 2 → B5; 3 → B6; 4 → B0/B16; 5 → B3; 6 → B20; 7 → B21.
- Readiness BLOCKER → B1; Undo → B7; planned → B8; tasks.md → B0; files → B11; freeze → B3; threshold → B9; T453 → B10;
  T447b → B15; DST → B18; Jaccard → B19; token → B21.
- Codebase 1 → B12; 2 → B11; 3 → B13; 4 → B22; 5 → B14; 6 → B0 (each Phase 20.5 task names its regression test via
  T449); 7 → B11; 8 → B0.

## Stage 8 (intermediate zoom-out, on the revised tasks.md)
No BLOCKER remains; every B0–B22 resolution has a home in tasks.md. Four MAJORs were found and applied:
- **B1 owner:** the WriteClock is one injected stamper in T439, with an architecture test. T440's Undo uses it, and
  T436 reloads the high-water mark after a restore or adopt. The stamp is `max(now, hwm + 1, row.updatedAt + 1)`.
- **`writeSeq` defined:** it is the envelope's write-clock high-water mark (informational). G4's pushSeq is superseded
  by B1.
- **B9 owners:** T433b (PortableSettings + v2 fixture) and T445 (the DataStore key + the Settings › Habits row).
- **T454 vs B3:** T454 is now only the script and a dry run; the first real publish is v1.4.0 at T419.

Also applied: "Files:" clauses on the remaining Phase 20.5 tasks, T420a ticked (B22), "the G3 table as amended by B6" in
T410b, and T414b goes through FoodRepository (B4).
