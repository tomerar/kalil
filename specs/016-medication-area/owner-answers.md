# 016 Medication area — owner answers (working record)

Draft record of the owner's answers during the 016 design rounds. Becomes `spec.md › Clarifications` once the spec is written.

## 2026-12-10 — before research
- Weekly vs daily = the medication type (weekly injection, daily pill); both are supported.
- Needs: remember and mark the dose; see that it works; get through hard days; learn helpful things. Medical tasks and doctor prep: low priority (he keeps a calendar).
- A dose taken early or late counts for the nearest week; the fixed weekday stays.
- Reminder: the evening before (plus the dose-time reminder).
- Scope: a full area like Weight.
- Colour: medication gets its own area colour (replaces the earlier "calm Kalil colour" answer).

## 2026-12-10 — round 1, after the research report
| Question | Answer |
|---|---|
| Area colour | Berry / plum (working value `#A23670`; final tone set by contrast checks in light and dark) |
| Top of the area | „השבוע“ hero (layout A in the report) |
| Estimated drug-level curve | **Yes, labelled as an estimate** — conflicts with D-80 as written; needs a new decision (D-119) with guardrails, see round 2 |
| Learning content | Short in-app cards in Hebrew/English, each with a source, one shown at the right moment; works offline |

## 2026-12-10 — round 2
| Question | Answer |
|---|---|
| Drug-level curve form | **Estimated mg, like Glapp** — confirmed after being told it amends D-80 and the app will be public; **with safety guardrails** (below) |
| Hard-day help | Only when he marks it („קשה לי היום“); nothing appears on its own |
| Dose notification | „נלקח“ · „אחר כך“ · „לא לקחתי“; tap opens the medication area; one follow-up +2 h (never after 22:00) that replaces the first, then silence; after „נלקח“ the notification becomes „נרשם · בטל“ |
| Hunger / food noise | One optional daily question „כמה רעב היום?“ 0–10, shown as a weekly line against his own start; a skipped day changes nothing |

### Guardrails for the estimated level (to become D-119, amending D-80)
- The dose amount becomes a number he types (mg). It is used only for the estimate — never compared, suggested or checked.
- The model runs only for a listed active ingredient with a label half-life and its source (tirzepatide, semaglutide). "Other" = no curve.
- Labelled „הערכה לפי מודל ממוצע, לא מדידה“ with „איך חישבתי“ (P18): model, half-life, source.
- No threshold lines, no "low" colour, no wording that ties the level to when to inject.
- The curve never drives reminders or any copy; everything else in D-80 stays (no missed-dose rules, no titration, never take/skip).
- Calculation in `:core`, test-first; nothing from it is saved.

## 2026-12-10 — round 3, after the prototype (owner: "looks really good")
- **Home (Today) shows nothing about medication** — it is optional and private. Today stays as it is in 1.9.6 minus the medication card. The area is reached from More and from the notifications. Only the medication area changes.

| Question | Answer |
|---|---|
| Several medications (up to 5 active) | One hero for whatever is nearest/needs action; every other medication is a compact row under it with a one-tap mark |
| „אחר כך“ in the dose notification | Silence until the single follow-up (+2 h, never after 22:00), then silence until he marks in the app (replaces 3 × 30 min) |
| An unmarked dose keeps asking until | The evening before the next dose; then it moves to history as „לא סומן“, silently, and can be corrected there |
| Evening-before reminder | 20:00 by default, changeable per medication, can be turned off on its own (quiet channel) |
| A dose change (e.g. 2.5 → 5 mg) | Counts from the next dose he marks; older marks keep their amount; the chart starts a new dose period |
| Supply (pens/doses) | Yes: doses left + a reminder to buy |
| Supply reminder | A quiet line in the area at 2 doses left; at 1 left, one line inside the evening-before notification (no extra notification); „קניתי עט“ resets the count |
| Hunger question | Only in the area, no notification |
| 1.8 side-effect chips + dot strip | Move inside „קשה לי היום“; the unlabeled dot strip becomes a dated table in Tools; recorded data kept |
| Medical tasks, visit summary, week-4 summary offer | In Tools; no offers on the area itself; task reminders keep working |

## Owner review of the screens board (2026-12-10)
The owner looked at the board on the phone and named three faults; all fixed in the prototype and board:
1. **The minus was on the wrong side** („2.4–“ instead of „−2.4“). Cause: a leading minus in an RTL line takes the
   line's direction. Spec rule: every signed number in the area goes through `signedRun` (`APP/ui/components/Format.kt:132`,
   LTR isolate + LRM), same as the rest of the app; a screenshot test in Hebrew checks it.
2. **The week ring was not centred** — the label sat on the ring's stroke, and an empty segment drew a stray dot at its
   end. Spec rule: one centred block inside the ring („יום“ small, the number large, „מתוך 7“ small); empty segments
   draw nothing (no zero-length round caps).
3. **The drawn body figure looked bad.** Replaced by a site grid: rows בטן / ירך, columns ימין / שמאל, 60 dp buttons;
   the suggested site is preselected with „מוצע“, last week's site says „בשבוע שעבר“; arms appear only when turned on
   (`SitesOff.DEFAULT_OFF`), with one line saying so. No body drawing anywhere in 016.
Also: the last dose and site moved from the hero text into a chip, so the hero text never wraps a site name.

## 2026-12-10 — round 6 (before the final spec)
| Question | Answer |
|---|---|
| The More tile (anyone holding the phone can see More) | Live state („היום · 10:00“, „נלקח ✓“), no name or dose |
| Notification text when unlocked | With the medication name (the lock screen stays „תזכורת מקליל“) |
| „קניתי עט“ with one dose still left | The recommended, safe count: add a pen to what is left (1 + 4 = 5); "we don't play with medication" |
| Version | 1.9.7 |
| The 1.8 protein-first chips (Today, from 15:00) and the low-intake line (close-day) | Move into the medication area; home stays exactly as without the module |
