# Bugs

Template: docs/qa-strategy.md §5. Newest first.

### BUG-001 Weigh-in field has no accessible name — S3 — status: verified
Flow: F08 (shape: bad, a11y)  ·  Build: 0.4.0
Steps: 1. Today › Weight tile (or Progress › Log weight). 2. TalkBack on the number field.
Expected: "Weight, kg, edit box".        Actual: an unnamed edit box (only the dialog title said "Weight today").
Evidence: F08WeightFlowTest.F08_B2_typoJumpAsksBeforeSaving could not find the field by its name.
Fix: label "Weight" on the field + regression tests F08_B2_* (F08WeightFlowTest).
