# <img src="docs/brand/bubble/chatgpt/icon-foreground.png" width="40" alt=""> Kalil

[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)
[![Download](https://img.shields.io/badge/download-latest%20release-2e7d5b)](https://github.com/tomerar/kalil/releases/latest)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3ddc84)
![Languages](https://img.shields.io/badge/languages-English%20%7C%20Hebrew-lightgrey)

**A free, local-first Android app for losing weight — and keeping it off.** *„קליל. ושבע.“ — Light. And full.*
Log a meal in seconds, get kind and timely reminders, and see a calorie target that adapts to your real progress.
No account, no subscription, no ads. Your data stays on your phone.

<p>
  <img src="docs/screenshots/today.png" width="15.5%" alt="Today: calories and protein rings, the next meal, water and movement cards">
  <img src="docs/screenshots/food.png" width="15.5%" alt="Food: the day's meals on a timeline, one row per food">
  <img src="docs/screenshots/add-food.png" width="15.5%" alt="Add food: search, barcode, photo with Claude, manual entry">
  <img src="docs/screenshots/progress.png" width="15.5%" alt="Progress: weight trend chart with axis, pace and averages">
  <img src="docs/screenshots/medication.png" width="15.5%" alt="Medication area: this week's dose, the suggested injection site and one action">
  <img src="docs/screenshots/today-hebrew-dark.png" width="15.5%" alt="Today in Hebrew, dark theme">
</p>

<sub>Screenshots use sample data.</sub>

## Download

**[⬇ Download the latest release](https://github.com/tomerar/kalil/releases/latest)** — `kalil.apk` and its SHA-256
are listed under *Assets* · Android 10 or newer

1. Open the link on your phone and allow your browser to install apps when Android asks.
2. To update later, install the new APK **over** the old one. Never uninstall first — uninstalling deletes your data.

**Status:** 1.10.0 is the first stable public release (December 2026). Kalil is not on Google Play and is still
actively developed — see [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

## Features

**A calm home**
- *Today* summarizes your day: calories and protein left, the next meal, and one card per area — food, water, weight,
  movement and fasting. Tap a card to open its area, where you edit.
- Four tabs — Today · Food · Progress · More — and a „+“ on every tab to log food for today.
- **Every change can be undone:** a bar with *Undo* after each change, and *Changes*, a 30-day list where any change
  can be reversed. A day you close locks its food until you reopen it.

**Logging that takes seconds**
- *Usual now*: the foods you usually eat at this hour, one tap to log. *Same as yesterday* repeats a meal.
- One search over your own foods and a built-in bank of 246 basic foods (English and Hebrew); type a number for quick
  calories.
- Barcode scanning (Open Food Facts), recipes and your own foods with portions.
- Food shows the day as a timeline with one row per food: change the amount, move or copy it.
- Photo logging with your own Claude app (optional): Kalil hands Claude the instructions, you share the answer back,
  you confirm. Nothing is saved until you do. *Snap for later* takes a photo now for the evening.

**No day stays empty**
- *Close the day*: one evening check with one tap per open meal — light, regular, big or "I didn't eat".
- A morning card to fill in yesterday. "This week: 3 of 3" instead of a streak that resets to zero.

**Targets that follow your progress**
- A weight trend that smooths daily swings, and an adaptive calorie target based on what you actually eat and weigh.
- Protein, water, steps (Health Connect), workouts and short movement breaks. Optionally, workouts recorded on your
  watch come in through Health Connect (marked "from the watch", counted once), and a short night shows one kind
  morning line.
- Fasting (an evening cut-off or intermittent fasting) with its own area, habits and a weekly story.

**Charts you can read**
- Calories, weight, steps and protein by week, month, 3 months or year: an axis, your target as a line, touch any day,
  and a full view with zoom and a table. One colour per area, the same in every theme.
- Your pace and an estimated goal date with how each was calculated, a comparison with the period before, an
  estimated energy balance, and calories and weight on one chart.
- *How Kalil calculates* (More › About Kalil): your own numbers, why, and the source of each — the method is written in
  [docs/nutrition-method.md](docs/nutrition-method.md), based on professional guidelines (not reviewed by a dietitian
  yet). A new plan doesn't learn from its first two weeks (mostly water), and a short, optional safety check
  (pregnancy, breastfeeding, an eating disorder, low-sugar medicines, kidney disease) offers safer settings — its
  answers are never stored.

**Reminders that help**
- Meal, water, weigh-in, movement and habit reminders that respect your quiet hours.
- Home-screen widgets for today, water, a quick toolbar and a checklist.

**Medication area** (optional, off by default — Settings › Advanced › Medication support, then open it from More)
- For people taking a prescribed weight-loss medication. This week's dose on top with one action, marking with the
  injection site you choose, a quiet reminder the evening before and one at dose time (*Taken · Later · Didn't take*).
- An estimated medication level and your weight by dose (estimates, never advice — see
  [docs/medication-method.md](docs/medication-method.md)), hunger 0–10, help on hard days, a supply count, and Tools:
  dose history you can correct, sites, symptoms, tasks and a visit summary (text or PDF).
- Kalil never recommends, skips or changes a dose. Medication never appears on the home screen, and its data stays on
  the phone and in Kalil's own and Android's backups — never in the GitHub sync or sent to Claude.

**Made for everyday use**
- English and full Hebrew (right-to-left), light and dark themes, large-text and TalkBack support.
- Supportive, non-judgmental wording throughout.
- A damaged database is moved aside, never deleted, and can be restored from your last backup.

## Privacy

Kalil is local-first: there is no Kalil server and no account.

- Your data lives in the app's own storage on your phone.
- Backups go to a folder **you** choose and to Android's own backup. Neither contains your GitHub token or crash
  reports; meal photos are in folder backups only if you turn that on.
- The app connects to the internet only for features you use: barcode lookups (Open Food Facts), the optional GitHub
  sync for the Claude companion, and Google Play services' barcode scanner (which may send usage metrics to Google).
  Reading a barcode from a photo happens on the phone.
- Medication data is never sent to Claude or to the GitHub sync.
- Sleep from the watch (optional) is never stored: Kalil keeps only last night's length in memory for the morning line.

Full details: [PRIVACY.md](PRIVACY.md).

## Feedback and contributing

- Found a bug or have an idea? [Open an issue](https://github.com/tomerar/kalil/issues/new/choose).
- Want to help with code, Hebrew wording or testing? Read [CONTRIBUTING.md](CONTRIBUTING.md) — it covers building,
  tests and how changes are planned.
- Security issue? Please follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## Building from source

Requirements: JDK 21 and the Android SDK (platform 37.1).

```bash
git clone https://github.com/tomerar/kalil.git
cd kalil/android
./gradlew :app:assembleDebug                  # debug APK in app/build/outputs/apk/debug/
./gradlew :core:test :app:testDebugUnitTest   # unit, Robolectric and Compose UI tests
```

The project layout, the full check list and the conventions are in [CONTRIBUTING.md](CONTRIBUTING.md); the feature
specs are indexed in [specs/README.md](specs/README.md).

## License

Kalil is free software under the [GNU General Public License v3.0](LICENSE).
The built-in food bank is derived from Israel's Ministry of Health national nutrition database and USDA FoodData
Central ([data/food-bank](data/food-bank/README.md)). Kalil is not a medical device and does not give medical advice.
