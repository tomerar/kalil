# QA Flow Catalog — 001-mvp-core

Method: [`docs/qa-strategy.md`](../../docs/qa-strategy.md). Each flow lists cases per shape:
**G** good · **B** bad · **M** mixed · **E** edge · **I** interruption · **R** recovery.
`[A]` = must be automated · `[D]` = device manual script · `[A+D]` = both.
IDs are stable; tests reference them in their names (e.g., `F05_B3_quotaKeepsPhotoPending`).

---

## F01 First launch & onboarding (US2, US5, US3 · FR-012, FR-024, FR-042, FR-070)
- **G1** [A] Fresh install → Welcome (language picker) → Start fresh → folder → profile → goal → day setup → notifications/battery → Today with correct target and coach-marks.
- **G2** [A] Choose עברית on Welcome → whole onboarding RTL, Hebrew, numbers LTR.
- **B1** [A] Folder picker cancelled → cannot continue, friendly explanation, retry works.
- **B2** [A] Impossible profile values (height 50 cm, weight 600 kg, goal > current for loss) → inline validation, no crash.
- **B3** [A+D] Notification permission denied → onboarding continues; Settings shows "reminders off" with fix link.
- **B4** [D] Battery exemption denied on OnePlus → warning + reliability check shows status.
- **E1** [A] Pace slider at max → capped at 1%/week; target never below 1,500.
- **E2** [A] Manual target 1,200 entered → floored to 1,500 with explanation.
- **I1** [A] Process death on step 4 → resume at step 4 with entered values.
- **R1** [A] Back navigation through all steps keeps values.
- **G3** [A] Day setup: wake-up/sleep set quiet hours (30 min before sleep → wake), meal times saved. *(added v0.7.2, A8)*
- **B5** [A] Day setup: < 8 h awake or a meal time that ends before it starts → refused, nothing saved. *(added v0.7.2)*
- **I3** [A] Day setup survives process death. *(added v0.7.2)*
- **E3** [A] Three tips on the first Today after a fresh setup — and, since 003 U-O-21, after a restore too (F02 U2); Next/Skip end them. *(added v0.7.2; changed 003)*
- **U2** [A] (003 T321) Every onboarding screen says "Step X of Y" for the way he took: 6 steps fresh, 3 restored, 4 with a profile already on the phone; never "4 of 3".
- **U3** [A] (003 T321) Welcome shows folder restore and Start fresh; the GitHub restore is under "More ways".
- **U4** [A] (003 T323 R-06) The chosen folder already holds a backup → "Restore this backup" is a button that scans it at once.

## F02 Restore after reinstall (US2 · FR-010–FR-014, FR-065)
- **G1** [A+D] Uninstall → reinstall → Restore from folder → all entities identical (round-trip equality).
- **G2** [A] Restore from GitHub `snapshot/latest.json` (FakeGitHub).
- **B1** [A] Corrupted `kalil-latest.json` → falls back to newest valid daily snapshot with message.
- **B2** [A] Folder with no backups → "No backup found", start-fresh still available.
- **B3** [A] Backup from a **newer** app version → refuses with "update Kalil first", nothing written.
- **B4** [A] GitHub token wrong/expired → clear error, folder restore still possible.
- **M1** [A] Replace with existing local data → safety copy saved first → restore → safety copy listed.
- **M2** [A] Merge: local newer edit vs backup older edit → newer wins; tombstone beats older edit.
- **E1** [A] Every historical fixture `backup-v*.json` restores.
- **E2** [A] Backup with 10,000 entries restores < 10 s, no ANR.
- **I1** [A] Process killed mid-restore → transaction rolled back, DB unchanged, retry works.
- **R1** [A] After restore: reminders rescheduled, secrets prompt shown, language applied.
- **I2** [A] Database suddenly lost its history (bad migration) → automatic backups pause, Today banner, good backup untouched; owner's "Back up now" confirms. *(added Phase 12, R05)*
- **R3** [A] Restore with a fasting plan → its alarms are armed at once, not at the next app start. *(added T112 charter 2)*
- **E3** [A] Backups carry the Claude hourly limit and Health Connect steps switch; older backups leave the phone's values. *(added v0.7.2, A11)*
- **M3** [A] Replace keeps a safety copy; Settings › Backups lists it with date/size, restores or deletes it (confirmed). *(added v0.7.2, A9)*
- **M4** [A] A Replace restore's safety copy is also written into the backup folder (an uninstall can't take it, U-S-17).
- **U1** [A+D] "Backup found" says which Kalil wrote it (beta / alpha) and its version, with record counts; Settings › My backup › More options has the step-by-step "move your data" (U-S-18). Device: move beta → alpha and back.
- **U2** [A] (003 T321) After a restore (no Day setup on that path) the three first-Today tips still come.
- **U3** [A] (003 T323 M3) An older backup (no appId) never claims which Kalil wrote it.
- **R4** [A] (003 T323 R-05) The Claude repo name travels in backups (never the key); after the restore the banner names both keys.

