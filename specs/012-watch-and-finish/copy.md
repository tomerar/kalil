# Copy: the watch fills in, plus the 1.9 leftovers (012)

Rules: P7 (Hebrew „…“ quotes, numbers and times bidi-isolated `⁨…⁩`), Constitution IV, `CopyLintTest` for both
languages, `<plurals>` (iw: one, two, other). Final wording may be tuned in T633 within these rules.

## Settings › Health
| Key | en | iw |
|---|---|---|
| settings_health (retitled, A-21; no `health_title`) | Health & watch | בריאות ושעון |
| health_workouts | Workouts from your watch | אימונים מהשעון |
| health_workouts_sub | Runs, gym and walks of 30+ min appear in Movement by themselves | ריצות, חדר כושר והליכות של 30+ דקות נכנסים לתנועה לבד |
| health_workouts_off_keeps | What already came in stays | מה שכבר נכנס נשאר |
| health_workouts_none | No workouts from the watch yet | עוד לא הגיעו אימונים מהשעון |
| health_workouts_last | Last: %1$s, %2$s | אחרון: %1$s, %2$s |
| health_workouts_denied | Kalil didn't get access to your workouts. You can allow it in Health Connect. | קליל לא קיבל גישה לאימונים שלך. אפשר לאשר את זה ב-Health Connect. |
| health_sleep | Sleep | שינה |
| health_sleep_sub | A short heads-up after a short night. Stays on this phone. | הודעה קצרה אחרי לילה קצר. נשאר רק בטלפון. |
| health_sleep_last | Last night: %s | אתמול בלילה: %s |
| health_sleep_none | No night from the watch yet | עוד אין לילה מהשעון |
| health_sleep_denied | Kalil didn't get access to your sleep. You can allow it in Health Connect. | קליל לא קיבל גישה לשינה שלך. אפשר לאשר את זה ב-Health Connect. |
| health_unavailable_any | Health Connect isn't available on this phone — everything works by hand. | Health Connect לא זמין בטלפון הזה — הכול עובד גם ידנית. |
| health_needs_update_any | Health Connect needs an update before Kalil can read from it. | צריך לעדכן את Health Connect כדי שקליל יוכל לקרוא ממנו. |
| hc_rationale_extra | Kalil reads your workouts and sleep to fill them in for you. It never reads calories burned. | קליל קורא אימונים ושינה כדי למלא אותם בשבילך. הוא לא קורא קלוריות שנשרפו. |

## Movement
| Key | en | iw |
|---|---|---|
| movement_connect_watch | Connect your watch | לחבר את השעון |
| workout_from_watch | from the watch | מהשעון |
| movement_connect_watch_hide | Hide | הסתר |
| workout_edit | Edit | ערוך |
| workout_km | %s km | %s ק״מ |
| workout_watch_a11y | (plurals) one: %1$s, %2$d minute, %3$s, from the watch · other: %1$s, %2$d minutes, %3$s, from the watch | (plurals) one: %1$s, %2$d דקה, %3$s, מהשעון · two/other: %1$s, %2$d דקות, %3$s, מהשעון |
| workout_watch_a11y_plain | (plurals) one: %1$s, %2$d minute, from the watch · other: %1$s, %2$d minutes, from the watch | (plurals) one: %1$s, %2$d דקה, מהשעון · two/other: %1$s, %2$d דקות, מהשעון |
| day_and_time | %1$s %2$s | %1$s %2$s |

`workout_from_watch_a11y` (one plain string) became the two `<plurals>` above (BUG-106: the Hebrew `one` keeps `%2$d`).
`day_and_time` (T634 R-11): a day and a start time, joined in the strings file — Movement's watch row and Settings'
„אחרון: …“ line.

## Home sleep line
| Key | en | iw |
|---|---|---|
| sleep_line | You slept %s. After a short night cravings can be stronger. A good afternoon snack ready helps. | ישנת %s שעות. אחרי לילה קצר החשקים עלולים להיות חזקים יותר. כדאי להכין נשנוש טוב לאחר הצהריים. |
| sleep_line_dismiss | Hide for today | הסתר להיום |

## Food item rows
Reused (A-21, no new key): `change_source_claude` („מ-Claude“) for the group label; the change bar and „שינויים“ say
item deletes and moves with `change_deleted` / `change_moved` / `change_moved_many` (the journal names the item).
| Key | en | iw |
|---|---|---|
| entry_group_label | %1$s · %2$s | %1$s · %2$s |
| group_copied | Copied | הועתק |
| item_row_cd | %1$s, %2$s calories, %3$s | %1$s, %2$s קלוריות, %3$s |
| item_row_cd_plain | %1$s, %2$s calories | %1$s, %2$s קלוריות |
| editor_whole_entry | (plurals) one: Whole meal (%d item) · other: Whole meal (%d items) | (plurals) one: כל הארוחה (פריט אחד) · two/other: כל הארוחה (%d פריטים) |
| item_half_cd | Half of this item | חצי מהפריט |
| item_as_logged_cd | This item as logged | הפריט כפי שנרשם |
| item_double_cd | Twice this item | פי שניים מהפריט |

## Add flow
| Key | en | iw |
|---|---|---|
| search_scan_barcode | Scan a barcode | סריקת ברקוד |
| tray_scan_more | Scan another | סרוק עוד |

## Corrupt database
| Key | en | iw |
|---|---|---|
| corrupt_title | We couldn't open your data | לא הצלחנו לפתוח את הנתונים |
| corrupt_body | The file was kept aside, nothing was deleted. Restore your latest backup to continue. | הקובץ נשמר בצד, שום דבר לא נמחק. שחזר את הגיבוי האחרון כדי להמשיך. |
| corrupt_restore | Restore latest backup | שחזר מהגיבוי האחרון |
| corrupt_no_backup | No backup in the folder from before this happened | אין בתיקייה גיבוי מלפני שזה קרה |
| corrupt_no_folder | No backup folder is set | לא נבחרה תיקיית גיבוי |
| corrupt_share | Share a copy for checking | שתף עותק לבדיקה |
| corrupt_share_confirm | This copy holds all your data. Share it only with someone who helps you check it. | בעותק הזה יש את כל הנתונים שלך. כדאי לשתף אותו רק עם מי שעוזר לך לבדוק. |
| corrupt_start_over | Start fresh | התחל מחדש |
| corrupt_start_over_confirm | Start with an empty app? The damaged copy stays on the phone. | להתחיל עם אפליקציה ריקה? העותק הפגום נשאר בטלפון. |

Reused (no new key): the restore's failure line `onb_fail_database`, the share result `newer_data_exported` /
`newer_data_export_failed`, the dialogs' `action_cancel`.

T634 (fresh review R-1, R-4; question #22): „שתף עותק לבדיקה“ shows only while the medication module is off (read from
the kept copy; unreadable = treated as on, so hidden), and asks `corrupt_share_confirm` first (buttons: `corrupt_share`,
`action_cancel`). The line under a disabled restore says why: `corrupt_no_folder` (no folder chosen) or
`corrupt_no_backup` (the folder has no backup from before the damage).

T631: the English button is "Start fresh" (was "Start over", which `CopyLintTest` F44_U1 bans as a streak-loss word).
