# Copy: calm home, safe changes (011)

Every new or changed string for 1.9.0. This file replaces plan.md §5. Rules: P7 (Hebrew „…“ quotes, names and
numbers bidi-isolated with `BidiFormatter`/`⁨…⁩`), Constitution IV (neutral, never "you made a mistake"),
`CopyLintTest` for both languages. Plurals use `<plurals>` (iw: `one`, `two`, `other`).
`%s` = a name; `%d` = a count; `%1$s kcal` style values come from the existing formatters.

## Navigation
| Key | en | iw |
|---|---|---|
| nav_today | Today | היום |
| nav_food | Food | אוכל |
| nav_progress | Progress | התקדמות |
| nav_more | More | עוד |

## Home area cards
| Key | en | iw |
|---|---|---|
| area_food | Food | אוכל |
| area_water | Water | שתייה |
| area_weight | Weight | משקל |
| area_movement | Movement | תנועה |
| area_med | My medication | התרופה שלי |
| area_food_summary_meal | %1$s %2$s | %1$s %2$s |
| area_food_empty | Nothing logged yet | עוד לא נרשם |
| area_water_summary | %1$s of %2$s L | %1$s מתוך %2$s ל׳ |
| area_weight_trend | Trend %1$s · %2$s this week | מגמה %1$s · %2$s השבוע |
| area_weight_none_today | Not weighed in today | עוד לא נשקלת היום |
| area_movement_week | %1$d min walking this week | %1$d דק׳ הליכה השבוע |
| area_quick_add | + Add | + הוסף |
| area_quick_cup | + Cup | + כוס |
| area_quick_weigh | Weigh in | שקילה |
| area_quick_workout | + Workout | + אימון |
| status_line | (plural) %d things to look at › | (plural) one: „דבר אחד לראות ›“ · other: „%d דברים לראות ›“ |
| status_sheet_title | Things to look at | דברים לראות |
| a11y_area_card | %1$s, %2$s. Opens %1$s | %1$s, %2$s. פותח את %1$s |

## Food area
| Key | en | iw |
|---|---|---|
| food_title | Food | אוכל |
| food_day_total | %1$s · %2$s kcal | %1$s · %2$s קק״ל |
| food_add_to_meal | + Add to %1$s | + הוסף ל%1$s |
| food_meal_empty | Nothing logged yet | עוד לא נרשם |
| food_calendar | Past days | ימים קודמים |
| food_changes | Changes | שינויים |
| editor_delete | Delete | מחק |
| a11y_row_actions | Edit, Delete | ערוך, מחק |

