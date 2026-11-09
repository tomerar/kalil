# Gemini integration review (2026-11-09)

> **Superseded by D-52 (1.3.0):** Gemini and in-app photo analysis were removed from Kalil (T354).
> Recognition runs in the owner's Claude app (skill `skills/kalil-meal/`), imported via Share/clipboard
> (`specs/001-mvp-core/contracts/claude-meal-share.md`). The files named below no longer exist. Kept as
> history of Phase 19/19b (v1.2.2–1.2.3).

**Trigger.** Owner on 1.2.1-beta.100, OnePlus 10T, valid key (an `AQ.…` key; `GET /v1beta/models` from
his phone browser returns the full model list incl. `gemini-flash-latest` and `gemini-2.5-flash`).
In the app the test shows "בודק…" for up to a minute and then "אין אינטרנט, או שהשימוש החינמי להיום
נגמר" — with `gemini-flash-latest` and with `gemini-2.5-flash`. The real cause is unknown, because the
app throws the evidence away. Files: `android/app/src/main/kotlin/app/kalil/ai/GeminiProvider.kt`,
`ui/settings/AiSettings.kt`, `di/AiModule.kt`, `food/AnalysisService.kt`.

## Findings

| ID | Sev | What | Why it matters | Fix |
|---|---|---|---|---|
| G1 | S1 | `call()` maps 429, every 5xx and every `IOException` (timeout, DNS, no route) to one `Retryable` → one message "no internet or quota". 401 becomes `BAD_REQUEST`; 404 (unknown model) becomes `BAD_REQUEST`. Google's `error.message`/`status` is discarded. | The owner (and we) can't tell a timeout from a quota of 0 from a wrong model. Violates Easy Mode P3. | Classify: `TIMEOUT`, `NO_NETWORK`, `QUOTA_TODAY` (429 with RetryInfo/daily), `NOT_IN_FREE_TIER` (429 whose message says limit 0), `SERVER`, `BAD_KEY` (400 API_KEY_INVALID, 401, 403), `MODEL_NOT_FOUND` (404), `BAD_REQUEST` (other 400). Keep `httpCode`, Google `status`, redacted `message`, duration. |
| G2 | S1 | Food requests send **no `thinkingConfig`**. `gemini-flash-latest` now resolves to a Gemini 3.x Flash where thinking is on by default; 2.5 Flash thinks dynamically too. | Slow answers (and a 60 s client timeout) on the main path — every meal photo. | Per model family: Gemini 3.x / `*-latest` → `thinkingLevel: "low"` (3.8 Flash has no "minimal"); 2.5 Flash/Flash-Lite → `thinkingBudget: 0`. If Google answers 400 about thinking, retry once without `thinkingConfig` and remember that for the model. |
| G3 | S2 | Coach (`chatBody`) always sends `thinkingBudget: 0`. Google's docs say Gemini 3.x uses `thinkingLevel` instead. | Coach may fail (400) or ignore the setting on the default model. | Same per-family rule as G2. |
| G4 | S2 | `parse()` reads only `parts[0].text`. Thinking models can return several parts (thought parts / signatures). | A valid answer can be read as "no candidate text" → a meal marked as failed. | Join the text of all non-`thought` parts (like `chatText` already does). Contract fixtures for 2.5 and 3.x shapes. |
| G5 | S2 | No `maxOutputTokens`; `finishReason` (MAX_TOKENS, SAFETY, RECITATION) ignored; `promptFeedback.blockReason` ignored. | Truncated JSON or a blocked image looks like "invalid answer". | Set a generous `maxOutputTokens`; map finish/block reasons to specific outcomes and copy. |
| G6 | S2 | The settings test has no timeout of its own (only OkHttp's 60 s `callTimeout`); "בדוק" can be tapped again while one runs. | "בודק…" for a minute looks broken. | Test = `withTimeout(25 s)` → `TIMEOUT`; button disabled while running; show seconds elapsed. |
| G7 | S2 | Default model is the moving alias `gemini-flash-latest`, typed as free text under Advanced. | Google can repoint it to a slower model, or one outside the free tier, without notice. | Default to a tested stable Flash. On `MODEL_NOT_FOUND` / `NOT_IN_FREE_TIER`, try the next model in a short tested list and remember the first that works ("משתמש ב-…"). Advanced shows a picker from `GET /v1beta/models` (generateContent-capable Flash models only), not free text. |
| G8 | S2 | `AnalysisService` retries every `Retryable` with WorkManager backoff. | A quota of 0 would retry forever; the meal stays "מנתח…". | `NOT_IN_FREE_TIER`, `BAD_KEY`, `MODEL_NOT_FOUND` are fatal → banner with a fix button; only TIMEOUT/NO_NETWORK/SERVER/QUOTA_TODAY retry. |
| G9 | S2 | No diagnostics: nothing records the last AI failure. | Every future issue needs guesswork and screenshots. | `AiDiagnostics` file (no key, no image): last 20 calls — time, model, kind, HTTP code, Google status, redacted message, duration. Shown under "פרטים" in the test result; included in crash/log export to `Download/Kalil`. |
| G10 | S3 | One shared OkHttp client: 60 s call/read timeout, default connect timeout; used for Gemini, GitHub, Open Food Facts. | A slow connect eats the whole budget. | `connectTimeout(15 s)`; Gemini call timeout 45 s for photos. |
| OK | — | Auth header `x-goog-api-key` (same as Google's own curl); REST `v1beta/models/{model}:generateContent`; JSON schema output; photos ≤ 1024 px / ≤ 300 KB; key encrypted and redacted (incl. `AQ.` since 1.2.1). | — | Keep. |

## Hypotheses for the owner's failure (to be settled by G9 data, not guessed)

1. Timeout: thinking on by default (G2) + 60 s budget → `InterruptedIOException` → "no internet".
2. Quota: the project behind the new `AQ.` key has 0 free-tier quota for these models → instant 429.
3. Network path from the app (not the browser) fails or stalls → `IOException`.

## Owner-visible copy (Hebrew, P3)

- TIMEOUT: "גוגל לא ענתה תוך 25 שניות. נסה שוב — אם זה חוזר, נעבור למודל מהיר יותר. [נסה שוב]"
- NO_NETWORK: "אין חיבור לאינטרנט כרגע. הארוחות נשמרות ויזוהו כשיחזור החיבור."
- QUOTA_TODAY: "השימוש החינמי של היום נגמר. מתאפס מחר בבוקר — הארוחות נשמרות."
- NOT_IN_FREE_TIER: "המודל הזה לא כלול בשימוש החינמי במפתח שלך. עברנו ל-%1$s. [בדוק שוב]"
- MODEL_NOT_FOUND: "גוגל כבר לא מציעה את המודל %1$s. עברנו ל-%2$s."
- BAD_KEY: "גוגל לא קיבלה את המפתח. צור מפתח חדש בדף של גוגל והדבק כאן. [פתח את הדף]"
- Details line (small): "פרטים: %1$s · %2$d שנ׳" (kind + HTTP code + Google status, never the key).

## Evidence from 1.2.2 diagnostics (owner, 2026-11-09 08:33 Bangkok)

| Model | Result | Time | Google's message |
|---|---|---|---|
| gemini-2.5-flash | MODEL_NOT_FOUND · HTTP 404 | 0.75 s | "no longer available to new users … use models/gemini-3.8-flash" |
| gemini-2.5-flash-lite | MODEL_NOT_FOUND · HTTP 404 | 0.45 s | "no longer available to new users … use models/gemini-3.5-flash-lite" |
| gemini-flash-latest | TIMEOUT | 23.8 s | InterruptedIOException (25 s test budget) |

Conclusions: the network and key are fine (404s answer in < 1 s). 2.5 models are closed to new keys,
so the fallback list must not contain them. The current Flash behind `-latest` is too slow for a
25 s check with our request. Next: Flash-Lite 3.x first for speed, explicit 3.x names, and follow
Google's own "use models/X" hint on 404.
