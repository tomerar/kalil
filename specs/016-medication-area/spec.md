# Spec: the medication area, from zero (016) → v1.9.7

**Status:** Approved by the owner on 2026-12-10, in rounds 1–6 (see §9 Clarifications). STEP 0 Goldfish (T720) adds the Amendments, and they bind.
**Author:** the architect. **Principle:** P19 (below). **Decisions:** D-119…D-127 (`docs/decisions.md`).

**Inputs:**
- [research.md](./research.md): the code diagnosis;
- [reports/Medication area redesign research.md](./reports/Medication%20area%20redesign%20research.md): the deep research, with sources;
- [owner-answers.md](./owner-answers.md): every answer, with dates;
- [code-facts.md](./code-facts.md): the 1.9.6 code map, file:line;
- [prototype.html](./prototype.html) (live: https://claude.ai/artifact/D2beUfqR8oFQt94W2Vnc1E);
- [screens.html](./screens.html) + [`screens/`](./screens/): 24 approved screens;
- [plan.md](./plan.md), [ux-flows.md](./ux-flows.md), [copy.md](./copy.md), [gaps.md](./gaps.md), [screen-map.md](./screen-map.md), [tasks.md](./tasks.md), [qa-flows.md](./qa-flows.md).

**Binding order when docs differ:**
1. Amendments;
2. this spec;
3. plan;
4. ux-flows;
5. copy;
6. the screens;
7. the prototype.

The prototype shows look and motion. It is not the logic: where it simplifies (fixed data, one medication, fake times), this spec wins.

---

## 1. Why
The owner, on 2026-12-10: "once a week… it's not clear what to do here… things thrown into one place… a reminder takes me to the main screen… it all looks half-working."

The 1.9.6 area has:
- 14 sections at one level;
- no control to mark this week's dose;
- reminders that open the app wherever it was;
- a 12-hour window that cannot take an early dose;
- instructions cut at 120 characters without a word;
- a medication card on Today that the owner does not want there.

The full diagnosis, with file:line, is in [gaps.md](./gaps.md).

## 2. What he wants (his four jobs, in his order)
1. **Remember and mark the dose.**
2. **See that it works.**
3. **Get through the hard days** (nausea, fatigue, protein, fluids).
4. **Learn what helps.**

Medical tasks and the doctor summary matter less (he keeps a calendar). They stay, one level down, in Tools.

## 3. P19 — one weekly job on top; Kalil counts and reminds, the leaflet decides
- **One job on top.** The area opens on one answer: is this week's dose done, and when is the next? There is one emphasised action, and only when there is something to do.
- **Private.** Nothing about medication appears outside the area, its notifications and its More tile. Home, Food, Progress, the close-day sheet, widgets, the Weekly Story, Claude and the data repo show nothing (D-79 stands).
- **Bookkeeping, never advice.** Kalil records what happened at its real time and reminds at his times. It never says take, skip, double, wait or change. Every "what should I do" points to his own instructions, the leaflet, a pharmacist or a doctor (D-80 stands, amended only by D-120).
- **Estimates say so.** Every derived number (estimated level, change since start, hunger average, doses left) has „איך חישבתי“ or a plain line saying what it is (P18).
- **Help when asked.** Hard-day help appears only after he says „קשה לי היום“. Nothing nags.

## 4. Requirements

### A. Entry, privacy, navigation
- **FR-MA01 — Today without medication.** With the module on, Today shows exactly what it shows with the module off.
  - Remove the medication card: `medicationCardSlot`, `MedicationCard`.
  - Remove the medication hero extras (`LocalMedHero`, `rememberMedHero`, `ProteinGapChips` on the hero).
  - Remove the close-day `LowIntakeHeader`.
  - Their content moves into the area (FR-MA89, FR-MA90; owner 2026-12-10).
  - Food, Progress, widgets, the Weekly Story and the weekly summary also show nothing (they already show nothing; tests prove it).
- **FR-MA02 — More tile = live state, no name.** The More tile `MoreItem.MED`:
  - uses the medication area colour;
  - shows the title „טיפול תרופתי“ and a state line from FR-MA22 in short form: „היום · 10:00“, „נלקח ✓“, „חמישי · 10:00“, „עוד לא סומן“ or „לא נלקח השבוע“;
  - for a weekly plan, shows a small week ring.
  - It never shows a medication name or dose (anyone holding the phone can open More; owner round 6).
  - With several medications, the tile shows the hero medication's state (FR-MA34).
- **FR-MA03 — Every module notification opens the area.** Dose, follow-up, evening-before and task notifications open `MedDest`, with the back stack Today › More › area. Back from the area goes to More; back again goes to Today.
  - A task notification opens Tools › tasks.
  - „הכן סיכום“ opens Tools › the summary.
  - With the module off, a stale intent opens nothing: the app stays where it was (as built, T729; drift D16-06).
  - Only Kalil's own intents are trusted (`InternalIntents.trusted`, as for the summary).
- **FR-MA04 — One home for medication.** Settings keeps only the module switch (Advanced › „מודולים נוספים“).
  - `SettingsPlace.MEDICATION` and every link to `SettingsSection.MEDICATION` now go to `MedDest`.
  - Turning the module on runs the intro once (`introSeenAt`), then the form (FR-MA100), then lands in the area.
  - Turning it off and deleting the data keep the 1.8 behaviour (D-78) and move to the area's ⋮ (FR-MA12). The switch also stays in Settings.
- **FR-MA05 — No bubble.** No Kalil bubble anywhere in the area, its sheets or its notifications (013 placement map, rows 18/30/31). `AreaScaffold(bubble = null)`, as 1.9.6.
- **FR-MA06 — Lock screen stays private.** Every module notification:
  - stays `VISIBILITY_PRIVATE`, with the public version „תזכורת מקליל“;
  - uses `ic_stat_plain` (D-79).
  - The unlocked content may name the medication (FR-MA52, owner round 6).

### B. The area layout (top to bottom)
- **FR-MA10 — Header.** It holds:
  - back;
  - the title „טיפול תרופתי“;
  - a subtitle with the hero medication in one line: `name · dose text · weekday time` (e.g. „מונג׳רו · 2.5 מ״ג · חמישי 10:00“; daily: „כל יום 08:00“);
  - 🕒 „שינויים“ (as every area);
  - ⋮ (FR-MA12).
- **FR-MA11 — Order.** The order is fixed:
  1. the system-notifications-off line, only when off;
  2. the hero (FR-MA20…MA35);
  3. other medications as rows (FR-MA34);
  4. the supply line (FR-MA63), only when due;
  5. the low-intake line (FR-MA90), only when due;
  6. the chart card (FR-MA70…MA80), only when it has something to show;
  7. three rows: „איך אתה מרגיש היום?“, „ידע קצר“, „כלים“;
  8. the bottom primary pill (FR-MA13).

  Nothing else. The week-4 summary offer, the walking bar, the side-effect chips, the dot strip, tasks, history, recent sites and the ended list leave the main page (see [screen-map.md](./screen-map.md) for where each one goes).
- **FR-MA12 — ⋮ menu.**
  - „הוסף תרופה“;
  - „ערוך את {name}“ (the hero medication);
  - „מנה נוספת“, with the 1.8 line „רק אם הרופא הורה כך“ (`logExtra`);
  - „על הליווי“ (the 1.8 about page);
  - „מתי לפנות לעזרה“ (FR-MA88);
  - „כבה את הליווי“ (D-78: hides everything, keeps the data);
  - „מחק את כל נתוני התרופות“ (the existing two-step delete).
- **FR-MA13 — The bottom pill** is the area's one primary action. It changes with the hero state:
  - **DUE:** „סימנתי שלקחתי“. One tap marks now with the suggested site, plays the confirm morph and shows the change bar.
  - **LATE:** „לקחתי…“ opens the mark sheet.
  - **EVE:** „כבר לקחתי“ opens the mark sheet; this is an early mark.
  - **Every other state:** „איך אתה מרגיש?“ opens the feel sheet, in the tonal style, not filled.
  - The pill never hides. It sits above the floating nav inset, as the other areas.
- **FR-MA14 — Change bar.** Every write in the area shows the P14 change bar with undo. The 1.9.6 area drops undo tokens (`AreaScreens.kt` `onMessage = { text, _ -> … }`, gaps G-9); that drop is fixed.

### C. The hero — what it says and when
The hero is computed by `:core` `MedWeek` (plan §3). Terms:
- **due(n):** a scheduled instant (`DoseSchedule.dues`, `calendarAt`).
- **dueDay(n):** its logical day.
- **open(n):** no TAKEN or SKIPPED row for that dose id, and not inside an off range.
- **eveAt(n):** the day before dueDay(n), at the medication's evening time (`eveMin`, default 20:00). It is a boundary even when the evening reminder is off.
- **unmarkedAfter:** due(n) + 240 min (`UNMARKED_AFTER_MIN`, kept).

- **FR-MA20 — Weekly states, in priority order.** The first that applies wins.

  | # | State | When | Hero (he) | Ring centre |
  |---|---|---|---|---|
  | 1 | **LATE(p)** | p open, now ≥ unmarkedAfter(p), now < eveAt(next(p)) | kicker „המנה של חמישי 10.12“, big „עוד לא סומנה“, line „מה שהיה, נרשום כמו שהיה.“; his own instructions box (FR-MA21) and the secondary button „לא לקחתי“ | „?“ with a full ring |
  | 2 | **DUE(n)** | n open, now ∈ [start of dueDay(n), unmarkedAfter(n)) | „היום, יום חמישי“, big „10:00“, line „בשבוע שעבר: בטן שמאל“; site chip „מקום מוצע: ירך ימין“; secondary „שעה או מקום אחר“ | „היום“, full ring |
  | 3 | **EVE(n)** | n open, now ∈ [eveAt(n), start of dueDay(n)) | „מחר, יום חמישי“, big „10:00“, line „מתכוננים בערב, מסמנים מחר.“; site chip | „יום 7 מתוך 7“ |
  | 4 | **TAKEN(n)** | n TAKEN, takenAt in today's logical day | „נלקח היום“, big takenAt („10:03“), line „הבאה: חמישי 17.12, 10:00“; site chip with the site | ✓ |
  | 5 | **EARLY(n)** | n TAKEN, takenAt before dueDay(n), now before the end of dueDay(n) | „נלקח מוקדם, שלישי 09:10“, big „נרשם לחמישי“, line „התזכורת של חמישי לא תצלצל. היום הקבוע נשאר חמישי.“ | ✓ |
  | 6 | **SKIPPED(p)** | p SKIPPED, now < eveAt(next(p)) | „השבוע“, big „לא נלקח“, line „נרשם כמו שהיה. הבאה: חמישי 17.12, 10:00.“ | „—“ |
  | 7 | **BETWEEN(n)** | otherwise; n = the next open due | „הזריקה הבאה“, big weekday („חמישי“), line „17.12, 10:00 · עוד 5 ימים“; chip „האחרונה: חמישי 10.12 · ירך ימין“; a small text button „לקחתי מוקדם“ | „יום k מתוך 7“ |

  - **k** = the days since the last TAKEN mark + 1, clamped to 1…7; it is 1 on the mark's day.
  - Before any mark, k is not shown and the ring is empty.
- **FR-MA21 — His instructions, in full.** In LATE, the hero shows his saved instructions (the full text, up to 1,000 characters, FR-MA103):
  - the first 4 lines, then „עוד“;
  - the label „ההוראות שכתבת“;
  - „פתח את העלון“ when a leaflet link or file exists.
  - With no instructions, it shows the one line „מה לעשות כששוכחים: לפי העלון, הרוקח או הרופא.“
  - It never shows a rule of its own (D-80).
- **FR-MA22 — An unmarked dose ends quietly.** At eveAt(next(p)), an open p stops asking:
  - it shows in History as „לא סומן“;
  - nothing is written (it stays "unknown", as 1.8);
  - it can be answered later from History (FR-MA95).
- **FR-MA23 — The week ring.**
  - 7 segments, filled from the top clockwise in LTR and mirrored in RTL (as the prototype).
  - Fill animates segment by segment with a 40 ms stagger (`KalilMotion` effects default); data never overshoots (D-105).
  - **The centre is one centred block:** „יום“ small, the number large, „מתוך 7“ small. It never touches the stroke (owner 2026-12-10, fault 2).
  - Empty segments draw nothing (no round cap on a zero-length dash).
  - Size: 118 dp in the hero, 64 dp on the More tile.
- **FR-MA30 — Daily states.** For DAILY:
  - **DUE:** today's due open, from the day start until unmarkedAfter → „היום · 08:00“;
  - **TAKEN:** „נלקח 08:10 ✓“;
  - **LATE:** open after unmarkedAfter, until the next day's due → „עוד לא סומן היום“;
  - **SKIPPED:** „היום לא נלקח“.
  - A daily medication has no ring. It has one dot per day for the last 7 days, newest on the right (R-02): filled = TAKEN, hollow = SKIPPED, nothing = not marked.
  - No evening-before reminder.
- **FR-MA31 — The daily row.** When a daily medication is not the hero, it is a row: name, time, state, and a 48 dp circle.
  - A tap on the circle marks now (TAKEN), with the check-stroke animation and the change bar.
  - A tap on the row opens its mark sheet (time only, no site).
- **FR-MA32 — As-needed (`NONE`).** No state and no reminder. Its row shows „רשום מנה“ (`logExtra`, as 1.8) and the last time logged.
- **FR-MA33 — Pills have no sites.** Site rotation applies to `INJECTION` only (as 1.8).
- **FR-MA34 — Several medications (up to 5, `MAX_ACTIVE`).**
  - **The hero** shows the medication whose state ranks first: LATE > DUE > EVE > TAKEN > EARLY > SKIPPED > BETWEEN. Ties go to the nearest due, then to `sortOrder`.
  - **Every other active medication** is a compact row under the hero (FR-MA31 for daily; for weekly: name, „חמישי 10:00“ or the state, and the circle only in DUE or LATE).
  - The header subtitle and the More tile follow the hero medication.
- **FR-MA35 — No medication yet.** The hero shows „עוד אין תרופה כאן“ and the primary pill „הוסף תרופה“. The rest of the page is hidden except „ידע קצר“.

### D. Marking a dose
- **FR-MA40 — Which dose a mark answers (bookkeeping).** A mark from the area answers:
  - **the LATE or DUE dose** when there is one;
  - **otherwise the next open due** (an early mark).
  
  The mark sheet's subtitle always names it: „זה יירשם למנה של חמישי 17.12“. This replaces the 12-hour `ANSWER_AHEAD_MIN` window. A notification action answers the dose of that notification. The weekday and time never change because of a mark.
- **FR-MA41 — The real time is kept.** `takenAt` is the time he chooses. A late mark keeps its real day: Saturday stays Saturday, answering Thursday's dose.
  - The time is chosen from three chips: „עכשיו, 10:03“; „במועד, 10:00“ (only if the due is in the past); „שעה אחרת“.
  - In LATE, the chips are „ביום המועד, 10:00“, „היום, עכשיו“ and „יום ושעה אחרים“.
  - The picker allows from 6 days before the target due (`FirstDose.WEEK_BACK_DAYS`) until now. Never the future.
- **FR-MA42 — The site grid (injections).** The grid replaces the 1.8 chips and any body drawing (owner fault 3: no body figure anywhere).
  - **Layout:** rows „בטן“ and „ירך“; columns „ימין“ and „שמאל“ (right column first in RTL); buttons ≥ 60 dp tall.
  - **The suggested site** (`SiteRotation.next`) is preselected and says „מוצע“ in the accent colour.
  - **Last week's site** says „בשבוע שעבר“.
  - **The selected site** gets the container fill, an accent border and a ✓ badge.
  - **Arms:** the row „זרוע“ shows only when arms are on (`sitesOff`; `SitesOff.DEFAULT_OFF` = arms off). With arms off, one line: „זרוע כבויה, כמו בעלון. אפשר להפעיל בכלים.“
  - **TalkBack:** each button reads „ירך ימין, מוצע“.
- **FR-MA43 — One-tap mark on the dose day.** In DUE, the bottom pill „סימנתי שלקחתי“ marks now with the suggested site, in one tap. „שעה או מקום אחר“ in the hero opens the sheet.
- **FR-MA44 — „לא לקחתי“** (LATE, and in the notification) writes SKIPPED. It is journaled, with the change bar. It never asks why and never advises.
- **FR-MA45 — The confirm moment.**
  - The pill morphs to a circle and draws a ✓: spatial fast spring, then a 160 ms check stroke.
  - Then one `CONFIRM` haptic and the change bar „נרשם 10:03 · ירך ימין · בטל“.
  - The hero swaps state: text slides 14 dp up with fade (spatial default), and the ring fills (FR-MA23).
  - With reduce motion: fades only. Writes nothing extra (the 014 save moment pattern).
- **FR-MA46 — Extra dose.** ⋮ „מנה נוספת“ (`logExtra`, random id) never answers a scheduled dose (as 1.8). It shows in History marked „נוספת“.
- **FR-MA47 — Everything is journaled and undoable.** Mark, skip, an edit in History, a late answer, the dose amount backfill (FR-MA105) and „קניתי עט“ (FR-MA64) are all journaled and undoable. Undo restores the exact prior rows (`MedUndo.Rows`).

### E. Reminders
- **FR-MA50 — Per medication**, for WEEKLY or DAILY with `reminderOn`:
  1. the evening-before notice (WEEKLY only, `eveOn`, default on, 20:00);
  2. the dose notification at due;
  3. at most one follow-up.
  
  `NONE` has no reminders.
- **FR-MA51 — Evening before (new).** At eveAt(n), if n is open:
  - **Channel:** a new channel `medication_quiet` (IMPORTANCE_LOW: no sound, no heads-up), named „תזכורות אישיות שקטות“.
  - **Unlocked:** title „מחר: {name} {dose text} · 10:00“; text „מקום מוצע: ירך ימין“, plus the supply line when FR-MA65 applies.
  - **Tap:** the area.
  - **No action buttons.**
  - **Quiet hours:** it posts silently inside quiet hours too (it never makes a sound).
  - It is cancelled if n is answered early.
  - It is not sent inside an off range.
- **FR-MA52 — The dose notification.** Channel `medication` (High, as D-82).
  - **Title:** „{name} {dose text} · 10:00“.
  - **Text:** weekly injection „הזריקה השבועית · מקום מוצע: ירך ימין“; pill „הגיע הזמן לכדור“.
  - **Actions:** „נלקח“ · „אחר כך“ · „לא לקחתי“.
  - **Tap:** the area (FR-MA03).
  - **Quiet hours:** it rings inside quiet hours (D-82, unchanged).
  - The 1.8 emoji title is removed.
- **FR-MA53 — „נלקח“ from the notification.**
  - Writes TAKEN at the tap time, with the suggested site for an injection.
  - Updates the same notification in place, without sound (`setOnlyAlertOnce`): „נרשם 10:03 · ירך ימין“ with „בטל“, for the 1.8 lifetime (`UNDO_ANSWER_TIMEOUT_MS`).
  - Cancels the follow-up.
- **FR-MA54 — „לא לקחתי“ from the notification.** Writes SKIPPED, updates in place to „נרשם: לא נלקח“ with „בטל“, and cancels the follow-up.
- **FR-MA55 — „אחר כך“.** Writes nothing and cancels the notification. The follow-up stays as planned.
  - The 1.8 snooze (`LATER_MIN` 30 min × `MAX_LATER` 3) is removed (owner round 3: silence until the follow-up).
  - If no follow-up will come (FR-MA56), the notification says so before he taps: its text ends with „זו התזכורת היחידה היום.“
- **FR-MA56 — One follow-up.** At due + 120 min (`FOLLOW_UP_AFTER_MIN`), if the dose is still open:
  - it replaces the first notification (same id) and rings once;
  - title „{name} · עוד לא סומן היום“, text „זו התזכורת האחרונה להיום.“;
  - actions „נלקח“ · „לא לקחתי“.
  - **No follow-up** when that instant is at or after 22:00 local, inside quiet hours, or inside an off range.
  - Then silence: the area's LATE state carries it.
- **FR-MA57 — Answering anywhere cancels everything pending for that dose:** the evening notice, the dose notification and the follow-up. This holds for a mark in the area, a mark from the notification, and an early mark.
- **FR-MA58 — Changes re-plan at once.** A schedule, time or evening-time change, an off range, the module off, or a restore re-plans through `MedAlarmPlanner` (as 1.8). Alarms stay exact when allowed, else inexact (as 1.8).
- **FR-MA59 — Task reminders.** Unchanged, except:
  - the date reads in words („יום ג׳, 16 בדצמבר“, not ISO — gaps G-12);
  - the tap opens Tools › tasks.
- **FR-MA60 — Notification ids.** The evening notice gets its own id range (plan §5). Dose ids are unchanged, so an existing notification can still be updated after the upgrade.

### F. Supply
- **FR-MA63 — Doses left (optional, per medication).** He can count doses: „כמה מנות בעט / בחבילה?“ (`supplyPerPack`) and „כמה נשארו עכשיו?“.
  - The count is **derived, never stored as a running number:** left = `supplyCount` − the TAKEN doses (scheduled and extra) with `takenAt` ≥ `supplySetAt`. Undoing a mark restores it by itself.
  - Shown never below 0.
  - **The quiet line in the area** appears when left × interval ≤ 14 days (weekly: ≤ 2 doses; daily: ≤ 14):
    - „נשארו 2 מנות בעט“;
    - „נשארה מנה אחת בעט“;
    - at 0, „העט נגמר“ (A-36: the count only).
    - For pills: „חבילה“ and „כדורים“.
  - **The line's button:** „קניתי עט“ (or „קניתי חבילה“).
- **FR-MA64 — „קניתי עט“.** Sets `supplyCount` = max(left, 0) + `supplyPerPack` and `supplySetAt` = now (owner round 6: add to what is left; never "playing" with doses).
  - Journaled, with the change bar.
  - Tools › „התרופות שלי“ lets him correct „יש לי עכשיו X מנות“ at any time.
- **FR-MA65 — The supply line in the evening notice.** For weekly, when left ≤ 1 at eveAt: the evening notice adds „נשארה מנה אחת בעט“ or „העט נגמר“. There is no separate supply notification (owner round 5).
- **FR-MA66 — Supply is never advice.** No "order now", no pharmacy, no link. Counting only.

### G. Seeing that it works
The chart card has a two-tab segmented control: „רמה משוערת“ and „משקל לפי מינון“.
- „רמה משוערת“ shows only when FR-MA70 allows it; otherwise the card shows only the weight view, with no tabs.
- The card opens on „משקל לפי מינון“ when a plan has fewer than 2 marks with mg.

**The estimated level (D-120, amends D-80):**
- **FR-MA70 — When it exists.** Only when all of these hold:
  - the form is INJECTION;
  - the schedule is WEEKLY;
  - the ingredient is TIRZEPATIDE or SEMAGLUTIDE (FR-MA102);
  - there is at least 1 TAKEN mark with a `doseMg`.
  
  Otherwise there is no curve, no tab and no mg number anywhere.
- **FR-MA71 — The model** (`:core` `DoseLevel`, test-first): one compartment with first-order absorption. The amount from each TAKEN mark with mg D at time t₀ is

  D·F·ka/(ka−ke)·(e^(−ke·Δ) − e^(−ka·Δ)), for Δ = t − t₀ ≥ 0, summed over marks.

  Constants per ingredient, from the US labels; T720 re-reads each label and writes the page and section into `docs/medication-method.md`:

  | Ingredient | Half-life | ke | F | ka |
  |---|---|---|---|---|
  | Tirzepatide | ≈ 5 days, 120 h | ln2/120 | 0.80 | 0.10 /h (peak ≈ 30 h, inside the label's 8–72 h) |
  | Semaglutide (injection) | ≈ 1 week, 168 h (A-37) | ln2/168 | 0.89 | 0.05 /h (peak ≈ 54 h, inside the label's 1–3 days) |

  - Only marked doses count. Unmarked, SKIPPED and extra-with-no-mg doses add nothing.
  - Nothing from the model is saved.
- **FR-MA72 — How it looks.**
  - A line chart of the last 28 days to now, sampled every 3 h; today is at the right edge (R-02). No future, no projection.
  - ▲ markers on the time axis at each TAKEN mark.
  - Axis on the right in „מ״ג“ (0 to the next whole mg above the peak, 3 ticks).
  - The readout above the plot: „רמה משוערת עכשיו“ with the large value „2.5 מ״ג“ (1 decimal).
  - Beside the readout: „הערכה לפי מודל ממוצע, לא מדידה“ and the text button „איך חישבתי“.
  - Scrub: tap or drag reads any 3-hour point (date, time, value), one tick per day.
  - The curve is drawn in the medication accent with a 12 % area fill.
- **FR-MA73 — The guardrails** (never relaxed by a later task):
  - no threshold or band;
  - no "low", "high", "therapeutic", "effective" or similar word;
  - no colour change by value;
  - nothing in the app reads the curve: no reminder, line, card or notification;
  - the tab is never the default when a dose is LATE or DUE (the hero carries the job);
  - the dose number is never compared, suggested or validated beyond being a positive number below 1,000.
- **FR-MA74 — „איך חישבתי“ (level).** A sheet with:
  - what goes in: only his marked doses, with his mg;
  - the model in one line;
  - the half-life, availability and peak, with the label as source;
  - „מה זה לא אומר“: no thresholds, no effect on reminders; when to inject and what to do after a missed dose come from the leaflet, pharmacist or doctor;
  - „לחומר פעיל אחר הקו לא מוצג“.
  
  Text in [copy.md](./copy.md) §G.

**Weight by dose:**
- **FR-MA77 — The chart.** `KalilChart(WEIGHT)` (the 015 look: trend line, weigh-in dots, axis right, scrub) with two new optional overlays (plan §6):
  - **dose-period bands:** the background behind each period in the medication container at 45 %; the label „בזמן 2.5 מ״ג“ at the band's top start; a period = consecutive TAKEN marks with the same `doseMg`, or the same dose text when there is no mg;
  - **▲ markers** at each TAKEN mark.
  - Range: from the medication's `startDay` (or 28 days, whichever is longer) to today. Today is on the right.
- **FR-MA78 — The readout.**
  - „מאז שהתחלת“ with the large signed value: „−2.4 ק״ג“ = trend(today) − trend(the first trend day on or after `startDay`).
  - **Signed numbers go through `signedRun`** (`Format.kt:132`), so the minus is on the left in Hebrew (owner fault 1). Never colour the sign.
  - Beside it: „מגמה, לא שקילה בודדת · „בזמן“ ולא „בגלל““ and „איך חישבתי“.
  - With fewer than 2 trend days since start: the line „צריך עוד כמה שקילות כדי להראות שינוי“ and no number.
- **FR-MA79 — Per dose period.** Under the chart, one plain line per period, newest first:
  - „2.5 מ״ג · 4 שבועות · −1.8 ק״ג במגמה“, signed through `signedRun`;
  - only for periods ≥ 14 days with ≥ 2 trend points;
  - no colour, no verdict.
- **FR-MA80 — „איך חישבתי“ (weight).** The trend comes from Kalil's existing smoothing (`WeightTrend`, method page), not single weigh-ins. A period's change is the trend at its end minus its start. „בזמן“ means "while", not "because": food, movement, sleep and the dose all play a part.

### H. Feel, hunger, hard days
- **FR-MA81 — „איך אתה מרגיש היום?“** One row opens the feel sheet.
  - Row subtitle: „רעב, ימים קשים, מה עוזר“, or after answering, „היום: רעב 4 · נרשם“.
  - The bottom pill opens the same sheet outside the dose moments.
- **FR-MA82 — Hunger, once a day, optional (D-126).**
  - „כמה רעב היית היום?“ on a 0–10 slider, from „בכלל לא“ to „הכי רעב שיש“; unset by default.
  - Saved only by „שמור“; „דלג“ and closing save nothing. One value per logical day (`med_hunger`, id `hunger-<day>`); answering again replaces it (journaled).
  - **No notification, ever** (owner round 4). A skipped day changes nothing.
- **FR-MA83 — The hunger line.** In the sheet, under the slider, when this week (Sun–Sat, D-73 weeks) has ≥ 3 answers and his first 7 answered days had ≥ 3:
  - „רעב השבוע: 4 בממוצע · בשבוע הראשון: 7“ (whole numbers).
  - No arrow, colour or praise. Otherwise nothing.
- **FR-MA84 — „והגוף?“** Two chips: „בסדר“ and „קשה לי היום“. „קשה לי היום“ reveals the help (FR-MA85…MA88) in the same sheet, with a 40 ms stagger. The choice itself is not stored.
- **FR-MA85 — The 1.8 symptoms live here.**
  - The 13 symptom chips with severity (`SideEffectChips`, `logSymptom`, same ids `se-<day>-<SYMPTOM>`) show under „מה מרגיש?“ in the revealed help.
  - The 1.8 fluids line (`SideEffects.fluidsLine`) shows when vomiting or diarrhoea is chosen.
- **FR-MA86 — Today's numbers, read-only:** „חלבון היום 46 / 120 ג׳“ and „שתייה היום 1.1 / 2.5 ל׳“, from the existing day data.
  - The 1.8 protein-gap chips (`ProteinGap`, his own foods ≥ 2× in 28 days, then bank basics) show here when the 1.8 rule holds (from 15:00, behind pace), with the same tap behaviour.
- **FR-MA87 — What helps** (cards with a source, never instructions about the medication):
  - „מה עוזר להרבה אנשים: ארוחות קטנות, חלבון קודם, לגימות מים לאורך היום, לאכול לאט ולעצור כשמרגישים מלא“, source: the 2025 joint advisory;
  - „זה בדרך כלל עובר“, source: Wharton et al. 2022.
- **FR-MA88 — When to get help.** A card listing the red flags (copy §H, from the Medication Guides), ending with „במצב חירום: מד״א 101“.
  - It is always reachable from ⋮ „מתי לפנות לעזרה“ and at the end of the hard-day help.
  - „101“ is a tappable dial link (`ACTION_DIAL`, never `ACTION_CALL`).
- **FR-MA89 — Protein first leaves Today.** The protein-gap chips now appear only in FR-MA86 (owner 2026-12-10). Their rules (`MedCare.ProteinGap`) are unchanged.
- **FR-MA90 — The low-intake line leaves the close-day sheet.** The `LowIntake` line (below 60 % of the floor, on a finished day or the next morning until noon) and its 3-in-7 doctor or dietitian line now show as a quiet line in the area under the hero. They never appear on Today or close-day. Their rules are unchanged (D-85).

### I. Short knowledge
- **FR-MA91 — Cards.** The row „ידע קצר“ opens a sheet with 7 cards, one per page, swiped (a pager with page dots; TalkBack reads „1 מתוך 7“).
  - Each card: title, 1–2 sentences, „מקור: …“.
  - The text is in copy §I. All of it is offline, bundled in strings.
- **FR-MA92 — One card at the right moment.** The row subtitle names one card (`:core` `LearnPick`), and the sheet opens on it:
  - DUE or EVE → „מחליפים מקום כל שבוע“;
  - within 28 days after a dose-period change → „הבחילה מגיעה בגלים“;
  - the FR-MA86 protein-gap rule holds → „חלבון קודם“;
  - otherwise the card of the week (ISO week number mod 7).
- **FR-MA93 — Cards never give medication rules.** No timing, no missed-dose rules, no dose talk. A test lists banned words (copy §L).

### J. Tools (one level down)
- **FR-MA94 — „כלים“** opens `MedToolsDest`, a list of rows. Each row opens its own sheet or screen:
  1. **„היסטוריית מנות“**: every dose by week, newest first. Each line: date, time, site, dose (as recorded), and „נלקח“, „לא נלקח“, „לא סומן“ or „נוספת“. Tap → edit (FR-MA95). This replaces „מנות שנרשמו“ (12) and „אזורים אחרונים“ (8).
  2. **„מקומות הזרקה“**: the rotation, the last 8 sites with dates, and the sites on/off switches (arms included).
  3. **„תסמינים“**: a dated table of the last 28 days. One line per day with a symptom („ג׳ 9.12 · בחילה (קלה), עייפות (בינונית)“). It replaces the 1.8 unlabeled dot strip `SymptomDots`. Tap a day → edit that day's symptoms.
  4. **„רעב“**: weekly averages, newest first, with the answer count.
  5. **„משימות רפואיות“**: the 1.8 tasks (`MedTasksSection`), now with edit and delete (gaps G-13).
  6. **„סיכום לביקור אצל הרופא“**: the 1.8 visit summary (text/PDF), unchanged.
  7. **„התרופות שלי“**: every medication. Add, edit, reorder, end treatment (with confirmation), ended medications, and the supply correction.
  8. **„תזכורות“**: per medication, dose on/off and time, evening on/off and time; one line explaining the follow-up rule; the system-settings link when notifications are off.
- **FR-MA95 — Correcting history.** Any past due dose — „לא סומן“, a wrong time, a wrong site — can be answered or changed: TAKEN at a chosen time, or SKIPPED.
  - It is journaled.
  - Correcting never moves the schedule.
- **FR-MA96 — No offers on the area.** The week-4 summary offer card is removed (`week4Offer`); the data field `summaryOffers` stays.
  - The task reminder's „הכן סיכום“ still works and opens Tools › summary.
- **FR-MA97 — Ending a treatment** asks once: „לסיים את {name}? הרשומות נשמרות.“ (gaps G-6: 1.8 ended with one tap).
  - Journaled, with undo.
  - An ended medication leaves the hero, rows and reminders and stays in „התרופות שלי“ › „הסתיימו“.

### K. The medication form
- **FR-MA100 — New medication = 3 short steps**, each one screen with „המשך“:
  1. **What:** the name (with `MedNameSuggestions`), the form (injection / pill / other) and the active ingredient (FR-MA102).
  2. **When:** the schedule (weekly / daily / as needed), the weekday, the time, the first dose (the 1.8 `FirstDose` flow), the dose reminder on, and the evening reminder on plus its time (weekly only).
  3. **Dose and instructions:**
     - the dose „כפי שנרשם לך“ as text (`doseText`, required as 1.8);
     - the optional number in mg (FR-MA104);
     - his instructions (FR-MA103) and the leaflet link;
     - supply (FR-MA63), optional and folded.
  
  Edit is all the fields on one page.
- **FR-MA101 — Defaults:** injection, weekly, today's weekday, 09:00 (`DEFAULT_TIME`), dose reminder on, evening on at 20:00.
- **FR-MA102 — Active ingredient.** Chips: „טירזפטייד“, „סמגלוטייד“, „אחר / לא יודע“.
  - **Prefilled from the name** when it matches `MedNameSuggestions`, as a suggestion he can change:
    - Mounjaro / Zepbound / מונג׳רו / טירזפטייד → tirzepatide;
    - Wegovy / Ozempic / Rybelsus / וגובי / אוזמפיק / סמגלוטייד → semaglutide.
  - It is used only for FR-MA70. For a pill (oral semaglutide) there is no curve.
- **FR-MA103 — Limits are visible, never silent.**
  - Instructions up to **1,000** characters (was 120). Name 60, dose text 40, notes 200 and task title 60 stay.
  - Every field shows a counter from 80 % of its limit. Input stops at the limit with the counter in the error colour and one line, „הגעת למקסימום“.
  - No `take()` in the UI. The repository's cut stays only as a last guard, and a test proves the UI never reaches it.
- **FR-MA104 — The mg number** (optional; for an injection with a listed ingredient):
  - the field „מספר במ״ג (לגרף ההערכה בלבד)“;
  - decimal; > 0 and < 1,000; locale decimal separator.
  - Never validated against a dose list (D-120). Never parsed from the text (D-80).
- **FR-MA105 — First mg, past marks.** When he saves an mg number for the first time and past TAKEN marks have exactly the same `doseText` snapshot and no `doseMg`, Kalil asks once: „להחיל 2.5 מ״ג גם על 6 הזריקות הקודמות שנרשמו כ„2.5 מ״ג“?“
  - „כן“ sets their `doseMg` (one journaled change); „לא“ leaves them.
  - This is the user's own confirmation, not parsing.
- **FR-MA106 — A dose change** counts from the next dose he marks (owner round 4). New marks snapshot the new `doseText` and `doseMg`; older marks keep theirs.
  - `doseChangesJson` gets `{fromDay: today, text, mg}`, as 1.8 plus mg.
  - The chart starts a new period at the first mark with the new amount.

### L. Colour, motion, accessibility, language
- **FR-MA110 — Medication area colour = berry** (D-124). It is a new `AreaRoles` entry `med`, the same in every theme (D-108):

  | Role | Light | Dark |
  |---|---|---|
  | accent | `#A23670` | `#F29BC9` |
  | container | `#F7DCEC` (A-19) | `#3A1A2D` |
  | onContainer | `#5E1A40` | `#FFD9EC` |
  | track | `#EEC3D7` | `#5A2645` |
  | text | `#8A1E58` | `#F29BC9` |
  | button | `#A23670` | `#F29BC9` |
  | onButton | `#FFFFFF` | `#3A0E26` |

  - T721 measures every pair. Text is ≥ 4.5:1 and non-text ≥ 3:1 on its background; a tone that fails moves darker or lighter and is logged.
  - Colour is never the only cue.
  - The notification accent stays neutral (no berry on the lock screen).
- **FR-MA111 — Motion** uses `KalilMotion` only: springs spatial and effects (fast, default, slow), a 160 ms check stroke, a 400 ms chart reveal and a 40 ms stagger.
  - With reduce motion, every motion becomes a fade.
  - Data never overshoots.
  - Shared element from the More tile into the area hero (`SharedKeys.AREA_MED`, kept).
- **FR-MA112 — Accessibility.**
  - Every target is ≥ 48 dp; site buttons ≥ 60 dp.
  - At 200 % font nothing is cut; the hero stacks the ring under the text.
  - TalkBack: the hero reads its state in one sentence („הזריקה הבאה: חמישי 17.12 בשעה 10:00, בעוד 5 ימים“); the ring is decorative; each chart has a summary plus „פתח את הטבלה“ (015 FR-D14).
- **FR-MA113 — Language.** he and en; RTL.
  - Times, dates and dose text are LTR-isolated where mixed.
  - Every signed number goes through `signedRun`.
  - The site grid mirrors (ימין on the right in Hebrew).
- **FR-MA114 — Copy rules.** Supportive, never judging (Constitution IV). Never „החמצת“, „פספסת“ or „שכחת“ as an accusation. Banned words are in copy §L, with a test.

### M. Data, backup, privacy
- **FR-MA120 — Schema 7** (`MIGRATION_6_7`, additive only; plan §2):
  - **New `medication` columns:** `ingredient`, `doseMg`, `eveOn` (default 1), `eveMin` (default 1200), `supplyPerPack`, `supplyCount`, `supplySetAt`.
  - **New `med_dose` column:** `doseMg`.
  - **A new table `med_hunger`.**
  - `FROZEN_V7_SHA256` is set. Migration tests run from 1…6 with module data.
- **FR-MA121 — Backup format 5:**
  - the new fields and `medHunger`;
  - a 4 → 5 converter with defaults;
  - `medHunger` added to `MODULE_KEYS`, so the `BackupScope.REPO` snapshot omits it (D-79);
  - `carriesModule` Replace covers it;
  - fixtures `backup-v5.json`; the contract `backup-format.md` gets a v5 row.
- **FR-MA122 — Journal.** `medication` and `med_hunger` join the journaled MED tables.
  - `saveMedication`, `endMedication`, the supply set and the mg backfill become journaled and undoable.
  - `setEnabled`, `markIntroSeen` and `deleteAll` stay unjournaled (D-78: on/off is a setting; delete is final by design).
  - Journal labels for MED stay masked (`ChangeWriter.kt:328`).
- **FR-MA123 — Nothing leaks.** Medication names, doses, hunger and supply are never:
  - in the data repo, Claude's view, widgets, the Weekly Story, diagnostics or crash logs (names masked as 1.8);
  - in any non-module notification.
  
  Tests extend F46PrivacyTest.

## 5. Success criteria
- **SC-MA1 — Private home.** With the module on and a dose DUE, Today, Food, Progress, the close-day sheet, widgets and the Weekly Story render byte-identical to module-off goldens. A compose-tree test finds no medication node.
- **SC-MA2 — Nothing lost.** Every 1.9.6 medication function has a place and a tap count in [screen-map.md](./screen-map.md), and a test or manual case proves each one.
- **SC-MA3 — The weekly job is fast.**
  - Marking on the dose day from the area: 1 tap (pill), plus 1 tap to open the area from the notification.
  - With another site: 3; another time and site: 4 (A-18).
  - From the notification: 1 tap („נלקח“).
- **SC-MA4 — Every notification lands in the area**, with More behind it (UI test: tap → area; back → More; back → Today).
- **SC-MA5 — The reminder table** (plan §5) is covered by `:core` and Robolectric tests, all green. It includes the early mark, the late mark, the 22:00 cap, quiet hours, an off range, a DST week, a time-zone change, „אחר כך“, answering from the area while a notification is showing, and two medications.
- **SC-MA6 — Never advice.**
  - The banned-words test passes on he/en module strings.
  - No threshold appears on the level chart.
  - No code path reads `DoseLevel` outside the chart, the readout and the „איך חישבתי“ sheet (grep test).
- **SC-MA7 — Data safety.**
  - Schema 6 → 7 with data, checked against `FROZEN_V7_SHA256`.
  - Backup v1…v4 fixtures restore into v5.
  - A v5 round trip is byte-stable.
  - The REPO scope has no module keys.
  - Undo restores rows exactly.
- **SC-MA8 — Quality.** he/en, light/dark, 100 % and 200 % font, TalkBack, reduce motion: goldens for every hero state, the sheets, Tools and the notifications (plan §8). The owner's three faults are covered: the minus side, the ring centre, no body figure.
- **SC-MA9 — The owner's phone check** (`ops/manual-tests.md` › "QA pass 1.9.7"): one real week with a weekly injection, including one early or late mark and one notification action.

## 6. Out of scope
- Dose advice of any kind; titration plans; missed-dose rules; drug interaction checks.
- Brand-specific dose lists or validation; parsing the dose text.
- Pharmacy or refill ordering.
- Sharing with a clinician beyond the 1.8 summary.
- A widget.
- Wear OS.
- Health Connect medication records.
- Low-blood-sugar content: it appears only with insulin or sulfonylurea, which Kalil does not ask about (research §4; a later decision if ever).
- A body drawing of any kind (owner fault 3).
- Changing D-82's rule that the dose notification rings in quiet hours.

## 7. Risks
Rows in `docs/risks.md` (added 2026-12-10; T736 updates them to as built):
- **R87:** a level curve read as advice. Mitigations: FR-MA73 and SC-MA6.
- **R88:** an early mark answering the wrong week. Mitigations: the FR-MA40 subtitle and undo.
- **R89:** the reminder migration leaving stale 1.9.6 alarms (a „אחר כך“ snooze in flight). Mitigation: plan §5.5 re-plans everything on first start of 1.9.7.
- **R90:** the supply count drifting. Mitigation: it is derived, plus the manual correction.

## 8. Assumed (the builder logs each in `ops/questions.md` as "assumed, to confirm" and asks in the end-of-build round)
1. The evening notice posts silently inside quiet hours (FR-MA51). The alternative: drop it inside quiet hours.
2. The follow-up's 22:00 cap is a fixed local time, not the quiet-hours start (FR-MA56).
3. The daily-pill supply line appears at 14 days left, with no notification (FR-MA63, FR-MA65).
4. The hunger line compares with his first 7 answered days, not with the module's start date (FR-MA83).
5. The More tile shows the week ring only for a weekly hero (FR-MA02).
6. Several curve-eligible medications: the chart shows the first by `sortOrder`, with a chip to switch (plan §6).
7. Module notifications stay off a paired watch (`setLocalOnly`, A-20). The alternative is to bridge the public version only.
8. No medication line in the global What's new; a one-time line in the area instead (A-2).

## 9. Clarifications (owner, 2026-12-10)
The full record is in [owner-answers.md](./owner-answers.md).

- **Before research:**
  - both a weekly injection and a daily pill;
  - the four jobs;
  - the nearest-week rule;
  - the evening-before reminder;
  - a full area;
  - its own colour.
- **Round 1:**
  - berry;
  - „השבוע“ on top;
  - the level curve, labelled as an estimate;
  - short cards.
- **Round 2:**
  - estimated mg with guardrails (D-120);
  - help only on „קשה לי היום“;
  - 3 actions and one follow-up;
  - an optional hunger 0–10.
- **Round 3:**
  - no medication on home;
  - one hero, others as rows;
  - „אחר כך“ = silence until the follow-up;
  - unmarked until the evening before the next.
- **Round 4:**
  - evening 20:00, changeable;
  - a dose change counts from the next mark;
  - supply yes;
  - hunger in the area only.
- **Round 5:**
  - supply = an area line at 2 plus a line in the evening notice at 1;
  - 1.8 chips inside „קשה לי היום“ and the dots become a dated table;
  - tasks and summary in Tools, with no offers.
- **Screens review:**
  - the minus on the left;
  - a centred ring;
  - a site grid, no body figure.
- **Round 6:**
  - the More tile = live state, no name;
  - notifications with the medication name (lock screen still private);
  - „קניתי עט“ adds to what is left;
  - version 1.9.7;
  - protein-first and low-intake move from Today into the area.

## Amendments
**Binding; they win over every section above.** A-1…A-22 come from the architect's pre-build Goldfish review (`docs/reviews/2026-12-10_016-goldfish-review.md`, G0-01…G0-22, all accepted on 2026-12-10). The builder's own T720 STEP 0 continues from A-23.

- **A-1 (G0-01, privacy):** MED change groups show in the change bar only while `MedDest`, `MedToolsDest` or one of their sheets is on screen. Everywhere else `ChangeGroups.bar` and `barCount` skip `Area.MED` as if the module were off. „שינויים“ opened from any other place excludes MED; only the area's 🕒 lists them. A MED sentence never carries a name outside the area. SC-MA1 adds: mark in the area, go back to Today → no change bar and no medication text in Today's tree. FR-MA122's sentence "Journal labels for MED stay masked (`ChangeWriter.kt:328`)" is void: names in the journal are device-only, and `deleteAll` purges them (`deleteMedGroups`).
- **A-2 (G0-02):** More module content leaves the rest of the app.
  - **The fluids line** (`ModuleEntry.FLUIDS_LINE`, `LocalFluidsLine`) leaves Today's water sheet (`TodayScreen.kt:466-470`, `WaterCard.kt`) and the Water area (`AreaScreens.kt:185-199`). It shows only in the feel sheet (FR-MA85).
  - **The first-meal protein hint** (`med_protein_first`, `TodayHero.kt:131-139`) moves into „קשה לי היום“ as the line above the protein-gap chips, with the same rule.
  - **The global What's new** (`WhatsNew.kt:116-120`) carries no medication line. The area shows a one-time line on its first 1.9.7 open: „האזור התחדש: מה שחשוב השבוע למעלה, השאר בכלים.“, dismissible. This is assumed #8.
  - screen-map rows 38 (the fluids line) and 39 (the first-meal hint). SC-MA1 adds the water sheet and the Water area with a vomiting symptom logged today.
- **A-3 (G0-03, the hero):**
  - **The order** is LATE > DUE > EVE > EARLY > TAKEN > SKIPPED > BETWEEN.
  - **EARLY(n)** = n TAKEN, takenAt < the start of DUE(n), now < the end of dueDate(n)'s logical day.
  - **TAKEN(n)** = n TAKEN, takenAt ≥ the start of DUE(n), takenAt in today's logical day.
  - **A due "can ask"** when it is open, not in an off range, and now < eveAt(next(it)). An older open due is UNMARKED: History only, never a hero and never a mark target.
  - **BETWEEN's n and the FR-MA40 early target** = the first open due with due(n) > now.
  - **k** = the days since the previous **scheduled** due's date + 1, clamped to 1…7. It is schedule-based, not mark-based, and is not shown before the first scheduled due on or after `startDay`.
  - **Only as-needed medications:** the hero is the as-needed row in hero size („רשום מנה“ + the last time).
  - **All ended:** FR-MA35 with the line „הטיפולים הסתיימו“ and „הוסף תרופה“.
  - **Tests:** an early mark Wed 21:00 → EARLY through Thursday; a three-week-old unmarked due is never the target.
- **A-4 (G0-04, night doses):**
  - **dueDate(n)** = the due's calendar date (`DueDose.date`).
  - **eveAt(n)** = dueDate(n) − 1 day at eveMin, in the zone (DST-safe like `calendarAt`). If that is ≥ due(n) − 60 min, eveAt = due(n) − 60 min.
  - **DUE(n)** starts at min(the start of the logical day containing due(n), due(n) − 60 min), never before eveAt(n).
  - **The DUE/EVE kicker** names dueDate's weekday. When due(n) is before 04:00 local, „היום“/„מחר“ read „הלילה“ (keys `medx_due_kick_night` „הלילה, {time}“ / "Tonight, {time}").
  - **F91 G1** states dayStartHour = 4 and DUE from Thu 04:00. **New F91 E5:** weekly Thursday 01:30 with dayStartHour 4 → EVE Wed 20:00–00:30, DUE from 00:30, kicker „הלילה“.
- **A-5 (G0-05, a schedule change after a mark):** a weekday, time or schedule change starts the new plan at the first due strictly after both the latest answered due (TAKEN or SKIPPED) and now. A new-plan due on or before the latest answered due's date + 6 days is not created. Before saving, the form shows „המנה של השבוע כבר סומנה. היום החדש מתחיל מ{day} {date}.“ **New F91 E6:** an early mark on Tuesday, then the weekday → Wednesday: no DUE and no DOSE this week; the first new due is next Wednesday. F55 E1 stays green.
- **A-6 (G0-06, journal reverts):** a journal revert of a `medication` row goes through `MedicationRepository.reactivatedSlots` (the A-20 rules: lowest free slot; with 5 active it is refused with „כבר יש 5 תרופות פעילות“). A revert of a `schedule`, `weekday` or `timeMin` change is refused once any dose row of that medication was written after it, with the change bar's "changed since" sentence. Tests cover the three cases.
- **A-7 (G0-07, safety):** the „מתי לפנות לעזרה“ card keeps **every** 1.8 `med_help_*` item and both tiers („מיד — חירום“, „בהקדם — לרופא“), including:
  - the conditional low-sugar line;
  - „כל תסמין שמדאיג אותך“;
  - the fast heartbeat in the allergy line;
  - the footer and the sources.
  
  Copy §H may reword an item, never remove one. The `med_help_*` keys are reused. Spec §6's "Low-blood-sugar content" line is void (the conditional 1.8 line stays). A test checks every 1.8 `med_help_*` key is reachable from ⋮ „מתי לפנות לעזרה“.
- **A-8 (G0-08, journal plumbing):**
  - `MEDICATION` and `MED_HUNGER` join `JournalTables.ALL` **and** `MED`.
  - `deleteMedGroups` covers all five tables.
  - Add `MedPart.MEDICATION`, `HUNGER` and `SUPPLY`, plus summary fields `takenAt` and `site` for DOSE, so `ChangeSentence` renders the copy §C/§F/§H bar lines (the `medx_bar_*` texts are its templates).
  - The area's one undo path is the journal revert (the bar, 🕒). `MedUndo.Rows` stays only for the notification fallback. T723's undo tests assert the journal revert.
- **A-9 (G0-09, data touch points):**
  - `med_hunger` joins `MedTables.ALL` (and so `BackupScheduler.TABLES`), `BackupData.forScope(REPO)` (`medHunger = emptyList()`), `liveModuleRows`, `records()`, `sorted()`, `readAll()` and the restore `tables` list (`module = true`).
  - `BACKUP_SCHEMA` becomes 7.
  - `deleteAll` tombstones `med_hunger` rows with `value = 0` and nulls `doseMg`, `ingredient`, `supplyPerPack`, `supplyCount`, `supplySetAt` and `med_dose.doseMg`.
  - `F46PrivacyTest` asserts each. A REPO maxStamp test: a hunger save makes no repo snapshot due.
- **A-10 (G0-10):** no follow-up when its local time is ≥ 22:00 **or** < the quiet-hours end (07:00 when quiet hours are off). Tests: due 23:00 and due 00:30 → no FOLLOW, with quiet hours on and off.
- **A-11 (G0-11, reminder mechanics):**
  - Add `AlarmChannel.MED_EVE(NotificationKind.MEDICATION_EVE, ttl 120)` to `MedAlarmPlanner.channels`. It is not in `RESTING_DROPS`, `TRAVEL_DROPS` or the intensity scaling (as D-82).
  - **Upgrade and restore:** clear every `AlarmChannel.MED_DOSE` snooze from the alarm ledger. `inputs()` stops passing a MED_DOSE snooze, and `fireDose` ignores `snoozeExtra`. Then cancel the notification ids and re-plan.
  - `ModuleState`'s dose observer cancels any posted DOSE, FOLLOW or EVE notification whose due now has a row, whatever wrote it (FR-MA57).
  - `ACTION_OPEN_SETTINGS` with `MEDICATION` + a trusted `EXTRA_MED_SUMMARY` → `openArea(TOOLS_SUMMARY)`.
  - F92 R1 seeds the ledger snooze, not an id.
- **A-12 (G0-12):** one PendingIntent request code per target: 8300 the area, 8301 Tools › summary, 8302 Tools › tasks. `NotificationIdsTest` asserts they are distinct, and that a task notification leaves the dose notification's target unchanged.
- **A-13 (G0-13, accumulation):**
  - The level How sheet adds „למה המספר יכול להיות גדול מהמנה: כל זריקה עוד לא התפרקה כשמגיעה הבאה, אז הכמויות מצטברות. זה צפוי, ולא אומר כלום על מינון.“ / "Why it can be above your dose: each injection hasn't cleared when the next arrives, so amounts add up. That's expected and says nothing about dosing."
  - `docs/medication-method.md` §2 documents the accumulation factor.
  - `DoseLevel` goldens include 8 weekly doses (steady state).
  - The readout never sits in the same row as the dose text.
- **A-14 (G0-14, copy vs banned words):**
  - en "after a missed dose" → "if a dose was not taken" (all three places).
  - he HowSheet: „ומה לעשות אם מנה לא נלקחה“.
  - „חובה“ is matched as a whole word not preceded by „לא “.
  - The en red-flag line ends "get help right away · call your local emergency number". The dial chip shows only in the he locale.
- **A-15 (G0-15, text by form, not by schedule):**
  - **INJECTION:** „הזריקה“, „סימון הזריקה“, the site grid, „עט“; a daily injection says „הגיע הזמן לזריקה“.
  - **PILL:** „הכדור“, „כדורים“, „חבילה“.
  - **OTHER:** „המנה“, „מנות“, no site. Add `medx_*_dose` variants.
  - **FR-MA31:** the row sheet has the site grid for an INJECTION.
  - **FR-MA92:** the site card only for an INJECTION.
  - **Cards 3–4 and „זה בדרך כלל עובר“** show only when the ingredient is tirzepatide or semaglutide.
- **A-16 (G0-16, real signatures):**
  - `DoseMark` gains `takenAt: Long?`, `doseMg: Double?` and `site`, with defaults.
  - `answerDue` returns `DoseWrite.AlreadyMarked`.
  - `DoseSchedule.calendarAt` and `FirstDose.WEEK_BACK_DAYS` become `internal` or public.
  - `AreaHeader` gains `menu: (@Composable () -> Unit)?`.
  - `KalilChart` gains `customFrom: LocalDate?` (null = the range chips) and `readout: (@Composable () -> Unit)?` (null = the topic readout). The 015 goldens stay byte-identical.
  - `Ingredient` lives only in `MedEnums.kt`.
- **A-17 (G0-17, the amount at the mark):**
  - A mark snapshots the `DoseChanges` entry in effect on the due's date (`fromDay ≤ dueDate`), not the current values. FR-MA106's "from the next mark" means marks for dues on or after the change day.
  - The picker's earliest time is the later of (target due − 6 days) and (the previous due's `takenAt`, or its due when unanswered) + 1 min.
- **A-18 (G0-18, QA):**
  - Re-run F46–F56.
  - Add F91 E5, F91 E6 and F92 E5 (a zone change Israel → London between EVE and DOSE: one DOSE at 10:00 London time, no double post).
  - Plan §3.1 uses `ZoneRules` transitions, not literal dates (Israel spring 2026 = 27.3).
  - SC-MA3: "another site: 3 taps; another time and site: 4".
  - Plan §8 notifications = Robolectric content assertions, not screenshots.
  - F95 B1 is about hunger only (symptom chips save on tap, as 1.8).
  - The notification tests are named `F92NotificationsTest` and `F92NotificationTapTest` (as built; drift D16-07).
  - Macrobenchmark cases are [D] on the owner's phone.
- **A-19 (G0-19, berry vs Movement):** T730a measures contrast **and** the distance to the other five areas: the container hue must be ≥ 20° from Movement's, checked on the More tile row in light and dark. If it fails, the berry container moves toward violet (e.g. light `#F1DDF0`, dark `#33193A`), logged in design-system §T. The accent stays `#A23670`.
- **A-20 (G0-20, a watch):** module notifications use `setLocalOnly(true)`, so a paired watch gets none. This is assumed #7; the alternative is to bridge the public version only.
- **A-21 (G0-21, small fixes):**
  - **References and thresholds:**
    - FR-MA02's states come from FR-MA20 and FR-MA30 (not FR-MA22).
    - FR-MA53 = the DOSE notification is cancelled and replaced by the ANSWER notification (as built), not updated in place.
    - FR-MA90's line sits at position 5 of FR-MA11.
    - The ring stacks under the text at ≥ 150 % font (FR-MA112 aligned).
  - **New copy keys:**
    - `medx_tile_eve` „מחר · {time}“; `medx_tile_daily_skipped` „היום לא נלקח“; EARLY and TAKEN tiles use „נלקח ✓“.
    - The ⋮ items reuse the 1.8 keys where they exist, otherwise `medx_menu_*`.
    - The level TalkBack summary `medx_level_a11y`.
    - The backfill „כן“ / „לא“.
    - Tools › Reminders labels.
    - The hint dismiss „הבנתי“.
    - The History schedule line `medx_hist_schedule` „מ-{date}: {day} {time}“.
  - **The hunger line (FR-MA83):** the base is the first Sun–Sat week with ≥ 3 answers. It shows from the second such week, when this week has ≥ 3.
  - **The ring stagger** uses a local 40 ms × index (0–6), not `staggerDelay` (capped at 6).
  - **Commit names:** gaps and code-facts both mean `main` @ 1b2624e (the same 1.9.6 code).
  - **Tools › Reminders** shows the times with „שנה“ → the form (P11: the time lives in the form only).
- **A-22 (G0-22, task size and order):**
  - T730 splits into T730a (`AreaRoles.med` + the tile), T730b (hero + ring + rows + pill) and T730c (the morph + the bar sentences of A-8).
  - T734 splits into T734a (Tools + History/Sites/Symptoms/Hunger), T734b (Tasks/Summary/My medications/Reminders), T734c (the form) and T734d (the removals, last).
  - „Settings keeps only the switch“ moves from T729 to T734d.
  - The What's new change of A-2 goes into T733.

### Builder STEP 0 (T720, 2026-12-10) — A-23…A-36
From the builder's fresh-context Goldfish pass (`docs/reviews/2026-12-10_016-builder-goldfish.md`, G1-01…G1-14) and the label re-read (`docs/medication-method.md` §3, §5). Builders never wait: each takes the recommended option; the medication-safety ones (A-25, A-26) take the safer one. All are logged in `ops/questions.md`.

- **A-23 (G1-01, schedule timeline):** `MedWeek`, `MedReminderPlan` and History read dues through the schedule timeline (`ScheduleTimeline` rows in `doseChangesJson`), never through the current plan alone. A-5's start is computed **once, at save time**, and stored as the new `ScheduleChange.fromDay` (the first new-plan due date strictly after both now and the latest answered due + 6 days); an undo or a History edit never makes dues appear or vanish after the fact. When next(p) does not exist (an ended medication), p can ask until dueDate(p) + 6 days at eveMin.
- **A-24 (G1-02, night doses, amends A-4):** DUE(n) starts at min(dueDate(n) at dayStartHour, due(n) − 60 min), never before eveAt(n). A Thursday 01:30 dose: EVE Wed 20:00–Thu 00:30, DUE from 00:30 (F91 E5 holds). The evening notice title uses „הלילה“ when due(n) is before 04:00 (`medx_n_eve_title_night`).
- **A-25 (G1-03, safety — stale notifications):** DOSE and FOLLOW carry `setTimeoutAfter` until the dose can no longer be marked (eveAt(next) for weekly; the next DUE start for daily). Posting DOSE(n) cancels the evening notice for the same dose. „נלקח“ / „לא לקחתי“ from a notification first check `MedWeek.canMark` for that due; if it can't be marked any more, they write nothing and open the area. New test F92 E7.
- **A-26 (G1-04, safety — a dose right after a late mark):** when the previous dose's TAKEN mark is later than its due's logical day, the DUE hero adds the fact line „הקודמת נרשמה {day} {time}“ (`medx_prev_late`) and his instructions box (FR-MA21), and the pill becomes „לקחתי…“ (opens the sheet, not a one-tap mark). The DOSE notification text adds the same fact. No threshold, no advice — only the recorded fact. An early mark more than one day before its due shows „התזכורת של {day} {date} לא תצלצל.“ in the sheet before „סיום“ (`medx_mark_early_note`).
- **A-27 (G1-05, daily):** daily medications have no eveAt. A daily dose can be marked until the next DUE starts; LATE ends there.
- **A-28 (G1-06, correcting History):** a journaled `correctDose(id, status, takenAt?, site?)`: TAKEN ↔ SKIPPED (SKIPPED clears the time and site); a site only for an injection; the time within the A-17 floor and never in the future; it never moves the schedule. An unmarked due goes through `answerDue`. Tests: F96 G2 + a status flip and its undo.
- **A-29 (G1-07, the first mg):** an mg number saved with an unchanged dose text also sets mg on every dose-text entry with that text (same save), so a late mark for an earlier due snapshots it too. FR-MA105's backfill question still asks about past marks.
- **A-30 (G1-08, an ingredient change):** a dose-text entry carries the ingredient in effect (`{fromDay, text, mg, ing}`); the level model counts only marks whose entry's ingredient equals the current one, and the How sheet says „מאז {date}“ when older marks were left out.
- **A-31 (G1-09, the hero moves with the clock):** `HeroState.nextChangeAt` = the next state boundary. The area and the More tile re-evaluate then, and on resume (the clock, zone and day start are read again). Tests use a fake clock.
- **A-32 (G1-10, reading marks):** the area reads all live dose rows of the module (small data), never a 120-day window.
- **A-33 (G1-11, docs follow the Amendments):** k after a Thursday dose marked Saturday is 3 (A-3, schedule-based): F91 E2's „k = 1“ is void. `AlreadyAnswered` = `DoseWrite.AlreadyMarked` (A-16). The 22:00 rule is "≥ 22:00 → none" (A-10). Test names follow A-18.
- **A-34 (G1-12, privacy):** the medication method text and sources appear only in the area's „איך חישבתי“ sheets and ⋮ „על הליווי“. The global „על קליל“ / „איך קליל מחשב“ get nothing; `MedicationMethodTest` checks `:core` constants against `docs/medication-method.md` only.
- **A-35 (G1-13):** the feel sheet's today lines show „/ {target}“ only when targets are shown (life mode) and a target exists; otherwise only the amount.
- **A-36 (G1-14, small fixes):**
  - supply copy counts only (FR-MA66): `medx_supply_1` „נשארה מנה אחת בעט“ / "One dose left in the pen"; `medx_supply_0` „העט נגמר“ / "The pen is empty";
  - `medx_early_line` „התזכורת של {day} לא תצלצל. בקליל היום הקבוע עדיין {day}.“ / "The {day} reminder won't ring. In Kalil your usual day is still {day}.";
  - FR-MA21 „פתח את העלון“ = the leaflet link only (there is no file column);
  - the dose notification keeps his instructions in the expanded text (unlocked only, as 1.9.6; screen-map row 30);
  - an as-needed medication's supply line shows at ≤ 2 left;
  - the evening notice's supply line is computed when it fires.
- **A-37 (labels):** the label re-read (2026-12-10) gives semaglutide's half-life as "approximately 1 week": `DoseLevel` uses **168 h**, not 165 h (FR-MA71's table; `docs/medication-method.md` §3). Tirzepatide stays 120 h (Mounjaro "approximately 5 days"; Zepbound says 5–6 days, noted). F, Tmax ranges and steady state match.
- **A-38 (owner's phone check, 2026-12-11, 1.9.8 T737; medication safety → the safer option):** the site saved is
  always one he saw. (1) In DUE, for an **injection**, „סימנתי שלקחתי“ (and a row's circle) opens the mark sheet with
  the suggested site selected; „סיום“ saves (2 taps; another site stays 3). A pill or other form still marks in one tap.
  Amends FR-MA43 and SC-MA3 ("marking … 1 tap" becomes 2 for an injection). (2) The dose notification's „נלקח“ names
  the site it records („נלקח · בטן ימין“). (3) A History correction of a taken dose opens on its own time and site
  (never the due time or the rotation's next site), and its button says „שנה שעה או מקום“ („שנה שעה“ for a pill).
  (4) The hero's site chip opens Tools › History. (5) Undoing a mark says „הסימון בוטל“. BUG-207…BUG-210.
- **A-39 (owner's History, 2026-12-11, 1.9.8 T738; two Thursday entries „נלקח“ 10:00 and „נוספת“ 12:57):** (1) History
  deletes an extra entry: its edit sheet adds „מחק את הרישום“ (only for an unscheduled „נוספת“ entry; a scheduled dose
  is still answered or re-timed, never deleted). The delete is a tombstone through the change journal, the bar says
  „הרישום נמחק“ and Undo says „הרישום הוחזר“. (2) The extra-dose sheet of a weekly medication whose dose was marked taken
  in the last six days says „המנה של השבוע כבר נרשמה: <day> <time>“ before „סיום“ — the fact only, never refused and
  never advice (D-80). BUG-211, BUG-212.
- **A-40 (owner, 2026-12-11, 1.9.8 T739; amends 014 FR-V10):** the floating nav shows every tab's **icon above its
  name**, as the 1.9.3 bar did (the owner: „היה לך גרסה עם אייקונים כזה יפה“); the selected tab keeps its
  `primaryContainer` pill and bold name. Progress uses a bar-chart icon (not a line: the auto-mirrored line read as
  falling in Hebrew, and charts keep today on the right, R-02). Font scale ≥ 1.5 is unchanged (unselected icon-only,
  names in semantics, never ellipsized). The pill stays 64 dp; nothing else in the frame moves.
