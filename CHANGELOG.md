# Changelog

All notable changes to Kalil. Format: [Keep a Changelog](https://keepachangelog.com/),
versions follow SemVer. Each entry: English + one Hebrew summary line.

## [Unreleased]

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