## Change bar and sentences
| Key | en | iw |
|---|---|---|
| change_added | Added: %1$s · %2$s | נוסף: %1$s · %2$s |
| change_added_many | (plural) Added %1$d items to %2$s · %3$s | (plural) „נוספו %1$d פריטים ל%2$s · %3$s“ (one: „נוסף פריט אחד ל%2$s · %3$s“) |
| change_deleted | Deleted: %1$s · %2$s | נמחק: %1$s · %2$s |
| change_deleted_many | (plural) Deleted %1$d items | (plural) „נמחקו %1$d פריטים“ |
| change_edited | Changed: %1$s · %2$s (was %3$s) | עודכן: %1$s · %2$s (היה %3$s) |
| change_moved | Moved %1$s to %2$s | %1$s הועבר ל%2$s |
| change_moved_many | (plural) Moved %1$d items to %2$s | (plural) „%1$d פריטים הועברו ל%2$s“ |
| change_copied | (plural) Copied %1$d items to %2$s | (plural) „הועתקו %1$d פריטים ל%2$s“ |
| change_day_closed | Day closed | היום נסגר |
| change_day_closed_on | Closed: %1$s (another day: "yesterday" / d.M) | נסגר: %1$s („אתמול“ / d.M) |
| change_day_reopened_on | Reopened: %1$s | נפתח מחדש: %1$s |
| change_from_yesterday | from yesterday (appended „ · “ to a sentence about yesterday, made today) | מאתמול |
| change_from_day | from %1$s (d.M) | מ-%1$s |
| change_day_yesterday | yesterday | אתמול |
| change_today | today (a copy into today without a meal) | היום |
| change_day_reopened | Day reopened | היום נפתח מחדש |
| change_meal_skipped | %1$s marked as not eaten | %1$s סומן „לא אכלתי“ |
| change_med_taken | Logged: %1$s | נרשם: %1$s |
| change_reverted | Back in %2$s: %1$s | הוחזר ל%2$s: %1$s |
| change_reverted_add | Removed again: %1$s | הוסר שוב: %1$s |
| change_restored | Back: %1$s | הוחזר: %1$s |
| change_edited_short | Changed: %1$s | עודכן: %1$s |
| change_generic | A change was made | בוצע שינוי |
| change_more_names | %1$s +%2$d | %1$s ועוד %2$d |
| change_undo | Undo | בטל |
| change_redo_delete | Delete again | מחק שוב |
| change_redo_add | Add again | הוסף שוב |
| change_redo_edit | Change again | החזר את השינוי |
| changes_row_remove | Remove | הסר |
| changes_row_restore | Restore | החזר |
| changes_row_restore_value | Back to %1$s | החזר ל-%1$s |
| change_all | Changes (%1$d) | שינויים (%1$d) |
| change_close | Close message | סגור הודעה |
| change_changed_since | %1$s was edited after this, so it can’t be undone here | %1$s נערך אחרי זה, אז אי אפשר לבטל מכאן |
| change_open | Open | פתח |
| change_source_notification | From a notification | מהתראה |
| change_source_claude | From Claude | מ-Claude |
| change_source_hc | From Health Connect | מ-Health Connect |
| change_source_widget | From the widget | מהווידג׳ט |
| change_source_shortcut | From a shortcut | מקיצור דרך |

## Today's changes sheet
| Key | en | iw |
|---|---|---|
| changes_title | Changes | שינויים |
| changes_today | Today | היום |
| changes_yesterday | Yesterday | אתמול |
| changes_more_days | More days | עוד ימים |
| changes_filter_all | All | הכל |
| changes_filter_deleted | Deleted only | רק מחיקות |
| changes_reverted_at | Undone at %1$s | בוטל ב-%1$s |
| changes_empty | No changes on this day | אין שינויים ביום הזה |
| changes_after_restore | The restore replaced your data — changes from before it aren't listed here | השחזור החליף את הנתונים — שינויים מלפני כן לא מופיעים כאן |
| changes_kept_days | Changes are kept for 30 days | שינויים נשמרים 30 יום |

## Meal tray (add flow)
| Key | en | iw |
|---|---|---|
| tray_line | (plural) %1$s: %2$d added · %3$s kcal | (plural) one: „%1$s: נוסף פריט · %3$s קק״ל“ · other: „%1$s: נוספו %2$d · %3$s קק״ל“ |
| tray_meal_total | %1$s now %2$s kcal | ב%1$s עכשיו %2$s קק״ל |
| tray_scan_more | Scan another | סרוק עוד |
| tray_save_mine | Save to My foods | שמור לאוכל שלי |
| tray_times | ×%1$d | ×%1$d |
| tray_done | Done | סיום |
| tray_remove | Remove %1$s | הסר את %1$s |
| add_row_plus | Add %1$s | הוסף את %1$s |
| add_row_added | Added | נוסף |

## More
| Key | en | iw |
|---|---|---|
| more_title | More | עוד |
| more_claude | Claude | Claude |
| more_recent_changes | Changes | שינויים |
| more_fasting | Fasting | צום |
| more_recently_deleted | Recently deleted | נמחקו לאחרונה |
| more_my_foods | My foods | המזונות שלי |
| more_settings | Settings | הגדרות |
| more_about | About | אודות |

