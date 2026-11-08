# QA report — v1.0.0 (Kalil 1.0 · 002 Phase 16 + full regression)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
US-D8: life modes (FR-D09), the Weekly Story (FR-D10), earned celebrations and a hidden delight — T229–T239.
**Full regression (T240):** F01–F19, every shape, through the whole automated suite; the screenshot matrix
(light/dark × en/he × 100/200 % for every component and screen, plus all 5 themes) re-recorded and verified;
the database migration 1 → 2 and every backup fixture (old `backup-v1.json` + 6 personas) restored.

## Coverage (`android/scripts/qa_coverage.py --check`)
**176 / 176 cases (100 %)** — every flow F01–F19 in six shapes; nothing planned or open.

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery |
|---|---|---|---|---|---|---|
| F17 Life modes | G1 Sick/Travel table on reminders, fasting, Today, widgets · G2 TDEE excludes mode days | B1 planned end passed → Normal on resume | M1 Travel + time-zone change | E1 mid-day start covers the day; paused week streak | — | R1 backup/restore + `profile.json`; merge with two open periods |
| F18 Weekly Story | G1 Monday 06:30 → 5 stored cards, once | B1 < 3 logged days → kind rough story | M1 Claude note missing → complete; fills in later | E1 Hebrew mirrors · E2 no auto-advance, one readable node per card | I1 process death → same card | — |

Rules in `:core` written test-first: `LifeModeRules`, `WeeklyStoryBuilder` (incl. the "rest" story),
`Milestones` (celebrations, new trend low), `TodayRules` (life-mode suggestion, calm card).

**Open S1/S2: 0.**

## Data safety
- `MIGRATION_1_2` only creates two tables; `MigrationTest` seeds v1 rows (incl. a tombstone and an active
  fast) and proves every value survives. Exported schema `2.json` committed. Destructive fallback off.
- Backup `formatVersion` stays 1 with two optional arrays; old files restore unchanged; stories merge by week.
- Backup trigger now also watches `life_mode` and `weekly_story` (found by the gate).

## Risks
R01–R22 unchanged. Added **R23** (a life mode left on hides reminders → chip, planned end, auto-end, Claude
check-in after 14 days), **R24** (first migration on the owner's alpha → CREATE-only, tested, backups),
**R25** (celebrations feel childish → earned only, once each, reduce-motion path).

## Checkpoint review (independent reviewer)
1 HIGH (ring tap no longer opened Progress), 6 MEDIUM (sheet could show a stale mode; Today, widgets and the
Weekly Story ignored life modes; a merge could leave two open periods; length chips at 200 %), 7 LOW.
All HIGH/MEDIUM and 6 LOW fixed with regression tests; 1 LOW accepted (celebration keys are device-local).
Details in `ops/questions.md`.

## Known issues
- After a reinstall + restore, today's milestones may celebrate once more (keys aren't backed up).
- The Weekly Story narrative from Claude appears only after Claude's Monday run (07:00) — the cards come first.

## Recommendation
**Ship v1.0.0** to owner testing; device script in `ops/manual-tests.md` › v1.0.0 (~25 min, install the beta over the
current app — never uninstall).
