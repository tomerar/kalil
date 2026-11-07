---
name: kalil-migration
description: Change the Kalil Room schema or backup format safely — migration, migration test, exported schema, backup contract converter and fixtures. Use whenever an entity, column, table or backup field changes.
---

# Safe schema / backup change (Constitution I)

1. Bump `KalilDatabase` version by 1. Never use `fallbackToDestructiveMigration`.
2. Write `MIGRATION_N_N+1` (prefer `AutoMigration` with a spec when Room supports the
   change; otherwise manual SQL). New columns need defaults; never drop user data —
   rename/copy instead.
3. Add a `MigrationTestHelper` test: create DB at N with representative rows, migrate,
   assert every row and value survived.
4. Commit the new exported schema JSON in `android/app/schemas/`.
5. Backup contract: if the change affects exported data, add optional fields (preferred)
   or bump `formatVersion` with a converter N→N+1 in the converter registry, and add a
   fixture `backup-vN+1.json`. Old fixtures MUST still restore (test all fixtures).
6. Update `specs/001-mvp-core/data-model.md` and, if needed,
   `contracts/backup-format.md` in the same commit.
