# Changelog

All notable changes to Kalil. Format: [Keep a Changelog](https://keepachangelog.com/),
versions follow SemVer. Each entry: English + one Hebrew summary line.

## [Unreleased]

## [0.2.0] — 2026-11-08 (in testing)
Claude companion (US8).
### Added
- Claude sync with your private `kalil-data` repo: debounced uploads 07:00–23:00, fresh
  `state/now.json` at :50, pulls every 15 min and on app open; day files, profile, 30-day
  summary, daily snapshot, opt-in meal photos and your replies/outcomes (T048–T050).
- Restore from GitHub in onboarding — repo + token saved only after a successful restore (T051).
- Deterministic delivery rules in `:core`: deliverAt/expiresAt, quiet hours, up to N per hour
  (1–10, default 6, scaled by intensity) with overflow bundled, 23:00 summary always, dedupe
  24 h, 5-min bundling, acted/ignored outcomes (T052–T053).
- Outbox import with validation and 14-day cleanup; notifications at the exact time with
  Accept/Dismiss; Claude tab with pinned corrections (Accept/Edit/Dismiss through the same
  validator), cards (diff/progress/table/checklist), quick replies, text replies, 👍/👎 (T054–T056, T059).
- Setup docs for the data repo and the hourly Claude scheduled task (T057–T058).
### Fixed
- Localized dates in Settings and onboarding no longer appear scrambled in Hebrew.
### Safety
- A phone that never restored from GitHub never uploads over the data there — you choose
  "Restore from GitHub" or "Replace". A Claude proposal is applied at most once.
- עברית: Claude מצטרף — סקירה כל שעה, תיקונים לאישור שלך, והתראות בזמן הנכון.

## [0.1.0] — 2026-11-07 (in testing)
Log food fast and never lose data (US1 + US2).
### Added
- Restore-first onboarding: restore from a backup folder (Replace/Merge), or start fresh with a
  required backup folder, profile and goal with a live, explained calorie target (T032, T035).
- Today: calories left (neutral "+over", never red), protein, daily rings, next action, water
  +250, weight, meal timeline by window, camera-first capture button (T036).
- Logging: photo → Gemini analysis → review (editable portions, "oil/butter/sauce?" question) →
  confirm; describe in words; barcode (ML Kit + Open Food Facts); manual entry; favorites and
  recents in two taps; edit/delete with undo (T037–T047).
- Data safety: versioned JSON backups to your folder (atomic, 14 dailies, photos), Android
  backup rules, export/import, restore from folder, safety copy before Replace, never
  overwriting a newer or existing backup (T025–T034).
- English and full Hebrew (RTL), light/dark, 200% font, screenshot-tested (T011–T012, T095–T099).
- CI, dev pre-releases and tagged releases with one permanent signing key (T001–T010).
- עברית: גרסה ראשונה — רישום אוכל מהיר (צילום, מועדפים, ברקוד, טקסט) וגיבוי שלא מאבד נתונים.
### Added
- Product specification, constitution, design system, UX flows, stack, tasks (no app code yet).
- תכנון מלא: אפיון, חוקה, מערכת עיצוב, מסכים ומשימות.
