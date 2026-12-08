# <img src="docs/brand/bubble/chatgpt/icon-foreground.png" width="40" alt=""> Kalil

[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
[![Download](https://img.shields.io/badge/download-latest%20release-2e7d5b)](https://github.com/tomerar/kalil/releases/latest)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3ddc84)
![Languages](https://img.shields.io/badge/languages-English%20%7C%20Hebrew-lightgrey)

**A free, local-first Android app for losing weight — and keeping it off.** *„קליל. ושבע.“ — Light. And full.*
Log a meal in seconds, get kind and timely reminders, and see a calorie target that adapts to your real progress.
No account, no subscription, no ads. Your data stays on your phone.

<p>
  <img src="docs/screenshots/today.png" width="19%" alt="Today screen: calories left, protein, drinks, weight and steps">
  <img src="docs/screenshots/add-food.png" width="19%" alt="Add food: usual foods for this hour and search">
  <img src="docs/screenshots/progress.png" width="19%" alt="Progress: weight trend chart">
  <img src="docs/screenshots/close-day.png" width="19%" alt="Close the day: one tap per meal">
  <img src="docs/screenshots/today-hebrew-dark.png" width="19%" alt="Today screen in Hebrew, dark theme">
</p>

<sub>Screenshots use sample data.</sub>

## Download

**[⬇ Download the latest release](https://github.com/tomerar/kalil/releases/latest)** — the APK and its SHA-256 are
listed under *Assets* (the first public release will be 1.8.1) · Android 10 or newer

1. Open the link on your phone and allow your browser to install apps when Android asks.
2. To update later, install the new APK **over** the old one. Never uninstall first — uninstalling deletes your data.

Kalil is not on Google Play. It is in active development (current version: 1.9.4): expect frequent updates. See [CHANGELOG.md](CHANGELOG.md)
for what changed.

## Features

**Logging that takes seconds**
- *Usual now*: the foods you usually eat at this hour, one tap to log. *Same as yesterday* repeats a meal.
- One search over your own foods and a built-in bank of 246 basic foods (English and Hebrew).
- Barcode scanning (Open Food Facts), quick calories, recipes and your own foods with portions.
- Photo logging with your own Claude app (optional): Kalil hands Claude the instructions, you share the answer back,
  you confirm. Nothing is saved until you do.
- *Snap for later*: take a photo now, fill in the details in the evening.

**No day stays empty**
- *Close the day*: one evening check with one tap per open meal — light, regular, big or "I didn't eat".
- A morning card to fill in yesterday. "This week: 3 of 3" instead of a streak that resets to zero.

**Targets that follow your progress**
- A weight trend that smooths daily swings, and an adaptive calorie target based on what you actually eat and weigh.
- Protein, water, steps (Health Connect), workouts and short movement breaks. Optionally, workouts recorded on your
  watch come in through Health Connect (marked "from the watch", counted once), and a short night shows one kind
  morning line.
- Fasting (an evening cut-off or intermittent fasting, with its own area), habits and a weekly story.
- Charts you can read: calories, weight, steps and protein by week, month, 3 months or year, your target as a line,
  touch any day, and a full view with a table. One colour per area, the same in every theme.
- *How Kalil calculates* (More › About Kalil): your own numbers, why, and the source of each — the method is written in
  [docs/nutrition-method.md](docs/nutrition-method.md), based on professional guidelines (not reviewed by a dietitian
  yet). A new plan doesn't learn from its first two weeks (mostly water), and a short, optional safety check
  (pregnancy, breastfeeding, an eating disorder, low-sugar medicines, kidney disease) offers safer settings — its
  answers are never stored.

**Reminders that help**
- Meal, water, weigh-in, movement and habit reminders that respect your quiet hours.
- Home-screen widgets for today, water, a quick toolbar and a checklist.

**Optional modules** (off by default, turned on in Settings)
- *Medication support* — for people taking a prescribed weight-loss medication: a dose log and reminder, eating
  enough protein, side effects with when to call a doctor, medical tasks and a visit summary (text or PDF). Kalil
  never recommends or changes a dose. This data stays on the phone and in Kalil's own and Android's backups — never in
  the GitHub sync or sent to Claude.

**Made for everyday use**
- English and full Hebrew (right-to-left), light and dark themes, large-text and TalkBack support.
- Supportive, non-judgmental wording throughout.

## Privacy

Kalil is local-first: there is no Kalil server and no account.

- Your data lives in the app's own storage on your phone.
- Backups go to a folder **you** choose and to Android's own backup.
- The app connects to the internet only for features you use: barcode lookups (Open Food Facts), the barcode
  scanner's Google ML Kit (which may send usage metrics to Google) and the optional GitHub sync for the Claude
  companion.
- Medication data stays on the phone and in Kalil's own and Android's backups. It is never sent to Claude or to the
  GitHub sync.
- Sleep from the watch (optional) is never stored: Kalil keeps only last night's length in memory for the morning line.

Full details: [PRIVACY.md](PRIVACY.md).

## Feedback and contributing

- Found a bug or have an idea? [Open an issue](https://github.com/tomerar/kalil/issues/new/choose).
- Want to help with code, Hebrew wording or testing? Read [CONTRIBUTING.md](CONTRIBUTING.md) — it covers building,
  tests and how changes are planned.
- Security issue? Please follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## Building from source

Requirements: JDK 17 or newer (21 recommended) and the Android SDK (compile SDK 37).

```bash
git clone https://github.com/tomerar/kalil.git
cd kalil/android
./gradlew :app:assembleDebug          # debug APK in app/build/outputs/apk/debug/
./gradlew :core:test :app:testDebugUnitTest   # unit, Robolectric and UI tests
```

The project layout, the full check list and the conventions are in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Kalil is free software under the [GNU General Public License v3.0](LICENSE).
The built-in food bank is derived from Israel's Ministry of Health national nutrition database and USDA FoodData
Central ([data/food-bank](data/food-bank/README.md)). Kalil is not a medical device and does not give medical advice.
