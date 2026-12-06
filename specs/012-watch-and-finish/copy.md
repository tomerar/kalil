# Copy: the watch fills in, plus the 1.9 leftovers (012)

Rules: P7 (Hebrew „…“ quotes, numbers and times bidi-isolated `⁨…⁩`), Constitution IV, `CopyLintTest` for both
languages, `<plurals>` (iw: one, two, other). Final wording may be tuned in T633 within these rules.

## Settings › Health
| Key | en | iw |
|---|---|---|
| health_title | Health & watch | בריאות ושעון |
| health_workouts | Workouts from your watch | אימונים מהשעון |
| health_workouts_sub | Runs, gym and walks of 30+ min appear in Movement by themselves | ריצות, חדר כושר והליכות של 30+ דקות נכנסים לתנועה לבד |
| health_workouts_off_keeps | What already came in stays | מה שכבר נכנס נשאר |
| health_workouts_none | No workouts from the watch yet | עוד לא הגיעו אימונים מהשעון |
| health_workouts_last | Last: %1$s, %2$s | אחרון: %1$s, %2$s |
| health_sleep | Sleep | שינה |
| health_sleep_sub | A short heads-up after a short night. Stays on this phone. | הודעה קצרה אחרי לילה קצר. נשאר רק בטלפון. |
| health_sleep_last | Last night: %s | אתמול בלילה: %s |
| health_sleep_none | No night from the watch yet | עוד אין לילה מהשעון |
| health_sleep_denied | Kalil didn't get access to your sleep. You can allow it in Health Connect. | קליל לא קיבל גישה לשינה שלך. אפשר לאשר את זה ב-Health Connect. |
| hc_rationale_extra | Kalil reads your workouts and sleep to fill them in for you. It never reads calories burned. | קליל קורא אימונים ושינה כדי למלא אותם בשבילך. הוא לא קורא קלוריות שנשרפו. |

## Movement
| Key | en | iw |
|---|---|---|
| movement_connect_watch | Connect your watch | לחבר את השעון |
| workout_from_watch | from the watch | מהשעון |
| workout_from_watch_a11y | %1$s, %2$d minutes, %3$s, from the watch | %1$s, %2$d דקות, %3$s, מהשעון |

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
| corrupt_no_backup | No backup in the folder | אין גיבוי בתיקייה |
| corrupt_share | Share a copy for checking | שתף עותק לבדיקה |
| corrupt_start_over | Start fresh | התחל מחדש |
| corrupt_start_over_confirm | Start with an empty app? The damaged copy stays on the phone. | להתחיל עם אפליקציה ריקה? העותק הפגום נשאר בטלפון. |

T631: the English button is "Start fresh" (was "Start over", which `CopyLintTest` F44_U1 bans as a streak-loss word).
