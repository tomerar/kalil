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
