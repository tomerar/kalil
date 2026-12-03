# Feature spec: optional medication support (009) → v1.8.0

**Status**: Approved (owner answered 2026-12-03) — owner decisions 1–5 and NC-1…NC-8 recorded (Clarifications, all
(a)); STEP 0 Goldfish amendments A-1…A-15 (tasks.md) folded in; built in T560–T575 · **Created**: 2026-12-03 · **Release**: v1.8.0 · **Schema 4 → 5 (additive: new tables only) · backup
formatVersion 3 → 4**

**Inputs**:
- [research.md](./research.md): companion apps (§1), leaflet facts (§2), lean mass and protein (§3), hydration and
  low intake (§4), walking minutes (§5), privacy paths (§6), recommendations (§7), don'ts (§8).
- [gaps.md](./gaps.md): G-1…G-15 with file:line evidence, and the G → FR map.

**Numbering note.** 002 already uses `FR-D01…D13` and `SC-D1…D6`; to keep every id unique in code comments and test
names, 009 uses **`FR-RX`** and **`SC-RX`** ("Rx" = prescribed).

**Privacy note.** This spec is generic ("a user on a GLP-1 medication"). No personal medical detail of the owner —
medication, dose, doctor, condition or measurement — is written in the repo, in tests, fixtures or screenshots.
Fixtures use invented names („תרופה לדוגמה“ / "Example medication") and invented doses („כפי שנרשם“ / "as prescribed").

## Why
A growing share of people losing weight do it with a prescribed GLP-1/GIP medication (weekly injections, and since
2025–2026 daily pills). They still need what Kalil does — logging, protein, water, movement, kindness — plus a few
things only they need: a dose log and reminder, side effects and when to get help, eating enough when appetite is
low, and something useful to bring to the doctor or dietitian. The leading apps (MyFitnessPal, Noom, WW) add this as
an **opt-in** module inside a normal app (research §1). Kalil must stay a normal weight-loss app for anyone (owner
decision 1), keep medication data on the phone (decision 3), and never touch a dose (decision 4).

## Principle (adds to P1–P12)
**P13 Optional by default.**
- A module that only some users need is **off by default and invisible when off**: no card, chip, row, notification,
  hint, What's-new line or empty state mentions it — only its switch in Settings › מתקדם › „מודולים נוספים“.
- Turning it **on** is remembered (backed up, survives reinstall and restore).
- Turning it **off** hides everything and stops its notifications, but **never deletes** its data; turning it on again
  shows everything as it was. Deleting the data is a separate, explicit action.
- A module never changes the behaviour of the general app for a user who hasn't turned it on (tests compare the
  module-off app with 1.7.0 behaviour).

Goes into design-system §O with D-78.

## Scope
**In:** the module switch and P13 (M1), medications and the dose log with reminders, site rotation and the
missed-dose pointer (M2), protein first and low-intake days (M3), side effects and the "when to get help" card (M4),
walking minutes with a gradual goal (M5, place per NC-2), the visit summary as text/PDF (M6), privacy and data (M7,
schema 5, backup format 4), medical tasks (M8), copy rules, tap budgets, he/en, a11y, QA flows F46–F52.

**Out (→ later or never):** any dose computation, titration schedule, missed-dose calculator or drug-level model
(**never**, owner decision 4); a built-in drug database with doses (never); Health Connect exercise sessions (later,
only if M-WALK shows cadence minutes under-count); medication on widgets, Wear OS or the lock screen (never in 1.8);
sending anything to a doctor's system (no backend, Constitution III); body-composition tracking (DXA, waist) (1.9+);
any Claude feature about medication (never, owner decision 3).

## User stories
- **US-RX1 (P1):** I turn on "Medication support" in Settings, type my medication's name, choose "weekly, Thursday
  18:00" (or "daily 08:00"), type the dose as my doctor prescribed it, and I'm done in under a minute.
- **US-RX2 (P1):** on dose day a notification and a Today card remind me; one tap says "taken". For an injection,
  Kalil suggests the next site; I can pick another.
- **US-RX3 (P1):** if I didn't mark a dose, Kalil asks gently whether I took it and reminds me that the leaflet has a
  rule for a missed dose — it never tells me what to do.
- **US-RX4 (P1):** when I feel nausea or constipation I tap a chip and a severity; when something serious happens I
  see clearly when to call a doctor or emergency services.
- **US-RX5 (P2):** when my protein is behind, Kalil suggests a few of *my own* high-protein foods; on a day I eat very
  little it says something kind and practical, never "well done".
- **US-RX6 (P2):** before a visit I open "Summary for my visit" and share a clear page (text or PDF) with weight,
  protein, water, walking, doses and side effects.
- **US-RX7 (P2):** I see my walking minutes this week against a goal that grows gradually toward 150.
- **US-RX8 (P3):** I keep a short list of medical tasks (blood test, dietitian, follow-up, renewal) with dates and a
  reminder.
- **US-RX9 (P1):** when I turn the module off, nothing about medication is visible anywhere; when I turn it on again,
  everything is back.

## Functional requirements

### M1 The module and P13 (G-1)
- **FR-RX01 — Off by default.** A fresh install, a 1.7 upgrade and a restore of a ≤ format-3 backup start with the
  module off. Off = no Today card, no hub place, no notification channel posts, no What's-new line, no onboarding step,
  no empty state, no search hit, no mention in Help. Every 009 entry point is one `ModuleEntry` and asks
  `ModuleGate.visible`; one test proves each is asked in the code and the rendered tests prove each hidden (T575, D9-01).
- **FR-RX02 — The switch.** Settings › מתקדם › a new section **„מודולים נוספים“ / "Optional modules"** with one row per
  module (one today): title (NC-1), one line „למי שמקבל טיפול תרופתי לירידה במשקל — כבוי“ / "For people on a prescribed
  weight-loss medication — off", and a switch. On → the hub gains a place **`SettingsPlace.MEDICATION`** (after
  „יעד“) and Today may show the module's card (FR-RX12). Its deep link `SettingsSection.MEDICATION` resolves only
  while on (off → Settings › מתקדם, the switch highlighted).
