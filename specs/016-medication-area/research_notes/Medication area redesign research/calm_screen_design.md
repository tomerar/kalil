# Calm, minimal, premium health screens for a once-a-week / once-a-day action (medication area)

Scope: design principles and transferable patterns for Kalil's medication area (weekly injection or daily pill), built
with Material 3 Expressive in Compose. Researched 2026-12-10. Sources were checked through web search and page fetches.
Claims marked **[unverified]** come from background knowledge or secondary sources I could not confirm against a primary
page in this session. Medium (Flo design blog) returned HTTP 403/404, so Flo's own case study is cited only from its
search summary.

## 1. Apple HIG and Apple Health: summary vs detail, Highlights, Medications. What makes a screen calm and glanceable?

### Takeaway
Apple Health splits health into a **Summary layer**, which holds a few pinned daily numbers plus "Highlights" (changes over
time, each one tap from its detail), and a **category detail layer**. Medications follows the same split. The daily
screen is a short "Log" list with two answers per dose (Taken / Skipped), and the reminder notification carries the same
two answers plus snooze. Calm comes from one question per screen, a fixed small set of answers, and detail one tap away.

### Cited Findings
- Apple's design principles name tone as a design goal: "a fitness app might energize; a meditation app might calm" — [Apple HIG design principles](https://developer.apple.com/design/human-interface-guidelines/design-principles.md)
- Health Summary "Highlights show your Health over time, so you can see how you're doing overall." You tap a highlight for its detail, or use "Show All Highlights" at the bottom of the list — [Apple Support: Use the Health app](https://support.apple.com/104997)
- The Pinned / Favorites list "shows how you're doing in each health category that day." The user chooses which categories appear (Edit, then toggle) — [Apple Support: Use the Health app](https://support.apple.com/104997)
- Trends flag significant changes ("trend lines show you how much these metrics have changed and for how long"). They sit further down the Summary, and their notifications are opt-in under Profile › Notifications › Trends — [Apple Support: Use the Health app](https://support.apple.com/104997) (some details come from an iOS 13-era guide and may be out of date: [MacRumors Health guide](https://www.macrumors.com/guide/health))
- Medications logging: "Tap the name of a medication in the list below Log, then below the medication, tap Taken or Skipped." You can log a scheduled or unscheduled medication at any time — [Apple iPhone User Guide: Track your medications](https://support.apple.com/en-bw/guide/iphone/iph811670c81/ios)
- Medication reminders let you pick Taken, Skipped, or snooze for 10 minutes. A follow-up reminder fires if a dose isn't logged 30 minutes after the scheduled time — [Apple Support 105064: Add and log medications](https://support.apple.com/en-ca/105064)
- "On a Cyclical Schedule" and "On Specific Days of the Week" schedules need iOS 18 / watchOS 11 or later. The watch reminds you by default from the iPhone schedule — [Apple Support 105064](https://support.apple.com/en-ca/105064); [Apple Watch User Guide: Medications](https://support.apple.com/guide/watch/apd3dd24d78b/watchos)
- HealthKit (WWDC25 session 321) models medications as "dose events" that represent "the times a medication was supposed to be taken, or actually taken." A scheduled quantity that differs from the dose quantity records the gap between plan and reality — [WWDC25 session 321](https://developer.apple.com/videos/play/wwdc2025/321/)
- HIG on health data: don't ask for health data you don't need. People "are unlikely to trust apps that request access to unnecessary or seemingly unrelated private health data" — [Apple HIG: HealthKit](https://developer.apple.com/design/human-interface-guidelines/healthkit.md)
- Apple's standalone Medications app is described as a quick logger: "Quickly log as-needed and scheduled medications, including the amount and time taken" — [App Store: Medications](https://apps.apple.com/us/app/medications/id1621166653)
- I found **no published Apple design guideline written for the Medications UI itself**. The patterns above come from user guides and the developer talk, not a design spec — (search result note, [Apple Support 105064](https://support.apple.com/en-ca/105064))

### Inferences
- **Pattern A1, "one question, two answers":** the medication screen's primary action is a binary record (Taken / Skipped) for the dose that is due. Every other function (schedule, history, side effects, visit summary) belongs on the detail layer. This maps onto Kalil's "one hero, one bottom primary action."
- **Pattern A2, "Highlight, not dashboard":** on idle days, show one Highlight-style sentence about change over time (for example "4 doses in a row on Sunday" or "weight −1.2 kg since the first dose"), tappable to its detail. Don't show a grid of every metric.
- **Pattern A3, "same answers everywhere":** the notification, the screen and the watch offer the same Taken / Skipped (+ later) choices. The user learns one tiny vocabulary.
- **Pattern A4, "plan vs actual":** model a scheduled dose and the actual dose as two facts, like HealthKit dose events. The UI can then show "taken Monday instead of Sunday" calmly, without calling it an error.
- Apple's "Trends" being opt-in for notifications suggests that analytic observations should not push by default. Only the dose reminder should notify.

### Gaps
- No Apple HIG page specific to medication UI, and no WWDC talk on the Medications screen's design rationale (only the HealthKit API talk).
- I could not confirm whether the iOS 26 Health app (2025–2026) changed Summary / Highlights. The support pages don't date the layout.

## 2. Material 3 Expressive (2025–2026): hero moments, shape, motion, emphasised actions, premium-but-calm motion

### Takeaway
Google's own research says expressive design works by **emphasis**: one key action made larger, higher in contrast,
contained and placed where the hand is. Users found it up to 4x faster. Google also warns explicitly that expressiveness
must not break familiar patterns, that "a strong minority" prefer calmer designs, and that health and banking contexts
differ from media apps. The motion system is spring-based: spatial springs (damping 0.9, slight overshoot) move things,
and effects springs (damping 1, no overshoot) change colour and opacity. That split is the technical basis for "data
never bounces."

### Cited Findings
- M3 Expressive research covered 46 studies, hundreds of designs and 18,000+ participants, using eye tracking, surveys, focus groups and usability tests — [Google Design: Better, Easier, Emotional UX](https://design.google/library/expressive-material-design-google-research); [Dezeen](https://dezeen.com/2025/05/28/google-ushers-in-age-of-expressive-interfaces-with-material-design-update/)
- Participants spotted key UI elements **up to 4x faster** in expressive designs. In the email case study the enlarged Send button was spotted 4x faster, and adults 45+ matched younger users' fixation times — [Google Design research](https://design.google/library/expressive-material-design-google-research)
- Emphasis guidance: the levers are colour, shape, size, motion and containment. Make the primary action larger and more prominent, give it a distinct colour, and place it where users act. The page itself gives little numeric guidance on motion or shape values — [Google Design research](https://design.google/library/expressive-material-design-google-research)
- Caveats, quoted: "What works in a media player or email app might not be suitable for something like a banking interface." "When basic interaction paradigms are broken, expressive design can lead to poor usability or negative sentiment." "No amount of expressive design will beat basic functionality." "No amount of emotion can compensate for a lack of clarity." Removing text labels from email actions hurt usability. A "strong minority" preferred calmer, less intense designs — [Google Design research](https://design.google/library/expressive-material-design-google-research)
- Android's developer docs repeat that some users prefer calmer versions and that user needs come first. They report that expressive design is especially preferred by ages 18–24 (up to 87%) — [Android Developers: Benefits of expressive design](https://developer.android.com/design/ui/wear/guides/get-started/benefits); [Google Design research](https://design.google/library/expressive-material-design-google-research)
- Material spring tokens from material-components-android `Motion.md`: FastSpatial damping 0.9 / stiffness 1400, FastEffects 1 / 3800, DefaultSpatial 0.9 / 700, DefaultEffects 1 / 1600, SlowSpatial 0.9 / 300, SlowEffects 1 / 800 — [material-components-android Motion.md](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Motion.md)
- Quoted from the same doc: "Spatial springs are used for animations that move something on screen." "Effects springs are used to animate properties such as color or opacity," where "the property's value should not be overshot … a background's alpha shouldn't bounce or oscillate above 100%." Speed follows size and distance: "full screen animations or transitions should use the slow spring" — [Motion.md](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Motion.md)
- Third-party implementations list a separate "expressive" spatial default (stiffness 380, damping 0.8), i.e. a bouncier scheme than "standard". **[unverified against m3.material.io]** — [pub.dev M3EMotion](https://pub.dev/documentation/m3e_slider/0.0.2/common_m3e_common/M3EMotion-class.html); [matraic m3e motion](https://matraic.github.io/m3e/styles/motion.html)

### Inferences
- **Pattern B1, "one emphasised button per screen":** the dose action ("סמן שלקחתי" / "Log dose") is the only large, filled, accent-coloured, bottom-placed control. Everything else uses tonal or text style. This is exactly the lever Google measured (4x faster spotting). On idle days the emphasised slot either disappears or changes to a quieter tonal action. It never keeps shouting for an action that isn't due.
- **Pattern B2, "hero moment only at the moment that matters":** spend expressive shape morph, size change and the save moment on the dose day and the confirmation. Idle days stay standard and calm. This matches Google's warning that health and banking contexts need restraint.
- **Pattern B3, "data never bounces", made concrete:** numbers, chart lines, ring progress and colour/opacity use **effects** springs (damping 1.0, no overshoot). Only containers, cards, sheets and the FAB use **spatial** springs (damping 0.9, a very small overshoot). Full-screen transitions such as tile → area use the Slow spring. This makes Kalil's existing D-105 / 014 rule ("data never bounces") traceable to an official token table.
- Keep text labels on all actions. Google measured a usability drop when labels were removed.
- Container transform / shared element (tile on Today → medication area) is the M3 way to keep physical continuity. Kalil already ships tile → area shared elements (014), so reuse that path. **[unverified: no M3 container-transform page fetched in this session]**

### Gaps
- m3.material.io pages (motion physics, "expressive vs standard motion scheme", hero moments) did not come up in search or fetch. The official "expressive" token values are therefore unverified (see the third-party numbers above).
- I found no public write-up of how Fitbit / Google Health or Android 16 system apps apply M3 Expressive to health data specifically.

## 3. Idle days: keeping a screen useful when the main action is days away

### Takeaway
Leading apps don't show an empty "nothing to do" screen on idle days. They switch the hero from **an action** to **a
status**: where you are in the cycle, what to expect today, the most relevant single insight. Oura's 2025 redesign made
"Today" a "Top Stories" page that surfaces one time-relevant insight. Flo's main screen started as "where am I in the
cycle + next prediction" (which is what most users opened it for), then added scrollable insight widgets below. GLP-1
trackers such as Shotsy put a **next-shot countdown** on the summary and in a home-screen widget.

### Cited Findings
- Oura redesign (Oct 2025): five tabs became three (Today, Vitals, My Health). "We wanted to make the Today tab like the 'Top Stories' page of a news app, delivering the most timely, relevant health updates to help you navigate your day." Scores stay at the top, with baselines and contributors one level deeper — [Oura blog: New Oura app experience](https://ouraring.com/blog/new-oura-app-experience/)
- Oura: "depending on the time of day (or night) you open the Oura App, Oura will surface a health insight relevant to your activities, habits, and how your biometrics have changed." Vitals is built for "a quick, holistic view … without feeling overwhelmed" — [Oura blog](https://ouraring.com/blog/new-oura-app-experience/)
- Press reports that parts of the redesigned Oura app change colour with the biometrics, as an at-a-glance cue (secondary source) — [Tom's Guide](https://tomsguide.com/wellness/fitness-trackers/forget-oura-ring-4-oura-ring-3-users-can-access-all-of-these-new-features-in-the-oura-app); [9to5Google](https://9to5google.com/2025/10/20/oura-app-redesign/)
- Flo (own product blog, 2019 baseline): the main screen offered only logging, symptoms, cycle position and predictions, and "a lot of users only visited the main screen to see their cycle position and expected next period before leaving." Flo later added scrollable cycle widgets, starting with a cycle-insights widget (Part 2 by product designer Alina Shipulina, 2022) — [Flo Health blog Part 1](https://medium.com/flo-health/how-we-evolved-and-enriched-the-main-screen-of-the-flo-app-part-1-stories-cee6f4035e5); [Part 2](https://medium.com/flo-health/how-we-evolved-and-enriched-the-main-screen-of-the-flo-app-part-2-cycle-widgets-b73d5ccb948d) (pages blocked when fetched; content from search summary)
- Shotsy (GLP-1 tracker, ~4.8★ from ~20K ratings): "Get countdowns, reminders, and next-dose notifications so you never miss a dose." It has a next-shot countdown on the Summary screen and a home-screen widget gauge, estimated medication-level charts from half-life / trial data (the developer states it is not medical guidance), and a fasting countdown for daily pills — [App Store: Shotsy](https://apps.apple.com/us/app/-/id6499510249) (listing and reviews only; not independently verified)
- Whoop's home screen moved from multiple tabs to three dials (Sleep, Recovery, Strain) on a denser scrolling page. A 2023 review warned that new users may find "the amount of information on the screen daunting" and that reaching deeper insights "is not always intuitive." Community posts in 2026 still criticise the look — [WHOOP: the all-new home screen](https://www.whoop.com/us/en/thelocker/the-all-new-whoop-home-screen/); [the5krunner 2023](https://the5krunner.com/2023/03/28/new-whoop-home-screen-looks-pretty-but-is-it-as-intuitive/); [the5krunner 2025](https://the5krunner.com/2025/10/15/whoop-homescreen-gets-a-revamp/); [WHOOP community](https://www.community.whoop.com/t/why-is-the-whoop-app-so-ugly-please-fix/16558)

### Inferences
- **Pattern C1, "status hero on idle days, action hero on the dose day":**
  - Dose day (or daily pill not yet taken): the hero is "היום: זריקה" / "Dose due today" with the one emphasised button.
  - Idle days: the hero is a calm status such as "Day 3 of 7 · next dose Sunday". Show a date and weekday, not a ticking countdown to the minute. A countdown measured in days ("in 4 days") is fine for a weekly injection, and a date is calmer than hours. **[inference, untested]**
  - After the dose is logged: "Done for this week ✓ Sunday 08:10", then the screen fades to status.
- **Pattern C2, "one relevant line, not a feed":** under the hero, show at most one contextual line chosen by the day of the cycle (for example "Days 1–3 after a dose: appetite is often lower, keep protein first"). This is Oura's "one timely insight" scaled down to Kalil's calm style. It must come from settled, owner-approved copy, never generated numbers (constitution).
- **Pattern C3, "the screen still answers 'how am I doing'":** the single chart on idle days is the reason to visit. Examples: weight across dose weeks, or protein on post-dose days vs other days. This gives the "why come here" answer without a list of 14 sections.
- **Pattern C4, "glance before open":** Shotsy's widget and summary countdown point to a surface outside the screen (a home tile on Today, a widget, or a line in the existing Today summary). The user then rarely *needs* to open the area on idle days, which is fine: the area is for the dose and for reflection.
- Whoop's experience warns against fixing idle days by adding density. More dials and cards made the screen "daunting."
- Apple Fitness rings, Headspace, Natural Cycles and Clue were in scope but yielded no primary sources this session. My background knowledge is that Natural Cycles shows a single daily status (a "green/red day" style day state) as the hero, and Apple's rings are a single glanceable daily-progress object. **[unverified]**

### Gaps
- No primary-source case study from Headspace, Clue or Natural Cycles on idle-day or phase home design was retrieved.
- No usability evidence comparing "countdown" vs "date" vs "day N of 7" framing for injection schedules. This needs testing with the owner.
- No data on how often GLP-1 tracker users open the app on non-injection days.

## 4. One primary action and progressive disclosure (NN/g)

### Takeaway
NN/g: put only the few frequently needed things on the first screen, because "the very fact that something appears on the
initial display tells users that it's important." Put the rest behind one clearly labelled, visible entry with strong
information scent. Keep to two levels at most. Applied here: hero + one chart + short list + one action on level 1, and
all tools (schedule, history, side effects, medical tasks, visit summary, settings) on level 2, grouped.

### Cited Findings
- "Initially, show users only a few of the most important options." Disclose "everything that users frequently need up front" — [NN/g: Progressive Disclosure](https://www.nngroup.com/articles/progressive-disclosure/)
- "The very fact that something appears on the initial display tells users that it's important." — [NN/g](https://www.nngroup.com/articles/progressive-disclosure/)
- Decide primary vs secondary with task analysis, field studies and frequency-of-use data, paired with observation, because high traffic may come from mistaken entries — [NN/g](https://www.nngroup.com/articles/progressive-disclosure/)
- Place the "advanced features" entry "in a clearly visible spot." "The progression should have strong information scent." — [NN/g](https://www.nngroup.com/articles/progressive-disclosure/)
- "Designs that go beyond 2 disclosure levels typically have low usability." If you need more, simplify, or "chunk your advanced features into groups that make sense." Offering multiple routes to secondary options is rarely a good idea — [NN/g](https://www.nngroup.com/articles/progressive-disclosure/)
- Staged disclosure (wizards) is "useful when you can divide a task into distinct steps that have little interaction" and "problematic when the steps are interdependent" — [NN/g](https://www.nngroup.com/articles/progressive-disclosure/)
- NN/g's video summary: progressive disclosure "defers advanced or rarely used features to a secondary screen, making applications easier to learn and less error-prone" — [NN/g video](https://www.nngroup.com/videos/progressive-disclosure/)

### Inferences
- **Pattern D1, "the 14-section failure, diagnosed":** the old design showed everything on level 1, so it told the user "all 14 things are equally important." The fix is a strict level-1 budget: hero (status or due action), one chart, a short list of at most 3 recent doses or side-effect notes, and one bottom action.
- **Pattern D2, "one door to the tools":** a single visible, labelled entry (for example a "כלים" / "Tools" row or the top-bar overflow, with a specific label) leads to a grouped level-2 screen. Suggested groups: *Schedule & reminder*, *History*, *How I feel* (side effects), *For the doctor* (tasks + visit summary). That is two levels, and only one route. This also respects Kalil's P11 "one job, one tool" and screen-map tap-count rules.
- **Pattern D3, "staged only for setup":** first-time setup (drug, dose, weekday, time) suits staged disclosure because the steps are independent. Editing later should not be a wizard.
- Use the owner's own frequency data (the 1.8–1.9 medication logs, if any exist) to rank what stays on level 1, as NN/g recommends.

### Gaps
- NN/g has no article specific to health or medication apps. The rules are generic and transferred.

## 5. Adaptive content by phase (cycle apps as an analogue for days since the injection)

### Takeaway
Cycle apps show that a **position-in-cycle hero** (a circle or day N plus the next event) is what users open the app for.
Content below can adapt by phase. The risks are clutter (articles and images pushing out the core info) and over-confident
predictions. Good analogues label estimates as estimates and keep the core position visible. For a GLP-1 week, "day N of
7 since the dose" is the direct analogue of "cycle day N."

### Cited Findings
- Flo found that many users opened the main screen just to see their cycle position and expected next period, then left. Flo then enriched the main screen with stories and cycle widgets below the core info — [Flo Health blog Part 1](https://medium.com/flo-health/how-we-evolved-and-enriched-the-main-screen-of-the-flo-app-part-1-stories-cee6f4035e5) (search summary; page blocked)
- An independent Flo redesign moved images and articles out of the way and centred cycle day and prediction info, citing reviews in which 70% said the main goal of a period app is to track and predict cycles. The author says it is not a full case study — [Julia Nova, Flo redesign](https://julianova.substack.com/p/flo-app-redesign)
- A Pratt design critique (2025) argues the home should match the user's mental model (a circular cycle diagram matching the cycle) and suggests a touchpoint to cycle stats next to the main cycle info — [Pratt IXD: Design critique Flo iOS](https://ixd.prattsi.org/2025/09/design-critique-flo-ios-app/)
- WHOOP's Clue integration labels all phases, including ovulation, as estimates, and says it is "not a medical device or medical advice" — [WHOOP x Clue](https://www.whoop.com/ae/en/whoop-x-clue/)
- Shotsy's estimated drug-level curve is a model from published trial data and half-life, and the developer disclaims medical guidance — [App Store: Shotsy](https://apps.apple.com/us/app/-/id6499510249)

### Inferences
- **Pattern E1, "week ring / day N of 7":** the hero can be a 7-segment arc or row of seven dots (dose day filled), with "today" marked. This mirrors the cycle circle, matches the mental model, and needs no numbers beyond "day N." For a daily pill the equivalent is "today: taken / not yet" plus a 7-day strip.
- **Pattern E2, "phase copy, never phase prediction":** the adaptive line changes by days since the dose (for example days 1–2, 3–5, 6–7). It must be phrased as a common experience ("many people notice…"), never a prediction about *him*. Kalil should **not** show an estimated drug-level curve. It is a model presented as data, it conflicts with P18 "every number shows how it was made" unless fully explained, and with the constitution's rule against unconfirmed calculated health numbers. **[inference; owner decision needed]**
- **Pattern E3, "user's own data by phase":** the one trustworthy adaptive insight is his own pattern, e.g. "on days 1–3 after a dose you ate ~300 kcal less on average." This is measured, explainable and supportive, and it should live in `:core`, test-first.
- What users dislike (from the critiques): core info buried under content, and too much on the home. Uncertainty presented as fact is a risk flagged by the disclaimers.

### Gaps
- I found no direct user research (app reviews, studies) on complaints about Clue or Flo phase-based home content. The Clue search returned only WHOOP's integration page.
- Natural Cycles' day-status design was not retrieved from a primary source.

## 6. Respectful notifications: frequency, day-before vs same-day, actionable notifications

### Takeaway
Primary guidance: few, relevant, user-controllable notifications. Use separate channels so the user can silence one kind
without losing the dose reminder. Update an existing notification instead of posting new ones. Put the answer on the
notification itself. Apple's Medications pattern is a same-day reminder at the scheduled time with Taken / Skipped /
Snooze 10 min, plus one follow-up after 30 minutes if not logged.

### Cited Findings
- Apple Medications: at reminder time you can pick Taken, Skipped, or snooze 10 minutes. A follow-up reminder fires if the dose isn't logged 30 minutes after the scheduled time. Reminders mirror to Apple Watch — [Apple Support 105064](https://support.apple.com/en-ca/105064)
- NN/g: many notifications in a short period overwhelm users and lead them to switch notifications off. Apps should give users control over frequency and relevance — [NN/g: Push notifications](https://www.nngroup.com/articles/push-notification/)
- Smashing Magazine (2025), citing a Facebook case study: fewer but better notifications are often better for engagement and retention. It suggests preset modes (calm / regular / power) and digest options — [Smashing Magazine: Design guidelines for better notifications UX](https://smashingmagazine.com/2025/07/design-guidelines-better-notifications-ux/)
- Android: action buttons "complete an app-related task from the notification — often without opening an activity." Actions that launch an activity require unlock. On API 31+ `setAuthenticationRequired(true)` can require unlock for any action — [Android Developers: About notifications](https://developer.android.com/develop/ui/compose/notifications)
- Android: "To avoid flooding your users … update an existing notification rather than issuing a new one." Since Android 8, every notification needs a channel, which "lets users disable specific notification channels for your app instead of disabling all your notifications." Importance per channel: Urgent (sound + heads-up), High (sound), Medium (no sound), Low (no sound, not in status bar) — [Android Developers: About notifications](https://developer.android.com/develop/ui/compose/notifications)
- Android 15 notification cooldown reduces sound and vibration for repetitive notifications for up to two minutes. Android 16 auto-groups notifications — [Android Developers: About notifications](https://developer.android.com/develop/ui/compose/notifications)
- Lock-screen visibility and detail level can be set per notification and controlled per channel by the user — [Android Developers: About notifications](https://developer.android.com/develop/ui/compose/notifications)

### Inferences
- **Pattern F1, "one reminder, one follow-up, then silence":** for the weekly injection, a same-day reminder at the chosen time with actions "לקחתי" / "Taken" and "Later", and at most one follow-up (Apple uses 30 minutes; Kalil could follow the existing reminder rules). After that, the miss shows only in-app, without blame.
- **Pattern F2, "day-before as an optional prep line, not a second alarm":** the evidence on day-before vs same-day reminders is thin (see Gaps). The defensible design is: same-day = the actionable reminder (on by default when the module is on); day-before = optional, low or medium importance, no sound, phrased as preparation ("Tomorrow is injection day, the pen is in the fridge?"). That gives a separate channel the user can turn off.
- **Pattern F3, "update, don't stack":** the snoozed or follow-up reminder replaces the original notification (same ID), so a missed dose never piles up as several cards.
- **Pattern F4, "private on the lock screen":** medication content should use private visibility (generic "Kalil reminder" on a secure lock screen) and require authentication for actions that open the app. This is consistent with Kalil's medication-privacy rules (009: data never leaves the phone or backups).
- A daily pill reminder should never be sent if the dose is already logged. A weekly one should be cancelled once logged early.

### Gaps
- No primary research found comparing day-before vs same-day reminders for weekly injectables (adherence or annoyance). Medical adherence literature probably exists but was not searched in this session's budget.
- NN/g's push notification article was found by search but not fetched in full.

## 7. Premium motion in health apps: high-end, not gimmicky

### Takeaway
Premium motion comes from **physical continuity** (the thing you tapped becomes the screen), **springs instead of fixed
curves**, and **restraint**: low or zero bounce, overshoot only on containers, never on data, and motion spent only on
meaningful moments. Apple's spring model (duration + bounce) and Material's spatial/effects split say the same thing in
two vocabularies.

### Cited Findings
- WWDC23 "Animate with springs": springs are controlled by two parameters, duration and bounce. Longer duration slows the motion, and higher bounce adds overshoot — [WWDC23 session 10158](https://developer.apple.com/videos/play/wwdc2023/10158/); [WWDC Notes](https://wwdcnotes.com/notes/wwdc23/10158)
- Apple docs: bounce ranges −1.0…1.0. 0 = critically damped, no overshoot. `duration` is the *perceptual* duration — [Apple docs: interpolatingSpring(duration:bounce:)](https://developer.apple.com/documentation/swiftui/animation/interpolatingspring(duration:bounce:initialvelocity:).md)
- Community notes on the talk: bounce ≈0.15 barely reads as bouncy, ≈0.3 is clearly noticeable, and >≈0.4 risks looking exaggerated in UI. Bounce 0 is a safe default (secondary source) — [WWDC Notes: Animate with springs](https://wwdcnotes.com/documentation/wwdc23-10158-animate-with-springs/)
- Material: spatial springs (damping 0.9) move things, and effects springs (damping 1.0) animate colour and opacity, where values "should not be overshot." Full-screen transitions use the slow spring — [material-components-android Motion.md](https://raw.githubusercontent.com/material-components/material-components-android/master/docs/theming/Motion.md)
- Google's expressive research lists motion as one of five emphasis levers, but warns that broken paradigms and lack of clarity cannot be compensated by emotion — [Google Design research](https://design.google/library/expressive-material-design-google-research)

### Inferences
- **Pattern G1, "motion budget for the medication area":**
  1. Tile → area: shared element or container transform on the slow spatial spring (reuse 014's shared-element path).
  2. Dose logged: the emphasised button morphs (shape and size, fast spatial spring) into the "Done ✓" status, plus one CONFIRM haptic. This is the one hero moment of the week (reuse 014 `SaveMoments`).
  3. The week ring or dots fill with an **effects** spring (no overshoot).
  4. Everything else is static. No idle animations, no looping pulses, and no countdown ticking.
- **Pattern G2, "Apple ↔ Material translation":** Material spatial damping 0.9 ≈ Apple bounce ~0.1 (barely perceptible). That is the premium zone. Expressive damping 0.8 is closer to Apple's "noticeable" zone and should be reserved for containers on the dose moment only. **[inference: the mapping between damping ratio and Apple's bounce is approximate and not from a source]**
- Respect the system "remove animations" setting. Kalil has an accessibility rule, so reuse it. **[not researched here]**
- Gimmick signals to avoid (inference from the caveats): motion on numbers, bounce on charts, animation that delays the primary action, decorative loops.

### Gaps
- No fetched WWDC "Designing Fluid Interfaces" (WWDC18) material. Its principles (interruptible, redirectable, motion follows the finger) are from background knowledge **[unverified]**.
- No public, measured study of "premium" perception of motion in health apps specifically. The evidence is platform guidance only.
- The official m3.material.io "Expressive motion scheme" token values and the hero-moment guidance were not retrieved.