## "What moved" card (H7, once)
| Key | en | iw |
|---|---|---|
| moved_title | Today has a new look | מסך „היום“ התחדש |
| moved_body | Your full diary is in the Food tab, and Claude is in More. Scrolling never deletes anything now, and anything you log can be undone for 30 days. | היומן המלא עבר ללשונית „אוכל“, ו-Claude עבר ל„עוד“. כבר שום דבר לא נמחק בגלילה, וכל מה שתרשום אפשר לבטל 30 יום. |
| moved_show | Show me | הראה לי |
| moved_ok | Got it | הבנתי |
| coach_1 | Tap a card to open its area | הקש על כרטיס כדי לפתוח את התחום |
| coach_2 | Your full food diary lives here, in the Food tab | כל יומן האוכל נמצא כאן, בלשונית „אוכל“ |
| coach_3 | After every change, Undo stays at the bottom until you close it | אחרי כל שינוי, „בטל“ נשאר למטה עד שתסגור |

## Removed strings
Delete the gesture-hint strings and the swipe coach-mark strings (`GestureHint`, the swipe tips); the copy lint must
show no orphans. `UNDO_SNACKBAR_*` strings go when the snackbar does. Keep `recently_deleted_*` (the screen stays).

## Banned words (added to `CopyLintTest`)
en: "oops", "mistake", "careful" in change copy. iw: „אופס“, „טעות“, „בטעות“, „שים לב“ in change copy.

## Added by the flow review (2026-12-03)
| Key | en | iw |
|---|---|---|
| next_usual | Usual: %1$s · %2$s | כרגיל: %1$s · %2$s |
| next_usual_cd | Log %1$s, %2$s calories | רשום %1$s, %2$s קלוריות |
| next_other | Something else | משהו אחר |
| add_title | Add food · %1$s ▾ | הוספת מזון · ל%1$s ▾ |
| add_search_hint | Search food or type calories | חפש מזון או הקלד קלוריות |
| add_close | Done | סיום |
| copy_meal_today | Copy to today | העתק להיום |
| copied_today | (plural) Copied %1$d items to today · %2$s | (plural) „הועתקו %1$d פריטים להיום · ל%2$s“ |
| entry_group_label | From %1$s · %2$s | מ-%1$s · %2$s |
| editor_whole_entry | (plural) Whole meal (%1$d items) | (plural) „כל הארוחה (%1$d פריטים)“ |
| day_prev | Previous day | יום קודם |
| day_next | Next day | יום הבא |
| a11y_undo_action | Undo: %1$s | בטל: %1$s |

Rules: the snack slot is always „נשנוש“ (`slot_snack`); the footer is „לסגור את היום“ (008 FR-E80); there is one name for
the changes list, „שינויים“, everywhere.

## A closed day locks food (D-94, 2026-12-04)
| Key | en | iw |
|---|---|---|
| day_locked_line | Day closed ✓ | היום סגור ✓ |
| day_locked_reopen | Reopen | פתח מחדש |
| day_locked_pill | Day closed ✓ · Reopen | היום סגור ✓ · פתח מחדש |
| day_locked_ask | %1$s is closed. Reopen it and add? (F1-37: the day named, e.g. „Saturday · 7.11“) | %1$s סגור. לפתוח אותו ולהוסיף? („יום שבת · 7.11“) |
| day_locked_open_add | Reopen and add | פתח והוסף |
| day_locked_cancel | Cancel | ביטול |
| day_locked_cd | Day closed. Reopen to change food | היום סגור. פתח מחדש כדי לשנות אוכל |
| locked_reopen_to_edit | Reopen to edit | פתח מחדש כדי לערוך |
| copy_meal_today (closed day row ⋮, D11-08) | Copy to today | העתק להיום |
| change_day_reopened | Day reopened | היום נפתח מחדש |
| drink_not_saved_day_closed (widget / tile cup on a closed day, F1-21 / F1-61) | The day is closed, so the drink wasn’t saved. Tap to open Kalil, then reopen the day and add it again. | היום סגור, אז המשקה לא נשמר. הקש כדי לפתוח את קליל, ושם תוכל לפתוח את היום ולהוסיף אותו שוב. |
| day_locked_not_saved (the day was reopened, but the write still failed, F1-07) | The day is open again, but this didn’t save. You can add it again. | היום נפתח מחדש, אבל זה לא נשמר. אפשר להוסיף שוב. |

