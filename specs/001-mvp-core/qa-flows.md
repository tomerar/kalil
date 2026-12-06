# QA Flow Catalog — 001-mvp-core

Method: [`docs/qa-strategy.md`](../../docs/qa-strategy.md). Each flow lists cases in seven shapes:
**G** good · **B** bad · **M** mixed · **E** edge · **I** interruption · **R** recovery ·
**U** first-time (comprehension; added 2026-11-08, D-48).
`[A]` = must be automated · `[D]` = device manual script · `[A+D]` = both.
IDs are stable; tests reference them in their names (e.g., `F01_U2_stepCounter`).
F05 was rewritten for the Claude share/clipboard flow in 1.3.0 (D-52, T356); Gemini-era
case names such as `F05_B3_quotaKeepsPhotoPending` are history.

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
- **M1** [A] Hebrew on Welcome, Start fresh, no Claude app, GitHub never touched and notifications denied at Android's dialog → the 1.9 home in Hebrew with the computed target and the area cards; the status sheet says reminders can't reach him, with Fix; More has no Claude row; no water alarm; one weigh-in journaled. *(added 1.9.1 finish)*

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
- **M1** [A] Changes made while the folder permission is revoked (a meal logged, an older one deleted) → re-pick the folder → the next backup holds both: the new meal and the delete; nothing made in between is lost. *(added 1.9.1 finish)*

## F04 Log food — favorites, text, manual, barcode (US1 · FR-001–FR-008)
- **G1** [A] Favorite in ≤ 2 taps → Today updates, scroll to entry, ring animates.
- **G2** [A] (D-52) Text is described in Claude ("צלחת חומוס עם פיתה") → shared back → the same review → confirm.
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
- **R1** [A] A food deleted three days ago (the bar has long moved on) → „שינויים“ › „עוד ימים“ › that day › „החזר“ → the same entry back in its day and meal with its items; that day's count back, today's unchanged; one REVERT. *(added 1.9.1 finish)*

## F05 Claude meal → Share / copy → review → confirm (D-52 · US1 · FR-003–FR-006 · contracts/claude-meal-share.md)
Since 1.3.0 food is recognised in the owner's Claude app (skill `kalil-meal`); Kalil only imports and confirms.
The ≤ 1.2 photo-analysis cases (Gemini, queue, model list, key test) were retired with that code (003 T354).
- **G1** [A] Logging sheet: "Snap in Claude" first, "Paste from Claude" next; no in-app photo or text recognition.
- **G2** [A+D] Share → Kalil → "Meal from Claude": items with Claude's count, the note, slot by time, totals by the app → Confirm saves once (CONFIRMED, note kept, library learns). Device: a real share from the Claude app.
- **G3** [A] The block says when and which meal ("time":"08:15", "slot":"breakfast") → the entry is at that time and in that meal (last night when the time is still ahead).
- **G4** [A] Copied instead of shared → on return, "There's a meal from Claude on the clipboard — import it?" → Import opens the review; never saved by itself; the same clip isn't offered twice.
- **B1** [A] Every failure has its own plain reason and a way forward, nothing saved: nothing shared, no block (Claude asked a question), a chat link, a cut-off block, no usable items, a newer skill version.
- **B2** [A] "No" on the banner → that meal is never offered again, even copied again later.
- **B3** [A] Hebrew problem screens: each says what happened; Enter manually / Open Claude (Add again for a duplicate).
- **B4** [A] `notFood` / empty list means no food (validator, shared with the parser).
- **B5** [A] Absurd item (9,000 kcal) → left out, and the review says how many were left out.
- **M1** [A] Edits before Confirm (remove an item, change grams, hidden fat) → what is saved is exactly what he saw.
- **E1** [A] Not a meal, a question, or a meal already imported on the clipboard → no banner.
- **I1** [A] Process death on the review → the answer comes back from the saved state (the inbox is empty by then).
- **R1** [A] A photo still waiting from ≤ 1.2 → at the next start it becomes "enter manually" with its photo kept; queued analysis is cancelled and the Google key is removed from the phone; manual entry confirms it.
- **U1** [A] Hebrew clipboard banner with its two buttons (הוסף / לא, תודה).
- **U2** [A] Hebrew review: "ארוחה מ-Claude", Claude's count ("4 יחידות"), "נאכל ב-13:10", items left out said in words.

