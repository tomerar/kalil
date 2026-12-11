# General medication apps and GLP-1 telehealth companion apps: how they design the medication experience (weekly shot and daily pill)

Researched 2026-12-10. Sources are vendor help centres, developer docs, App Store listings, press releases and a few third-party reviews. Each claim has a source. Claims from competitors, advertorials, single user posts or aggregators are marked **[unverified]**. I did not install or test any app, so nothing here comes from first-hand use.

## Q1. Apple Health Medications: the list and Log flow, Taken/Skipped from the notification, follow-up reminders and Critical Alerts, weekly medication on non-dose days, "As needed", and log history

### Takeaway
Apple uses one day-based screen. A day picker sits at the top. Under it are a "Log" list of that day's scheduled doses and a separate "As Needed Medications" list. Each dose is answered with two words, "Taken" or "Skipped". You can do this in the app, from a notification, or on the Watch. If you set nothing, nothing escalates. You opt in to a follow-up 30 minutes later, and you can make that follow-up a Critical Alert for each medication. History lives on each medication's page, shown as how often you took or skipped it. I found no Apple source that says what a weekly medication looks like on its six days off.

### Cited Findings
**Structure and Log flow**
- Path: Browse › Medications, then "Select a day at the top of the screen". For a scheduled medication, tap its name in the list below Log, then tap "Taken" or "Skipped". For an unscheduled one, tap "As Needed Medications" below Log, then "Taken". "You can log a medication, scheduled or unscheduled, at any time." — [Apple iPhone User Guide, Track your medications (iOS 16 version)](https://support.apple.com/en-vn/guide/iphone/track-your-medications-iph811670c81/16.0/ios/16.0)
- Current Apple support article: open Health › Medications and tap the plus sign next to the medication. For an As Needed medication, tap the medication itself. Then tap "Skipped" or "Taken" and Done. — [Apple Support 105064, Add and log medications](https://support.apple.com/en-ca/105064)
- When every scheduled dose for the day is logged, the top of the Log reads "All Scheduled Medications Logged". Tapping a past date shows what was logged that day. — [TidBITS, iOS 16 Medications review](https://tidbits.com/?p=59847)
- On iPhone, you can press and hold the notification to open the log entry and change the time taken. — [TidBITS](https://tidbits.com/?p=59847). Apple's own tip: "press and hold a notification to log a scheduled medication, then choose an option". — [Apple iPhone User Guide iOS 16](https://support.apple.com/en-vn/guide/iphone/track-your-medications-iph811670c81/16.0/ios/16.0)
- Setup lets you pick a pill shape and colours, plus a **Display Name used in notifications** (a nickname) and notes. — [TidBITS](https://tidbits.com/?p=59847)
- The Watch has a separate Medications app with "Log as Taken". In the iOS 16 era there was also a "Log All as Taken" bulk action. — [Apple Support 105064](https://support.apple.com/en-ca/105064); [MacRumors iOS 16 guide](https://macrumors.com/guide/ios-16-health-app)

**Notifications, follow-ups and Critical Alerts**
- On iPhone you tap the notification, then choose "Skipped" or "Taken". **On the Watch the notification offers "Skipped", "Taken" or "Remind Me in 10 Minutes"**. So snooze is a Watch-only action. — [Apple Support 105064](https://support.apple.com/en-ca/105064)
- Follow-up reminders came in iOS 17 and are opt-in under Medications › Options. They fire "30 minutes after the initial notification" if the dose has not been logged. — [Apple Support 105064](https://support.apple.com/en-ca/105064); [MacRumors, iOS 17 follow-up reminders](https://www.macrumors.com/2023/06/06/ios-17-follow-up-medication-reminders/)
- Critical Alerts are set per medication and appear only after Follow Up Reminders is on. They show on the Lock Screen and make a sound even when a Focus is on or the phone is muted. — [MacRumors how-to](https://www.macrumors.com/how-to/set-up-critical-medication-reminders-ios); [Apple Support guide via search summary](https://support.apple.com/en-bw/guide/iphone/iph811670c81/ios)
- A time zone change sends a notification asking you to confirm the schedule. — [Apple Support 105064](https://support.apple.com/en-ca/105064)
- User complaints: the iOS 16 notifications disappeared after a few minutes, had no badge and were "not loud enough" ([TidBITS reader reports](https://tidbits.com/?p=59847)). On iOS 18 reminders stopped working for some users ([Apple Community thread, unresolved](https://discussions-jp-prz.apple.com/thread/255955677)). On iOS 26 notifications "do not persist throughout the day" ([Apple Discussions](https://discussions-cn-prz.apple.com/thread/256143464)). **[unverified, anecdotal]**

**Schedule types, weekly and As needed**
- Schedules have days of the week, a time of day and a cycle, plus an optional Start/End date. "On a Cyclical Schedule" and "On Specific Days of the Week" need iOS 18 / watchOS 11 or later. To change the schedule type you use "Reset Schedule". — [Apple Support 105064](https://support.apple.com/en-ca/105064)
- As Needed medications have no schedule and no reminders. You log them whenever you take them, from their own list. — [Apple iPhone User Guide iOS 16](https://support.apple.com/en-vn/guide/iphone/track-your-medications-iph811670c81/16.0/ios/16.0); [TidBITS](https://tidbits.com/?p=59847)
- One iOS 16 reader reported that "a once-weekly medication works fine". The review does not say how it looks on days off. — [TidBITS](https://tidbits.com/?p=59847)

**History**
- Tap a medication to see "how frequently you took or skipped the medication". "Export PDF" shares the current medication list. — [Apple Support 105064](https://support.apple.com/en-ca/105064)
- The iOS 16 review says each medication shows adherence by day, week, month, six months and year, with a calendar for past days. — [TidBITS](https://tidbits.com/?p=59847)
- Archive (swipe left) keeps the details and the log history. Delete removes everything. — [Apple Support 105064](https://support.apple.com/en-ca/105064)

**Platform (iOS 26)**
- At WWDC25 Apple opened Medications to third-party apps, read-only. `HKUserAnnotatedMedication` carries `isArchived`, `hasSchedule` and `nickname`. `HKMedicationDoseEvent` carries a log status (taken, skipped, and statuses for snoozed or not answered), dose quantity (0 when skipped), scheduled date and scheduled quantity. Access is granted per medication. Apple's sample app pairs medications with side-effect symptom logging on a five-level emoji scale. — [WWDC25 session 321](https://developer.apple.com/videos/play/wwdc2025/321/)

**Criticisms**
- A reviewer criticised clock-time-only scheduling (some users want "morning" or "evening"), the lack of separate weekday and weekend schedules, and the lack of tapering or fixed-length courses. — [TidBITS](https://tidbits.com/?p=59847)

### Inferences
- Apple's model has five parts: a day picker, the day's doses to answer, an "as needed" area, a done state, and a per-medication history. A weekly shot fits it with no special case, because a day just has zero or one scheduled entry. The cost is that on days off the shot drops out of "today", and nothing on the main screen says when the next one is due (see Gaps).
- "Taken / Skipped" as two equal words fits Kalil's supportive tone (Constitution IV). A skip is recorded as a fact, not a failure. Apple's dose event also stores the scheduled amount next to the actual amount, so a partial dose can be recorded without a separate flow.
- Escalation is opt-in and set per medication. That suits "optional by default" (P13): a weekly GLP-1 shot could have a follow-up while a vitamin does not.
- The "Display Name for notifications" field is Apple's privacy control: the user writes the word that appears on the lock screen.

### Gaps
- I found no Apple source that says what a weekly medication looks like on the six days off. It may be absent from "Log", or there may be a "next dose" hint. This needs a device check.
- No current (iOS 18/26) Apple page describes the history chart. Day/week/month adherence and the calendar come from an iOS 16 third-party review.
- No source says whether Critical Alerts repeat beyond one follow-up.
- No Apple newsroom page for iOS 26 Medications changes turned up. Only the WWDC25 API was confirmed.

## Q2. Medisafe: Take/Snooze/Skip, "Set time" for early or late doses, rescheduling, the daily timeline home, Medfriend, the pill-box visual, and hidden names

### Takeaway
Medisafe's home is a list of today's doses. It can be a **timeline** (each dose at its exact time, with dose amount and notes; the default for new users) or a **pillbox** (Morning / Afternoon / Evening / Night quadrants with start hours the user sets). Tapping a dose gives Take, Skip, Snooze and Reschedule. A long-press on Take gives "Now / On Time / Set Time" for late or early logging. Rescheduling moves only the reminder: the dose card stays where it was, and the next dose does not shift by itself. Medfriend is a watch-only buddy. They get a message about one hour after a missed dose and cannot edit anything. By default the notifications hide medication names; "Show med names" turns them on.

### Cited Findings
- **Set Time:** tap the dose, then long-press the Take icon. Options are "Now", "On Time" and "Set Time" (pick the date and time it was actually taken). — [Medisafe Help: How can I choose the time I marked my dose?](https://help-center.medisafe.com/en/articles/8103135-how-can-i-choose-the-time-i-marked-my-dose)
- **Reschedule:** Home › tap the dose › "Reschedule" › new date and time. The dose itself stays put. Only the reminder moves to the new time. — [Medisafe Help: How do I reschedule a dose?](https://help-center.medisafe.com/en/articles/8103007-how-do-i-reschedule-a-dose)
- **Early or late dose:** Medisafe "does not include a feature that will automatically reschedule your next dose". The workaround is to move the next reminder by hand by the same amount. "The dose cards stay in their original spots on the Home screen." The team says automatic adjustment is planned. — [Medisafe Help: early or later than scheduled](https://help-center.medisafe.com/en/articles/9827604-if-i-take-a-dose-earlier-or-later-than-the-scheduled-time-will-the-next-dose-update)
- **Snooze:** the snooze length is a setting ("Snooze Time") and applies only when you tap Snooze. On iOS, an ignored reminder comes back after 10 minutes by default. — [Medisafe Help: snooze interval](https://help-center.medisafe.com/en/articles/8098013-how-do-i-change-the-snooze-interval-for-my-meds). There is also a location snooze, "snooze my meds until I get home or to work". — [Medisafe Help](https://help-center.medisafe.com/en/articles/8103261-how-do-i-snooze-my-meds-until-i-get-home-or-to-work)
- Other per-dose actions in the help centre: add a note to a dose, delete a single dose, add an extra dose, half doses, every-other-day and custom-cycle schedules, and an "as needed" schedule. — [Medisafe Help: Controlling Your Medications collection](https://help-center.medisafe.com/en/collections/5317393-controlling-your-medications)
- **Timeline home (2018):** shows "the exact time of upcoming doses, dosage instructions, and any notes you've added", with a visual cue for taken or not taken. New users on version 5.8+ start on the timeline. The pillbox view is still available under Settings › Home Screen Style. — [Medisafe blog: Daily Timeline View](https://medisafeapp.com/?p=6119)
- **Pillbox:** tapping a quadrant such as "Morning" lists those meds by their hours. You can take them early or reschedule from there. "Pillbox Hours" sets when each quadrant starts. A reviewer noted that "not everything falls under the am, afternoon and pm schedule", which the timeline addresses. — [Medisafe FAQ: pillbox quadrant times](https://www.medisafe.com/faq/how-do-i-change-my-pillbox-quadrant-times); [Medisafe: New on Android: Menu Bar and Timeline](https://medisafe.com/new-on-android-menu-bar-and-timeline) (search summary)
- **Medfriend:** a linked person who gets alerts for missed doses "if no action is made on your notifications". You get a reminder, then another 30 minutes later; the Medfriend is told about 1 hour after the scheduled time. You cannot change this interval. Medfriends "can only view", not edit, "for security". — [Medisafe Help: What is a Medfriend](https://help-center.medisafe.com/en/articles/8097801-what-is-a-medriend-and-how-does-the-feature-work); [My Medfriend is not receiving reminders](https://help-center.medisafe.com/en/articles/8097804-my-medfriend-is-not-receiving-reminders-for-my-missed-doses)
- **Names hidden by default (inferred from the docs):** the help centre explains how to turn on "Show med names" (Android: Manage › App Settings › General Settings › Medication Reminders; iOS: the "Show My Meds" toggle, then long-press the notification to see the name). It does not state the default outright. — [Medisafe Help: Can I see the name of my medications with my notifications?](https://help-center.medisafe.com/en/articles/8103246-can-i-see-the-name-of-my-medications-with-my-notifications). A third-party walkthrough says the lock-screen reminder leaves out the drug name by design. — [techenhancedlife (search summary)](https://www.techenhancedlife.com/research_content/how-use-medisafe-app/) **[unverified, third party]**
- App Store: 4.7 from about 102K ratings. Features include refill reminders, measurements (weight, blood pressure, glucose) that sync to Health, PDF progress reports and interaction warnings. — [Medisafe App Store listing](https://apps.apple.com/us/app/medisafe-medication-management/id573916946)

### Inferences
- Medisafe shows the risk of splitting "when the dose is due" from "when the reminder fires". Rescheduling moves the reminder but not the card, so the screen and the phone disagree. For a weekly shot taken a day late, the user then expects next week's shot to move, and Medisafe makes them do it by hand. Kalil should decide this clearly; it is a weekly-shot question (see Gaps).
- "Now / On Time / Set Time" is a fast way to record a late dose truthfully. It matches P8 (two ways to everything): one tap for now, a long-press for the real time.
- Hiding names by default is the industry precedent for lock-screen privacy with a sensitive medicine like a GLP-1.
- Medfriend is a caregiver feature. For a single-owner local-first app it is mostly out of scope. It does show that escalation to another person exists and comes after about one hour.

### Gaps
- No Medisafe help article for "Skip" surfaced: what Skip records, and whether it asks for a reason.
- No current (2025–2026) screenshots or specs of the Medisafe home. The timeline and pillbox details come from 2018-era posts.
- I could not confirm how Medisafe shows a weekly injection on days off, or whether it shows a "next dose in N days" countdown.

## Q3. Samsung Health, Google Health and MyTherapy (other general apps)

### Takeaway
Samsung Health has a Medications feature with logging, reminders and an optional "strong" full-screen reminder for crucial medicines. Users report a "passed" label for missed slots and a re-alert after about 15 minutes. Google's Health app (formerly Fitbit) appears to have **no** medication reminders as of late 2026; it only shows synced US medical-record medication lists. MyTherapy is a daily to-do list with tap-to-confirm, several snooze options, injection-site rotation, a symptom diary, reports and streaks.

### Cited Findings
- Samsung: crucial medications can get a "strong" reminder: "a full screen alert on their smartphone accompanied by a long tone". It needs Android 10+ and Samsung Health 6.28+. — [Samsung Newsroom US: new medications tracking feature (search summary; the page timed out when fetched)](https://news.samsung.com/us/new-medications-tracking-feature-samsung-health)
- Samsung user reports: missed times show "passed" and the date circles turn incomplete. A reminder dismissed without "take" comes back after about 15 minutes. Users ask for snooze and for logging past days. — [Samsung Community: Medications on Samsung Health](https://r2.community.samsung.com/t5/Tech-Talk/Medications-on-Samsung-Health-is-a-Joke/m-p/18395450); [Feature requests thread](https://us.community.samsung.com/t5/Samsung-Apps-and-Services/Samsung-Health-Feature-Requests-and-Feedback/td-p/2407800/page/11) **[unverified, user reports]**. There is a Watch tile with "Take All" (a thread reports it does not log). — [Samsung Community](https://us.community.samsung.com/t5/Galaxy-Watch/Pressing-quot-Take-All-quot-on-the-Medication-tile-doesn-t/td-p/3383644)
- After One UI 8, one user's medication lists and reminders disappeared. — [Samsung Community](https://us.community.samsung.com/t5/Samsung-Apps-and-Services/Samsung-Health-Medications-Reminder-lists-removed/td-p/3447499) **[unverified]**
- Google Health app (Fitbit redesign, May 2026): in the US you can sync medical records "to quickly view key information like lab results, vitals and medications". That is viewing, not scheduling. — [Google blog: Introducing the Google Health app](https://blog.google/products-and-platforms/products/google-health/google-health-app/?pubDate=20260507). A competitor's article says Google's Help Center documents no medication reminders and that a feature request for native dose scheduling is open. — [Pillo blog](https://pillo.care/blog/does-google-health-have-medication-reminders) **[unverified, competitor source]**
- MyTherapy: "Set flexible, personalized reminders", confirm with a tap, several snooze options, a daily log, tasks you can reschedule, "document and rotate injection sites", a Symptom & Pain Diary, health reports for doctor visits, streaks. Rated 4.8 (about 8.6K ratings). Reviewers praise the "Simple interface" and logging at the real time taken. One review notes that low-supply alerts only work if you keep the counts up to date. — [MyTherapy App Store listing](https://apps.apple.com/app/id662170995)
- One MyTherapy complaint: the reminder stays on screen after the dose is marked taken or skipped in the app. — [MyTherapy App Store listing (search summary)](https://apps.apple.com/app/id662170995) **[single review]**

### Inferences
- Samsung's "strong reminder" is opt-in and per medication, like Apple's Critical Alert. Samsung's own app can show it full-screen, but third-party apps on Android 14+ generally cannot (see Q6).
- The MyTherapy complaint (notification stays after logging in the app) is a known failure mode. Logging anywhere should clear the notification.
- The Google Health app offers no medication reminders, so on Android, Kalil cannot hand reminders to a platform feature.

### Gaps
- No official Samsung documentation of the log screen, weekly schedules or the history view was retrieved. The newsroom page timed out.
- I did not find whether Samsung Health Medications reads or writes Health Connect medication data.

## Q4. GLP-1 telehealth companion apps (WW Med+/Clinic, Noom Med / GLP-1 Companion, Calibrate, Found, Ro Body, Hims & Hers, Sequence, Omada): what the home shows for medication, how it combines with coaching, and what users praise or criticise

### Takeaway
These apps treat medication as one tracker inside a lifestyle programme, not as the centre of the home. The shared medication core is: **log each injection (medicine, dose, site), log side effects, get reminders**. The lifestyle layer is protein-first nutrition, hydration targets, strength training against muscle loss, GLP-1 education and access to a coach or clinician. None of their public material describes a home screen or a "next shot" hero. Reviews focus on billing, refunds, access to medicine and coach responsiveness, not on the tracker's design. Dedicated GLP-1 tracker apps, not the telehealth companions, are where injection-site maps, dose-escalation timelines and next-shot countdowns show up.

### Cited Findings
**WeightWatchers (Med+ / GLP-1 Program / WW Clinic, formerly Sequence)**
- "Log injections—including the medication, dose, and site" and side effects, "so you can better understand your body and what helps you feel your best". There is "advanced tracking" of injections and side effects, plus meals tracked for "protein and fiber". The FAQ sets protein at 1 g per kg of starting body weight and water at 8 cups a day. There is also a "go-to GLP-1 foods list", dietitian 1:1 sessions, strength-training videos and a community. Reminders and a home screen are not described. Company claim: "72% … say it helped minimize side effects." — [WeightWatchers GLP-1 Program page](https://www.weightwatchers.com/us/how-it-works/glp-1-program)
- WW Clinic is the former Sequence (bought in 2023). It has a care coordinator, dietitian, fitness specialist and clinician, and monthly clinician check-ins for Wegovy/Zepbound. Clinic and the GLP-1 Program live in the same WW app, and the Program also supports people prescribed elsewhere. — [WW Clinic page](https://weightwatchers.com/us/crm/sequence-by-ww-1); [MedCity News](https://medcitynews.com/2023/12/weightwatchers-glp1-weight-loss/) (search summary)

**Noom (Noom Med / GLP-1Rx / GLP-1 Companion)**
- "A Med Tracker with reminders, a medication log, and integrated side-effect support". There is also a protein tracker with a "high protein tag", photo meal logging "to preserve lean mass", GLP-1 education, "Muscle Defense" resistance training and dynamic calorie goals. Published January 2025, updated June 2025. — [Noom press release, GLP-1 Companion update](https://www.noom.com/in-the-news/nooms-glp-1-companion-receives-major-update-to-prepare-for-new-expected-prescription-drug-use-related-software-pdurs-model/)
- Company figure: 56% of GLP-1Rx patients used the Med Tracker. — [Nutrition Insight](https://www.nutritioninsight.com/news/noom-upgrades-glp-1-weight-management-app-features-as-digital-therapeutics-gain-us-market-traction.html) (self-reported)
- A free GLP-1 Companion for anyone on a GLP-1, whoever the prescriber, launched in June 2026. — [GlobeNewswire via Manila Times](https://www.manilatimes.net/2026/06/24/tmt-newswire/globenewswire/noom-launches-free-version-of-its-powerful-glp-1-companion-empowering-providers-with-a-research-backed-tool-to-support-weight-loss-that-lasts/2372144/amp)
- A competitor says Noom has no injection-site body map. — [GlucoPal comparison](https://glucopal.com/blog/glucopal-vs-noom) **[unverified, competitor]**
- Complaints are mostly about billing and trials, and meal entries that disappear. — [ConsumerAffairs](https://www.consumeraffairs.com/health/noom.html?page=2); [Trustpilot](https://uk.trustpilot.com/review/noom.com?page=6) (search summaries)

**Found**
- App Store: log routines, "reflect on highs and lows", share daily updates with a coach, "share reflections on medication", medication / weigh-in / meal-logging reminders, steps and sleep from Apple Health, streaks, challenges, resources shared by the coach. Rated 4.7 (about 8.9K ratings). — [Found App Store listing](https://apps.apple.com/us/app/id1581179653)
- Praise: "My coach Jenny … checks in on me all the time". Complaints: "The so-called health coach barely checked in", "very dangerous side effects that were not communicated", refunds. — [Found App Store listing](https://apps.apple.com/us/app/id1581179653)

**Calibrate**
- Members-only app. Coaching is biweekly 1:1 video. Members "track their daily progress" in the app. Medical check-ins come through the app at milestones or every few months. No source confirms a medication tracker or a weekly check-in. — [Calibrate App Store](https://apps.apple.com/us/app/-/id1514232557); [Calibrate program updates](https://www.joincalibrate.com/member/updates-to-your-calibrate-program-enterprise) (search summaries)

**Ro Body**
- Ro's own page lists "progress tracking and treatment guidance" and provider check-ins. — [Ro Body Membership](https://ro.co/weight-loss/)
- An injection log (dose, date, site rotation, dose-escalation timeline, next-dose reminders, missed-dose alerts) appears only in an advertorial. — [AccessNewswire](https://www.accessnewswire.com/newsroom/en/healthcare-and-pharmaceutical/ro-weight-loss-step-by-step-guide-to-fda-approved-glp-1-treatments-in-1096605) **[unverified, labelled advertorial]**

**Hims & Hers**
- The Hers app was rebuilt in August 2026 around "one continuous conversation" with providers, care teams and AI. Members who opt in can "track their goals, medications, and progress", and clinical questions go to providers. A free smart scale syncs weight. — [Hims & Hers newsroom](https://news.hims.com/newsroom/hims-hers-doctor-led-ai-native-care-experience) (search summary)
- The membership includes in-app weight tracking, dose adjustments and side-effect support. — [Hims weight loss page](https://www.hims.com/weight-loss); [Healthline 2026 review](https://www.healthline.com/health/hims-weight-loss) (search summaries)

**Omada (GLP-1 Care Track)**
- Care teams help manage side effects. There are clinically based educational materials on GLP-1 side effects and use, a moderated GLP-1 peer group, AI meal support, food and activity tracking, CBT and mindfulness-based coaching, and support after stopping the medicine. Company claim: 63% kept the weight off or kept losing for 1 year after stopping. — [Omada GLP-1 support](https://omadahealth.com/for-individuals/glp-1-support); [Omada GLP-1 Care Track](https://www.omadahealth.com/glp-1-care-track) (search summaries; company figures)
- Omada's expanded track puts muscle-mass preservation first. — [Fierce Healthcare](https://www.fiercehealthcare.com/digital-health/omada-glp-1-program-prioritize-muscle-mass-restoration-through-expanded-care-tarck) (title only)

**Dedicated GLP-1 trackers (context, outside the telehealth list)**
- Common features: shot-day reminders with an optional alert 1 hour or 1 day before, every-N-days or set-weekday schedules, an injection-site body map (green = available, amber = recent, red = last used), estimated medication level from logged shots and half-life, a clinic PDF of 12 weeks, and data kept on the device. Some have added daily GLP-1 pills. — [App Store search summaries for GLP-1 trackers](https://apps.apple.com/ca/app/id6499510249); [bodydex guide](https://bodydex.app/guides/glp1-tracker-app) **[unverified, vendor claims]**

### Inferences
- In these apps, medication is one area among food, weight and movement. They add GLP-1-specific coaching around the medication data: protein targets, hydration, strength training and side-effect education. Kalil already has protein first, low intake, side effects and walking minutes (009), so it matches the companion apps' content. The design question is the layout of the area, not missing features.
- The repeated praise and complaints are about **human follow-through** ("checks in on me" versus "barely checked in", side effects not explained). The local equivalent is a timely, calm side-effect check-in after a shot, with plain education, and never a silent screen after a hard day.
- The shot record these apps share is medicine, dose, site and side effects. That is the minimum record for a weekly shot. A daily pill needs only "taken / skipped" and the time.
- Estimated medication level and similar charts come from third-party trackers, not the telehealth apps. They produce health numbers, so under Kalil's rules they would belong in `:core` and stay out of the UI unless the owner approves.

### Gaps
- No public screenshots or help-centre text describe any telehealth app's **home screen** for medication (a next-shot card, dose level or escalation timeline). Hands-on use or recent review screenshots are needed.
- No official confirmation of reminder timing, notification actions or deep links for any telehealth app.
- No source describes how these apps handle oral GLP-1 pills (for example oral Wegovy) next to injections in the same UI, though Hims mentions oral options.
- App-store reviews about the trackers' design (rather than billing) were scarce.

## Q5. One UI for daily pills and weekly shots: how the best apps avoid two mental models

### Takeaway
The general apps (Apple, Medisafe, MyTherapy, Samsung) use one model: **a list of dose events for a chosen day**. A weekly shot is a dose event that appears on one day in seven. The day stays the unit, and history is per medication (Apple), a timeline (Medisafe) or a calendar (Apple, MyTherapy). Dedicated GLP-1 trackers use the opposite model, a "shot day" card with a countdown. No source showed one app that does both well. The unanswered question is what the area shows on the six days off.

### Cited Findings
- Apple: a day picker at the top, "Log" for the day's scheduled doses, "As Needed Medications" for unscheduled ones, "All Scheduled Medications Logged" when done. The schedule types (every day, specific weekdays, cyclical, as needed) all feed that same daily list. — [Apple iPhone User Guide iOS 16](https://support.apple.com/en-vn/guide/iphone/track-your-medications-iph811670c81/16.0/ios/16.0); [Apple Support 105064](https://support.apple.com/en-ca/105064); [TidBITS](https://tidbits.com/?p=59847)
- Apple's data model has one dose event type for every schedule (scheduled date, scheduled amount, log status, actual amount). — [WWDC25 session 321](https://developer.apple.com/videos/play/wwdc2025/321/)
- Medisafe: one Home list of dose cards for the day (timeline or pillbox). Schedules include every other day and custom cycles. — [Medisafe blog](https://medisafeapp.com/?p=6119); [Medisafe Help collection](https://help-center.medisafe.com/en/collections/5317393-controlling-your-medications)
- MyTherapy: a daily plan and log, plus a calendar view for past and coming entries. — [MyTherapy App Store](https://apps.apple.com/app/id662170995)
- GLP-1 trackers lead with a shot-day reminder, often with a pre-alert 1 hour or 1 day before, and a site map. — [GLP-1 tracker search summary](https://apps.apple.com/us/app/glp-1-tracker-injections-log/id6747810242); [glp1shotday.app](https://glp1shotday.app/) **[unverified, vendor]**
- Apple reviewers asked for "morning/evening" slots instead of clock times. Medisafe offers both (pillbox quadrants and timeline). — [TidBITS](https://tidbits.com/?p=59847); [Medisafe FAQ](https://www.medisafe.com/faq/how-do-i-change-my-pillbox-quadrant-times)

### Inferences
- **A unified pattern drawn from the evidence (a synthesis, not something one app does):** keep one dose-event model and one "today" list, and add a "next dose" line for anything not due today. A daily pill shows as a row today ("Taken / Skipped"). A weekly shot shows as a row on its day, and on the other six days as a quiet line such as "next: Thursday" plus "last: Thursday, 2.5 mg, left thigh". Both answer one question, "what is due, and what did I do?", with one gesture.
- History: a week strip or calendar with one mark per scheduled dose works for both. A daily pill fills seven marks; a weekly shot has one marked day per week. Apple's per-medication day/week/month adherence view works the same for both schedules.
- A weekly dose taken late raises a question no daily pill does: does next week's date move? Medisafe shows that leaving it unanswered (card stays, reminder moves, user shifts by hand) is confusing. The spec should decide this explicitly.

### Gaps
- No source shows the "next dose" or off-day state in Apple Health or Medisafe. This is the key unknown and needs device screenshots.
- No UX case study (NN/g, UX Collective) on combining daily and weekly schedules turned up. I ran out of search budget before searching NN/g specifically.

## Q6. Android notification patterns: actions, deep links with a back stack, full-screen intent limits on Android 14+, exact alarms, lock-screen privacy

### Takeaway
On Android a medication reminder should be an ordinary notification. It can have up to three action buttons (for example Taken / Snooze / Skip) that log in the background through a BroadcastReceiver without opening the app. A tap opens the log screen through a `TaskStackBuilder` back stack, so Back returns to the area and then home. Full-screen intents are limited to calling and alarm apps for targets on API 34+. Exact alarms are denied by default for new installs. Lock-screen privacy comes from `VISIBILITY_PRIVATE` plus `setPublicVersion()`, as Medisafe does by hiding names.

### Cited Findings
- "A notification can offer up to three action buttons that let the user respond quickly, such as to snooze a reminder". Actions "must not duplicate the action performed when the user taps the notification". An action can start "a BroadcastReceiver that performs a job in the background so that the action doesn't interrupt the app". — [Android Developers: Create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification)
- Since Android 10 the system auto-generates action buttons unless you opt out with `setAllowSystemGeneratedContextualActions(false)`. — [Android Developers: Create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification)
- After handling an action, update the notification with the same ID (or cancel it). `setOnlyAlertOnce()` stops updates from alerting again. `setTimeoutAfter()` removes it after a set time. — [Android Developers: Create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification)
- Tap target: "Tapping the Back button must take the user back through the app's normal work flow to the Home screen". For a regular activity use `TaskStackBuilder.addNextIntentWithParentStack()` with `parentActivityName`, and `editIntentAt()` for arguments. A "special activity" that exists only for the notification needs no back stack (`taskAffinity=""`, `excludeFromRecents`). — [Android Developers: Start an Activity from a Notification](https://developer.android.com/develop/ui/views/notifications/navigation)
- Full-screen intents: for apps targeting Android 14 (API 34)+, "apps that are allowed to use this permission are limited to those that provide calling and alarms only. The Google Play Store revokes default USE_FULL_SCREEN_INTENT permissions for any apps that don't fit this profile". Check with `NotificationManager.canUseFullScreenIntent()` and send the user to `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`. — [Android 14 behaviour changes](https://developer.android.com/about/versions/14/behavior-changes-14)
- Exact alarms: `SCHEDULE_EXACT_ALARM` is "no longer being pre-granted to most newly installed apps targeting Android 13 and higher". `USE_EXACT_ALARM` is only for calendar and alarm-clock apps. Apps should check `canScheduleExactAlarms()`, ask with `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, and otherwise "gracefully degrade", for example with `setWindow()` (minimum 10-minute window) or `setAndAllowWhileIdle()`. — [Android 14: Schedule exact alarms denied by default](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)
- Lock screen: `VISIBILITY_PRIVATE` shows "only basic information, such as the notification's icon and the content title". `setPublicVersion()` supplies a redacted version (the example is an SMS app showing "You have 3 new text messages"). `VISIBILITY_SECRET` shows nothing. "The user always has ultimate control." — [Android Developers: Create a notification](https://developer.android.com/develop/ui/views/notifications/build-notification)
- Precedent: Medisafe hides medication names unless "Show med names" is on. — [Medisafe Help](https://help-center.medisafe.com/en/articles/8103246-can-i-see-the-name-of-my-medications-with-my-notifications). Apple lets the user set a Display Name for notifications. — [TidBITS](https://tidbits.com/?p=59847)
- Cross-platform precedent for actions: Apple's iPhone notification offers Taken/Skipped, and the Watch adds "Remind Me in 10 Minutes". — [Apple Support 105064](https://support.apple.com/en-ca/105064)

### Inferences
- A practical Android set: **Taken** (logs now, in the background) · **In 1 hour** or **Snooze** · **Skip**, with the tap going to the medication area's log sheet on a TaskStackBuilder stack (Home › Medication area › log). That gives one-tap logging plus a full view for "Set time", dose, site and side effects, in line with P8/P10.
- A Taken action from the notification bypasses the app's undo bar. To honour P14 ("every change can be reversed"), the notification should update in place to "Logged 08:12 · Undo" (same ID, `setOnlyAlertOnce`), or the change journal should record it so it can be undone in the app. This is my inference; no source showed a medication app doing it.
- A third-party Android app cannot reproduce Samsung's full-screen "strong reminder" or Apple's Critical Alerts reliably. The closest legitimate escalation is a high-importance channel the user can configure, plus a follow-up notification (Apple's 30-minute pattern).
- Default to `VISIBILITY_PRIVATE` with a public version such as "Kalil: time for your planned dose" that leaves out the medicine name. That matches Medisafe's default and suits GLP-1 privacy.

### Gaps
- I did not fetch the Android 14 "behaviour changes for all apps" page. As I recall (unverified), Android 14 makes most ongoing (`FLAG_ONGOING_EVENT`) notifications dismissible, which matters if a "sticky until logged" reminder was planned.
- Android 15/16 changes to notification cooldown or alarms were not checked.
- No source documents which deep-link target (log sheet or area) Medisafe, MyTherapy or the telehealth apps use for a notification tap.
- The JMIR 2025 systematic review and meta-analysis of adherence apps ([JMIR 2025;e60822](https://www.jmir.org/2025/1/e60822)) concluded that apps "were shown to improve medication adherence" and uses a feature taxonomy (general, adherence attributes such as reminders and dose logging, medication management, connectivity) (search summary). The full text did not load, so feature-level effect sizes are missing.