Built (T612a): `day_locked_reopen` is the existing `close_day_reopen` (same words); `day_locked_pill` is home's Food
card pill on a closed day.

Built (T613): the three tips show in place of the card (no arrows), so coach_2 / coach_3 name the place („בלשונית
„אוכל““, „למטה“). A-19 sentences: change_weight „משקל: %1$s“, change_workout „אימון: %1$s · %2$s“, change_check_in
„נרשם מה הביא לזה“, change_med_side_effect „תופעת לוואי נרשמה“, change_med_task_added „נוספה משימה רפואית“,
change_med_task „משימה רפואית עודכנה“, change_med_dose „עודכן: %1$s“ (the medication's name only, D-80); a no-meal
undo of a delete reads change_restored „הוחזר: …“. A-30: onb_start_fresh „התחל“ (primary), onb_restore_folder „שחזר
מגיבוי“ (secondary).

## Built as (drift D11-21, 2026-12-04)
The strings files are the source of truth; this table records where they differ from the rows above.
| Key above | Built |
|---|---|
| `area_quick_cup` | Superseded by round 5 Q2: the Water pill is „+<last drink>“ (TalkBack `drinks_add_again_cd` „Log again: …“). |
| `food_add_to_meal` | An icon button with `add_to_meal_cd` („Add to <meal>“). |
| `food_meal_empty` | The 1.8 meal empty line is reused. |
| `editor_delete`, `a11y_row_actions` | `action_delete` („מחק“) in the editor, the ⋮ and the TalkBack action. |
| `add_row_plus`, `add_title`, `add_search_hint` | The 007 Add food strings are kept („Log <name>, the usual amount“, the 007 title and hint). |
| `tray_save_mine` | `quick_save_action`. |
| `day_locked_reopen` | `close_day_reopen` (same words, noted above). |
| `copied_today` | Built in drift D11-02 (en + iw plurals). |
| `entry_group_label`, `editor_whole_entry` | Not added: item rows are deferred (D11-06). |
| `change_save_failed`, `change_try_again` | Dropped (D11-11): no failure form; a failed local write is a crash report. |
| `status_line` | No "›" in the string (the row has a chevron icon). |
| `change_added_many`, `tray_line` (iw, one) | „נוסף 1 פריט …“ / „נוסף 1 פריט“ with the number, not „נוסף פריט אחד“. |
| `more_my_foods` (iw) | „האוכל שלי“ (the 1.6 screen's title; owner question open). |
| `quick_saved`, `my_foods_archived_snack`, `my_foods_restored_snack` | Removed in D11-05: those Undos are in the change bar. |
| `add_row_added` | Removed in 1.9.1 (F1-40g): unused. |
| (new in 1.9.1) | `changes_row_action_cd` „%1$s — %2$s“ (TalkBack: the row's sentence — its action, F1-49); `error_item_macros_max` „Protein, carbs and fat: up to %1$s g each“ / „חלבון, פחמימות ושומן: עד %1$s גרם כל אחד“ (F1-24); `barcode_camera_off` „The camera didn’t open, or no photo was taken. Scan again, or go back and add the food another way.“ / „המצלמה לא נפתחה, או שלא צולמה תמונה. אפשר לסרוק שוב, או לחזור ולהוסיף את האוכל בדרך אחרת.“ (F1-64, drift D191-08); `drink_not_saved_day_closed` and `day_locked_not_saved` are in the day-lock table above (drift D191-11). |