Added at T417 (1.4 · US-L10, FR-L13, G9, G10, G13 · contracts/claude-meal-share.md › Kalil behaviour):
- **G5** [A+D] Correction re-share: he corrects Claude ("only 2") and shares again (same `ref`) → the review shows the one-line kcal diff and "Update the meal"; one tap updates the meal in place (no second meal); explicit slot/time in the correction win. Device: a real correction in the Claude app.
- **G6** [A] Drink block: a latte (`drink` coffee_milk, 450 ml) → its item goes to the drinks diary, linked, with Claude's kcal; a block of water only goes to drinks, not food (DR-22).
- **B6** [A] Duplicate: the same meal shared again under another ref within 24 h → "already added" with Add again; nothing saved by itself (G9).
- **B7** [A] A drink of the same type logged by hand within ±30 min → "כבר רשום בשתייה — לקשר?" with link on by default; one coffee, not two; "another drink" logs both.
- **M2** [A] He edited (or moved) the meal after import, then a correction comes → Keep mine is the default; Replace replaces; nothing is written over a version changed while the review was open (G21).
- **E2** [A] An identical re-share → "nothing changed", nothing written.
- **E3** [A] The earlier version was deleted → added as new and the review says so; another meal under the same ref (Jaccard < 0.5) → add as new by default, update one tap away; a ref older than 24 h matches nothing.
- **E4** [A] The meal was moved to another day → the diff names that day and Replace keeps it there.
- **I2** [A] Process death on the Replace / Keep choice (a trip to Claude) → the choice comes back (SM-F-10).
- **R2** [A] Undo of a Replace → the earlier version, its drink and its library learn come back; a second Undo does nothing.
- **U3** [A] Hebrew RTL at 200 %: the diff, the choice and "לקשר?" read in Hebrew; TalkBack: radio rows, the other choice is one tap, Confirm says what it does.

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
- **U1** [A] First weigh-in: before it, home's Weight card says plainly he hasn't weighed in today; after it, the card shows the trend at that one weigh-in and no week's change (never a made-up trend); one journaled weigh-in; en + he. *(added 1.9.1 finish)*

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

