# Copy fixes — Hebrew first (003 Easy Mode)

Rules: what happened · where · the next step (as a button) · no jargon or file paths · units on every
number · "קליל" everywhere · Hebrew quotes „…" (or `\"`). English strings get the same treatment.

**⊘ = superseded by D-52 (1.3.0).** Rows 18–26 and 30 were Gemini / AI-key / coach copy. Gemini, the AI key
and the in-app coach were removed (T354), and these strings are gone, with three exceptions:
- `settings_ai` (#23) now reads „זיהוי אוכל" (the Claude guide in Settings).
- `review_waiting_hint` (#24) still exists, used only by the legacy WAITING phase of the review screen.
- #30 became `keys_prompt_both` („…להדביק שוב את מפתח GitHub של Claude").

| # | String | Current (he) | Proposed (he) |
|---|---|---|---|
| 1 | all 14 "כליל" + `whats_new_title` | כליל / Kalil | קליל |
| 2 | day setup `WINDOW_ORDER` (owner case) | זמן ארוחה צריך להסתיים אחרי שהוא מתחיל. | ארוחת %1$s מתחילה ב-%2$s, לפני שאתה קם (%3$s). [הזז ל-%4$s] |
| 3 | day setup out-of-day | זמני הארוחות צריכים להיות בין הקימה לשינה. | ארוחת %1$s נגמרת ב-%2$s, אבל שעות השקט מתחילות ב-%3$s (חצי שעה לפני השינה). [הקדם ל-%4$s] |
| 4 | day setup awake hours | השאר לפחות 8 שעות ערות בין הקימה לשינה. | בין %1$s לשינה ב-%2$s יש רק %3$s שעות. התכוונת ל-%4$s? [כן] |
| 5 | day setup skip | השתמש בזמנים הרגילים | המשך עם התיקון האוטומטי |
| 6 | `error_required` (profile) | חובה | צריך למלא את %1$s כדי לחשב יעד |
| 7 | `error_out_of_range` height | כדאי לבדוק את המספר | גובה בס״מ, בין 120 ל-230 (למשל 178) |
| 8 | goal ≥ weight | כדאי לבדוק את המספר | היעד צריך להיות נמוך מהמשקל של היום (%1$s ק״ג) |
| 9 | birth year | כדאי לבדוק את המספר | שנה בין 1926 ל-2010 |
| 10 | battery body | שני מתגים קצרים | שתי פעולות קצרות, כדי שהתזכורות יגיעו בזמן |
| 11 | battery skip | לא עכשיו — אעשה את זה אחר כך בהגדרות | דלג — ייתכן שתזכורות לא יגיעו |
| 12 | `onb_oneplus_steps` | ב-OnePlus … פרטי האפליקציה › סוללה… | 1. „שימוש בסוללה" › „אפשר פעילות ברקע". 2. במסך האפליקציות האחרונות — לחיצה ארוכה על קליל › נעילה. |
| 13 | `check_token_days` | …צור טוקן חדש (ops/kalil-data-README.md)… | הגישה של Claude לנתונים נגמרת בעוד %1$d ימים. הקש כדי לחדש — 2 דקות. |
| 14 | `check_token_expired` | הטוקן של GitHub פג… | Claude לא מקבל נתונים חדשים — צריך לחדש גישה. שום דבר לא אבד. |
| 15 | `sync_token_banner` | GitHub לא קיבל את טוקן הסנכרון… | Claude לא מקבל נתונים חדשים. הנתונים שלך בטוחים. [חדש גישה] |
| 16 | `check_drill_text` | …(ops/manual-tests.md › Always — data safety) | בדיקה חודשית: הקש כדי לוודא שהגיבוי נפתח. לוקח דקה. |
| 17 | `feed_review_late` | …(ops/claude-scheduled-task.md) | Claude לא שלח עדכון כבר 3 שעות. הנתונים שלך בטוחים. |
| 18 ⊘ | `ai_key_missing` | עוד אין מפתח Gemini — קבל מפתח חינמי ב-Google AI Studio | כדי שקליל יזהה אוכל מתמונה צריך מפתח חינמי מגוגל. [קבל מפתח] |
| 19 ⊘ | `ai_key_label` | מפתח API של Gemini | מפתח מגוגל (מתחיל ב-AIza) |
| 20 ⊘ | `ai_test_bad_key` | המפתח או המודל נדחו — כדאי לבדוק | גוגל לא קיבלה את המפתח. העתק אותו שוב מהדף של גוגל והדבק כאן. |
| 21 ⊘ | `ai_test_offline` | אין חיבור או שהמכסה נגמרה… | אין אינטרנט, או שהשימוש החינמי להיום נגמר. נסה שוב בעוד שעה — הארוחות נשמרות. |
| 22 ⊘ | `ai_test_ok` | עובד — התמונות ינותחו | ✓ עובד! צלם ארוחה כדי לנסות. |
| 23 ⊘ | `settings_ai` | AI (ניתוח תמונות וטקסט) | זיהוי אוכל מתמונה |
| 24 ⊘ | `review_waiting_hint` | אין חיבור או מפתח AI?… | נשמר. נזהה את האוכל כשיהיה חיבור — או הזן ידנית עכשיו. |
| 25 ⊘ | `coach_error_key` | הוסף מפתח Gemini בהגדרות › AI… | כדי לדבר עם המאמן צריך מפתח מגוגל. [הגדר עכשיו] |
| 26 ⊘ | `coach_error_off` | ה-AI כבוי בהגדרות › AI. | זיהוי האוכל כבוי. [הפעל] |
| 27 | `sync_error_repo` | המאגר לא נמצא… | לא מצאנו את התיקייה של Claude ב-GitHub. כדאי לבדוק עם מי שהגדיר. |
| 28 | `sync_error_offline` | אין חיבור ל-GitHub — ננסה שוב | אין אינטרנט כרגע. ננסה שוב לבד. |
| 29 | `feed_not_set_up` | הגדר סנכרון עם Claude בהגדרות… | Claude עוד לא מחובר. [איך מחברים] |
| 30 ⊘ | `keys_prompt` | …מפתח Gemini והטוקן של GitHub אף פעם לא נשמרים בגיבוי… | השחזור הושלם ✓. מטעמי אבטחה צריך להדביק שוב את מפתח גוגל. [הדבק עכשיו] |
| 31 | `backup_msg_failed` | הגיבוי נכשל — בדוק את התיקייה | הגיבוי לא נשמר. בחר שוב את תיקיית הגיבוי. [בחר] |
| 32 | `backup_error_folder_unavailable` | …התיקייה לא זמינה | אין גישה לתיקיית הגיבוי. בחר אותה שוב — זה מחזיר את הגישה. |
| 33 | `backup_error_integrity` (66 words) | … | נראה שנמחקו הרבה רשומות, אז עצרנו את הגיבוי כדי לשמור את הישן. מחקת בכוונה? [המשך לגבות] לא? [שחזר] |
| 34 | `backup_banner` | הגיבויים לא עובדים כרגע | הגיבוי נעצר — הנתונים בטלפון בטוחים. [תקן את הגיבוי] |
| 35 | `onb_merge` / `onb_replace` | מזג (שומר את החדש מכל רשומה) / החלף בגיבוי | שלב את שניהם (מומלץ) / רק הגיבוי (הנוכחי נשמר בצד) |
| 36 | `backup_import` / `backup_export` | ייבא / ייצא הכול | פתח קובץ גיבוי / שמור קובץ גיבוי |
| 37 | `onb_folder_body` | …Documents/Kalil מתאימה. | בחר איפה לשמור עותק. במסך הבא: Documents › תיקייה חדשה „Kalil" › „שימוש בתיקייה הזו". |
| 38 | macros on Today | ח 24 · פ 48 · ש 26 | חלבון 24 · פחמימות 48 · שומן 26 |
| 39 | trend / micro / full day | מגמה · מיקרו-אימונים · סמן יום כמלא | משקל ממוצע (בלי תנודות יומיות) · תרגיל קצר · רשמתי את כל מה שאכלתי היום |
| 40 | FAB tip (coach-mark 3) | כפתור ה-+ למטה רושם הכול בלחיצה… | הכפתור למטה פותח את כל דרכי הרישום: צילום, מהאחרונים, ברקוד, כתיבה וידני. |
| 41 | `settings_health` | Health Connect | צעדים ומשקל מאפליקציות אחרות |
| 42 | weekly target wait | ללא שינוי: 8 ימים מלאים מתוך 14 האחרונים (צריך 10). | היעד יתעדכן אחרי עוד 2 ימים מלאים. |
