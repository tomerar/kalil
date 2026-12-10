# Screen map: every 1.9.6 medication item → its 1.9.7 place (016, SC-MA2)

The 1.9.6 places are listed from `main` @ 1b2624e (`MedicationScreen.kt:99-160`, `MedicationPlace.kt`, `TodayScreen.kt`, `MedAlarmPlanner.kt`).

**Taps** are counted from the area (A), from More (M = A + 1), or from Today (T). "Kept" = same behaviour; "Changed" = see the FR.

The builder fills the **Test** column at T735. Every row needs either a test name (`F9x_…`) or a manual case.

| # | 1.9.6 item (place) | 1.9.7 place | Taps 1.9.6 → 1.9.7 | Status | Test |
|---|---|---|---|---|---|
| 1 | Today medication card: due line + „נלקח“ (`MedicationCard`) | The area hero + bottom pill; the notification | T 1 → M 2 (area 1) | Changed (FR-MA01, MA43) | |
| 2 | Today card „מתי?“ when-sheet (`DoseSheet`, `takenChoices`) | The mark sheet (FR-MA41) | T 2 → A 2 | Changed | |
| 3 | Today card site chips (`SiteChips`) | The site grid (FR-MA42) | T 2 → A 2 | Changed | |
| 4 | Today hero protein-gap chips (`ProteinGapChips`) | Feel sheet › „קשה לי היום“ (FR-MA86, MA89) | T 0 → A 2 | Changed (owner 2026-12-10) | |
| 5 | Close-day low-intake line (`LowIntakeHeader`) | The area line under the hero (FR-MA90) | T 0 → A 0 | Changed (owner 2026-12-10) | |
| 6 | RemindersOffCard | The area line „ההתראות כבויות…“ + Tools › „תזכורות“ | A 0 → A 0 | Kept (restyled) | |
| 7 | Week-4 summary offer card (`week4Offer`) | Removed from the area; the summary is in Tools (FR-MA96) | A 0 → A 2 | Changed (owner round 5) | |
| 8 | „התרופות שלי“ list + rows (`MedicationRow`) | The hero + rows (FR-MA34); full list in Tools › „התרופות שלי“ | A 0 → A 0 / 2 | Changed | |
| 9 | Row „ערוך“ | ⋮ „ערוך את {name}“; Tools › „התרופות שלי“ | A 1 → A 2 | Kept (moved) | |
| 10 | Row ⋮ „רשום מנה נוספת – רק אם הרופא הורה כך“ (`logExtra`) | ⋮ „מנה נוספת“ (FR-MA46) | A 2 → A 2 | Kept | |
| 11 | Row „סיום טיפול“ (no confirmation) | Tools › „התרופות שלי“ › end, with a confirmation and undo (FR-MA97) | A 1 → A 4 | Changed (safer) | |
| 12 | „הוסף תרופה“ button | ⋮ „הוסף תרופה“; the empty hero; Tools › „התרופות שלי“ | A 1 → A 2 | Kept (moved) | |
| 13 | „פתח סיכום לביקור“ button | Tools › „סיכום לביקור אצל הרופא“ | A 1 → A 2 | Kept (moved) | |
| 14 | „איך אתה מרגיש?“ title + „מתי לפנות לעזרה“ | The feel row + ⋮ „מתי לפנות לעזרה“ + the end of the hard-day help (FR-MA88) | A 1 → A 2 | Kept (moved) | |
| 15 | 13 side-effect chips + severity (`SideEffectChips`) | Feel sheet › „קשה לי היום“ › „מה מרגיש?“ (FR-MA85) | A 1 → A 3 | Kept (moved; owner round 5) | |
| 16 | Fluids line after vomiting/diarrhoea | Same place, same rule (FR-MA85) | — | Kept | |
| 17 | Symptom dot strip (`SymptomDots`) | Tools › „תסמינים“, a dated table (FR-MA94) | A 0 → A 2 | Changed (owner round 5) | |
| 18 | Medical tasks (`MedTasksSection`) | Tools › „משימות רפואיות“, now with edit and delete | A 0 → A 2 | Changed | |
| 19 | „מנות שנרשמו“ (12) + edit (`DoseHistory`, `editDose`) | Tools › „היסטוריית מנות“ (all), with edit and late answers (FR-MA95) | A 1 → A 3 | Changed | |
| 20 | „רשום מנה שלקחתי“ (only with empty history) | The hero / pill (FR-MA43); History answer | A 1 → A 1 | Changed | |
| 21 | „אזורים אחרונים“ (8) (`LastSites`) | Tools › „מקומות הזרקה“ (+ the hero chip „האחרונה“) | A 0 → A 0 / 2 | Changed | |
| 22 | Sites on/off (in the form) | Tools › „מקומות הזרקה“ | A 3 → A 2 | Kept (moved) | |
| 23 | Walking bar (`WalkingBar`, `WALKING_IN_MODULE`) | Removed from the module; Movement area and Today's movement sheet keep it (`WorkoutsCard.kt:87`, `DetailSheets.kt:67`) | — | Removed here (G-18) | |
| 24 | „הסתיימו“ list | Tools › „התרופות שלי“ › „הסתיימו“ | A 0 → A 2 | Kept (moved) | |
| 25 | Footer (about / privacy line) | ⋮ „על הליווי“ | A 0 → A 2 | Kept (moved) | |
| 26 | Settings place ⋮: about, when to get help, off, delete | The area ⋮ (FR-MA12); the switch also stays in Settings › Advanced | S 2 → A 2 | Kept (moved) | |
| 27 | Settings place undo (snackbar) | The area change bar (FR-MA14) | — | Kept (moved) | |
| 28 | Intro (first on) + first-dose flow (`FirstDose`) | The same, then the 3-step form (FR-MA100) | — | Kept + changed form | |
| 29 | Add/edit form (one screen) | 3 steps for new; one page for edit (FR-MA100) | — | Changed | |
| 30 | Dose notification: „נלקח“, „אחר כך“ ×3 / 30 min, follow-up „לא עכשיו“ | „נלקח“ · „אחר כך“ · „לא לקחתי“; one follow-up (FR-MA52…MA56) | — | Changed (owner round 2/3) | |
| 31 | Answer notification with undo | The same, plus „נרשם: לא נלקח“ | — | Kept + added | |
| 32 | Task notification: done / tomorrow / undo; „הכן סיכום“ | The same actions; date in words; the tap opens Tools (FR-MA59) | — | Kept + fixed | |
| 33 | More tile „התרופה שלי“ (neutral) | „טיפול תרופתי“ with live state, berry (FR-MA02) | M 1 → M 1 | Changed | |
| 34 | Visit summary text/PDF (`VisitSummaryScreen`) | Tools › summary, unchanged | A 1 → A 2 | Kept | |
| 35 | Module off / delete all (Settings › Advanced) | Kept in Settings + area ⋮ | — | Kept | |
| 36 | Off ranges (`offRangesJson`: the stretches the module was off, written by `setEnabled` :253-263) | Unchanged and automatic: no due inside a range asks, rings or counts as „לא סומן“ | — | Kept | |
| 37 | Schedule timeline (recorded, never shown) | Shown in History (G-20) | — | Added | |
| 38 | Fluids line in Today's water sheet and the Water area (`TodayScreen.kt:466-470`, `AreaScreens.kt:185-199`, `ModuleEntry.FLUIDS_LINE`) | Feel sheet › „קשה לי היום“ (A-2) | T 1 → A 2 | Changed (P19) | |
| 39 | First-meal protein hint on the Today hero (`med_protein_first`, `TodayHero.kt:131-139`) | Feel sheet › „קשה לי היום“, above the protein-gap chips (A-2) | T 0 → A 2 | Changed (P19) | |
| 40 | The medication line in the global What's new (`WhatsNew.kt:116-120`) | A one-time line in the area on the first 1.9.7 open (A-2) | — | Changed (P19) | |