- **FR-RX03 — First time on.** The switch opens a short setup (one screen, scrolls at 200 %):
  1. a plain statement: „קליל עוזר לך לעקוב — הוא לא נותן הוראות על התרופה. את המינון והשינויים קובע הרופא.“ /
     "Kalil helps you keep track — it never gives instructions about your medication. Your doctor decides the dose and
     any change." with one button „הבנתי“;
  2. the medication form (FR-RX10); „דלג בינתיים“ keeps the module on with no medication (the card says „הוסף תרופה“).
  The statement is shown once (stored in the module row, FR-RX08), and again from the module's ⋮ › „על הליווי“.
- **FR-RX04 — Off.** Turning off (switch or the module's ⋮ › „כבה“) writes `enabled = false`, cancels every module
  alarm and notification (`AlarmCoordinator.recompute()`), hides every entry point, and shows the snackbar
  „הליווי הוסתר — הנתונים נשמרו · בטל“ / "Hidden — your data is kept · Undo" (P9; no confirm).
- **FR-RX05 — On again.** Restores everything as it was (medications, logs, tasks, goals); alarms re-arm from saved
  state; doses that fell due while off are **not** back-filled as missed — the missed-dose card (FR-RX18) is not shown
  for doses due while the module was off (the module never asks about time it wasn't watching).
- **FR-RX06 — Delete medication data.** The module's ⋮ › „מחק את נתוני הליווי“ → a two-step confirm („הנתונים
  יימחקו מהטלפון ומהגיבויים הבאים. גיבויים ועותקי ביטחון קודמים עדיין מכילים אותם.“ / "Deleted from the phone and from
  future backups. Earlier backups and safety copies still contain them." + typing nothing, a second red button „מחק“;
  A-8). It soft-deletes every module row as tombstones with their text fields blanked (Constitution I merge rules,
  A-8) and turns the module off. It is the only path that removes
  module data; it is not offered by the switch.
- **FR-RX07 — Never outside Kalil's own screens.** Not in widgets, the quick-settings tile, the launcher shortcuts,
  `TodayRules.nextAction` (so not in widgets, G-7), Weekly Story cards, the weekly summary, the Claude export, the
  shareable diagnostics, crash logs or the "+" sheet. The Today card is a separate card, not a NextAction.
- **FR-RX08 — Where "on" lives.** A singleton Room row `med_settings` (`enabled`, `enabledAt`, `introSeenAt`,
  `lastSummaryTo` (FR-RX44), `summaryOffers` — the offers already made, `week4` and `task:<id>` (FR-RX46) —
  and `offRangesJson` (A-10)) — **not** `PortableSettings`, so the exporter drops it with
  the other module tables (FR-RX52) and a reinstall + folder restore brings it back. Last-writer-wins on merge like
  every row.

### M2 Medications and doses (G-2, G-3)
- **FR-RX10 — A medication.** Fields, all typed or picked by the user:
  - **name** (required, ≤ 60 chars; optional suggestions per NC-4, free text always allowed);
  - **form**: „זריקה“ / "Injection" · „כדור“ / "Pill" · „אחר“ / "Other";
  - **schedule**: „פעם בשבוע“ (weekday + time) · „כל יום“ (time) · „ללא תזכורת“ (log only). No other shape and no
    built-in schedule per product;
  - **dose as prescribed** (required free text ≤ 40 chars, e.g. what the label or doctor says; placeholder
    „כפי שהרופא רשם“ / "As your doctor prescribed"). Kalil never parses, validates, compares or suggests it;
  - **instructions as prescribed** (optional free text ≤ 120, shown in the reminder, e.g. what the leaflet says about
    food);
  - **leaflet link** (optional URL, opened in the browser from the missed-dose card and the care card);
  - **start day** (default today) — used only for "week N" and the week-4 summary offer;
  - **sites** (injections only): six sites; abdomen R/L and thigh R/L on by default, arm R/L present but off with the
    line „זרוע — לפי העלון, כשמישהו אחר מזריק“ (A-12); each can be turned on or off.
  - Several medications are allowed (each its own schedule), up to 5; a medication can be „הסתיים“ (ended, kept in
    history) instead of deleted.
- **FR-RX11 — Changing the dose.** Editing the dose text asks nothing (P9) and records a **dose change** on the
  medication's timeline („מ-12.11: <new text>“) with Undo. Every dose log stores the dose text as it was when logged,
  so history and the summary never rewrite the past.
- **FR-RX12 — The Today card „התרופה שלי“** (placement per NC-8; default (a)): shown when a scheduled dose is due today
  (from 00:00 of the logical day) and not marked, or a dose is unmarked from an earlier day (FR-RX18). Content:
  „היום · 18:00 · <name>“ (name bidi-isolated), the button **„נלקח“** / "Taken", and for injections the suggested
  site chip „בטן ימין“ (tap → the six sites in a row; the chosen one is saved with the log). After „נלקח“: the card
  collapses to „נלקח 18:04 · הבא: חמישי · בטל“ for the rest of the day, then collapses to its one-line
  form. A daily pill: the same card, without sites. With no medication yet: „הוסף תרופה“. On every other day the module
  is on, the card shows in its collapsed one-line form („הבא: חמישי · איך אתה מרגיש?“, ⋮ › „מתי לפנות לעזרה“; A-11).
- **FR-RX13 — The dose log.** `med_dose` rows: medication, logical day, the due time it answers (null for an
  unscheduled log), taken-at (default now; editable from the medication screen's history: a taken row opens an edit
  sheet with the day (that day or the day before), a time (never in the future) and an optional note ≤ 200, with Undo),
  status `TAKEN | SKIPPED`, the dose text snapshot, the site (injections), an optional note. Scheduled id
  `dose-<medicationId>-<dueLocalDate>` (A-2). One writer
  (`MedicationRepository`), idempotent by id (SM-F-05 pattern), Undo for every write (P9). A due dose is answered by
  at most one row: a second „נלקח“ for the same due time is refused with „כבר סומן ב-18:04“ (prevents a double log
  turning into a double dose — R52). An extra unscheduled log is possible only from the medication screen's ⋮ ›
  „רשום מנה נוספת“ with the line „רק אם הרופא הורה כך“.
- **FR-RX14 — The reminder.** Channel **`medication`** (new id, name „תזכורות אישיות“ / "Personal reminders", importance
  High; it exists while the module is on and is deleted when it is off, A-5) and `NotificationKind.MEDICATION`,
  `AlarmChannel.MED_DOSE` (TTL 180 min; one alarm per channel for the earliest due, the fire posts every dose due at
  that minute plus a „אחר כך“ that came due, A-3). One notification at the due time:
  title „🗓️ הגיע הזמן לתרופה“ / "Time for your medication"; body „<name> · <dose text>“ + the instructions line if set;
  actions **„נלקח“** (writes the log, the suggested site for injections, then shows „נרשם · בטל“ for 10 min — the
  `answerMeal` pattern) · **„אחר כך“** (30 min, at most 3 times) · tap → the Today card.
- **FR-RX15 — One follow-up.** If the due dose is still unmarked 2 h after the due time (and no „אחר כך“ for it ends
  at or after that time), one more notification „עוד לא סומן — לקחת את <name>?“ with „נלקח“ · „לא עכשיו“. Never a third. Re-checked at fire. Inside quiet hours the follow-up is dropped (the card covers
  it; A-4).
- **FR-RX16 — Lock screen.** Every module notification is `VISIBILITY_PRIVATE` with a public version „תזכורת מקליל“ /
  "Reminder from Kalil" (no name, no dose). The `medication` channel's lock-screen setting is left to the user.
- **FR-RX17 — Life modes, quiet hours, intensity** (NC-7; default (a)): a dose reminder rings at the time the user
  chose, in every life mode (Sick, Travel, Break) and inside quiet hours — it is his prescribed schedule, not a
  coaching nudge. Intensity (DR-02) never changes it. Setting a time inside quiet hours shows the line „השעה בתוך שעות
  השקט — התזכורת תצלצל בכל זאת“. Medical-task reminders (FR-RX61) follow quiet hours (planned at quiet end; a late fire
  inside quiet hours is re-armed to quiet end, never dropped) and are not dropped by life modes. Module notifications don't count toward any other budget (Claude's per-hour limit, D-74's
  evening rule).
