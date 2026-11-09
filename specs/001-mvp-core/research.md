# Phase 0 Research — Technical Decisions

Each decision: what we chose, why, and what we rejected.

## D1. Platform & UI: Kotlin + Jetpack Compose (native)
- **Why**: Android-only personal app; best access to Health Connect, alarms, notification
  actions, Auto Backup; Compose is Google's recommended UI toolkit.
- **Rejected**: Flutter / React Native — cross-platform not needed; native APIs
  (exact alarms, Health Connect, SAF) need bridging.

## D2. Storage: Room as source of truth
- **Why**: Offline, transactional, mature migration tooling with tests.
- **Rejected**: Firebase/Supabase as primary — requires accounts, network, and
  potential cost; violates Constitution III.

## D3. Surviving uninstall without paying
- **Android Auto Backup** stores app data in a private folder of the user's Google Drive,
  limited to 25 MB per app, not counted against Drive quota; restore happens after the APK
  is installed and before first launch. Backups run roughly daily when the device is idle,
  charging and on Wi-Fi — so timing is *not* under our control. → Used as layer L3 only.
  (Source: https://developer.android.com/identity/data/autobackup)
- **SAF folder snapshots**: files written to a user-chosen shared folder are not deleted
  on uninstall; on reinstall the owner re-grants the folder and we restore. → Primary L2.
- **GitHub data repo**: free private repo; also gives Claude access. → L4.
- **Same signing key**: prevents the "signatures don't match, uninstall first" problem,
  which is the most common cause of data loss during development.

## D4. AI provider: Gemini Flash free tier by default
**Superseded by D-52 (1.3.0)**: Gemini is removed from the app. Recognition runs in the
owner's Claude app (skill `kalil-meal`, $0 on his Max plan, no keys) and Kalil imports the
result via Share/clipboard (`contracts/claude-meal-share.md`). Kept below as history.
- **Why**: Free tier without a credit card that includes vision (photo) input.
- **Caveats found**: Google cut free-tier limits significantly during 2026 and the Pro
  models are paid-only; exact per-model limits are shown in AI Studio and change often.
  Unpaid-tier data may be used to improve Google products.
  → Model name configurable, client-side rate limiting, pending-photo queue, manual
  fallback. Personal use (~5–15 calls/day) is well inside typical free limits.
- **Alternative**: Claude API (paid, a few $/month at personal volume, higher quality,
  no training on API data). Kept as a drop-in `ClaudeProvider`.
- **Rejected**: On-device food recognition models — poor accuracy on mixed/Israeli dishes.
- Sources: https://pecollective-com.pages.dev/tools/gemini-free-tier-guide/ ,
  https://agentdeals.dev/gemini-api-pricing-changes , https://ai.google.dev/gemini-api/docs/rate-limits

## D5. Photo accuracy strategy
- Research shows photo apps underestimate calories by ~⅓ on average; hidden oil is the
  main culprit. → Confirm step, explicit fat/sauce question, personal library few-shot
  hints, and the adaptive TDEE algorithm (which self-corrects systematic under-logging
  over weeks because it fits expenditure to *logged* intake vs. real weight change).

## D6. Barcode: ML Kit (on-device) + Open Food Facts API
- Free, no key. Israeli coverage partial → manual add saves to library.

## D7. Adaptive TDEE: own deterministic implementation
- Inspired by MacroFactor's published approach (expenditure derived from intake and
  weight trend). Implemented in `:core` with conservative smoothing and caps.

## D8. Secrets: DataStore + Tink with Android Keystore
- `EncryptedSharedPreferences` is deprecated; Tink AEAD keyed by Keystore is the
  supported path. Secrets excluded from L2/L3/L4 backups → re-entered after restore.

## D9. Claude integration channel: git repo of Markdown/JSON
- **Why**: zero cost, works with the owner's existing Claude sessions (which can attach
  GitHub repos), human-readable, versioned history, bidirectional (Claude writes notes).
- **Rejected**: Claude API calls from the app for memory (cost), MCP server on the phone
  (complex, battery).

## D10. Distribution: GitHub Releases APKs
- CI builds signed APKs; the owner installs from the Releases page on the phone.
  Optional later: in-app "update available" check against the releases API using the
  sync token.
