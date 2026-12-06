# QA flows: the watch fills in, plus the 1.9 leftovers (012), F66–F70

Method: `docs/qa-strategy.md`, seven shapes. Health Connect is a fake in automated tests; [D] device steps use a test
account's Health Connect data (Health Connect Toolbox or a second app on a test account, A-26), never the owner's real data.
[A] automated (test name carries the id, `F66_G1`) · [D] device step in `ops/manual-tests.md` › "QA pass 1.9.2".

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F66 Watch workouts** | A 32-min run appears in Movement, counts in the week and ring | Permission denied; HC missing/outdated; read throws | Typed gym + watch run same day = 2; typed run + watch run = 1 | 9-min session; 25-min walk; 04:00 boundary; DST; 2 apps same session | Kill during import | Delete an import → reopen → still gone; edit kept | A stranger turns it on from Movement's link |
| **F67 No nag after a watch workout** | Imported today → no 19:00 nudge | Read throws → nudge as today | Planned gym, watch run imported → still „done“ for the day | Read slower than 5 s → nudge, no crash | Reminder while app killed | — | — |
| **F68 Sleep line** | 5:10 night → line until 14:00 → ✕ hides for the day | No permission; no session; nap 40 min | Two apps, overlapping nights → no double | 18:00 / 14:00 window edges; DST night; past day on home | Rotate with the line shown | Switch off → values cleared | A stranger sees the status line after turning it on |
| **F69 Food item rows + add-flow** | Fix one item of a 4-item Claude meal in 3 taps incl. save (A-19); tray edit; scan 3 with „סרוק עוד“ | Delete the last item of an entry | Select 2 items of 2 entries → move → undo re-joins | Closed day: rows read-only; 20 items; 200 % | Process death in the tray editor | Undo a split move from „שינויים“ | A stranger finds and fixes one wrong item |
| **F70 Corrupt database** | Garbled file → recovery screen → restore latest → data back | No backup folder → restore disabled with its reason; share works | Corrupt + newer-data guard both apply → corrupt first | 4th corruption → 4 folders, none deleted (A-1) | Kill during the move aside | „התחל מחדש“ twice → empty app, copy kept | A stranger on the recovery screen understands it (copy test) |

## F66 — Watch workouts (FR-W01…W16)
- **G1** [A] One 32-min RUN session with 5.1 km → one row `hc-<id>`, RUN, 32, 5100, HEALTH_CONNECT, journaled „מ-Health Connect“, not in the bar.
- **G2** [A] Imported workout counts: week „X מתוך Y“ +1, move ring workoutDone, coach `workoutsThisWeek`.
- **B1** [A] Permission denied → switch stays off, nothing imported.
- **B2** [A] Health Connect outdated → update link, no dead switch.
- **B3** [A] Client throws → no row, no crash, masked log.
- **M1** [A] Typed GYM + watch RUN same day → both.
- **M2** [A] Typed RUN + watch RUN same day → only the typed.
- **M3** [A] (A-24, assumed) A watch run imported, then the same run typed → both rows stay; both count.
- **E1** [A] 9-min session skipped; 25-min walk skipped; 35-min walk imported.
- **E2** [A] Session starting 03:50 belongs to the previous logical day.
- **E3** [A] Two apps export the same session (≥ 50 % overlap, same type) → one row, the longer.
- **E4** [A] Unknown exercise type → OTHER.
- **I1** [A] Process killed between read and write → next open imports once.
- **R1** [A] Delete an imported workout → re-import → stays deleted (tombstone).
- **R2** [A] Edit an imported workout to 40 min → re-import → still 40.
- **R3** [A] (A-24, assumed) A typed run deleted → the watch session it blocked imports on the next run.
- **R4** [D] (A-29) After a Replace restore, a watch session deleted in the last 7 days may come back: the backup is the
  truth and its tombstones replace the phone's — delete it again. Documented, no code.
- **U1** [A] Movement link „לחבר את השעון“ → permission → imported; the link is gone.

## F67 — No nag after a watch workout (FR-W14)
- **G1** [A] Session imported at reminder time → no planned-workout reminder.
- **G2** [A] Same for the 19:00 nudge.
- **B1** [A] Read throws → reminder posted as in 1.9.1.
- **M1** [A] Plan says GYM, the watch has a RUN → the day counts as done (any workout, as typed today).
- **E1** [A] Read exceeds 5 s → reminder posted, no ANR.
- **I1** [D] Reminder with the app killed and background permission granted → no reminder after a watch run.

## F68 — Sleep line (FR-W30…W36)
- **G1** [A] 5:10 night → line shown; ✕ → hidden for the rest of the day.
- **G2** [A] 7:20 night → no line; Settings status „אתמול בלילה: 7:20“.
- **B1** [A] No permission / no session → no line; status „עוד אין לילה מהשעון“.
- **B2** [A] A 40-min nap only → unknown → no line.
- **M1** [A] Two overlapping sessions from two apps → union, no double.
- **E1** [A] Session ending 17:59 the day before → not counted; ending 14:01 → not counted.
- **E2** [A] DST night computed in local time.
- **E3** [A] After 14:00 → no line; past day on home → no line.
- **I1** [A] Rotation with the line shown → still shown, ✕ state kept.
- **R1** [A] Switch off → `DeviceLocalStore` sleep values cleared.
- **R2** [A] SC-W3: backup JSON, repo export and coach context have no sleep field.
- **U1** [A] Copy lint: no "only", "not enough", grade words; a statement with ✕, no question.

## F69 — Food item rows and add-flow details (FR-W50…W63)
- **G1** [A] SC-W5: 4-item Claude meal → tap „חומוס“ → change amount → save: 3 taps including save (SC-W5, A-19); one journal group.
- **G2** [A] Tray: tap an item → editor sheet → save → back in the tray with new totals.
- **G3** [A] Scan → „סרוק עוד“ → scan → „סרוק עוד“ → scan = 3 items.
- **B1** [A] Delete the last item of an entry → the entry is gone; undo brings both back.
- **M1** [A] Select 2 items from 2 entries → move to dinner → undo → both back in their entries.
- **E1** [A] Closed day → item rows open read-only (FR-W54) — „פתח מחדש“ to edit, never the editor.
- **E2** [A] 200 % font, RTL, TalkBack order: label, then items.
- **E3** [A] Reduced motion → static 2 s tint on return.
- **I1** [A] Process death with the tray editor open → the tray rebuilds; no half-saved item.
- **R1** [A] Undo a split move from „שינויים“ → re-joined into one entry.
- **U1** [A] A stranger's path: Food → wrong item → fixed, ≤ 3 taps.

## F70 — Corrupt database (FR-W70…W73)
- **G1** [A] Garbled `kalil.db` fixture → moved to `files/corrupt/<ts>/` → recovery screen → restore latest → data back, marker cleared.
- **B1** [A] No backup folder → restore disabled with „אין גיבוי בתיקייה“; share works.
- **M1** [A] Corrupt marker and a newer-data state → the corrupt screen first.
- **M2** [A] (T633, A-2 d) Corrupt marker set and the smart-scale weight import on and granted → nothing read, no row; cleared → it imports.
- **E1** [A] Fourth corruption → four folders, none deleted (A-1).
- **I1** [A] Kill during the move → the original is still there (delete only after a verified copy).
- **R1** [A] „התחל מחדש“ needs two confirmations; the corrupt copy stays.
- **R2** [A] Auto Backup rules exclude `restore-safety/` and `corrupt/` (XML test); every copy kept (A-1).
- **U1** [A] Copy lint on the recovery screen (he/en).