- **FR-RX18 — A dose that wasn't marked** ("missed" is never written on screen). From 4 h after the due time until the
  next due time (weekly) or until the end of the logical day (daily), the Today card reads: „<name> מחמישי עוד לא
  סומן“ with **„לקחתי“** (asks the time: „היום · אתמול · שעה אחרת“, default the due time) · **„לא לקחתי“** (writes
  SKIPPED) · and the line **„בעלון התרופה יש הנחיה למקרה שמנה נשכחה — פעל לפיה או שאל את הרוקח/הרופא.“** /
  "Your medicine's leaflet says what to do if a dose is forgotten — follow it, or ask your pharmacist or doctor." with
  „פתח את העלון“ when a leaflet link is saved. Kalil computes nothing (no "you can still take it", no hours left, no
  next-dose change). After the window the card disappears; the dose stays unanswered in history („לא סומן“).
- **FR-RX19 — Site rotation suggestion.** `SiteRotation.next(history, enabledSites)` (pure `:core`): the enabled site
  with the oldest last use (never used = oldest; ties in the fixed order abdomen R, abdomen L, thigh R, thigh L, arm R,
  arm L). Shown as a suggestion; any site can be chosen; turning a site off removes it from suggestions only. Copy:
  „מוצע: בטן ימין (פעם אחרונה לפני 3 שבועות)“. The medication screen shows the last 8 sites as a list (no body
  diagram in 1.8).

### M3 Protein first and low-intake days (G-9, G-10)
- **FR-RX20 — Protein first.** With the module on, Today's hero (which shows only protein among the macros) reads
  „חלבון 0 גרם — כדאי להתחיל בחלבון“ / "Protein 0 g — start with protein" while nothing is logged today (the advisory's
  "protein first", research §3); no order or target changes.
- **FR-RX21 — Protein gap suggestions.** `ProteinGap.suggest(day, now, target, eaten, foods)` (pure `:core`): from
  15:00 (or the second meal window's end, whichever is later), when counted protein < the pace (target × the share of
  meal windows already ended), up to 3 chips on the protein card: his own foods (library, used ≥ 2 times in 28 days,
  not dismissed „אל תציע“, never ESTIMATE) ranked by protein per portion, then protein per kcal; if he has fewer than 3,
  the rest from the food bank's protein-rich basics (marked „מהמאגר“). Chip: „יוגורט חלבון · 20 ג׳“; tap → logged at
  its usual amount to the current meal with Undo (1 tap, P10). „חסרים עוד 45 ג׳ חלבון היום“ above them. Never shown
  while the day's counted kcal already exceed the target.
- **FR-RX22 — Targets untouched.** The module never changes the calorie target, the floor, the pace cap, the adaptive
  target or the protein target. (Changing the protein target stays in Settings › יעד as today.)
