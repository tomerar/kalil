# Research: polish and a shorter Claude loop (005 → v1.4.2)

*Researched 2026-11-12. Purpose: decide how short the "photograph → Claude → Kalil" loop can get, what the leading
apps count as "fast", and what Android lets Kalil hand to Claude. Complements `specs/004-logging-power/research.md`
(pattern catalog) and `docs/market-research.md`. Confidence: **H** = official docs / the vendor's own help page,
**M** = vendor marketing or a blog, **L** = unverified.*

## 1. What "fast" means in the leading apps

| Finding | Conf. | Source |
|---|---|---|
| MacroFactor measures speed in **discrete actions** (taps, selections), not seconds: its Food Logging Speed Index runs four standard tests (search, multi-add, barcode, quick-add of calories) and counts actions per test. Its published comparison with MyFitnessPal: 24 vs 36 actions in total (a 50 % difference). | M (vendor's own method) | S1, S2 |
| MacroFactor's photo flow: tap **+ › AI**, then **Photo**, **Photo & Text** (a short description next to the photo) or **Upload** from the gallery. The result opens in an editable "Plate"; nothing is committed before the user logs it. | H (help center) | S3, S4 |
| A 2026 speed test of six photo apps (vendor blog, so treat the absolute numbers as marketing) lists the *steps* required: 1–2 for the fastest app, 2–3 for Cal AI, 4–5 for Lose It's Snap It. The slow pattern is: open, camera, snap, wait, confirm **each** item, adjust **each** portion. | M | S5 |
| A 2026 buyer's guide claims retained users share one trait: fewer than four taps from opening the app to a confirmed meal, and the day's summary visible on the home screen without navigating. | L/M (blog claim) | S6 |
| Lose It! frames its whole logging model as four verbs — Snap it, Say it, Scan it, Log it — i.e. several first-class ways to the same result, with photo and voice as the speed features. | M | S7 |

**What it means for Kalil.** Our photo loop crosses two apps, so we cannot reach 1–2 steps. What we *can* do is count
the actions honestly (a number, like MacroFactor does), remove the ones that are pure overhead (open Claude, find the
project/new chat, attach, paste), and keep the editable review before anything is saved (already true: P1, D-52).
"Photo & Text" and "Upload" map onto what Kalil already offers through Claude (text description; photo from the gallery).

## 2. What Android lets Kalil hand to Claude

| Finding | Conf. | Source |
|---|---|---|
| `ACTION_SEND` carries data from one app to another; binary content (an image) goes in `EXTRA_STREAM` with a MIME type; the receiving app declares what it accepts with an intent filter (`image/*`, `text/plain`…). | H | S8, S9 |
| The official receive guide shows reading **`EXTRA_STREAM` and `EXTRA_TEXT` from the same intent** ("handle the EXTRA_TEXT as well"), so image + text in one share is a supported pattern on the *sender's* side. Whether a given receiver (Claude) uses both is up to the receiver. | H (pattern) / **L (Claude)** | S9 |
| A raw `file://` URI fails on Android 7+ (`FileUriExposedException`) and private files are unreadable to the receiver: share through a `FileProvider` content URI with `FLAG_GRANT_READ_URI_PERMISSION`. Kalil's manifest already queries `IMAGE_CAPTURE` and `com.anthropic.claude`; it has a `FileProvider` (`${applicationId}.files`, `res/xml/file_paths.xml`, cache path `capture/`). | H | S10 |
| A reviewer-style blog says Claude for Android appears in the share sheet for all content types (articles, photos, documents, URLs). Not an Anthropic page. | M/L | S11 |
| **Nothing documented** says that a share into Claude opens a *new* chat with the image **and** the text already filled in, or that Claude honours `setPackage` targeting. That is the single biggest unknown → spike T470, default OFF (D-64). | **L** | — |
| Earlier sessions' finding (D-60 research, 2026-11-11): skills don't reliably sync between Claude surfaces; Project instructions apply to every chat in a Project and are reachable on mobile (editing is easier on a computer); no documented way to prefill a new chat from a link. | M | `docs/decisions.md` D-60 |

## 3. Hebrew next to Latin words (corrected after review, AR-01/AR-02)

- In a right-to-left paragraph, a neutral character (hyphen, quote, space) between a Hebrew letter and a Latin letter takes
  the paragraph's direction. So "ב-Claude" is drawn as "Claude-ב" and is read correctly by a Hebrew reader. This is how every
  Hebrew app draws it, not a bug (Unicode bidi algorithm; Android's `BidiFormatter` docs describe the same embedding case, S12).
- The real bidi trap is **numbers and ranges** ("1,130 / 1,950", "12:30–14:00"), which the app already handles with
  `ltr()` / `ltrRun()` (one LRI…PDI run, `ui/components/Format.kt`, T453) and `isolate()` for free text.
- Quote style is settled by **Easy Mode P7**: Hebrew uses „…“, enforced by `CopyLintTest`. 005 adds no new bidi rule (D-62).

## Unverified (the spike or the owner's phone must settle these)


1. Does Claude's share receiver accept **image + text** in one intent, open a **new** chat, and show both? (T470)
2. Does it work with the Claude app's *current* version on the OnePlus 10T, and is the instructions text (≈ a few KB)
   accepted as `EXTRA_TEXT` without truncation?
3. Is the image attached as a photo Claude can see, or as a file? (Affects whether recognition works.)
4. Is Kalil offered as a **direct share target** (first in Claude's share sheet) via `androidx.sharetarget`? (T474, S3)

## Sources

- S1 MacroFactor — "Is MacroFactor Still the Fastest Food Logger? (FLSI)": https://macrofactor.com/fastest-food-logger-2025/
- S2 MacroFactor vs MyFitnessPal (action counts): https://macrofactor.com/macrofactor-vs-myfitnesspal-2025/
- S3 MacroFactor help center — AI Food Logging: https://help.macrofactorapp.com/en/articles/258-ai-food-logging
- S4 MacroFactor — AI food logging: https://macrofactor.com/ai-food-logging/
- S5 Nutrola — photo-calorie app speed test (vendor): https://nutrola.app/en/blog/best-app-to-snap-a-photo-of-food-and-get-calories
- S6 Macaron — best AI calorie trackers (blog): https://macaron.im/blog/best-ai-calorie-tracker-apps
- S7 Lose It! press release (Snap It / Say It / Scan It / Log It): https://www.newswire.com/news/lose-it-finds-ai-powered-logging-boosts-weight-loss-success-and-22557702
- S8 Android — Send data to other apps: https://developer.android.com/training/sharing/send
- S9 Android — Receive data from other apps: https://developer.android.com/training/sharing/receive
- S10 CodePath — sharing images, FileProvider, `file://` exposure: https://guides.codepath.org/android/Sharing-Content-with-Intents
- S11 ClaudeLog — Claude Android integration (blog): https://claudelog.com/faqs/claude-android-specific-features-integration/
- S12 Android — BidiFormatter: https://developer.android.com/reference/android/text/BidiFormatter