## F03 Continuous backup (US2 · FR-010, FR-011, FR-072)
- **G1** [A] Change → backup written within debounce; daily copy created; 14 kept.
- **B1** [A+D] Folder deleted/permission revoked → banner on Today; app keeps working; Fix → re-pick → banner clears.
- **B2** [A] Storage full (write fails) → retry with backoff, banner, no partial file replaces a good one.
- **E1** [A] Day rollover at 04:00 → new daily file; pruning keeps exactly 14.
- **I1** [A] App killed during write → tmp file ignored, previous latest intact.
- **R1** [A] Atomicity: checksum verified before replacing `kalil-latest.json`.
- **U1** [A] First-time: one card says "✓ your data is protected" with time and folder; two visible actions; the rest under "More options" (003 FR-E11).
- **U2** [A] Backups paused after a big deletion → "keep backing up" or "restore", as buttons (copy-fixes #33).

## F04 Log food — favorites, text, manual, barcode (US1 · FR-001–FR-008)
- **G1** [A] Favorite in ≤ 2 taps → Today updates, scroll to entry, ring animates.
- **G2** [A] Text "2 eggs and a slice of bread" → proposal → confirm.
- **G3** [A+D] Barcode known product → amount → logged.
- **B1** [A] Barcode not found / Open Food Facts offline → manual add, saved to library.
- **B2** [A] Manual entry with kcal inconsistent with macros (>25%) → warning, can still save.
- **B3** [A] Negative/empty values rejected inline.
- **M1** [A] Edit an entry from yesterday → totals of yesterday change, today unaffected, backup updated.
- **M2** [A] Delete → Undo → entry restored with same id; delete → 30 days → purged.
- **E1** [A] 03:59 log counts to previous day; 04:00 to today.
- **E2** [A] 30 entries in a day → Today still renders < 300 ms.
- **I1** [A] Rotation/process death mid-entry → form state kept.
- **G4** [A] (003 T318) Swipe a meal off Today → it disappears → Undo brings it back.
- **M3** [A] (003 T318) Forgot yesterday's dinner → ‹ to yesterday → "Add a meal to this day" → saved on yesterday, not today.
- **U1** [A] (003 T318) First run: no empty "Diary" tab; Today has ‹ › to see earlier days (≤ 7 back, never past today) and a past day asks for nothing.
- **G5** [A] (003 T322) Live barcode scanner: a known code goes straight to the product; no code read → "no barcode" with Scan again; no Play services → the photo way.
- **U2** [A] (003 T322) Narrow Hebrew screen: every meal chip is visible (they wrap), in the day's order.
- **M4** [A] (003 T323 H2/R-01) On an earlier day, a meal's camera goes to that day; water/weight first return to today — nothing lands on a day he isn't looking at.
- **B5** [A] (003 T323 R-03) Manual entry: the message and red mark name the wrong field (name, calories, grams, macros), en + he.

## F05 Photo → Gemini → review → confirm (US1 · FR-003–FR-006, FR-060–FR-061)
- **G1** [A+D] Photo → items → oil "1 tbsp" → confirm → library updated.
- **B1** [A] Offline → PENDING entry, manual kcal possible, auto-analysis when online.
- **B2** [A] HTTP 429 → stays PENDING, backoff, user informed, no duplicate calls.
- **B3** [A] Malformed JSON / missing fields → rejected, "couldn't analyze", manual path.
- **B4** [A] `notFood` / blurry → "no food detected".
- **B5** [A] Absurd item (9,000 kcal) → dropped/flagged by validator.
- **B6** [A] No API key / AI off → camera still logs photo for manual entry.
- **M1** [A] Photo meal during an active fast → "Break the fast?" → yes → fast ends correctly.
- **M2** [A] Photo meal outside windows → off-schedule check-in after confirm.
- **E1** [A] Rate limiter: 5th call within a minute queued, 61st call of the day blocked.
- **I1** [A] App killed while analyzing → on reopen entry is PENDING/PROPOSED, never lost.
- **R1** [A] Retry after quota reset processes queue once (idempotent per photo id).
- **U1** [A] (003 T322) The camera said "saved" but no photo exists → "The photo wasn't saved" with Try again (never a silent return).
- **B7** [A] (003 T323 E-02) Google refuses the key (or the request) → a Today banner says so with Fix → photo recognition; never "waiting for a connection" forever.
- **G2** [A] (003 T332, G4) Gemini 3.x answer split over several parts with a thought part → the proposal is read (contract fixture).
- **B8** [A] (003 T331, G2/G3; T340) Default is the 3.x Flash-Lite (`gemini-3.5-flash-lite`) with `thinkingLevel: "low"` inside `generationConfig` and `maxOutputTokens`; every 3.x / `*-latest` name gets the level (request-body test per name), 2.5 Flash a zero budget — food and coach.
- **B9** [A] (003 T331) Google refuses the thinking setting (400) → one retry without it, remembered for that model.
- **B10** [A] (003 T334, G7) Model gone (404) or not in the free tier (429 "limit: 0") → next model in the tested list, the first that works is kept; all refused → fatal, no loop.
- **B11** [A] (003 T335, G8) Photo queue: TIMEOUT / NO_NETWORK / SERVER / QUOTA_TODAY / RATE_LIMIT retry; NOT_IN_FREE_TIER / MODEL_NOT_FOUND / BAD_KEY stop with a Today banner and a fix; the meal is kept.
- **I2** [A] (003 T336, G10) No answer within the call budget → TIMEOUT (retry) with the seconds recorded; nothing listening → NO_NETWORK.
- **E2** [A] (003 T330, G9) AI diagnostics keep the last 20 calls (kind, HTTP, Google status, ms), never the key or the photo.
- **B12** [A] (003 T337 review H1) A fallback to an alias model sticks; the next meal goes straight to it.
- **I3** [A] (003 T337 review M2) One time budget for the whole call — slow fallbacks never add up past it.
- **B13** [A] (003 T339, 1.2.2 diagnostics) 404 "no longer available to new users … use models/X" → X is tried next and kept; a hint naming a model already tried → the list goes on; a stored 2.5 model reads as the 3.x default.

## F06 Water & habit reminders (US3 · FR-020–FR-024)
- **G1** [A+D] Reminder fires → +250 from notification → total updates without opening app.
- **B1** [D] Exact-alarm permission denied → inexact fallback + notice.
- **B2** [A] Notifications disabled → in-app indicator, no crash.
- **M1** [A] Goal reached → later water reminders suppressed same day.
- **M2** [A] Meal logged on time → no meal reminder; unlogged → one reminder at +45 min.
- **E1** [A] Quiet hours boundaries 22:29/22:30/06:59/07:00; snooze into quiet hours → deferred.
- **I1** [A+D] Reboot / app update → all alarms re-armed.
- **R1** [D] Reliability check shows missed reminders after OEM kill; fix guidance works.
- **E2** [A] Daily self-checks never notify inside quiet hours; nothing is marked sent, it comes the next day. *(added T112 charter 4)*
- **M3** [A] Lunch snapped offline (AI pending) counts as logged → no "did you eat?" reminder. *(added T112 charter 1)*
- **U1** [A] (003 T323 A-04) Notifications off (skipped or later revoked) → Today says reminders can't reach him with Fix → Reminders; the Settings list says "off".

## F07 Claude companion sync & messages (US8 · FR-064, FR-080–FR-086)
- **G1** [A] Push day files/photos → FakeGitHub contains contract-valid files.
- **G2** [A] Outbox message → imported → delivered at deliverAt → feed card.
- **G3** [A] CORRECTION accepted → item added via validator, library updated, applied once.
- **B1** [A] Invalid message JSON / unknown type → ignored, logged, others still imported.
- **B2** [A] Proposal fails validation → shown as "can't apply", no data change.
- **B3** [A] Token expired / 401 → sync paused, Settings + Today banner, data safe.
- **B4** [A] Remote head moved (Claude committed) → rebuild commit, no overwrite of Claude paths.
- **M1** [A] Owner edits meal, then Claude correction for old version arrives → shown as stale, owner chooses.
- **M2** [A] Never-restored phone cannot overwrite existing remote data (safety rule).
- **E1** [A] 7 messages in one hour → 6 pushed, rest bundled; SUMMARY always pushed; quiet hours hold.
- **E2** [A] Same dedupeKey twice in 24 h → newest only; expired → never shown.
- **I1** [A] Sync interrupted mid-batch → retried atomically, no partial commit.
- **R1** [A] Reply/feedback written to `replies/` and outcomes (acted/ignored) exported.
- **B5** [A] Token-expiry reminder quotes the real days left. *(added T112 charter 4)*
- **M3** [A] Edit form open while a Claude correction is accepted → Save never drops it; form reloads and says so. *(added T112 charter 3)*
- **M4** [A] Stale UPDATE_ITEM tapped after the owner's own edit → not applied. *(added T112 charter 3)*
- **G4** [A] Daily summary due 22:00, or 30 min before quiet hours if earlier; exported in profile.json. *(added v0.7.2, A2)*
- **E3** [A] A correction for a meal deleted meanwhile closes by itself, never notified. *(added v0.7.2, A11)*
- **R4** [A] Handling a message in the app also clears the bundle notification that listed it. *(added v0.7.2, A11)*
- **M5** [A] Edit conflict: "Keep mine" saves the draft; check + save are one transaction. *(added v0.7.2, A10)*
- **M6** [A] `basedOn.entryUpdatedAt` equals the meal → applied, even right after an edit. *(added v0.7.2, A3)*
- **M7** [A] `basedOn.entryUpdatedAt` differs → stale, however old the change. *(added v0.7.2, A3)*
- **U2** [A] (003 T323 E-04) The coach is reachable without Claude: "Ask the coach" in Today's menu and "Ideas from the coach" in the craving sheet.

## F08 Weight & adaptive target (US5 · FR-040–FR-045)
- **G1** [A] 21-day fixture → expected TDEE/target within tolerance; reason text shown.
- **B1** [A] < 10 complete days → no change + explanation.
- **B2** [A] Typo jump > 2 kg → confirm dialog.
- **M1** [A] Goal reached → maintenance proposal → accepted → regain alert after 7 days > +1.5 kg.
- **E1** [A] Clamp ±150/week; floor and pace cap re-applied; missing days interpolated.
- **I1** [A] Weekly worker missed (phone off Sunday) → runs on next start, once.
- **R1** [A] Merge-restore a backup with the same week → still one weekly target; Today uses it. *(added v0.4.0 QA)*
- **B3** [A] No weigh-ins in the window → "not enough weigh-ins" (never blamed on logging). *(added v0.4.0 QA)*
- **G2** [A] (003 T320) Weigh-in notification reply "92,4 kg" → saved → the notification says "Saved: 92.4 kg" (en + he) and leaves by itself.
- **B4** [A] (003 T320) Reply with words or 924 → not saved; the notification says why (just a number / the range) with the reply box again.

## F09 Meal windows, snacking, fasting (US4 · FR-030–FR-035)
- **G1** [A] Off-schedule log → check-in reason saved; Insights after 7 days.
- **G2** [A+D] 16:8 fast: timer, window notifications, completion recorded.
- **B1** [A] Fast would push intake below floor → auto-disabled with warning.
- **M1** [A] Break fast early → recorded neutrally, streak rule applied, no shaming copy.
- **E1** [A] Fast across midnight and the 04:00 boundary; cut-off at 00:00.
- **I1** [A] Reboot during fast → timer continues from stored start.
- **R1** [A] Plan turned off mid-fast → unfinished fast cleared, card disappears. *(added v0.5.0 QA)*
- **M2** [A] Food saved inside the fast from outside Today (widget, tile, snack sheet) → fast recorded as broken early, never completed. *(added v0.5.0 QA)*
- **R2** [A] Broken fast + app reopened during the same fast → no second fast for that night. *(added v0.5.0 QA)*
- **B2** [A] Morning part of a fast, nothing eaten yet → still asked "Break the fast now?" (the floor lift applies only after the eating time). *(added v0.5.0 QA)*
- **G3** [A] (003 T319) "Start fast now" on the card in the eating window → fasting at once (card + lock screen), no second fast at the usual close, completed at the next opening.
- **M3** [A] (003 T319) "End fast" on the card → kind confirm → recorded as ended early; the card shows the eating window until its usual close.
- **U1** [A] (003 T319) First time: the fasting card itself offers the one action that fits (Start / End) — no hunting in Settings.
- **U2** [A] (003 T319) From 14:00, "Craving something?" sits in the Snack section and opens the snack flow (en + he).
- **I2** [A] (003 T319) The 10-minute wait keeps running after leaving Kalil → a notification when it's over → Today asks "How do you feel now?" once.
- **R3** [A] (003 T323 H1) End fast on an early-started fast after the window closed → it stays ended; no second fast that night.
- **R4** [A] (003 T323 M2) Fast ended by breakfast, then Start fast → it really starts (never a dead button).
- **M4** [A] (003 T323 M1) A meal added to yesterday never breaks tonight's fast.

## F10 Workouts, micro-workouts, steps (US6 · FR-050–FR-055)
- **G1** [A] Plan 3/week → reminders → mark done → adherence/streak.
- **G2** [A] Run with km + time → pace computed.
- **B1** [A+D] Health Connect unavailable/denied → steps hidden with enable link.
- **M1** [A] Micro-workout Done from notification while app closed → tally updates.
- **E1** [A] Week boundary (Sun/Mon per locale) for adherence; 0 planned days.
- **G3** [A] Workout done (app or notification) → no reminder or evening nudge that day. *(added v0.6.0 QA)*
- **I1** [A+D] Reboot / time change → movement alarms re-armed. *(added v0.6.0 QA)*
- **R1** [A] Restore / plans deleted by the owner → defaults are not re-seeded over them. *(added v0.6.0 QA)*
- **E2** [A] Workout "Later" into quiet hours → moved to their end, never dropped. *(added T112 charter 4)*
- **U1** [A] (003 T323 #4 A-02) Steps permission declined → explained with "Open permissions"; re-checked on return; a "connect steps" link shows the steps part first.

## F11 Coach chat & weekly review (US7 · FR-060–FR-063)
- **G1** [A] Question → answer consistent with remaining kcal; context ≤ 2k tokens.
- **B1** [A] AI unavailable → weekly summary shows deterministic stats only.
- **B2** [A] Coach suggests changing target → shown as suggestion, no data change.
- **G2** [A+D] Sunday 21:00 → weekly summary of Sun–Sat once; missed Sunday caught up; pushed to `summaries/weekly/`. *(added v0.7.0 QA)*
- **E1** [A] Coach context stays ≤ 2k tokens with huge notes; nothing invented for missing data. *(added v0.7.0 QA)*
- **I1** [A] Rate limit / no key / AI off / before setup → kind message, the question stays. *(added v0.7.0 QA)*
- **I2** [A] Weekly runs missed for 2 weeks → both summed up, the newest notified. *(added v0.7.0 QA)*
- **R1** [A] AI down on Sunday → narrative added on a later run; numbers never lost. *(added v0.7.0 QA)*

## F12 Settings, language, appearance (FR-070–FR-072)
- **G1** [A] Switch en ↔ he → whole app re-renders, `profile.language` saved and exported.
- **E1** [A] 200% font on every main screen → no clipped critical numbers.
- **B1** [A] Secrets never appear in logs, backups, exports or data repo (grep test over outputs).
- **U2** [A] (003 T320) Health Connect weight declined → a plain explanation and "Open permissions" (never a switch silently back off).
- **U3** [A] (003 T320) Health Connect needs an update → "Update Health Connect", not a dead switch.
- **U4** [A] (003 T323 A-02) Settings › My goal opens the profile and goal steps filled in; Save changes only what he changed, never adds a weigh-in for the same weight.

## F13 Updates & signing (D-04, P0-02)
- **G1** [A+D] Install dev build over previous release and release over dev builds of the same version → succeeds, data intact.
- **B1** [A] versionCode ordering test across dev/release scheme.
- **E1** [D] Old v0.1.0 data → current version: migrations run, all screens OK.

## F20 First run end-to-end (003 US-E1, US-E3, US-E4 · FR-E05–E08, FR-E10)
- **G1** [A+D] Photo key saved → the camera opens directly; the Claude tab stays hidden until Claude is connected. Device: fresh install → photo, reminders and backup all verified working.
- **G2** [A] Key wizard: Google's page, then "paste" takes the copied key from the clipboard.
- **G3** [A] After the automatic test: a plain "works — snap a meal", no more steps.
- **B1** [A] Camera without a key → "set up (2 min)" or "log without a photo", never a stuck spinner.
- **B2** [A] Pasted text isn't a Google key → plain message, field marked.
- **B3** [A] "Write what you ate" without a key → the same setup offer (added by the builder, Phase 17 review).
- **M1** [A] Photo step skipped in onboarding → the camera asks later and "log without a photo" works.
- **E1** [A] A notification's fix opens the exact Settings section (not the top of Settings).
- **I1** [D] Leave to Google's key page mid-wizard and come back (incl. the app being killed) → still on the wizard, nothing lost.
- **R1** [D] Restore path (folder backup) → Reminders + photo steps still offered, then Today.
- **R2** [A] Key saved but recognition switched off → says "off" and turns on in one tap, never "✓ on" (review).
- **U1** [D] First-time, Hebrew, fresh install, no help: onboarding in ≤ 5 min, zero dead ends (owner acceptance).
- **U2** [A] Hebrew wizard says what to do on Google's page, step by step.
- **U3** [A] Claude not connected → a setup card with a button; no "next review" time; no developer paths.
- **U4** [A] Coach without a key → says so before typing, offers the fix, send stays off.
- **U5** [A] Settings: six places + Advanced, each with its state in words (FR-E11).
- **U6** [A] (003 T323 R-04) Connecting Claude: GitHub's key page opens pre-filled, Paste takes the copied key, Save checks at once; plain words ("Update now").
- **U7** [A] (003 T323 A-01) Right after onboarding, in the same app session, a notification's Fix / Snap / weight still opens its place.
- **G4** [A] (003 T334) Advanced › model: a picker from Google's list (generateContent Flash models only), not free text.
- **G5** [A] (003 T334) A fallback model took over during the test → "✓ Works — now using …".
- **B5** [A] (003 T333, G1) Every failure kind has its own test result — never "no internet" for a quota or a timeout.
- **B6** [A] (003 T333) Quota today (he) → the plain reason, "נסה שוב", and "פרטים: QUOTA_TODAY · HTTP 429 · RESOURCE_EXHAUSTED · 2 שנ׳".
- **I3** [A] (003 T333, G6) While the test runs: "בודק… 7 שנ׳", the button waits; at most 25 s, then TIMEOUT.
- **B7** [A] (003 T341) The test times out on a slow model → one faster model inside the same 25 s (the slow one gets 60 %), kept when it passes ("now using …"); only once; a model the owner picked keeps the whole 25 s and is never swapped; photos keep their full 45 s on one model.

## F21 Settings hand-offs (003 US-E3 · FR-E05, FR-E07)
- **G1** [A] Already allowed → the card just confirms ("great — it's set up").
- **B1** [A] Notifications denied twice → the next tap opens the app's notification settings (never a dead button).
- **M1** [A] Opened but not on yet → "not on yet" with "try again" and "show me how".
- **E1** [A] A phone without the specific screen → falls back to App info; nothing at all never crashes.
- **E2** [A+D] OnePlus extras can't be read back → "did it work?"; yes confirms. Device: the OnePlus labels match the steps (suspected — `ops/manual-tests.md`).
- **I1** [D] Process killed while in system settings → back in Kalil the card re-checks and shows the real state.
- **R1** [D] Permission granted later from system settings → the card turns ✓ on return.
- **U1** [A] First-time, Hebrew: each fix explained step by step, the fix is primary, skip says the cost.
- **U2** [A] (003 T323 A-03) OnePlus: once all three cards are done ("Yes, done"), the big Continue shows at once.

## F22 Day setup (003 US-E2 · FR-E01–E04)
- **G1** [A] The 08:30 case → breakfast moves to 09:00–10:30 by itself, with an undo note, no error.
- **B1** [A] A meal set by hand stays; its problem is named on that meal and fixed with one real tap.
- **M1** [A] Touched vs untouched → his meal stays, untouched meals follow the new wake-up.
- **E1** [A] AM/PM slip (sleep 11:00) → "did you mean 23:00?" and one tap fixes it.
- **E2** [A] Impossible day with no AM/PM guess → Continue sets a bedtime and says so (review).
- **I1** [A] Process death mid-edit keeps wake-up, automatic moves and touched meals.
- **R1** [A] Undo puts a moved meal back (and it then counts as his).
- **U1** [A] First-time, Hebrew: only "Continue" with a broken meal → saved, fixed and told.
- **U2** [A] Settings › Reminders shows each meal's time and quiet hours "from bedtime"; "change" opens My day = the same Day setup, with fasting below (FR-E04, U-S-11).

---
- **U3** [A] (003 T323 E-01) Wake 08:30 → the 07:30 weigh-in and the 08:00 water start move to 09:00, and the confirmation says so; Settings › Reminders offers the same move as a button.

## Coverage rule
A flow is **covered** when every listed case is implemented (test name contains the ID)
or has a manual script step referencing the ID, and the last run is green. Track in
`ops/qa/coverage.md` (flow × shape table with test names / script steps).