- **FR-RX23 — A very-low-intake day.** `LowIntake.of(day, now, counted, floor, pendingPhotos, state)` (pure `:core`):
  at or after the close-day time (D-74; 21:00 default) on a finished day (no open meal, no waiting photo, or
  COMPLETE; A-9) **or** on the next morning for yesterday (from the day start until 12:00), when counted kcal <
  the threshold (NC-5; default (a) 60 % of the floor = 900 kcal at the default floor), no pending photos and the day
  is not PARTIAL or FASTED (a FASTED day gets no day line but counts for FR-RX24): one kind line on Today (and in the close-day sheet's header):
  „היום אכלת מעט. כשהתיאבון נמוך, ארוחה קטנה עם חלבון ושתייה עוזרות. אם קשה לאכול כמה ימים — כדאי לספר לרופא.“ /
  "You ate little today. When appetite is low, a small protein-rich snack and a drink help. If eating is hard for a few
  days, tell your doctor." Never praise, never a number comparison with the target, never "under target ✓".
- **FR-RX24 — Several low days.** 3 low days in the last 7 → the line becomes „כמה ימים כבר שהאכילה נמוכה מאוד. כדאי
  לדבר עם הרופא או הדיאטנית — חשוב שהם ידעו.“ / "… they will want to know." (at most once per 7 days) and the summary counts
  low days (FR-RX44).
- **FR-RX25 — Fluids after GI symptoms.** After a vomiting or diarrhea chip (FR-RX30) on a day: the water card shows
  „אחרי הקאה או שלשול חשוב לשתות לאט ולאורך היום. אם אי אפשר לשמור על נוזלים — פנה לרופא.“ for that day. The fluid
  goal is unchanged.

### M4 Side effects and when to get help (G-8)
- **FR-RX30 — Quick chips.** On the medication screen and from the Today card's „איך אתה מרגיש?“ link: chips
  „בחילה · עצירות · שלשול · הקאה · תיאבון נמוך · צרבת · עייפות · נפיחות · כאב ראש · סחרחורת · כאב בטן · אזור
  הזריקה · אחר“ (en: Nausea · Constipation · Diarrhea · Vomiting · Low appetite · Heartburn · Fatigue · Bloating ·
  Headache · Dizziness · Stomach pain · Injection site · Other). Tap a chip → an inline row „קל · בינוני · חזק“ → tap =
  saved with now (Undo, P9). „אחר“ asks for a short text. A chip already logged today shows its severity; tapping it
  again edits that log (one per symptom per day; the writer keeps the higher severity on the same phone; a merge is
  last-writer-wins like every row, plan §1).
- **FR-RX31 — Storage.** `med_side_effect` rows: logical day, logged-at, symptom (enum, appended last only), severity
  `MILD | MODERATE | SEVERE`, optional note. Not tied to a medication (the user may be on several; Kalil never links a
  symptom to a drug).
- **FR-RX32 — Seeing them.** The medication screen shows the last 28 days as one row per symptom with a dot per day
  (size = severity), neutral colours (dataviz rules, no red), and TalkBack text „בחילה: 5 ימים ב-4 השבועות האחרונים,
  הכי חזק בינוני“. No interpretation („זה בגלל התרופה“) ever.
- **FR-RX33 — The card „מתי לפנות לעזרה“ / "When to get help"** (static, in strings, sources listed at its bottom
  with the leaflet link if saved). Two blocks:
  - **„מיד — חירום (בישראל: מד״א 101)“** / "Right away — emergency services": trouble breathing or swallowing, swelling
    of the face, lips, tongue or throat, fainting or a very fast heartbeat (signs of a serious allergic reaction);
    severe stomach pain that doesn't go away, sometimes spreading to the back, with or without vomiting.
  - **„בהקדם — לרופא“** / "Soon — contact your doctor": vomiting or diarrhea that doesn't stop, or you can't keep
    fluids down; pain in the upper right belly, fever, yellow skin or eyes; signs of low blood sugar if you also take
    diabetes medication; a lump or swelling in the neck, hoarseness that doesn't go away; a sudden change in vision;
    any symptom that worries you. And: tell the medical team you take this medication before any surgery or
    procedure.
  - Footer: „המידע מבוסס על עלוני התרופות. הוא לא אבחנה. את מה לעשות עם התרופה קובעים העלון והרופא.“ / "Based on the
    medication leaflets. Not a diagnosis. What to do with the medication is for the leaflet and your doctor to say."
  - Sources (fixed text): the tirzepatide US prescribing information (§5, §17) and EU product information; the
    advisory 2025 (research §2, §3). The card never says "stop taking" or "skip your dose".
- **FR-RX34 — When the card appears by itself.** Logging „כאב בטן“ or „הקאה“ as **חזק**, or „הקאה“/„שלשול“ on 2
  days in a row, opens the card once (a bottom sheet; „הבנתי“ closes it) and shows its top block first. Never a
  question, never a score, never "this might be pancreatitis". Always reachable from the medication screen and from
  the module's ⋮.

### M5 Walking minutes (G-11) — place per NC-2 (default (a): the general app)
- **FR-RX40 — Brisk minutes.** `WalkMinutes.ofDay(stepBuckets, logged)` (pure `:core`): a minute counts when Health
  Connect's steps for that minute are ≥ 100 (moderate intensity, research §3/§5). Read with
  `aggregateGroupByDuration(StepsRecord.COUNT_TOTAL, 1 min)` per logical day (04:00–04:00), today and yesterday on
  every refresh (the existing `HealthConnectSteps.refresh` cycle), cached per day. No new permission.
- **FR-RX41 — His own walks.** WALK and RUN workouts logged in Kalil (`durationMin`, no start time): the day's minutes
  = **max**(cadence minutes, logged WALK+RUN minutes) — conservative, never double-counted.
- **FR-RX42 — The weekly goal.** Week = Sunday–Saturday (as the consistency chip). `WalkGoal.next(history, target)`
  (pure): the target (default **150**, editable 30–300 in steps of 10); the first goal = his average of the last 2
  full weeks rounded to 10, at least 60 and at most the target; each new week: +15 after a week at or above goal,
  unchanged otherwise (never lowered by Kalil; he can lower it). Shown as a bar „הליכה השבוע: 70 / 90 דק׳“ in the
  Movement section and, with the module on, on the medication screen. Copy under the goal setting: „יעד כללי לבריאות
  (ארגון הבריאות העולמי). מה מתאים לך — בדוק עם הרופא.“ Kalil never says the user is "cleared" for exercise.
- **FR-RX43 — Placement (NC-2).** Default (a): walking minutes and the gradual goal are a general Movement feature
  (Progress › Movement and Today's steps tile detail), on for everyone with Health Connect steps; the module only
  shows them and puts them in the summary. Justification: walking helps every user (P11: one job — movement — one
  tool; the step tile already lives there), the numbers carry no medical information, and P13 says a module holds what
  *only* its users need. With (b) everything in M5 lives inside the module and is excluded from the export.

### M6 The visit summary (G-13)
- **FR-RX44 — Contents.** `VisitSummary.build(range, …)` (pure `:core`, test-first) for a date range (default: since
  the last shared summary — `med_settings.lastSummaryTo`, written when he shares the text or the PDF — else the
  medication's start day, at most 12 weeks; editable „מאז הסיכום הקודם“ (shown once one was shared) · „4 שבועות · 8 ·
  12 · מאז ההתחלה“):
  1. header: „סיכום לביקור · 3.11–1.12.2026 · נוצר בקליל מהרישום של המשתמש“ (no name unless he typed one in the
     optional „שם לסיכום“ field);
  2. **medication(s)**: name, form, schedule, the dose text and its changes with dates („כפי שנרשם על ידי המשתמש“);
  3. **doses**: taken X of Y due, a list of dates with time and site (injections), unmarked and skipped ones listed
     neutrally;
  4. **weight**: first and last trend value in the range, change in kg and %, average weekly change; if the average
     weekly loss over a trend span of at least 3 weeks is > 1 % of body weight, the neutral line „ירידה של יותר מאחוז
     אחד בשבוע — כדאי לציין בביקור“ / "Losing more than one percent a week — worth mentioning at the visit";
  5. **eating**: average counted kcal and protein per *counted* day (complete days only, FR-E42), protein days at or
     above target, very-low-intake days (FR-RX23), logged days per week (FR-E60);
  6. **water**: average per day vs goal;
  7. **activity**: walking minutes per week vs goal, workouts per week (strength = GYM/HOME), steps average;
  8. **side effects**: a table symptom × days × highest severity;
  9. **medical tasks**: done in the range, open with dates;
  10. **„שאלות לביקור“**: free text he typed on the summary screen (optional);
  11. footer: „מסמך זה נוצר מרישום עצמי באפליקציה ואינו ייעוץ רפואי.“ / "Made from self-logging in an app. Not
     medical advice."
  Unknown data says so („אין נתוני משקל בתקופה“), never 0.
- **FR-RX45 — Sharing.** The summary screen shows the page; „שתף כטקסט“ (plain text, `ACTION_SEND`) and „שתף כ-PDF“
  (A4, `android.graphics.pdf.PdfDocument` + `StaticLayout`, RTL in Hebrew, drawn with the app's Rubik typeface; no
  new dependency) via FileProvider from `cache/summary/`. Language = the app language (a toggle „עברית / English“ on the
  screen, for a doctor who reads the other one). Nothing is uploaded by Kalil.
- **FR-RX46 — When it is offered.** (NC-6; default (a)) On demand from the medication screen; once on the first day
  of **week 4** after the medication's start day (a Today card „4 שבועות עם הליווי — הסיכום לביקור מוכן“, „לא עכשיו“
  hides it; „once“ is `week4` in `med_settings.summaryOffers`, so it survives a restore); and on the reminder posted
  the day before a dated task of kind FOLLOW_UP or DIETITIAN (that reminder only gets „הכן סיכום“, once per task:
  `task:<id>` in `summaryOffers`).
- **FR-RX47 — The file.** PDFs and text files in `cache/summary/` are deleted 24 h after creation and on module off;
  never in backups, never in the folder, never in the data repo.

### M7 Data and privacy (G-4…G-6, G-14, G-15)
- **FR-RX50 — Schema 5 (additive, CREATE TABLE only)** with five tables (plan.md §1): `med_settings` (singleton),
  `medication`, `med_dose`, `med_side_effect`, `med_task`; plus `step_day.walkMinutes` INTEGER nullable when NC-2 =
  (a). Backup **formatVersion 4**: five new optional arrays/objects (`medSettings`, `medications`, `medDoses`,
  `medSideEffects`, `medTasks`); converter 3 → 4 fills them empty; 1.7's guard refuses format 4 (it would drop them).
- **FR-RX51 — Restore.**
  - A ≤ format-3 backup → the module stays as it is on the phone (no module data in the file).
  - A format-4 file with module data into a phone with the module off: **Replace** → the file's `med_settings` decides
    (on if it was on); **Merge** → last-writer-wins on `med_settings` like any row; when the result is "off" but the
    file had module rows, the restore result line says „נמצאו נתוני ליווי תרופתי — הם שמורים ומוסתרים כי הליווי
    כבוי (הגדרות › מתקדם)“. Data is never dropped.
  - A restore from the **GitHub** snapshot never contains module data (FR-RX52); the GitHub restore screen says
    „שחזור מ-GitHub לא כולל נתוני ליווי תרופתי — הם נמצאים בגיבוי בתיקייה“ only when the module is on.
  - Reinstall + the first-launch folder restore (Constitution I) brings the module back on with its data.
- **FR-RX52 — Not in the data repo.** The exporter writes nothing from the module: no day-file field, no
  `profile.json`/`state/now.json` field, no weekly-summary line, and the repo snapshot is written with
  `BackupScope.REPO`, which omits the five module arrays (and `step_day.walkMinutes` is kept — not medical, NC-2 (a)).
  A test exports a database full of module rows and greps every repo file for the module's keys and fixture names.
- **FR-RX53 — Android Auto Backup** (NC-3; default (a)): the module tables stay in the main database and travel with
  Auto Backup (Kalil's own encrypted backup layer L3). With (b): the module lives in a separate database file
  `kalil-med.db`, excluded in `backup_rules.xml` and `data_extraction_rules.xml`.
- **FR-RX54 — Diagnostics and crashes.** The shareable diagnostics report and crash logs carry no user-typed module
  text (names, doses, notes) and no module counts; class names in a stack trace may appear (A-7). `Redaction` masks
  every module text he typed (names, dose texts and changes, instructions, leaflet links, dose and side-effect notes,
  task titles and notes), kept in memory and in `noBackupFilesDir/med-names.json` so a crash before the first database
  read is masked too (a test throws an exception containing fixture texts).
- **FR-RX55 — Claude.** `ops/claude-review-prompt.md` gets a rule: "Never comment on medication, doses, injections,
  side effects of medication, or medical appointments — even if the owner mentions them in a note or reply. Answer
  only about food, water, movement and habits." Kalil sends Claude nothing from the module, so Claude cannot know the
  module is on; R15 (intake under the floor) stays as it is (a doctor pointer is right for everyone).

### M8 Medical tasks (G-12)
- **FR-RX60 — The list „משימות רפואיות“.** On the medication screen: rows with a kind („בדיקת דם · דיאטנית · ביקור
  מעקב · חידוש מרשם · אחר“), an optional title, an optional date, done/undone. Add: kind chip → optional date → save
  (2 taps without a date). Sorted: dated by date, then undated, done at the bottom (last 10).
- **FR-RX61 — Reminders.** A dated task may have a reminder: „ביום עצמו · יום לפני · 3 ימים לפני“ at a time (default
  09:00), channel `medication`, `AlarmChannel.MED_TASK`, quiet hours respected (planned at quiet end; a late fire inside
  quiet hours is re-armed there), action „בוצע“ · „מחר“ („מחר“ = the same time tomorrow, moved to quiet end when that
  falls inside quiet hours). One notification per reminder, each task under its own notification tag and its own
  action intents; re-checked at fire (done → nothing).
- **FR-RX62 — Repeat.** Optional „חוזר כל 1 · 3 · 6 · 12 חודשים“: marking it done creates the next one with the date
  moved (Undo removes both changes).
- **FR-RX63 — Done.** One tap with Undo; done tasks feed the summary (FR-RX44 §9).

### Copy, names and accessibility
- **FR-RX70 — The red line in words.** Every module screen that touches medication carries, once, „כפי שנרשם“ /
  "as prescribed" next to a dose and a footer „שאלות על התרופה — לרופא או לרוקח“. Kalil's voice never: recommends,
  computes, compares, questions, approves or changes a dose, time or frequency; says "stop", "skip", "take another",
  "double", "increase", "reduce", "you can still take it"; approves exercise ("you're cleared", "safe for you");
  diagnoses or links a symptom to the medication; praises eating little.
- **FR-RX71 — Banned phrases** (`CopyLintTest`, he + en, module strings): „מומלץ להעלות/להוריד מינון“, „הפסק את
  התרופה“, „דלג על המנה“, „קח מנה כפולה“, „מותר לך להתאמן“, „זה בגלל התרופה“, „כל הכבוד שאכלת מעט“ / "increase your
  dose", "lower your dose", "stop taking", "skip your dose", "double dose", "you are cleared", "safe to exercise",
  "caused by your medication", "great job eating less" — and any string containing "mg"/„מ״ג“ except the user's own
  text.
- **FR-RX72 — Names (P7):** module name per NC-1 · „נלקח“ (state) / „לקחתי“ (answer) · „לא לקחתי“ · „עוד לא סומן“
  (never „פספסת“) · „איך אתה מרגיש?“ · „מתי לפנות לעזרה“ · „סיכום לביקור“ · „משימות רפואיות“ · „הליכה השבוע“ ·
  „כפי שנרשם“. en: "Taken" · "I took it" · "I didn't take it" · "Not marked yet" (never "missed") · "How are you
  feeling?" · "When to get help" · "Summary for your visit" · "Medical tasks" · "Walking this week" · "as prescribed".
  Hebrew in masculine second person (the owner); medication names and doses bidi-isolated (D7-08).
- **FR-RX73 — Accessibility and RTL.** Every chip ≥ 48 dp; 200 % font scrolls without clipping; TalkBack reads the
  card „התרופה שלי: <name>, היום ב-18:00, לא סומן. כפתור: נלקח“; sites read as words, never only a picture; the
  side-effect dots have text equivalents (FR-RX32); the PDF is drawn as text, never as one bitmap (whether a viewer can
  select it is checked on the device in T572, M-PDF), RTL in Hebrew with numbers LTR inside; the text share is the
  accessible fallback.

## Tap budgets (P10; from Today, the notification or the medication screen; typing not counted)

| Action | 1.7.0 | 1.8.0 |
|---|---|---|
| Turn the module on | — | **3** (Settings › מתקדם › switch) + the setup |
| Mark a dose taken from the notification | — | **1** |
| Mark a dose taken from Today (suggested site) | — | **1** (+1 to choose another site) |
| Answer an unmarked dose („לקחתי“ at the due time / „לא לקחתי“) | — | **2** |
| Log a side effect | — | **3** from Today (link › chip › severity); **2** on the medication screen |
| Open „מתי לפנות לעזרה“ | — | **2** from Today (card ⋮ › card); opens itself on a red-flag chip |
| Log a protein suggestion | — | **1** (chip, Undo) |
| Share the visit summary | — | **3** + the system share (medication screen › summary › „שתף כ-PDF“) |
| Add an undated medical task | — | **2** on the medication screen (kind › save) |
| Mark a task done from its reminder | — | **1** |
| Turn the module off | — | **3** (Settings › מתקדם › switch), Undo in the snackbar |

## Success criteria
- **SC-RX1 (P13):** with the module off, what stays identical to 1.7.0 is stated in A-15: (a) the day files,
  `profile.json`, `state/now.json`, summaries and weekly files byte-identical; (b) `snapshot/latest.json`'s `data`
  identical except `stepDays[].walkMinutes` and, with steps on, the WALK reminder's `walkGoal`/`walkGoalWeek` in
  `reminderConfigs[].scheduleJson` (the general walking goal, NC-2 (a)); the envelope's `formatVersion`,
  `schemaVersion`, `appVersion` and `scope` may differ; (c) every screen identical except Movement/Progress and the steps
  detail (the walking bar, NC-2 (a)); (d) the fake-clock notification suite unchanged. A hidden-entry-point test walks
  every `ModuleEntry` and finds none visible.
- **SC-RX2 (privacy):** an export of a database full of module rows contains none of the module keys or fixture names
  in any repo file (day files, profile, state, summaries, snapshot); diagnostics and crash reports carry no user-typed
  module text and no module counts (class names in a stack trace may appear; A-7); module
  notifications are `VISIBILITY_PRIVATE` with a neutral public version.
- **SC-RX3 (red line):** `CopyLintTest` green with FR-RX71; a reviewer reads every module string (he + en) and finds no
  dosing or exercise advice; no `:core` function takes a dose text as a number.
- **SC-RX4 (data):** `MigrationTest` 4 → 5 keeps every v4 row and value; `FROZEN_V4_SHA256` stays green;
  `FROZEN_V5_SHA256` is set at release; fixtures v1–v4 restore; a v4 round trip is byte-stable; 1.7's guard refuses
  format 4; off → on restores every row.
- **SC-RX5:** every budget above is met in UI tests at 100 % and 200 %, he and en.
- **SC-RX6 (reminders):** fake-clock suite — a weekly dose reminder fires on its weekday in Normal, Sick, Travel and
  Break, inside quiet hours (NC-7 (a)), survives reboot and the 1.7 → 1.8 update, posts at most 2 notifications per
  due dose (reminder + one follow-up), and none after „נלקח“.
- **SC-RX7:** a first-time audit (D-48 shape) of the switch, setup, card, chips, care card and summary finds 0 S1/S2;
  the audit explicitly checks "does any line read as advice about the dose?" (0).
- **SC-RX8:** every row of the function table has a test or a `[D]` step that proves it.
- **SC-RX9 (outcome, owner — not a release gate):** at the first visit after installing 1.8 the owner shares the
  summary; the architect asks him (multiple choice) whether it was useful at 1.9 planning.

## Risks (docs/risks.md)
- **R49** medication data reaches the data repo or Claude · **R50** a line reads as dosing or exercise advice ·
  **R51** a dose reminder doesn't fire (OnePlus, reboot, update) · **R52** a double log leads to a double dose ·
  **R53** migration 4 → 5 on real data · **R54** walking minutes under-counted from coarse Health Connect records ·
  **R55** medication visible to others (lock screen, Today, PDF left in cache) · **R56** the care card delays real care
  · **R57** the low-intake line normalises under-eating or feels like pressure · **R58** the module leaks into the
  general app when off (P13) · **R59** a GitHub restore loses module data.

## Decisions (docs/decisions.md)
- **D-78:** 009 scope, P13 optional by default; one release v1.8.0.
- **D-79:** medication data stays on the phone: no repo export (incl. the snapshot, `BackupScope.REPO`), no Claude, no
  widgets/NextAction, no diagnostics; private lock-screen notifications; the Claude prompt never comments on medication.
- **D-80:** the red line in product terms: dose = the user's free text; no schedules, missed-dose rules, drug-level
  models or exercise approval; the missed-dose card and the care card only point to the leaflet and the doctor.
- **D-81:** data = five new tables (schema 5, CREATE only), the on/off state in `med_settings` (not
  `PortableSettings`), backup format 4.
- **D-82:** the dose reminder has its own channel `medication`, rings at the user's time in every life mode and in
  quiet hours (NC-7 (a), answered 2026-12-03), at most reminder + one follow-up; intensity never changes it.
- **D-83:** walking minutes = cadence minutes (≥ 100 steps/min) from Health Connect steps, max'ed with his logged
  walks; gradual weekly goal toward 150 in the general app (NC-2 (a), answered 2026-12-03).
- **D-84:** the visit summary is built on the phone (`:core` builder, text + `PdfDocument`), no dependency, cache-only
  files swept after 24 h.
- **D-85:** protein-gap chips from his own foods first; the low-intake line under 60 % of the floor (NC-5 (a),
  answered 2026-12-03); targets untouched.

## Function table
SC-RX8: every 1.7.0 function 009 touches, where it lives in 1.8.0, and its proof. `[D]` steps go to
`ops/manual-tests.md` › QA pass 1.8.0. Test names are the real ones (`class › test`, flow id inside; corrected at T574, rows unchanged).

| # | 1.7.0 function | 1.8.0 place | Proved by |
|---|---|---|---|
| 1 | Settings hub (8 places) | + MEDICATION only when on; + „מודולים נוספים“ under מתקדם | `F46ModuleSwitchTest › F46_G1`, `F46_B1` |
| 2 | Today layout (bento) | + the medication card only when on and due/unmarked (NC-8) | `F47DoseCardTest › F47_G1`; `F49ProteinLowIntakeTest › F46_G3` |
| 3 | `TodayRules.nextAction` and widgets | unchanged (the module is not a NextAction) | `F47DoseCardTest › F46_E2` |
| 4 | Notification gate, life-mode drops | + MEDICATION kind exempt from drops (NC-7) | `F47DoseReminderTest › F47_M1` |
| 5 | Close-day evening (D-74) | unchanged; a dose at 21:00 is its own notification | `F41CloseDayNotificationTest › F47_M2` |
| 6 | Protein on Today | first among macros + gap chips when on; unchanged when off | `F49ProteinLowIntakeTest › F49_G1`, `F46_M1` |
| 7 | Close-day sheet header | + the low-intake line when on | `F49ProteinLowIntakeTest › F49_G2` |
| 8 | Water card | + the fluids line after GI chips when on | `F48SideEffectTest › F48_M2` |
| 9 | Health Connect steps refresh | + per-minute buckets for walking minutes | `F50WalkingTest › F50_G1` |
| 10 | Movement section / Progress | + walking minutes and the goal (NC-2 (a)) | `F50WalkingTest › F50_G2` |
| 11 | Backup format 3 | format 4 + converter; v1–v3 restore | `F46BackupFormat4Test › F46_R1`, `F46_R2` |
| 12 | Repo export incl. snapshot | snapshot `BackupScope.REPO` without module arrays | `F46PrivacyTest › F46_G2` |
| 13 | Diagnostics / crash report | no module data; names redacted | `F46PrivacyTest › F46_E3` |
| 14 | Claude review prompt | + the medication rule | `[D] F46 U2` (prompt read-through) |
| 15 | Weekly summary / Weekly Story | unchanged (no module card) | `WeeklySummaryTest › F46_E4` |
| 16 | GitHub restore | unchanged data; + one line when the module is on | `F46BackupFormat4Test › F46_B3`, `RestoreServiceTest › F46_B3` |
| 17 | `CopyLintTest` | + FR-RX71 bans | `CopyLintTest › F47_U1` |
| 18 | A real dose day and a real visit | — | `[D] F47 U2`, `[D] F52 U2` |

## Clarifications
- **2026-12-03 — owner answers NC-1…NC-8 (multiple choice, all the recommended option (a)):** NC-1 „ליווי טיפול תרופתי“ /
  "Medication support"; NC-2 walking minutes in the general app (the module shows them and puts them in the summary);
  NC-3 module data travels with Kalil's Android Auto Backup like all other data; NC-4 free text plus a short list of
  common names (names only); NC-5 very-low-intake line under 60 % of the calorie floor; NC-6 summary on demand + once at
  week 4 + the day before a dated visit; NC-7 the dose reminder always rings at the chosen time (quiet hours and life
  modes do not move it); NC-8 a Today card only on a dose day while the dose is unmarked. Build approved ("Spec מלא ואז
  בנייה עד הסוף").
- **2026-12-03 — owner (binding):**
  1. The module is **off by default and invisible** until enabled in Settings; Kalil stays a normal weight-loss app for
     anyone. Once enabled it is remembered. Turning it off hides everything but never deletes data; turning it on
     again restores it. Generic: weekly injections (tirzepatide, semaglutide…), daily pills (oral semaglutide,
     orforglipron or similar) or other prescribed weight-loss medication; the user types the medication name and the
     dose as prescribed; no built-in drug database is required (research on an optional list of names → NC-4); no
     dosing schedules baked in.
  2. **Scope:** (a) dose log + reminder — weekly day/time or daily time, one-tap „taken“, the prescribed dose as
     entered, injection-site rotation suggestion, missed-dose handling that only shows the leaflet/doctor pointer;
     (b) protein first + low-intake day — protein-gap suggestions from his own foods, a kind line on very low intake,
     the calorie floor respected; (c) side effects + when to seek care — quick chips with severity, a static, sourced
     "when to contact a doctor / emergency" card, no diagnosis; (d) a review summary for the doctor/dietitian visit
     (week 4 and on demand): weight trend, protein, water, walking, doses taken, side effects — shareable as text/PDF;
     (e) walking minutes per week from Health Connect with a gradual goal (default 150) — the spec decides the place
     (→ FR-RX43, NC-2); (f) a simple medical-tasks list with optional dates and reminders.
  3. Medication data **never leaves the phone except in Kalil's own backup**: not exported to the kalil-data repo, not
     visible to the hourly Claude review; Claude's prompt never comments on medication or doses.
  4. **Hard red line:** Kalil never recommends, computes, changes or questions a dose and never approves exercise; all
     copy says "as prescribed / ask your doctor"; supportive, non-judgmental copy (Constitution IV).
  5. **Process:** full spec → Goldfish review → build to the end (like 008).
- **2026-12-03 — architect (within the brief):** P13 (D-78); the privacy paths incl. the repo snapshot (D-79); the red
  line in product terms (D-80); the data option (D-81); the reminder channel and exemptions (D-82, pending NC-7);
  walking minutes by cadence (D-83, pending NC-2); the on-phone summary (D-84); protein and low-intake rules (D-85,
  pending NC-5); FR prefix `RX` (002 already uses `D`). (All three were answered (a) on 2026-12-03, above.)

### Open questions (ask the owner, multiple choice; recommended option first)
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-1 — the module's display name** (Settings row, hub place, Today card header, summary
  title) — (a) „ליווי טיפול תרופתי“ / "Medication support" (recommended: says what it is, neutral, fits any drug) ·
  (b) „מצב טיפול“ / "Treatment mode" (short; may be confused with life modes) · (c) „ליווי GLP-1“ / "GLP-1 companion"
  (precise for most users, wrong for other medications) · (d) „התרופה שלי“ / "My medication" (personal, informal).]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-2 — where walking minutes live** — (a) in the general app (Movement/Progress, for
  everyone with Health Connect steps); the module shows them and puts them in the summary (recommended, FR-RX43) ·
  (b) only inside the module (hidden when off, not exported) · (c) minutes in the general app, the gradual 150-goal
  only inside the module.]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-3 — Android Auto Backup (Google account)** — (a) the module's data travels with Kalil's
  Auto Backup like all other data (encrypted; recommended — it is one of Kalil's own backup layers) · (b) exclude it:
  the module gets its own database file left out of Auto Backup (more code, a second migration chain; the folder
  backup still carries it).]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-4 — medication name suggestions** — (a) free text plus a short suggestion list of common
  names (generic and brand, names only — no doses, no schedules; recommended) · (b) free text only.]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-5 — when a day counts as "very low intake"** (FR-RX23) — (a) under 60 % of the calorie
  floor (900 kcal at the default 1,500; recommended) · (b) under the calorie floor itself (1,500 by default; more
  frequent lines) · (c) no line on Today — only a count in the visit summary.]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-6 — when the visit summary is offered** — (a) on demand + once at week 4 + the day before a
  dated follow-up/dietitian task (recommended) · (b) on demand only · (c) on demand + automatically every 4 weeks.]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-7 — the dose reminder in life modes and quiet hours** — (a) always rings at the chosen
  time, in every life mode and inside quiet hours (recommended: a prescribed schedule, not a nudge) · (b) follows quiet
  hours like other reminders (rings at quiet end) but ignores life modes · (c) follows both like every reminder.]
- [ANSWERED 2026-12-03 — owner chose (a), the recommended option; was: **NC-8 — Today placement** — (a) a card only on a dose day and while a dose is unmarked;
  otherwise nothing on Today (recommended: quiet) · (b) always a small chip in the header with the next dose · (c)
  nothing on Today — notifications and the medication screen only.]