## F11 Coach & weekly review (US7 · FR-060–FR-063 · D-52: the coach is Claude, in the Claude app)
- **G1** [A] "Ask Claude" (Today's menu, the craving sheet, the Claude tab) opens the Claude app; there is no in-app chat and no AI call from Kalil.
- **B1** [A] The weekly summary is the numbers (no in-app AI narrative); old summaries keep the narrative they had.
- **G2** [A+D] Sunday 21:00 → weekly summary of Sun–Sat once; missed Sunday caught up; pushed to `summaries/weekly/`. *(added v0.7.0 QA)*
- **E1** [A] Coach context stays ≤ 2k tokens with huge notes; nothing invented for missing data. *(added v0.7.0 QA)*
- **I2** [A] Weekly runs missed for 2 weeks → both summed up, the newest notified. *(added v0.7.0 QA)*
- **M1** [A] The weekly summary is due Sunday 21:05 while the close-day question posts at 21:00 → both arrive; the summary waits until 21:30 (A-6), never two at once. *(added 1.9.1 finish)*
- **R1** [A] A weekly summary saved just before a crash still gets its notice after the restart — once. *(added 1.9.1 finish)*
- **U1** [A] First Sunday after install with only Thursday–Saturday logged → the summary counts those 3 days and averages over them; the card says "Days logged: 3 of 7"; en + he. *(added 1.9.1 finish)*

## F12 Settings, language, appearance (FR-070–FR-072)
- **G1** [A] Switch en ↔ he → whole app re-renders, `profile.language` saved and exported.
- **E1** [A] 200% font on every main screen → no clipped critical numbers.
- **B1** [A] Secrets never appear in logs, backups, exports or data repo (grep test over outputs).
- **U2** [A] (003 T320) Health Connect weight declined → a plain explanation and "Open permissions" (never a switch silently back off).
- **U3** [A] (003 T320) Health Connect needs an update → "Update Health Connect", not a dead switch.
- **U4** [A] (003 T323 A-02) Settings › My goal opens the profile and goal steps filled in; Save changes only what he changed, never adds a weigh-in for the same weight.
- **M1** [A] Switch English → עברית while the change bar shows "Deleted: Toast" → the bar says the same change in Hebrew („נמחק: Toast“) and its „בטל“ still brings Toast back (a REVERT of that group). *(added 1.9.1 finish)*
- **I1** [A] Process death right after Settings › Language › עברית → `profile.language` was saved before the switch (backup carries HE) and the app locale is kept across the restart (AppCompat autoStoreLocales / the system's per-app language). *(added 1.9.1 finish)*
- **R1** [A] A backup restore brings back the language and the appearance; the app applies them at once. *(added 1.9.1 finish)*

## F13 Updates & signing (D-04, P0-02)
- **G1** [A+D] Install dev build over previous release and release over dev builds of the same version → succeeds, data intact.
- **B1** [A] versionCode ordering test across dev/release scheme.
- **E1** [D] Old v0.1.0 data → current version: migrations run, all screens OK.
- **M1** [A] The public app (`app.kalil`) next to the beta finds the beta's backup in the shared folder and restores it; afterwards each app writes its own files (D-92 data move). *(added 1.9.1 finish)*
- **I1** [D] The update install is interrupted (Cancel at the installer, or the battery dies mid-install) → the old version still opens with all data; installing again succeeds over it. *(added 1.9.1 finish)*
- **R1** [A] After an in-place update from 1.8 the data is all there and „מה זז“ shows once; „הבנתי“ ends it for good. *(added 1.9.1 finish)*
- **U1** [A+D] First update: Settings › About › Update opens the public Latest release page; after installing, What's new lists this version's items in his language, once. *(added 1.9.1 finish)*

## F20 First run end-to-end (003 US-E1, US-E3, US-E4 · FR-E05–E08, FR-E10 · D-52: no key to set up)
- **G1** [A+D] Nothing to set up for food: the Claude tab stays hidden until Claude is connected. Device: fresh install → Snap in Claude → share → confirm, a reminder arrives, Settings › Backup shows a backup.
- **B1** [A] Claude isn't installed → "Snap in Claude" opens its Play Store page (never a dead button); if neither opens, a plain message.
- **E1** [A] A notification's fix opens the exact Settings section (not the top of Settings).
- **I1** [D] Mid-way: Snap in Claude, photograph, Share → Kalil while Kalil was killed → the meal opens for review, nothing lost.
- **R1** [D] Restore path (folder backup) → reminders and the Claude step are offered, then Today with the data.
- **U1** [D] First-time, Hebrew, fresh install, no help: onboarding in ≤ 5 min, zero dead ends (owner acceptance).
- **U3** [A] Claude not connected → a setup card with a button; no "next review" time; no developer paths.
- **U5** [A] Settings: six places + Advanced, each with its state in words (FR-E11) — food recognition says "With Claude".
- **U6** [A] (003 T323 R-04) Connecting Claude: GitHub's key page opens pre-filled, Paste takes the copied key, Save checks at once; plain words ("Update now").
- **U7** [A] (003 T323 A-01) Right after onboarding, in the same app session, a notification's Fix / Snap / weight still opens its place.
- **U8** [A] (T353) First "Snap in Claude": the 3 steps (photo → Share → קליל → Confirm) and the skill link once, then Claude opens; later taps open Claude at once. The onboarding step explains the same and counts as seen.
- **M1** [A] First run with Claude not installed, GitHub skipped and notifications denied → home's status sheet says reminders are off with Fix, More has no Claude row, no water alarm armed → nothing is a dead end. *(added 1.9.1 finish)*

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

## F23 Edit & delete (004 US-L1, US-L2 · FR-L02–L06, G11, G20–G22)
Runs in Robolectric with real touches; `[D]` also on the OnePlus 10T. Tap budgets are counted by the test (performed actions).
- **G1** [A] Tap a meal row → the edit sheet; change one item's amount with the keypad → kcal and macros rescale live → Save → Today shows the new total; ≤ 3 actions from Today.
- **G2** [A] Edit sheet ×½ / ×2 scales every item of the meal; Undo restores the old values (one snackbar, 6 s).
- **G3** [A] Change the meal and the time/day in the sheet → the entry moves (logical day re-stamped, offSchedule recomputed).
- **G4** [A] (T409, BUG-024) "+ Add item" in the sheet: name + amount + kcal (macros optional, manual entry's rules) → saved with the meal, one Undo; a meal with no items (an old waiting photo via "Enter manually") opens on this form and is CONFIRMED when saved.
- **B1** [A] The meal changed elsewhere while the sheet was open (Claude correction, another device) → "Keep mine / Use theirs"; nothing is overwritten silently.
- **B2** [A] Keep mine on a meal deleted meanwhile → it comes back on its original day.
- **B3** [A] (T409) Invalid values in the sheet (an impossible amount; a new item with no name, kcal out of 0–2,500 or a negative macro; Save on a meal with no items) → the field is marked, nothing is written; macros may stay empty.
- **M1** [A] Swipe one row, delete another from its ⋮ menu → two Undo snackbars, the latest replaces the first; each Undo restores exactly its own entry.
- **E1** [A] Delete a meal that broke a fast → the fast reopens (G15); Undo of the delete → broken again.
- **E2** [A] Double-tap Save in the sheet → one save (idempotent).
- **I1** [A] Process death with the sheet open → the draft comes back; nothing saved twice.
- **R1** [A] Undo after delete restores the entry and all its items with updatedAt = now (pushed again).
- **U1** [A] First-time, Hebrew RTL: swipe direction correct in RTL (Compose test with LayoutDirection.Rtl), a one-time hint, the ⋮ alternative works; delete one item = 1 action (+ Undo).
- **U2** [A+D] TalkBack: every row has Edit / Delete custom actions; the snackbar has no timeout while TalkBack is on. Device: swipe direction confirmed by the owner at T419.

## F24 Move / copy / repeat (004 US-L3, US-L4 · FR-L04, FR-L07, G19, G22)
- **G1** [A] Long-press a row → selection mode; select a second row; Move → Dinner → both move; one Undo restores both; ≤ 3 actions for one item.
- **G2** [A] "כמו אתמול" (Same as yesterday) on Lunch → yesterday's lunch copied to today at its local time (now if later), `copiedFromId` set, ref/fingerprint cleared; ≤ 2 actions; the chip hides once copied.
- **G3** [A] Copy to chosen dates (tomorrow + 2 more) → planned entries ("מתוכנן"), counted in their own day, not breaking fasts or teaching meal times until their time passes.
- **G4** [A] Re-log a recent food → the amount step (last amount pre-filled) → logged; the row's "+" logs the last amount in 1 action.
- **B1** [A] Select all → Delete asks "מחק N פריטים" / "השאר"; Keep changes nothing.
- **B2** [A] Switching the day in selection mode clears the selection with a hint (never acts on a hidden day).
- **M1** [A] Copy a meal that shares a photo, then delete the source → the photo stays until no live entry uses it.
- **E1** [A] Copy to today at a time later than now → time = now; copy across a DST gap → valid instant (B18).
- **I1** [A] Process death in selection mode → back on Today with no selection and nothing half-moved.
- **R1** [A] Undo of a batch move/copy restores every entry (copies are deleted, moves go back).
- **U1** [A] First-time, Hebrew: long-press hint once; Back exits selection; FAB hidden while selecting; quick calories in the add sheet logs kcal without a food.

## F25 My foods & recipes (004 US-L5, US-L6 · FR-L08, G23)
- **G1** [A] Create a food from a label (per 100 g, 3 macros, one portion) → ≤ 8 fields + Save → appears under "שלי" (Mine) and logs by grams.
- **G2** [A] A recipe with 3 ingredients and total cooked weight 900 g → log 300 g → one third of every value.
- **G3** [A] Barcode miss → "צור מהתווית" (create from the label) with the code pre-filled → saved and logged.
- **B1** [A] Invalid numbers in the form (negative, kcal far from macros) → the field is marked; saving is blocked only for negatives.
- **M1** [A] Archive a food used in old meals → hidden from recents/search/My foods; old meals keep their values; the "archived" filter restores it.
- **E1** [A] Rename and Duplicate & edit → the copy is a new food; past entries keep the old name.
- **I1** [A] Process death in the create form → the typed values come back.
- **R1** [A] Save a Claude meal's items as My foods → qty/unit kept ("4 יחידות").
- **U1** [A] First-time, Hebrew: filters מועדפים · שלי · ארוחות · מתכונים each show the right list; empty states explain how to add.

## F26 Drinks (004 US-L7 · FR-L10, G12–G14)
- **G1** [A] Tap the usual cup → +250 ml water, 1 action; "+ אחרון" (+ last) repeats the last drink.
- **G2** [A] Coffee with milk 200 ml → fluids +200 and a linked food entry (80 kcal); delete the drink → its calories disappear too; Undo brings both back.
- **G3** [A] Claude block with a latte (drink coffee_milk, 450 ml) → a drinks-diary row linked to the item; Claude's kcal win (no catalog kcal).
- **B1** [A] A drink of the same type within ±30 min of a Claude drink → "כבר רשום בשתייה — לקשר?" (already logged — link?) instead of a double count.
- **M1** [A] Edit a caloric drink's ml → the linked food rescales; move its time → both move.
- **E1** [A] "−" removes the last drink (and its linked food); on an empty day it is disabled.
- **I1** [A] Notification "נשמר · בטל" (Saved · Undo) works after the process was killed (B7).
- **R1** [A] Past day: add and edit drinks on yesterday; totals for yesterday only.
- **U1** [A] First-time, Hebrew: the cups editor (name, drink, size, order, hide); the goal explanation in "היום שלי" (My day).

## F27 Smart reminders (004 US-L9 · FR-L12, G14, G16, G17)
- **G1** [A] Behind pace at 14:00 → one water reminder with the usual cup as an action; on track → none.
- **G2** [A] 7+ lunches around 14:00 in 14 days → a Today card "אתה בדרך כלל אוכל צהריים ב-14:00 — להזיז?" (move it?); yes moves the window.
- **G3** [A] Meal reminder actions: "כמו אתמול", "צלם ב-Claude" (hidden when Claude isn't installed), snooze 30 min, mute today.
- **B1** [A] Quiet hours: water/meal reminders dropped, weekly summary held until quietEnd (G16 matrix).
- **M1** [A] Sick/Break life mode → meal, movement, craving and weekly-target reminders dropped; water still on.
- **E1** [A] ≥ 90 min between pace reminders, ≤ 6 per day, none in the last hour before sleep.
- **I1** [A] Reboot mid-day → the pace alarm is re-armed from saved state (AlarmCoordinator).
- **R1** [A] "No" to the move suggestion → not asked again about that meal for 14 days.
- **U1** [A] First-time, Hebrew: pace mode replaces fixed water reminders with one setting, explained in plain words.

## F28 State & time robustness (004 Phase 20.5 · FR-L14–L20, D-54…D-58, B1–B20)
Fake clock (TestDb / DayClock), Robolectric; `[D]` = also on the device.
- **G1** [A] Restore then push → push cursors were reset; every restored record is pushed once (SM-D-07).
- **G2** [A] Clock set back 2 h after an edit → the edit is still pushed (B1 write clock).
- **G3** [A] Phone off 22:00–08:00 → on boot at most one notification per kind (G17 catch-up).
- **B1** [A+D] Reinstall → same folder: the older DB never overwrites the newer folder file (G3, B6). Device: real reinstall.
- **B2** [A+D] Alpha and beta in one folder → each writes its own files; restore lists both (G2). Device: both apps installed.
- **B3** [A] Photo rename failure → backup reports failure; no local photo is deleted (SM-D-03).
- **B4** [A] GitHub restore from an older snapshot → the snapshot is pushed with every change; nothing older overwrites newer days (SM-D-04).
- **B5** [A] remote_exists + pull in one run → the Restore/Replace choice stays until answered (SM-D-05).
- **B6** [A] Reinstall without the token → "token missing" with a fix, never "set" (SM-D-06).
- **B7** [A] Double-tap Save (Manual, AddFood, Barcode, Review, Claude) → one entry (SM-F-05).
- **B8** [A] Fresh 1.4 install → Keep separate → app update → still separate (B6).
- **M1** [A] Restore during a backup/push → one waits for the other (DataMutex); the export is one snapshot (SM-D-09).
- **M2** [A] Log a meal while the fasting alarm fires → no deadlock, one ACTIVE fast at most (B5, SM-T-01).
- **M3** [A] Two concurrent syncFastLog at boot → one ACTIVE fast (SM-T-01).
- **E1** [A] DST fall-back and spring-forward in Asia/Jerusalem: quietEnd correct, the fast window correct (SM-T-05, SM-T-08).
- **E2** [A] Time-zone jump mid-fast (Asia/Bangkok ↔ Asia/Jerusalem) → the fast keeps its instants; an ended fast doesn't come back.
- **E3** [A] Re-stamp into a DST gap (02:30 on the spring-forward night) → a valid instant (B18).
- **E4** [A] Meal reminder at 23:50 + 15 min → wraps to 00:05, not skipped (SM-T-15).
- **E5** [A] 04:00 rollover while a past day is shown → the same date stays shown; "today" actions use today (SM-F-12).
- **I1** [A] Process death mid-confirm (Claude, Review, Barcode, Manual) → no duplicate, no half-saved meal (SM-F-09).
- **I2** [A+D] Onboarding killed at every step → resumes at that step; "done" only after the last (SM-F-01). Device: swipe away at each step.
- **I3** [A+D] Share from Claude while Kalil is open → one Kalil, the review replaces nothing else (SM-F-08). Device: real share.
- **I4** [A] Doze-delayed alarm (fires 20 min late) → still delivered within its TTL; older ones dropped (SM-T-07).
- **I5** [A] Claude message held across a 03:00 reboot → delivered once after quietEnd (B17).
- **I6** [A] Notification "בטל" (Undo) after process death → the drink and its linked food are removed (B7). The
  answer with "בטל" stays for 10 min (`setTimeoutAfter`, G20 — D4-13 confirmed in T419; CR-03 moves the code from 8 s).
- **R1** [A] Undo of a fast-breaking meal → the fast reopens (SM-T-02).
- **R2** [A] "Later" across quiet hours and midnight → dropped when its logical day ends (SM-T-03).
- **R3** [A] Two meal reminders while the first is still in the shade → the second alerts (SM-T-04).
- **R4** [A] Weekly target at night or in Sick mode → held / dropped by the gate (SM-T-06).
- **R5** [A] Life mode chosen while a past day is shown → planned end from today (SM-F-04).
- **U1** [A] Reboot at a window close with two concurrent syncs → one alarm per kind, no burst (G17).

## F29 Snap first-time (004 T460 · D-60 amends D-52 · Goldfish 2026-11-11 #1–#6, #12, #13)
Written at T459, before any T460 code. The bundled instructions = `kalil-instructions.txt`, generated at build time
from `skills/kalil-meal/SKILL.md` (compact markers). `[D]` = a step on the Claude app side, checked on the owner's
phone (`ops/manual-tests.md` › "QA pass 1.4.1 (F29)").
- **G1** [A] Guide already seen, no Project: Snap (capture sheet) → the clipboard holds exactly the bundled text, the
  snackbar "Paste at the start of a new chat, attach the photo, send" shows, then Claude opens. One tap (P10).
- **G2** [A] The same Snap from the Add-food chip, the meal reminder's "צלם ב-Claude" action and the widget (the
  snap request) → each copies first, then opens Claude; no second button anywhere.
- **G3** [D] In Claude: a new chat, paste (~6k characters) + a photo + send → the answer is one Hebrew line and a
  `kalil` block → Share → Kalil → the review. (manual-tests F29-G3)
- **G4** [A] "I set up the Project" (the one-time setup) → Snap only opens Claude: clipboard untouched, no hint.
- **B1** [A] The bundled text is on the clipboard when Kalil comes back → no banner (`KALIL-INSTRUCTIONS` marker);
  `parse(bundled)` = NoBlock although it contains the example block (#1).
- **B2** [A] "Paste from Claude" (or Share) of an answer without a block → the NoBlock screen keeps its question line,
  says "If Claude didn't get the instructions, copy them again and paste them at the start of a new chat" and has
  [Copy instructions]; nothing saved (#6).
- **B3** [A] Claude not installed → the existing fallback (Play Store), the instructions are still copied, no crash.
- **B4** [D] Claude ignores the pasted text (no block) → Share → NoBlock → Copy instructions → new chat → a block.
- **M1** [A] A Claude meal not yet imported is on the clipboard and he taps Snap → "add it first?" (#13): Add →
  the review with that meal, the clipboard untouched; "Not now — open Claude" → copies and opens.
- **M2** [A] The meal on the clipboard was already imported or declined → Snap copies without asking.
- **E1** [A] Generator (buildSrc): first line `KALIL-INSTRUCTIONS v<sha8 of SKILL.md>`, only the compact parts,
  ≤ 6,000 characters, every field of SKILL.md's Fields table present, equal to the reviewed golden file.
- **E2** [A] A whole shared chat that still contains the pasted instructions → NoBlock (the marker wins); the NoBlock
  screen says how to go on. Sharing Claude's answer itself (not the chat) imports normally. *(2026-11-11, V1-02:
  the marker is the header line `KALIL-INSTRUCTIONS v<sha8>` on a line of its own — still NoBlock; a prose mention
  of the word in an answer parses as a meal.)*
- **E3** [A] The T350 fixtures (no marker) still parse exactly as before.
- **I1** [A] Back in Kalil after a Snap without pasting (window focus again) → no banner, no second hint, the
  clipboard still holds the instructions for the next try.
- **I2** [D] A ~6k paste in the Claude Android app is not cut off or turned into an attachment Claude ignores.
- **R1** [A] NoBlock → [Copy instructions] → the clipboard == the asset, "Copied" is said in words (no own toast on
  API 33+, the system shows one); Open Claude is next to it.
- **R2** [A] Project flag on, the setup screen offers the way back ("Copy instructions on every Snap again") → Snap
  copies again.
- **U1** [A] First Snap ever (guide not seen) → the guide with the new steps and one button "Copy instructions &
  open Claude"; one tap copies, opens Claude and marks the guide seen; no skill-check dialog anywhere.
- **U2** [A] Hebrew RTL at 200 %: the one-time setup (3 steps, "קל יותר במחשב", "העתק הוראות", "הגדרתי את הפרויקט",
  the kalil-meal line) reads fully; TalkBack: a heading, buttons say what they do, "Copied" is announced.
- **U3** [A] Settings › Log food with Claude and the onboarding step: "Copy instructions & open Claude" and
  "One-time setup (recommended)"; Hebrew "העתק הוראות ופתח את Claude".
- **U4** [D] A Claude Project named Kalil: created on Android or only on claude.ai on a computer; instructions
  pasted into Project instructions; a photo chat started from the Project → a block without pasting.

## Coverage rule
A flow is **covered** when every listed case is implemented (test name contains the ID)
or has a manual script step referencing the ID, and the last run is green. Track in
`ops/qa/coverage.md` (flow × shape table with test names / script steps).
