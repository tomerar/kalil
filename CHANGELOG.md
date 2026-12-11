# Changelog

All notable changes to Kalil. Format: [Keep a Changelog](https://keepachangelog.com/),
versions follow SemVer. Each entry: English + one Hebrew summary line.

## [1.10.0] — 2026-12-11 — the first stable release
The first public release of Kalil (`app.kalil`, signed with Kalil's private release key). It is the app of 1.9.8 —
everything below, from 0.1 on — checked as one release. No schema or backup change (schema 7, backup format 5).
Later updates install over it and keep your data. If you used an internal beta build (`app.kalil.beta`), move your
data once with a backup and restore — see `ops/install-guide.md`.
### What Kalil does
- A calm home: calories and protein left, the next meal and one card per area; four tabs and a „+“ on every tab.
- Logging in seconds: usual foods for this hour, same as yesterday, a search over your foods and 246 basic foods,
  barcodes, quick calories, photo logging with your own Claude app, snap for later and closing the day in one tap per
  meal.
- Every change can be undone, from the bar or from a 30-day list of changes.
- A weight trend and a calorie target that adapt to what you eat and weigh, explained in „איך קליל מחשב“; charts with
  pace, an estimated goal date and comparisons.
- Water, steps, workouts (also from the watch), fasting, habits, reminders that respect quiet hours, and widgets.
- An optional medication area (off by default): this week's dose, injection sites, reminders, an estimated level,
  hunger and a visit summary — never advice, never on the home screen, never in the GitHub sync or sent to Claude.
- English and full Hebrew, light and dark, large text and TalkBack.
### Changed
- The documentation was brought up to date for developers: README, PRIVACY, SECURITY, CONTRIBUTING, the install
  guide, a spec index (`specs/README.md`) and an ops index (`ops/README.md`); one-off build prompts were removed.
- 1.10.0 is the first version published on GitHub Releases as Latest; earlier versions were internal test builds.
- הגרסה היציבה הראשונה של קליל לציבור: כל מה שנבנה עד 1.9.8 בגרסה אחת חתומה, בלי שינוי בפורמט הנתונים; עדכונים
  הבאים מותקנים מעליה ושום דבר לא נמחק.

## [1.9.8] — 2026-12-11 — the injection site is always yours
Fixes from the owner's phone check of 1.9.7 (016 T737–T739, A-38…A-40, BUG-207…BUG-212). No schema or backup change (schema 7,
backup format 5).
### Fixed
- Correcting a past dose in History no longer changes its site and time: it opens on the dose's own time and site,
  and the button says „שנה שעה או מקום“ (BUG-207, BUG-209).
- An injection's „סימנתי שלקחתי“ opens the mark sheet with the suggested site selected, so the site you used is the one
  saved; a pill is still one tap. The notification's „נלקח“ names the site it records (BUG-208).
- The site chip on the main card opens the dose history (BUG-209).
- Undoing a mark says „הסימון בוטל“ instead of an empty „הוסר שוב:“ (BUG-210).
- An extra („נוספת“) dose entry logged by mistake can be deleted from History („מחק את הרישום“, with Undo); a
  scheduled dose is never deleted this way (BUG-211).
- Logging an extra dose in a week whose dose is already marked says when it was recorded, before „סיום“ (BUG-212).
### Changed
- The main bar shows an icon above every tab's name again (Today, Food, Progress, More); Progress has a bar-chart icon.
- מקום ההזרקה תמיד שלך: תיקון בהיסטוריה שומר את המקום והשעה, „סימנתי שלקחתי“ בזריקה מראה את המקום לפני השמירה,
  וההתראה אומרת איזה מקום תרשום. רישום „נוספת“ שנרשם בטעות נמחק מההיסטוריה, ומנה נוספת בשבוע שכבר נרשם בו אומרת זאת.
  בסרגל הראשי חזרו האייקונים מעל שמות הלשוניות.

## [1.9.7] — 2026-12-11 — the medication area, from zero
One weekly job on top; Kalil counts and reminds, the leaflet decides (P19, 016, D-119…D-127, T720–T736). Optional
and off by default, as before. Schema 7 (additive) and backup format 5; every 1.8 dose, note and task is kept.
Medication stays on the phone and in Kalil's own backups — never on home, in the data repo or for Claude.
### Added
- **The medication area** from More (a berry tile with this week's state): the week hero answers "this week"
  (late, due, the evening before, taken, early, skipped, between) with one action, and a ring counting the days since
  the last dose (T730a–T730c).
- **The mark sheet:** one tap marks the nearest open dose; another time or another injection site in two more taps;
  the sheet names the dose it answers before „סיום“ (T731).
- **Reminders:** a quiet evening-before notice and the dose notification with „נלקח · אחר כך · לא לקחתי“, one
  follow-up (+2 h, never after 22:00), a private lock-screen text (T728).
- **An estimated level** from the leaflet's half-life and his own marks, with „איך חישבתי“, and **weight by dose**
  periods on the weight chart — estimates, never advice (D-120, T726, T732).
- **How are you feeling:** hunger 0–10, symptoms, a hard-day card with what helps and when to get help (T733).
- **Tools:** History, Sites, Symptoms, Hunger, Tasks, Visit summary, My medications, Reminders; a supply count; the
  medication form (T734a–T734d).
### Changed
- The 1.8 medication screens moved into the area; nothing was lost (every item has its place, `screen-map.md`, T735).
- The change list opens a medication change in its area (R-3).
### Fixed
- Review fixes before release: an Android 14-only date call in the schedule (it could crash on Android 10–13), the
  "added doses" count after buying a pack, a late follow-up after 22:00, reminders left showing after a medication
  ended (`docs/reviews/2026-12-11_016-reviews.md`).
- אזור הטיפול התרופתי נבנה מחדש: מה שחשוב השבוע למעלה, סימון בהקשה אחת, תזכורות שקטות, רמה משוערת ומשקל לפי מינון,
  איך אתה מרגיש, וכל השאר בכלים — בלי לאבד דבר מ־1.9.6, ובלי שום תרופה בבית.

## [1.9.6] — 2026-12-09 — charts you can read, analysis you can trust
Every number shows how it was made (P18, 015, D-111…D-118, T700–T716). No schema or backup change (schema 6, backup
format 4, `ALGORITHM_VERSION` 1). No calories burned from the watch, ever.
### Added
- **Pace and an estimated date** on Progress › Weight, the Weight full view and the Weight area: "at this pace you
  reach 85 kg around 24 January", from the trend of the last 21 days, capped at 1 % a week, with „איך חישבתי“ that
  shows the numbers (T704, T705, T709–T711).
- **Compared with the period before** on every bar topic („לעומת …“), and an **estimated balance** in the Calories full
  view: what you ate against the burn Kalil learned from your own weigh-ins, as a dashed line and a tile (T712, T713).
- **Calories and weight together:** two plots, one time axis, one selection, in both full views (T714).
- **Zoom and pan** in the full view, „הכל“ to return, and a landscape full view (T707, T708).
- **Quick exercises as a chart** in the workouts card, with ranges, the full view and the table (T715).
- **TalkBack:** every chart speaks its average, lowest, highest, latest and target, and offers „פתח את הטבלה“ (T715).
### Changed
- Taller charts with a calmer grid, the unit over the axis, a light ±10 % band around the calorie target, a crosshair
  on every topic; lowest and highest come from logged days only (T702, T706).
- The week sparklines draw today on the right in Hebrew too, like every other chart (T715).
- Vico 3.3.1 → 3.4.0 (T701).
### Fixed
- A fake weigh-in dot on the weight year chart (BUG-206); Hilt tests no longer write a settings file (BUG-205); the
  pace share keeps "%" inside its number in Hebrew (DS-1).
- גרפים שקל לקרוא: קצב ותאריך משוער ליעד עם „איך חישבתי“, השוואה לתקופה הקודמת, מאזן משוער, קלוריות ומשקל יחד,
  זום, ותרגילים קצרים כגרף — בלי שינוי בנתונים או בגיבוי.

## [1.9.5] — 2026-12-08 — fixes from the 1.9.4 acceptance check
Fixes only, no new feature. No schema or backup change (schema 6, backup format 4, `ALGORITHM_VERSION` 1). Every fix
has its bug entry and regression test (`ops/qa/bugs.md` BUG-175…BUG-203; plan `ops/qa/fix-1.9.5-plan.md`; findings in
`docs/reviews/2026-12-08_194-acceptance.md`).
### Fixed
- **The „+“ on Progress, More and Fasting always logs for today** — it read the day Today/Food was showing: the craving
  sheet's „נשארו“, snack ideas, the break-fast check and the closed-day question now use today (BUG-175).
- **Charts give the average after your first week, even with a missing day** — the first week is decided from your
  stored days, not the range on screen; a new install no longer gets a year's average after 3 days (BUG-176).
- **Data safety:** „התחל מחדש“ on the recovery screen unlinks the GitHub data repo so an empty phone never pushes over
  your snapshot (BUG-177); the one-tap recovery restore prefers this app's own regular backup (BUG-178); a deleted
  Claude meal shared again is not restored twice (BUG-180); the tray's „בטל“ after a tray edit takes the item away
  (BUG-179).
- **Day and time:** a crafted close-day link can no longer crash Kalil (BUG-182); a meal reminder from yesterday writes
  nothing (BUG-183); Progress' logged-days bars and the Steps area move at the day start (BUG-184); a scale weigh-in
  takes the day of its own time zone (BUG-192).
- **Charts and readouts:** the last known trend instead of „—“ when the last weigh-in is older than the range
  (BUG-181); „ימים עם רישום“ runs today-on-the-right, starts at your first data and keeps labels on one line at 200 %
  (BUG-186); „יום אחד“ / „יומיים“ plurals (BUG-188); „N מתוך M“ counts the same days (BUG-189); axis labels never touch
  (BUG-200); the weight readout keeps number and unit together at 200 % (BUG-203, question #66).
- **Screens:** the „הראה לי“ walk scrolls to what it shows, stays below the status bar, shows one card and survives
  rotation (BUG-185, BUG-191); Water's full view never stacks a second Water screen (BUG-190); „+1,500 מ״ל“ grouped
  in the change bar too (BUG-195); a photo change says „נוסף: תמונה“ (BUG-196); one first-run card at a time after a
  restore (BUG-197); Today's header is two rows (BUG-198).
- **Tests and process:** the local Windows test run is green (BUG-201); SC-V6, SC-V8 and T666 now assert what they
  name (BUG-187, BUG-193, BUG-194); rewritten tests carry an „on purpose“ line (BUG-202).
- תיקונים מבדיקת הקבלה של 1.9.4: ה„+“ תמיד רושם להיום, ממוצע בגרפים גם כשחסר יום, שחזור והתחלה מחדש בטוחים
  יותר, וקריאות טובה יותר בטקסט גדול — בלי שינוי בנתונים או בגיבוי.
### Deferred
- BUG-199 the hero's 244 dp minimum keeps the cards still when the hero changes (spec 002 F15_G2) — owner question.

## [1.9.4] — 2026-12-08 — a clearer look, charts you can read
No schema or backup change (schema 6, backup format 4, `ALGORITHM_VERSION` 1). Every number on screen comes from data
Kalil already stores; every 1.9.3 place keeps its tap count (P17, D-103…D-110).
### Added
- **Charts you can read** (one `KalilChart` everywhere): an axis on the right, today on the right, your target as a line,
  week · month · 3 months · year, touch any day to read it, and ⤢ for the full view with summary tiles and a table equal
  to the plot. A missing day is a dot, never a 0 bar; today and unfinished days never enter an average.
- **Progress topics** Calories · Weight · Steps · Protein (opens on Weight, as before).
- **A Fasting area** (More › צום or the home tile): the fast now, a ring and the clock, start / end as before.
- **„הראה לי“ — a short walk** through the new home, offered once from What's new (it writes nothing).
- **The save moment:** a small ✓ on the „+“ and a bubble nod when you add something; undo stays in the bar below.
### Changed
- **One colour per area** (food, water, weight, movement, fasting), the same in every theme and never the only cue.
- **The Kalil bubble in every header**, reacting to what you do and the time of day — never to your numbers, never on
  medication screens.
- **Floating navigation and a „+“ on all four tabs** (tap = the full add sheet, long-press = Claude); rounded cards and
  sheets, expressive motion (nothing moves with reduce motion).
- Today: a calorie ring with a protein ring (only when you have a protein target) and area tiles; Food: a meal
  timeline; Add opens as a sheet; More, the area screens, sheets, empty days and the Claude screen restyled.
- What's new: three lines for 1.9.4.
- מראה חדש: צבע לכל תחום, הבועה בכל כותרת, גרפים עם ציר, יעד ומבט מלא, נושאי התקדמות, אזור צום, „הראה לי“ קצר, רגע
  קטן בכל שמירה — בלי שינוי בנתונים או בגיבוי.
### Fixed
Found in the new 1.9.4 parts before release, each with a regression test (`ops/qa/bugs.md` BUG-133…BUG-174):
- Accessibility at 200 % and in Hebrew: tab names, ring numbers, tile captions, range buttons, month labels and More's
  tiles no longer cut or break words (BUG-133, 136, 137, 139, 146–148, 151, 153); the water glass's words and the
  chart's selected range now meet contrast (BUG-149, 150); the quick exercise button reads in full (BUG-152).
- Charts: correct day counts and goal lines in the full view, no re-grow on every save, stable selection and labels,
  the day start respected (BUG-138, 140, 141, 161–163, 165, 167–170).
- The rings filled under the cold-start blink (BUG-134); a widget cold start missed Snap (BUG-135); predictive back
  shrank screens under reduce motion (BUG-144); two bubbles under a sheet (BUG-164); Add's tray animated under reduce
  motion (BUG-171); smaller fixes BUG-142, 166.
- From the owner's screenshots (acceptance O-1, O-2): words beside a long button no longer wrap a word per line —
  the button goes under them when they would get less than 60 % of the card (BUG-173); the weight chart reads with
  sparse weigh-ins and a jump: every weigh-in a solid dot (one waiting for your OK too), at least three axis numbers,
  „שקילה אחרונה“ in the readout (BUG-174).
- Test harness only (no change in the app): BUG-143, 145, 154–160, 172.
### Known issues
- To confirm with the owner: the full view's selection carry-over, a few ponytail simplifications left for later, and
  the weight chart's goal line, an unconfirmed weigh-in drawn as a dot, the 60 % rule's reach and the month's 30 days
  (`ops/questions.md` #60–#65).

## [1.9.3] — 2026-12-07 — the Kalil bubble
No schema or backup change (schema 6, backup format 4, `ALGORITHM_VERSION` 1). Existing plans keep exactly the same
targets (P16, D-99…D-102).
### Added
- **The Kalil bubble brand:** a new launcher icon (a cream bubble with a face on an ink gradient, with a themed icon on
  Android 13+); the splash on ink with one blink on a launcher cold start (Android 12+ only, never in onboarding, none
  with reduced motion); a new notification glyph — medication notifications use a plain glyph without a face (P13); the
  bubble on calm places only: the welcome and onboarding, empty states, some area headers, close-day, the photo and
  craving sheets, sick day / break and the recovery screens — never next to a number, never on medication screens. The
  tagline „קליל. ושבע.“ / "Light. And full.".
- **„על קליל“ / "About Kalil"** (More): what Kalil is, **„איך קליל מחשב“ / "How Kalil calculates"** with your own
  numbers, a „למה?“ and a source for each part (from `docs/nutrition-method.md`, kept equal to the code by a test), and
  the brand. „איך זה מחושב?“ links on Today, Progress › targets and Settings › „היעד שלי“. No dietitian claim.
- **A short safety check** (new users in onboarding, existing users once from a home card, any time from Settings ›
  „היעד שלי“): pregnancy, breastfeeding, an eating disorder, insulin or a low-sugar medicine, kidney disease. Each answer
  shows a short explanation and, where it fits, an offer you can decline (maintenance, a slower pace and an 1,800 kcal
  floor, less protein), with „בטל“ after applying. **Nothing is stored**: the answers live only on the screen — never in
  the database, settings, backups, the data repo, Claude or crash reports — and Recents shows no snapshot of the check.
### Changed
- **The brand theme:** the default „קליל“ theme is ink, cream, mint and night (dark). Data colours and the other four
  themes are unchanged.
- **Early weeks for new plans:** a plan started from 1.9.3 on doesn't learn from its first 14 days (mostly water), so
  its first learned update comes on day 28 („בשבועיים הראשונים רוב הירידה היא מים…“). Plans from before 2026-12-07 are
  unchanged.
- **Sedentary by default for new profiles**, with two examples per activity level and one line: most people pick one
  level too high. Existing profiles keep their level.
- **Edge-to-edge fixes:** screens with their own top bar no longer add the status bar twice; the keyboard no longer covers
  the focused field on long forms; the recovery screens stay clear of the system bars; the status-bar icons follow
  Kalil's own Light/Dark setting.
- What's new: one line for 1.9.3.
- מותג הבועה של קליל (אייקון, מסך פתיחה עם קריצה, סמל התראה — רגיל בתרופות), „על קליל“ עם „איך קליל מחשב“, בדיקת בטיחות
  קצרה שלא נשמרת בשום מקום, ערכת צבעים חדשה, השבועיים הראשונים של תוכנית חדשה לא מלמדים, ברירת מחדל „יושבני/ת“.
### Fixed
Found in the new 1.9.3 parts before release, each with a regression test (`ops/qa/bugs.md` BUG-110…BUG-132):
- „דרכים נוספות“ on a small screen now brings the GitHub restore into view (BUG-110).
- Back-dated Health Connect weigh-ins no longer shorten a new plan's early weeks (BUG-112).
- The pregnancy offer also turns a manual deficit target off (BUG-113).
- A safety offer never prints its answer in a log line (BUG-114); onboarding Back no longer undoes an accepted offer
  (BUG-115); a database error while applying an offer shows a calm line instead of crashing (BUG-116).
- „איך קליל מחשב“ shows the early-weeks line only for a new plan (BUG-117); its wordmark heading is read by TalkBack
  (BUG-118); it keeps its place after Android closes Kalil (BUG-130); the pace shows two decimals (BUG-126).
- The status bar was added twice on screens with a top bar (BUG-119); the recovery screens drew under the bars
  (BUG-120); the keyboard covered the focused field (BUG-121).
- The safety check could show in the Recents snapshot (BUG-122).
- The status-bar icons ignored the in-app Light/Dark (BUG-123); the blink ran on Android 10–11 and over What's new
  (BUG-124); the window background still had the 1.9.2 colours (BUG-125).
- Hebrew number ranges read backwards (BUG-127); the FAB covered „לסגור את היום“ on an empty day (BUG-128); „בהמשך
  היום“ was below AA contrast (BUG-129); the cream bubble vanished on cream — now a thin ink outline (BUG-131).
- Test harness only (no change in the app): the F01 onboarding tests clicked a clipped button and stalled (BUG-111);
  two privacy tests matched the wall clock and an object hash (BUG-132).
- תוקנו לפני השחרור: שקילות מ-Health Connect בתאריך קודם, יעד ידני בהריון, בדיקת הבטיחות ב„אחרונים“, פס סטטוס כפול,
  מקלדת מעל שדה, טווחי מספרים בעברית, ניגודיות ומתאר לבועה.
### Known issues
- After „חזרה לירידה במשקל“ in the safety check, the target keeps the maintenance value until the next weekly update
  (no deficit before then — the safe side; R-14).
- In dark mode the bubble's floor shadow is light grey and can read as a glow (DS-11).
- At the largest font the big bubble on some onboarding steps pushes „המשך“ below the fold — scroll down (DS-20).
- Pregnancy and breastfeeding are also offered to a profile set to male (DS-27, owner call).
- בעיות ידועות: אחרי „חזרה לירידה במשקל“ היעד מתעדכן רק בעדכון השבועי הבא; צל הבועה בהיר במצב כהה; בגופן הגדול ביותר
  „המשך“ בחלק משלבי הפתיחה מתחת לקפל.
### Tests
- `:core` 1020, `:app` 2523 (0 failed, 1 skipped), QA 964/964 flow cases (F71–F76 added).

## [1.9.2] — 2026-12-06 — the watch fills in
No schema or backup change (schema 6, backup format 4). The watch only fills in facts: it never changes a target, a
calorie, the week's count or a reminder rule, and calories burned are never read (P15, D-95…D-98).
### Added
- **Workouts from the watch (optional, off by default):** Settings › „בריאות ושעון“ / "Health & watch" ›
  „אימונים מהשעון“. Runs, gym sessions and walks of 30+ minutes recorded on the watch come in through Health Connect
  as ordinary workouts, marked „מהשעון“, with their start time and distance. Sessions under 10 minutes are skipped. A
  workout you typed for the same day and type wins, and one session counts once — in the week, the move ring and
  Claude — even when it comes back again. Edit or delete an imported workout like any other; a deleted one stays
  deleted. Turning the switch off reads nothing more and keeps what already came in („מה שכבר נכנס נשאר“). Before a
  workout reminder Kalil checks the watch first, so a run you already did doesn't get a reminder.
- **A short-night line (optional, off by default):** with „שינה“ on, after a night under 6 hours home shows one kind
  line until 14:00 — „ישנת ‎5:10‎ שעות…“ — and ✕ „הסתר להיום“ hides it for the day. The night is kept only in memory on
  the phone: never stored, never in a backup, the data repo, Claude or a crash report.
- **Damaged-database protection:** if Kalil's data file is damaged, it is moved aside, never deleted — every copy is
  kept in Kalil's own folder. A calm screen („לא הצלחנו לפתוח את הנתונים“) offers „שחזר מהגיבוי האחרון“ (the newest
  backup from before the damage), „שתף עותק לבדיקה“ (after a warning) and „התחל מחדש“. While the file is damaged,
  backups, the sync and Health Connect imports wait, so nothing overwrites a good backup.
### Changed
- **Food item rows:** a meal of two or more foods shows one row per food under a small label (the time, „מ-Claude“,
  „הועתק“ or the My foods name). Each food can be edited (×½ ×1 ×2), moved, copied, selected or deleted on its own,
  with „בטל“ as always; a one-food meal looks as before. A closed day stays read-only.
- **Add food details:** the barcode button sits inside the search field („סריקת ברקוד“); after a scan, „סרוק עוד“ at
  the top of the tray scans the next item; tap an item in the tray to edit it there; back in Food, what you just
  added is tinted for 2 seconds (a still tint with reduced motion).
- Settings › Health is now „בריאות ושעון“ / "Health & watch".
- אימונים מהשעון דרך Health Connect („מהשעון“, נספרים פעם אחת), שורה קצרה אחרי לילה קצר (לא נשמרת), שורה לכל מאכל
  בארוחה, ברקוד בשדה החיפוש ו„סרוק עוד“, והגנה על קובץ נתונים פגום (נשמר בצד, לא נמחק, שחזור מגיבוי).
### Fixed
Found in the new 1.9.2 parts before release, each with a regression test (`ops/qa/bugs.md` BUG-106…BUG-109):
- A one-minute watch workout's Hebrew TalkBack sentence could crash its formatter (BUG-106).
- A photo waiting for review, selected together with an item row, now moves with it (BUG-108).
- A partial night read early no longer shows a false short-night line until 14:00: a short night is read again
  every 30 minutes until it is whole or it is 14:00 (BUG-109).
- Test isolation only (no change in the app): a share test of the damaged-file copy no longer breaks the next
  crash-report share test (BUG-107).
- תוקנו לפני השחרור: משפט TalkBack לאימון של דקה, תמונה שממתינה עוברת עם הפריט, שורת לילה קצר שגויה.
### Known issues
- After a **Replace** restore, watch workouts you deleted in the last 7 days may come back — the backup is the truth;
  delete them again (A-29).
- A workout typed **after** the watch's copy came in, or typed as a different type than the watch's ("Other workout",
  "Strength"), shows twice in Movement; the week's „X מתוך Y“ stays right. Delete one (R68).
- בעיות ידועות: אחרי שחזור „החלפה“ אימון מהשעון שנמחק ב־7 הימים האחרונים עלול לחזור; אימון שהוקלד אחרי הייבוא או
  בסוג אחר יופיע פעמיים בתנועה — מוחקים אחד.
### Tests
- `:core` 981, `:app` 2270 (0 failed), QA 903/903 flow cases (F66–F70 added).

## [1.9.1] — 2026-12-06 — the finish pass
Fixes only: no new features, no schema or backup change (schema 6, backup format 4). 69 bugs found by fresh reviewers,
journey tests J1–J20 and a full flow × shape pass were fixed, each with a regression test (`ops/qa/bugs.md`
BUG-035…BUG-105; one deferred to 1.9.2, one not reproduced).
### Fixed
- **Data safety:** a crafted backup's photo path can no longer read or write other app files; „צלם לאחר כך“ on a
  closed day keeps the photo after „ביטול“; an Undo racing a restore no longer writes old rows over restored data; a
  clock set far ahead or back no longer wipes or misorders the change journal.
- **Undo and „שינויים“:** an undo is refused, kindly, when something changed since (an item added to the meal, a later
  edit, a My foods edit); „נמחקו לאחרונה“ restores only what was deleted; an undone Health Connect weight stays undone;
  medication „בטל“ never erases a later edit, and Undo works on notifications from 1.9.0.
- **Closed days:** every way in (the edit sheet, the manual form, the label, move/copy, Claude's Accept, the widget's
  calorie cup, the photo review) asks „לפתוח ולהוסיף?“ and names the day; nothing waits only in memory; a closed day's
  home no longer asks for a meal.
- **Add food:** items saved on a step reach the meal tray; the tray shows only this meal's own adds; changing the meal
  mid-flow moves the tray; My foods and the label log onto the day you opened; one item can't go far above sane caps; a meal logged on another tab (also after a rotation) stays out of the tray;
  a damaged row with no valid calories no longer stops home, Food or its delete.
- **Navigation:** taps from a widget, shortcut or the evening check work after a rotation; tabs no longer stack after
  onboarding; a double tap opens a screen once; the change bar follows the new day after 04:00.
- **Sentences:** moves and copies name their items and count; home, Food and the tray show the same calories.
- **Large text (200 %) and TalkBack:** home's header, area cards, Food's rows, the calendar legend, „שינויים“ and the
  hero ring stay readable; row buttons in „שינויים“ say which change they act on; signed kg reads right in Hebrew.
- **Background work:** the hourly state push no longer cancels itself or piles up retries; the fasting notification
  comes back as soon as notifications are allowed again; micro-workout Done / Skip counts once per reminder.
- **Barcode:** with no usable camera, a kind message instead of a stuck screen.
- Copy: no „טעות“ in the weigh-in warning (Hebrew and English).
### Removed
- Code left over from 1.8 (old tile sheets, unused undo paths, about 60 unused strings). The retired release script
  only refuses to run.
- תיקונים בלבד: 69 באגים תוקנו — בטיחות נתונים, ביטול ו„שינויים“, יום סגור, הוספת אוכל, ניווט, טקסט גדול ו־TalkBack.

## [1.9.0] — 2026-12-05 — calm home, safe changes
### Changed
- **A calm home:** Today shows a short summary and cards for food, water, weight, movement and (when it's on)
  medication. A card opens its area, where you add and edit. The usual meal is one tap from home („כרגיל“).
- **New tabs:** Today · Food · Progress · More. Past days open from Food's calendar button („ימים קודמים“) — the same
  day list as before. Claude and the settings live in More.
- **Adding a meal stays in the meal:** add several foods one after another; the tray above the keyboard shows what you
  added, and „סיום“ takes you back.
### Added
- **Every change can be reversed:** after an add, edit, delete or move, a bar shows what happened with „בטל“. It stays
  on every tab until you close it — no timer. „שינויים“ lists the last 30 days of changes, and you can undo any of them.
- **A closed day stays closed:** after you close a day, its food can't be changed by accident. „פתח מחדש“ opens it in
  one tap; food that arrives from outside asks first and is never lost. Water stays open.
- A one-time card shows where things moved.
### Removed
- Swipe to delete. Scrolling never deletes; delete is in the ⋮ menu or the edit screen, always with „בטל“.
- בית רגוע עם כרטיסים, כל שינוי אפשר לבטל מ„שינויים“, יום סגור נשאר סגור, בלי מחיקה בהחלקה.

## [1.8.1] — 2026-12-03 — ready to share
### Changed
- **The public app:** Kalil now comes from GitHub Releases ("Latest"), signed with a private key, with its SHA-256
  next to the APK. It installs as a new app next to the old beta: back up in the beta, restore in the new app. The
  in-app "Update" link opens the latest release.
- **Calorie target:** a weight-loss target stays at or above your daily floor and never above what your body burns.
  When your floor is at or above what your body burns, the target is your maintenance, and Kalil says so kindly. New profiles get a floor of 1,200 or your resting
  burn, whichever is higher; your saved floor stays as it is. You can change it in Settings, with a warning.
- A goal weight below the healthy range for your height asks once more before it is saved.
- Photo sharing with the sync is off for new installs. The sync refuses to send data to a public repository.
- Bundled Claude instructions are general, with nothing personal in them.
### Fixed
- **Medication support:** a dose time after midnight lands on the right day; you can log a dose you already took; a
  schedule change shows in the dose history and the visit summary follows the plan that was in force; changing the
  schedule on a day you already took the dose keeps that day on the old plan.
- Reminders that can't show are not set; at least a minute between alerts; after a clock or time zone change the
  reminders are set again.
- Very long shared text and very large backup files are refused kindly instead of slowing the app.
- Saving a copy of data from a newer Kalil no longer changes that file and no longer freezes the screen.
- קליל הציבורית מ-GitHub Releases עם מפתח פרטי; יעד ירידה לא מעל מה שהגוף שורף; תיקוני מועדי תרופה ותזכורות.
### Privacy
- Crash reports are no longer saved to `Download/Kalil`: they stay inside Kalil, and Settings › About › "Share crash
  report" sends the latest one where you choose. Older reports already in `Download/Kalil` are left there — you can
  delete them. The copy in your backup folder's `logs/` stays.
- דוחות קריסה נשמרים עכשיו בתוך קליל ומשותפים רק כשאתה בוחר („שיתוף דוח קריסה“ באודות); קבצים ישנים בהורדות נשארים.

## [1.8.0] — 2026-12-03 — optional medication support
### Added
- **Medication support (off by default):** Settings › Advanced › "More modules" › „ליווי טיפול תרופתי“ / "Medication
  support". For people taking a prescribed weight-loss medication (weekly injections or daily pills). When it is off,
  nothing about it appears anywhere; turning it off later hides everything but keeps your data, and deleting is a
  separate step.
- **Doses:** your medications (free text or a short list of common names), a dose log with "Taken" from Today on a dose
  day, a reminder at the time you choose, "Later", a follow-up, injection site rotation, and editing the time of a
  taken dose. A dose is identified by its date, so a time-zone change never asks twice. Kalil never recommends or
  changes a dose.
- **Eating enough:** protein first and a protein gap chip, a kind line when yesterday's intake was very low (under 60 %
  of your floor), and a line about fluids.
- **Side effects:** a quick log with when to call your doctor and when to seek urgent care (from the leaflet).
- **Medical tasks:** blood tests, visits and refills, with reminders („מחר“ / „בוצע“).
- **Visit summary:** on demand, at week 4 and the day before a visit — text or PDF, since the last summary you shared.
- **Walking minutes** (for everyone, not only the module): minutes per week with a gradual weekly goal.
### Privacy
- Medication data stays on the phone: it is never sent to Claude or to your kalil-data repo, crash reports mask every
  text you typed in the module, and notifications show no details on the lock screen. It is in your local backups and
  Android's own backup.
### Known limits
- **Data change:** database schema 5 (new tables only, nothing removed) and backup format 4. Install over 1.7.0 — your
  data moves over by itself; older backups still restore and never wipe medication data.
- עברית: „ליווי טיפול תרופתי“ — מודול אופציונלי שכבוי כברירת מחדל: יומן מנות ותזכורת, חלבון קודם ואכילה מספקת, תופעות לוואי ומתי לפנות לרופא, משימות רפואיות, סיכום לרופא ודקות הליכה. הנתונים נשארים בטלפון בלבד, והאפליקציה לעולם לא ממליצה על מינון.

## [1.7.0] — 2026-12-02 — no day stays empty
### Added
- **Close the day:** one evening check (21:00 by default, inside your quiet hours it moves earlier; Settings ›
  Reminders). Each open meal gets one tap — light, regular or big (from your own last 28 days), "I didn't eat", or as
  usual. Late meal reminders fold into it, so there is one food notification in the evening. A meal you don't know
  never counts as zero; a day with nothing logged asks before it counts as a fasted day.
- **Snap for later:** the „צלם לאחר כך“ chip on each meal and a launcher shortcut keep a photo now; the meal counts as
  logged and the details wait for the evening — a rough size, or all the photos to Claude in one round.
- **Mornings:** when yesterday has open meals, Today offers to fill them in until noon — or not now.
- **Days logged instead of a streak:** "This week: 3 of 3" on Today and 8 weekly bars on Progress. Every logged,
  fasted or closed day counts; nothing resets to zero. A kind line after a gap: one day doesn't change the trend.
### Changed
- The adaptive target leaves out days closed as partial and days with photos still waiting; a fasted day counts as 0.
- Photos waiting for details are no longer turned into "failed" at start-up or restore, and backups keep them.
- Claude's hourly review doesn't ask about meals after the close-day time.
### Known limits
- **Data change:** database schema 4 (two new columns, nothing removed) and backup format 3. Install over 1.6.0 — your
  data moves over by itself; older backups still restore.
- The day starts at 04:00 for these rules (not a setting yet).
- עברית: סגירת יום בערב בהקשה אחת לכל ארוחה (קלה / רגילה / כבדה, „לא אכלתי“, כמו בדרך כלל), „צלם לאחר כך“ ותמונות ל-Claude בסבב אחד, השלמת אתמול בבוקר, ו„השבוע: 3 מתוך 3“ במקום רצף שמתאפס — ארוחה שלא ידועה אף פעם לא נספרת כאפס.

## [1.6.0] — 2026-11-30 — one job, one tool
### Changed
- **Manual entry searches as you type:** the name field suggests your foods and the bank; a pick fills the amount and
  calories. Calories alone are fine ("Quick calories").
- **Quick calories live in the search:** type a number in Add food and the first row is "Log N kcal" (1–2500). The
  separate quick-calories field is gone. Nothing found? "Not found? Add it by hand" opens manual entry with the name.
- **Claude is one split row:** "Snap in Claude | Paste" (the "+" sheet has 8 rows instead of 9). Paste is highlighted
  for 30 minutes after a Claude visit; Kalil never reads the clipboard to decide this.
- **One meal picker everywhere:** one row of 4 meals (breakfast · lunch · snack · dinner), chosen by the time; the
  amount step shows "For lunch ▾". "By the time" is gone.
- **Add food shows two lists:** "Usual now", then "Yours" (★ first), with no food twice; filters while typing.
- **One way to save to My foods,** and it asks when the name is taken: update (only your own food of the same kind) or
  save as new. ★ only pins. The craving sheet and the meal notification now offer your usual foods.
- **Barcode:** a product already in My foods logs as yours; not found offers Manual entry (the barcode is attached),
  Scan again or From the label. The Claude review and the edit sheet can swap an item for one of your foods, with Undo.
- One name for each thing in Hebrew and English.
### Fixed
- "Save as favorite" in manual entry could overwrite a bank or learned food with the same name.
### Known limits
- A pending "name taken" question or the quick-save Undo is lost if Android kills the app while it is open; nothing is
  written wrongly.
- No schema or backup change: install over 1.5.0, your data stays.
- עברית: הזנה ידנית עם חיפוש, קלוריות מהירות מתוך החיפוש, שורת Claude אחת („צלם | הדבק“), בורר ארוחה אחד, שתי רשימות בהוספת מזון, דרך אחת לשמור לאוכל שלי עם שאלה כשהשם תפוס, ותיקון באג שדרס מזון מהמאגר.

## [1.5.0] — 2026-11-30 — food bank and smart reuse
### Added
- **Food bank: 246 basic foods** (fruit, vegetables, bread and grains, dairy, eggs, meat and fish, oils, sauces and
  snacks), bundled in the app and read-only. Values per 100 g come from Israel's National Nutrition Database (Ministry
  of Health, data.gov.il, open licence), with a USDA FoodData Central fallback; each food has 1–4 home portions in
  English and Hebrew. Settings › Advanced › Food data credits both sources.
- **One search for all foods** (Add food, My foods, the ingredient picker): Hebrew and English, ignores niqqud,
  final letters and full/short spelling (יוגורט = יוגרט); your foods come first ("Yours"), then "Basics".
- **Usual now:** Add food and Today suggest what you usually eat at this hour (recency × closeness to the time).
  In the first week it is filled from the bank. One tap on a Today chip logs your usual amount.
- **Same as yesterday:** yesterday's meal is the first row of Usual now in Add food.
- **"Don't suggest"** on any suggestion; Settings › Advanced › Not suggested brings it back ("Suggest again").
### Changed
- A bank food you log becomes your own food (with its source line), so later logs use your last amount.
- A food you type by hand is remembered for next time (quick calories are not).
- A learned food never overwrites values you entered or values from the bank.
### Known limits
- Claude's meal recognition keeps its own baseline values, which can differ slightly from the bank's.
- "Don't suggest" is kept on this phone only; a reinstall forgets it.
- Corrections in the edit sheet do not update My foods yet.
- No schema or backup change: install over 1.4.4, your data stays.
- עברית: בנק של 246 מזונות בסיסיים ממאגר התזונה הלאומי, חיפוש אחד בעברית ובאנגלית, „עכשיו בדרך כלל“ ב„הוספת מזון“ וב„היום“, „כמו אתמול“, „אל תציע“, ומזון שרשמת נשמר כשלך.

## [1.4.4] — 2026-11-30 — hotfix: reminder settings and the weigh-in time
### Fixed
- **Settings › Reminders:** the "Notifications" and "Battery" cards were drawn on top of the "How often" choice and the
  reminder switches. They now sit below them, under "So reminders arrive".
- **The weigh-in reminder follows your wake-up time.** If you never changed its time (07:30) and you wake up later, it
  now comes 15 minutes after your quiet hours end instead of never, and Settings no longer shows the red quiet-hours
  warning for it. A time you picked yourself stays as it is.
- עברית: הכרטיסים „התראות“ ו„סוללה“ כבר לא מכסים את „כמה תזכורות“, ותזכורת השקילה מגיעה רבע שעה אחרי שעות השקט אם לא שינית את השעה שלה.

## [1.4.3] — 2026-11-12 — new icon: the aperture
### Changed
- **New icon: the aperture.** Six rounded blades around a coral centre on Kalil green = "snap your food". One mark for
  the home screen, the themed icon (Android 13+), every notification and the water tile; the old ring-and-check icon
  and the leaf in the status bar are retired.
- Test builds (alpha) are called "Kalil (alpha)" on a slate background, so they are never mistaken for the daily app.
  The daily app keeps its name, app id and key: install over 1.4.2, your data stays.
- עברית: אייקון חדש — הצמצם: אותו סימן במסך הבית, באייקון המעוצב, בהתראות ובאריח המים; גרסת האלפא נקראת „קליל (אלפא)“.

## [1.4.2] — 2026-11-12 — polish and a shorter Claude loop
### Added
- **Experiment, OFF by default: send the photo to Claude from Kalil** (Settings › זיהוי אוכל). Snap → take or pick a
  photo → "שלח ל-Claude" shares one re-encoded photo (no location data, ≤ 300 KB) together with the instructions. The
  1.4.1 copy-and-open route is always one tap away („לא עבד? העתק הוראות“). Photos live in the app's cache only and are
  deleted after 24 h. Kalil asks once „זה עבד?“.
- **Diagnostics** (Settings › מתקדם › About › אבחון): how long a meal through Claude usually takes, the last 7 meals,
  Kalil's own steps per meal, and how often „בא לי לנשנש“ was opened. Kept on the phone only; "Share report" sends it
  only when you tap it.
- The streak chip says "12 days" and explains the free missed day; a one-time hint shows that the rings explain
  themselves.
- Progress has a „עוד“ list (all weigh-ins, past fasts) with real buttons; the cards stack at large text.
### Changed
- Shorter card texts on Progress ("Average, no daily swings"; the 30-day card says "After a month of weigh-ins" — it
  needs a month, not two weeks).
- No favorites yet: one short line with a star instead of a heading and a sentence.
- The setup note no longer shows a developer folder name.
### Fixed
- After a restore, "Import complete" could show twice and the backup buttons could stay disabled.
- The app's install identity is no longer rewritten by statistics, and its file is synced to disk before it is
  replaced.
- עברית: ניסוי (כבוי כברירת מחדל) לשליחת התמונה ל-Claude מתוך קליל; מסך אבחון; „12 ימים“ ברצף; רשימת „עוד“ בהתקדמות; תיקון שחזור.

## [1.4.1] — 2026-11-11 — Snap in Claude works the first time
### Added
- **"צלם ב-Claude" copies Kalil's instructions and opens Claude** — paste them at the start of a new chat, attach the
  photo, send; Claude answers with a block Kalil imports. The instructions are generated from the `kalil-meal` skill
  at build time (one source). A one-time "Claude Project" setup (easier on a computer) turns the copying off.
- Tiles open a **7-day sheet**: weight, steps, workouts, quick exercises (their usual action stays one tap away).
- **Restore list** in Settings › Backups: every backup in the folder, newest first, with its kind and date.
- **Past fasts** from Progress.
### Fixed
- A reply without a block now offers to copy the instructions again; copied instructions are never imported as a meal.
- Named portions ("2 slices") keep their count and unit through edits, backup and restore.
- Quick calories typed fast could come out in the wrong order ("250" → "502").
- עברית: ״צלם ב-Claude״ מעתיק את ההוראות ופותח את Claude; גיליון 7 ימים לכל אריח; רשימת שחזור; צומות קודמים מההתקדמות.

## [1.4.0] — 2026-11-09 — logging like the best apps + stability
### Added
- **Edit any meal**: tap it — amounts (grams, portions, pieces), ×½ / ×2, meal, day and time, note; Save is
  always visible and swiping the sheet away keeps your change. Move or copy to another meal or day (up to a week
  ahead as "planned"), duplicate, and **"כמו אתמול"** in one tap. Long-press to select several; one Undo for all.
- **My foods & recipes**: per 100 g or per portion, named portions ("2 slices · 60 g"), create from a label when a
  barcode isn't found, recipes logged by grams or share; re-log with your last amount.
- **Drinks**: your usual cups, coffee/tea/juice with their calories (linked: delete one, both go; Undo brings both),
  a drinks timeline, the fluid goal explained, notification and widget cups with "נשמר · בטל".
- **Smart reminders**: water follows your pace; meal reminders offer "רשום כמו אתמול", your favorite, "צלם ב-Claude"
  (when installed), Later and Mute today; a "move your usual lunch time?" card.
- **Claude meals are first-class**: a corrected re-share updates the meal (one Undo, kcal diff), duplicates are
  caught, Claude's quantities are kept, drinks go to the drinks diary.
- **History**: a calendar to any day and the Diary day list; Recently deleted (30 days); fix or remove past weigh-ins.
### Fixed
- Stability: 55 state-machine findings — backups never overwrite newer data, restores resume safely,
  one alarm owner (reminders survive reboot, time and zone changes, no double posts), a double tap logs once,
  Undo reverses everything a log changed (incl. a broken fast), DST-correct fasting.
- Hebrew numbers read eaten-first ("1,130 / 1,950"); fasting threshold "up to X kcal".
- עברית: קליל 1.4 — עריכה, העברה והעתקה עם ביטול אחד, המאכלים שלי, שתייה עם קלוריות, תזכורות חכמות, ארוחות Claude מתעדכנות.

## [1.3.0] — 2026-11-09 — food recognition moves to Claude
### Changed
- **Snap and describe meals in the Claude app.** With the `kalil-meal` skill, Claude answers in one Hebrew line
  plus a block for Kalil. Share → Kalil (or copy — Kalil offers to import it, or "Paste from Claude") opens
  **Meal from Claude**: items, Claude's count and note, the meal and time prefilled, totals by the app, unsure
  items marked. Nothing is saved before Confirm; the same meal twice is caught ("You already added this meal").
- Every way it can go wrong says what happened and what to do: a question instead of a meal, a link instead of
  the answer, a cut-off block, a newer skill version — with Enter manually / Open Claude.
- The + menu starts with "Snap in Claude" and "Paste from Claude"; the first time it shows the three steps once.
  Meal reminders, the next-step card and widgets say "Snap in Claude"; "Ask Claude" replaces the in-app coach.
### Removed
- In-app photo and text recognition (Gemini), its key, model settings, test and diagnostics, the photo-key
  onboarding step (now "Claude recognizes food for you") and the in-app coach chat. The stored Google key is
  deleted from the phone. Photos that were still waiting become "enter manually" with the photo kept; all meals,
  old summaries and backups stay as they were (backup format unchanged).

קליל 1.3.0: זיהוי האוכל עבר ל-Claude — מצלמים ב-Claude, משתפים לקליל, בודקים ומאשרים. בלי מפתחות ובלי Gemini.

## [1.2.3] — 2026-11-09 — hotfix: Gemini models that answer new keys
### Fixed
- **Photo recognition works on new Google keys.** Google closed the 2.5 models to new keys (404 "no longer
  available to new users") and the "latest" Flash took over 24 s. The default is now the fast Gemini 3.5
  Flash-Lite; the fallback list is 3.x only (3.5 Flash-Lite → Flash-Lite latest → 3.8 Flash), and a stored 2.5
  model moves to the new default by itself.
- **Follows Google's own advice.** When Google answers "use models/X", Kalil tries X next and keeps it if it works.
- **The settings test doesn't give up on a slow model.** If the model doesn't answer in time, the test tries one
  faster model within the same 25 s and keeps it when it passes. Photos still get their full 45 s.
- Low thinking is confirmed in every request for 3.x and "latest" models (tested per model name).

קליל 1.2.3: זיהוי התמונות עובד עם מפתחות חדשים — מודל Gemini 3 מהיר, מעבר למודל שגוגל ממליצה עליו, ובבדיקה ניסיון אחד נוסף במודל מהיר יותר.

## [1.2.2] — 2026-11-09 — hotfix: photo recognition you can rely on
### Fixed
- **The photo-key test says what really happened.** Instead of "no internet or quota" for everything, it names
  the cause: Google didn't answer in 25 s, no connection, today's free use is over, too many requests this
  minute, Google busy, the model isn't in your key's free tier, the model is gone, or the key was refused —
  with a small "Details" line (kind · HTTP code · Google status · seconds; never the key). While it runs it
  shows the seconds, and it can't be started twice.
- **Faster, steadier answers.** Default model is the stable Gemini 2.5 Flash (was the moving "latest" alias);
  thinking is turned down per model family (2.5 Flash: off, Gemini 3: low) for meals and the coach, with one
  retry without it if Google refuses. Answers in several parts (newer models) are read correctly; cut-off or
  blocked answers are named.
- **Automatic fallback.** If a model is gone or not in your free tier, Kalil tries the next tested model and
  keeps the one that works ("now using …"). Advanced lets you pick a model from Google's list.
- **Meals never wait forever.** A refused key, a model outside the free tier, or a retired model now stops
  the retries and shows a Today banner with the fix; only temporary problems are retried.
- Connections give up after 15 s to connect, photo requests after 45 s. The last 20 AI calls are kept
  (without key or photo) and included in crash reports.
- עברית: בדיקת מפתח התמונות אומרת עכשיו בדיוק מה קרה (עם שורת "פרטים"), המודל ברירת המחדל יציב ומהיר יותר, ואם מודל לא זמין קליל עובר לבא בתור.

## [1.2.1] — 2026-11-09 — hotfix
### Fixed
- **Google's new photo keys work.** AI Studio now issues keys starting with "AQ."; the setup rejected
  them because it expected "AIza". It now accepts any real-looking key and lets the automatic test
  decide. The new keys are also hidden in crash reports and logs.
- עברית: מפתחות הצילום החדשים של גוגל (מתחילים ב-AQ.) מתקבלים עכשיו.

## [1.2.0] — 2026-11-08 (in testing) — Easy Mode, part 2
Daily comforts and one clear place for everything.
### Changed
- **Settings is a short list of places** (My backup, My day, Reminders, Photo recognition, Appearance, More) —
  each with its status in one line; a "fix" link opens the right place and Back returns where you were.
- **My backup:** one card says whether your data is protected, when the last backup ran and where; two buttons,
  the rest under "More options" — including a step-by-step "move your data" between beta and alpha. A found
  backup says which Kalil saved it and its version.
- **Today:** swipe a meal away (Undo brings it back); ‹ › shows earlier days so a forgotten meal goes on the right
  day; the unfinished Diary tab is gone. Tap the three rings for what they mean.
- **Cravings and fasting:** from the afternoon, "Craving something?" sits in the Snack section; the 10-minute wait
  keeps going when you leave and a notification tells you when it's over. The fasting card has Start fast / End fast.
- **Answers instead of silence:** the weigh-in notification says "Saved: 92.4 kg" or why not; a Health Connect "no"
  is explained with the permissions screen one tap away; a photo that wasn't saved says so, with Try again.
- **Easier onboarding:** "Step 3 of 6" on every screen; GitHub restore under "More ways"; after a restore you still
  get the three first-day tips. Errors name the field and its range; macros are spelled out.
- **Barcode:** a live scanner — point at the code, done (the photo way stays as a fallback).
- **Connecting Claude in 3 steps:** GitHub's key page opens filled in, "Paste" takes the copied key, Save checks the
  connection at once. A folder restore keeps the repository name and asks for both keys again.
### Fixed (independent first-time re-audit)
- On an earlier day, nothing lands on today by mistake; the weight chart reads left to right in Hebrew (a loss no
  longer looks like a gain); manual entry names the field that's wrong; "Restore this backup" right on the folder
  step; ending an early-started fast sticks; the water notification confirms what it saved.
- עברית: קליל ברור יותר בכל יום — מחיקה בהחלקה עם ביטול, ימים קודמים בלחיצה, טיימר נשנוש שממשיך גם מחוץ לאפליקציה, כפתורי צום בכרטיס, והגדרות כרשימה קצרה של מקומות.

## [1.1.0] — 2026-11-08 (in testing) — Easy Mode, part 1
Day one works without guessing.
### Changed
- **"Your day" sets itself:** change wake-up or bedtime and untouched meals move with it (with Undo). A problem
  shows right under its meal, with a one-tap fix ("Move to 09:00–10:30"); Continue never blocks — it fixes and
  tells you. A bedtime of 11:00 asks "did you mean 23:00?".
- **Settings take you there:** every banner, notification and "fix" button opens the exact Settings section.
  Notifications, battery and OnePlus background steps are explained first, open the right system screen, and
  confirm when they're on ("Great — it's set up"). The permission dialog no longer pops up unexplained.
- **Photo recognition in 2 minutes:** a guided step (open Google's page → paste → automatic test), in onboarding
  and in Settings. Without a key, the camera offers the setup or logging without a photo — no endless spinner.
- **One tap on the main button** shows every way to log, labelled; long-press still opens the camera.
- **Plain words:** no file paths or "token/API" jargon; the Claude tab appears once Claude is connected; the
  coach says it needs a key before you type. One name everywhere: קליל.
- עברית: קליל פשוט יותר מהיום הראשון — היום שלי מסתדר לבד, כל תיקון לוקח אותך בדיוק למקום, וזיהוי אוכל מתמונה ב-2 דקות.


## [1.0.2] — 2026-11-08 — hotfix
### Fixed
- **The keyboard can always be closed:** tap any empty space, or press Done on the last field of
  a step (onboarding weight, goal, manual target). Applies across the app.
- עברית: אפשר לסגור את המקלדת בלחיצה על אזור ריק או על "סיום".

## [1.0.1] — 2026-11-08 — hotfix
### Fixed
- **Onboarding crashed on the first digit of your weight.** The live pace preview treated "9"
  (on the way to "92") as a real weight; 1% of 9 kg is below the minimum pace, which made an
  empty range and crashed the app. Partial values are now ignored and the pace range can never
  be empty. Regression test types every keystroke.
- Hardening from a crash audit of every input field: the weight trend tolerates two weigh-ins on
  one day (possible after restoring an old backup), and time pickers tolerate an out-of-range
  stored time. Both with regression tests.
### Added
- **Crash reports you can share.** If Kalil ever crashes, the next start saves a report
  (versions, device, stack trace, recent app log) to `Download/Kalil/` and to `logs/` in your
  backup folder. Send the file to the architect — no computer or developer options needed.
- עברית: תוקנה קריסה בהזנת המשקל בהגדרה הראשונית; דוח קריסה נשמר ב-Download/Kalil ובתיקיית הגיבוי.

## [1.0.0] — 2026-11-08 (in testing) — Kalil 1.0
Design refresh, part 4: life modes, the Weekly Story and earned celebrations. Kalil 1.0 =
001 (all of v0.1–v0.7) + the full 002 design refresh, QA-tested end to end.
### Added
- **Life modes** — Normal · Sick · Travel · Break from the avatar menu (or offered after 2 quiet days).
  Sick and Break keep only water reminders, hide targets and pause streaks, fasting and workouts; Travel
  drops meal-window reminders. Days in a mode never change your calorie target. Set an end (3 days, a
  week) and Kalil goes back to Normal on its own. Claude adapts its tone.
- **Weekly Story** — every Monday from 06:00: five cards about the week that ended (best habit, eating,
  movement, weight trend, one focus), kind on a rough week, swipe or tap at your own pace; Claude can add
  a short note. Older stories stay in Progress.
- **Earned celebrations** — a short burst and a gentle buzz when a ring closes, a fast completes, the
  week's workouts are done or your trend hits a new low. Once each; just a line with Reduce motion.
- Long-press the kcal ring for a timeline of your day.
- עברית: מצבי חיים, סיפור שבועי, חגיגות קטנות על הישגים אמיתיים.
### Data
- Database version 2 (two new tables). Your data is kept as is; backups gain two optional lists and older
  backups still restore.

## [0.10.0] — 2026-11-08 (in testing)
Design refresh, part 3: lock screen, widgets, charts.
### Added
- While fasting, a quiet ongoing notification shows the countdown and progress on the lock screen, with
  End fast and +250 ml (Android 16: as a Live Update when the system allows it).
- New widgets: quick-log toolbar (water · camera · weight), today's checklist, and Today's kcal left with
  the next step — in your Kalil theme.
- Weight chart: 2W / 1M / 3M / All, a finger scrub with each day's value, the goal line (when it is near your weights) and a "lowest so far" note.
- Notifications: colors per topic, the meal photo on Claude's corrections, water progress.
- עברית: צום על מסך הנעילה, ווידג׳טים חדשים וגרף משקל לחקירה.
### Fixed
- Ending a fast early (from the notification or Today) removes the ongoing notification at once; a fast
  left open from an earlier night is closed correctly.

## [0.9.0] — 2026-11-08 (in testing)
Design refresh, part 2: bento Today, capture and continuity.
### Added
- Today in a fixed bento layout: the ring (or the fast) on top, the next step, water at the start, weight
  and steps beside it, and one spotlight (meal window, workout or micro-workout) that changes — nothing
  else moves while you look. One column at large font sizes.
- The camera button opens the camera; long-press (or TalkBack "More ways to log") opens six ways to log.
- Review: analysis status in the photo, items appear one by one, "Check portion" / "Not sure" badges,
  a toolbar that stays above the keyboard.
- Screens connect: the ring and weight tile open Progress, the camera button opens Review, a meal opens its
  details — with fades when reduce motion is on; predictive back.
- Performance tests and a Baseline Profile generator (run on the phone).
- עברית: מסך היום החדש בתבנית קבועה, מעברים רציפים ומסך בדיקה משופר.

## [0.8.0] — 2026-11-08 (in testing)
Design refresh, part 1: themes, motion and haptics.
### Added
- Settings › Appearance: five themes (Kalil, Forest, Ocean, Sunset, Mono), light/dark, contrast
  (standard/medium/high or follow the phone), reduce motion, true black — saved in backups.
- Saving a meal: the button turns into a check with a confirm vibration, then you're back on Today.
- Invalid numbers shake with a gentle "no" vibration; +250 ml water ticks.
### Changed
- Stronger data colors in light mode (better contrast); one shape scale; one set of motion tokens
  (numbers and rings never overshoot).
- עברית: חמש ערכות נושא, ניגודיות, פחות תנועה ורטט עדין כששומרים.

## [0.7.2] — 2026-11-08 (in testing)
Carry-over hardening from the 001 QA pass.
### Added
- Onboarding "Your day": wake-up and sleep set quiet hours, meal times editable; three tips on the first Today.
- Settings › Backups lists the safety copies kept before a restore — restore or delete them.
### Changed
- Weekly review every Sunday at 21:00; Claude's daily summary at 22:00 (or 30 min before your quiet hours).
- A meal edit that collides with a newer change keeps your draft: "Keep mine" or "Use latest".
- Claude corrections carry the meal version they were written for — never applied over a newer edit.
- Backups also carry the Claude hourly limit and the Health Connect steps switch.
### Fixed
- A correction for a deleted meal closes by itself; handling a message clears its bundle notification.
- עברית: הגדרת היום שלך בהתחלה, סיכום שבועי ב-21:00, ועותקי ביטחון שאפשר לשחזר.

## [0.7.1] — 2026-11-08 (stable candidate — owner QA pass, then the owner tags)
Polish and full QA: every flow tested in six shapes, risk controls.
### Added
- Risk controls: GitHub token expiry reminders and a Today banner when the token is rejected;
  AI success/failure count; weekly reminder self-check; integrity check that pauses
  automatic backups when data suddenly shrinks; backup-age banner; photo storage meter and
  keep-photos choice; "Claude hasn't reviewed for 3 h" warning; log redaction;
  monthly restore drill; Claude risk watch in the review prompt.
- R8 + resource shrinking (release 16.5 MB) with a release smoke test; "What's new" after updates;
  switches announce what they control (TalkBack).
- QA: 120 flow cases, 100 % covered; persona fixtures; coverage matrix `ops/qa/coverage.md`.
### Fixed
- Onboarding keeps its values (process death, system Back); goal must be below today's weight.
- Restore applies the language, asks for keys again and arms reminders, fasting and workouts at once.
- A meal edit never drops a Claude correction accepted meanwhile; an old correction is never applied
  over your newer edit (you review it in the feed).
- Language switch in Settings is saved to the profile (backup, AI prompts).
- A photo waiting for AI counts as logged (no "did you eat?" reminder).
- Self-checks and workout "Later" respect quiet hours; token reminder says the real days left.
- 200 % font: meal times and workout rows wrap cleanly.
- עברית: גרסה יציבה לבדיקה — בדיקות מלאות לכל זרימה, הגנות מפני סיכונים ותיקוני באגים.

## [0.7.0] — 2026-11-08 (in testing)
In-app coach chat & weekly review.
### Added
- `CoachContextBuilder` and weekly stats in `:core` (test-first): a deterministic context ≤ 2k
  tokens; numbers always fit, notes are trimmed; nothing invented for missing data.
- Coach (Claude tab › Ask the coach): Gemini answers with today's numbers, 14 days, goals,
  patterns, Claude's coach notes and food knowledge — suggestions only, it can't change data.
- Weekly review every Sunday 20:00 (caught up if missed): numbers always, a short AI narrative
  when available; Progress › Last week, a notification, and `summaries/weekly/` in `kalil-data`.
### Changed
- CI: Robolectric's Android jar now comes through Gradle (no runtime download flakes).
- עברית: מאמן בצ׳אט וסיכום שבועי ביום ראשון בערב — רק הצעות, בלי לשנות נתונים.

## [0.6.0] — 2026-11-08 (in testing)
Workouts, micro-workouts & steps.
### Added
- Workout rules in `:core` (test-first): weekly adherence, week streaks, evening nudge, run pace,
  micro-workout prompt times, Move ring.
- Settings › Workouts & micro-workouts: weekly plan (default Run/Gym/Home, 3 a week), reminders at
  workout time, a 19:00 "even 15 minutes counts" nudge only when not done.
- Log a workout from Today (run/walk: distance + duration → pace; gym/home: duration + note).
- Micro-workouts: 3 prompts a day (10:00–19:00) with Done · Later · Skip in the notification, seeded
  exercises in your language, a daily tally on Today.
- Steps from Health Connect (optional), daily step goal and walk reminder.
- Progress › Workouts; Claude's day file now includes steps, workout and micro-workouts.
- עברית: אימונים, מיקרו-אימונים וצעדים — תזכורות עדינות, בלי אשמה.

## [0.5.0] — 2026-11-08 (in testing)
Organized eating, mindful snacking & fasting.
### Added
- Fasting state machine, floor safety and eating-pattern stats in `:core` (test-first): cut-off and
  intermittent plans (14:10 / 16:8 / 18:6 / custom, windows across midnight), break-early recorded
  neutrally, a fast never pushes the day under the calorie floor.
- Settings › Meal times & fasting; food outside meal times or after the cut-off asks one skippable
  "what brought this on?" question.
- "I want to snack": what's left today, planned snacks that fit, a 10-minute wait-with-water timer.
- Live fasting card on Today, window-open / closing-soon / kitchen-closing notifications, fast log,
  "Break the fast now?" before logging inside a fast.
- Progress › Eating patterns from 7 days of data, plus fasts reached vs planned.
- עברית: זמני ארוחות, "בא לי לנשנש", צום עם טיימר ודפוסי אכילה — בלי אשמה.

## [0.4.0] — 2026-11-08 (in testing)
Weight trend & adaptive target.
### Added
- Weight trend in `:core` (test-first): missing days interpolated, EWMA α = 0.1, a weigh-in more
  than 2 kg off the trend needs confirming.
- Weekly adaptive target in `:core` (test-first): 21-day window, complete-day rule, ≥ 10 of 14
  days, 0.7/0.3 smoothing, ±150 kcal per week, floor and pace cap re-applied, maintenance proposal
  and regain alert.
- Progress: chart of weigh-ins + trend, 7/30-day change, weekly targets with their reason, switch
  to maintenance; weigh-in dialog warns about unusual values.
- Sunday update of the target with one short notification; Today, widgets and the Claude export
  use it.
- Optional Health Connect weight import — a weight you type always wins.
- "Mark day complete" on Today.
- עברית: מגמת משקל חכמה ויעד קלוריות שמתעדכן כל שבוע לפי מה שבאמת קורה.

## [0.3.0] — 2026-11-08 (in testing)
Water & basic-habit reminders.
### Added
- Reminder rules in `:core` (test-first): water every 90 min 08:00–21:00 unless the goal is
  met, a meal reminder 45 min after a window with nothing logged, morning weigh-in only if not
  weighed, quiet hours 22:30–07:00, snooze.
- Water sheet on Today: +250 / +500 / custom, today's log with remove, undo.
- Reminder notifications with direct actions: +250/+500 ml, 📷 Snap, inline weigh-in, Later;
  exact alarms with fallback, re-armed after reboot and updates.
- Settings › Reminders: per type on/off, interval, times, one quiet-hours setting (also used
  for Claude's messages) and a reminder-reliability check.
- Onboarding "reminders that arrive" step: notifications permission, battery optimization,
  OnePlus guidance.
- Home-screen widgets (4×2 calories + water + snap, 2×1 water) and a "+250 ml" quick-settings
  tile.
### Fixed
- Two reactions to the same Claude message at once (e.g. a reply and 👍) no longer overwrite
  each other.
- עברית: תזכורות למים, לארוחות ולשקילה עם פעולות ישירות מההתראה, ווידג׳טים למסך הבית.

## [0.2.0] — 2026-11-08 (in testing)
Claude companion.
### Added
- Claude sync with your private `kalil-data` repo: debounced uploads 07:00–23:00, fresh
  `state/now.json` at :50, pulls every 15 min and on app open; day files, profile, 30-day
  summary, daily snapshot, opt-in meal photos and your replies/outcomes.
- Restore from GitHub in onboarding — repo + token saved only after a successful restore.
- Deterministic delivery rules in `:core`: deliverAt/expiresAt, quiet hours, up to N per hour
  (1–10, default 6, scaled by intensity) with overflow bundled, 23:00 summary always, dedupe
  24 h, 5-min bundling, acted/ignored outcomes.
- Outbox import with validation and 14-day cleanup; notifications at the exact time with
  Accept/Dismiss; Claude tab with pinned corrections (Accept/Edit/Dismiss through the same
  validator), cards (diff/progress/table/checklist), quick replies, text replies, 👍/👎.
- Setup docs for the data repo and the hourly Claude scheduled task.
### Fixed
- Localized dates in Settings and onboarding no longer appear scrambled in Hebrew.
### Safety
- A phone that never restored from GitHub never uploads over the data there — you choose
  "Restore from GitHub" or "Replace". A Claude proposal is applied at most once.
- עברית: Claude מצטרף — סקירה כל שעה, תיקונים לאישור שלך, והתראות בזמן הנכון.

## [0.1.0] — 2026-11-07 (in testing)
Log food fast and never lose data.
### Added
- Restore-first onboarding: restore from a backup folder (Replace/Merge), or start fresh with a
  required backup folder, profile and goal with a live, explained calorie target.
- Today: calories left (neutral "+over", never red), protein, daily rings, next action, water
  +250, weight, meal timeline by window, camera-first capture button.
- Logging: photo → Gemini analysis → review (editable portions, "oil/butter/sauce?" question) →
  confirm; describe in words; barcode (ML Kit + Open Food Facts); manual entry; favorites and
  recents in two taps; edit/delete with undo.
- Data safety: versioned JSON backups to your folder (atomic, 14 dailies, photos), Android
  backup rules, export/import, restore from folder, safety copy before Replace, never
  overwriting a newer or existing backup.
- English and full Hebrew (RTL), light/dark, 200% font, screenshot-tested.
- CI, dev pre-releases and tagged releases with one permanent signing key.
- עברית: גרסה ראשונה — רישום אוכל מהיר (צילום, מועדפים, ברקוד, טקסט) וגיבוי שלא מאבד נתונים.
### Added
- Product specification, constitution, design system, UX flows, stack, tasks (no app code yet).
- תכנון מלא: אפיון, חוקה, מערכת עיצוב, מסכים ומשימות.
