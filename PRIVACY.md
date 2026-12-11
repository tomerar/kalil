# Privacy

Kalil is local-first. There is no Kalil server, no account, no analytics and no ads.

## Where your data is
- **On your phone**, in the app's private storage.
- **In your backups**: automatic backup files in a folder you choose (for example `Documents/Kalil`), and Android's
  own backup to your Google account, if it is on. Neither contains your GitHub token, crash reports or copies of a
  damaged database. Meal photos are in folder backups only if you turn that on. The 30-day list of changes stays on the
  phone and is not backed up.

## What leaves the phone, and only when you use it
| Feature | What is sent | To |
|---|---|---|
| Barcode lookup | The barcode number | Open Food Facts |
| Barcode scanner | The live scanner is Google Play services' code scanner: the camera image is read on the phone, and Google may receive usage metrics. Reading a barcode from a photo uses an on-device model and sends nothing | Google (scanner metrics only) |
| Photo logging with Claude (optional) | The photo or text you choose to send, from **your own** Claude app | Anthropic, under your Claude account |
| Claude companion sync (optional, advanced) | A copy of your logs, targets and settings (never medication data), so Claude can review them | A private GitHub repository you create and own (Kalil refuses to sync to a public one) |
| Meal photos with the sync (optional, off by default) | Compressed meal photos, uploaded with each day | The same private GitHub repository |
| Health Connect (optional) | Nothing is sent — Kalil only **reads** steps, weight and (each with its own switch, off by default) workouts (with their distance) and sleep. With workouts on, Kalil also reads in the background, so a workout you already did doesn't get a reminder. Workouts become ordinary workouts in Kalil; sleep is kept only in memory for the morning line and never stored, backed up, synced or sent to Claude. Calories burned are never read | — |

The Claude features go through your own Claude app or your own GitHub repository, under your accounts. The sync alone
sends nothing to anyone else; the hourly Claude review is an advanced scheduled task you set up and run yourself. When
both are off, Kalil only goes online for barcode lookups (and the scanner's metrics above).

## Medication data
The optional *Medication area* (off by default) stays on the phone and never appears on the home screen. It is in your local and Android backups, so you can
restore it. It is never part of the GitHub sync, never sent to Claude, and masked in crash reports.

## Crash reports
If Kalil crashes, it keeps a report inside the app (the newest five) and puts a copy in your backup folder's `logs/`.
Nothing is uploaded. You decide whether to share it: More › About Kalil › **Share crash report**. A report holds the
app version, the phone model and Android version, the error and a short recent app log; text you typed in the
medication area is masked. Read it before you send it.

## Deleting your data
Uninstalling Kalil deletes its app data. Backup files in your folder stay until you delete them. The medication area
also has its own **Delete all medication data** button.

## Not medical advice
Kalil helps you track and stay consistent. It is not a medical device, does not diagnose, and never recommends or
changes a medication dose. Talk to your doctor about medical decisions.
