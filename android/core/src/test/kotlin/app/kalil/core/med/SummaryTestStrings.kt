package app.kalil.core.med

/** 009 T566: the summary's words for the golden tests (the app's `SummaryStrings` reads the same from resources). */
object EnSummaryStrings : SummaryStrings {
    override fun title(range: String) = "Visit summary · $range"

    override val madeBy = "Made in Kalil from the user's own logging"

    override fun forName(name: String) = "For: $name"

    override fun heading(section: SummarySection) = when (section) {
        SummarySection.MEDICATIONS -> "Medication"
        SummarySection.DOSES -> "Doses"
        SummarySection.WEIGHT -> "Weight"
        SummarySection.EATING -> "Eating"
        SummarySection.WATER -> "Water"
        SummarySection.ACTIVITY -> "Activity"
        SummarySection.SIDE_EFFECTS -> "Side effects"
        SummarySection.TASKS -> "Medical tasks"
        SummarySection.QUESTIONS -> "Questions for the visit"
    }

    override fun form(form: MedForm) = when (form) {
        MedForm.INJECTION -> "injection"
        MedForm.PILL -> "pill"
        MedForm.OTHER -> "other"
    }

    override fun schedule(schedule: MedSchedule, weekday: Int?, time: String?) = when (schedule) {
        MedSchedule.WEEKLY -> "weekly, ${weekdayName(weekday)} $time"
        MedSchedule.DAILY -> "daily $time"
        MedSchedule.NONE -> "no fixed time"
    }

    private fun weekdayName(d: Int?) =
        listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday").getOrElse((d ?: 1) - 1) {
            ""
        }

    override val asWritten = "Dose as written by the user:"

    override fun ended(day: String) = "ended on $day"

    override fun doseFrom(day: String, text: String) = "from $day: $text"

    override fun dosesTaken(taken: Int, due: Int) = "Taken $taken of $due due"

    override fun doseLine(kind: DoseLineKind, day: String, time: String?, site: InjectionSite?): String {
        val what = when (kind) {
            DoseLineKind.TAKEN -> "taken"
            DoseLineKind.SKIPPED -> "skipped"
            DoseLineKind.UNMARKED -> "not marked"
            DoseLineKind.UNKNOWN -> "unknown"
            DoseLineKind.EXTRA -> "extra dose"
        }
        return listOfNotNull(day, time, what, site?.let(::siteName)).joinToString(" · ")
    }

    private fun siteName(s: InjectionSite) = when (s) {
        InjectionSite.ABDOMEN_R -> "abdomen right"
        InjectionSite.ABDOMEN_L -> "abdomen left"
        InjectionSite.THIGH_R -> "thigh right"
        InjectionSite.THIGH_L -> "thigh left"
        InjectionSite.ARM_R -> "arm right"
        InjectionSite.ARM_L -> "arm left"
    }

    override fun offRange(from: String, to: String?) =
        if (to == null) "Medication support was off from $from" else "Medication support was off $from–$to"

    override fun weight(first: String, last: String, changeKg: String, changePct: String) =
        "Trend $first → $last kg ($changeKg kg, $changePct%)"

    override fun weeklyChange(kg: String) = "Average change per week: $kg kg"

    override val fastLoss = "Loss faster than 1% a week — worth mentioning at the visit"
    override val noWeight = "No weight data in this period"

    override fun eatingAverages(kcal: Int, protein: Int, days: Int) =
        "Average per complete day: $kcal kcal, $protein g protein ($days complete days)"

    override val noCompleteDays = "No complete days in this period"

    override fun proteinDays(n: Int, of: Int) = "Protein at or above target: $n of $of days"

    override fun lowDays(n: Int) = "Very-low-intake days: $n"

    override fun loggedPerWeek(perWeek: String) = "Logged days per week: $perWeek"

    override fun water(avg: Int, goal: Int?) = if (goal ==
        null
    ) {
        "Average $avg ml a day"
    } else {
        "Average $avg ml a day (goal $goal)"
    }

    override val noWater = "No water data in this period"

    override fun walking(avg: Int, goal: Int?) =
        if (goal == null) "Walking: $avg min a week" else "Walking: $avg min a week (goal $goal)"

    override val noWalking = "No walking data in this period"

    override fun workouts(perWeek: String, strength: String) = "Workouts: $perWeek a week, strength $strength a week"

    override fun steps(avg: Int) = "Steps: $avg a day on average"

    override val noSteps = "No step data in this period"

    override fun symptom(s: Symptom) = s.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    override fun severity(s: Severity) = when (s) {
        Severity.MILD -> "mild"
        Severity.MODERATE -> "moderate"
        Severity.SEVERE -> "severe"
    }

    override fun symptomRow(name: String, days: Int, worst: String) =
        "$name: ${if (days == 1) "1 day" else "$days days"}, strongest: $worst"

    override val noSymptoms = "No side effects logged"

    override fun task(kind: MedTaskKind, title: String?) = title ?: kind.name.lowercase().replace('_', ' ')

    override fun taskDone(task: String, day: String) = "Done: $task · $day"

    override fun taskOpen(task: String, day: String?) = if (day == null) "Open: $task" else "Open: $task · $day"

    override val noTasks = "No medical tasks"
    override val footer = "Made from self-logging in an app. Not medical advice."
}

object HeSummaryStrings : SummaryStrings {
    override fun title(range: String) = "סיכום לביקור · $range"

    override val madeBy = "נוצר בקליל מהרישום של המשתמש"

    override fun forName(name: String) = "עבור: $name"

    override fun heading(section: SummarySection) = when (section) {
        SummarySection.MEDICATIONS -> "תרופות"
        SummarySection.DOSES -> "מנות"
        SummarySection.WEIGHT -> "משקל"
        SummarySection.EATING -> "אכילה"
        SummarySection.WATER -> "מים"
        SummarySection.ACTIVITY -> "פעילות"
        SummarySection.SIDE_EFFECTS -> "תופעות לוואי"
        SummarySection.TASKS -> "משימות רפואיות"
        SummarySection.QUESTIONS -> "שאלות לביקור"
    }

    override fun form(form: MedForm) = when (form) {
        MedForm.INJECTION -> "זריקה"
        MedForm.PILL -> "כדור"
        MedForm.OTHER -> "אחר"
    }

    override fun schedule(schedule: MedSchedule, weekday: Int?, time: String?) = when (schedule) {
        MedSchedule.WEEKLY -> "פעם בשבוע, יום ${weekdayName(weekday)} $time"
        MedSchedule.DAILY -> "כל יום $time"
        MedSchedule.NONE -> "בלי שעה קבועה"
    }

    private fun weekdayName(d: Int?) = listOf("שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת", "ראשון").getOrElse(
        (d ?: 1) - 1,
    ) { "" }

    override val asWritten = "המנה כפי שנרשמה על ידי המשתמש:"

    override fun ended(day: String) = "הסתיים ב-$day"

    override fun doseFrom(day: String, text: String) = "מ-$day: $text"

    override fun dosesTaken(taken: Int, due: Int) = "נלקחו $taken מתוך $due"

    override fun doseLine(kind: DoseLineKind, day: String, time: String?, site: InjectionSite?): String {
        val what = when (kind) {
            DoseLineKind.TAKEN -> "נלקחה"
            DoseLineKind.SKIPPED -> "דולגה"
            DoseLineKind.UNMARKED -> "לא סומנה"
            DoseLineKind.UNKNOWN -> "לא ידוע"
            DoseLineKind.EXTRA -> "מנה נוספת"
        }
        return listOfNotNull(day, time, what, site?.let(::siteName)).joinToString(" · ")
    }

    private fun siteName(s: InjectionSite) = when (s) {
        InjectionSite.ABDOMEN_R -> "בטן ימין"
        InjectionSite.ABDOMEN_L -> "בטן שמאל"
        InjectionSite.THIGH_R -> "ירך ימין"
        InjectionSite.THIGH_L -> "ירך שמאל"
        InjectionSite.ARM_R -> "זרוע ימין"
        InjectionSite.ARM_L -> "זרוע שמאל"
    }

    override fun offRange(from: String, to: String?) =
        if (to == null) "הליווי היה כבוי מ-$from" else "הליווי היה כבוי $from–$to"

    override fun weight(first: String, last: String, changeKg: String, changePct: String) =
        "מגמה $first ← $last ק״ג ($changeKg ק״ג, $changePct%)"

    override fun weeklyChange(kg: String) = "שינוי ממוצע בשבוע: $kg ק״ג"

    override val fastLoss = "ירידה מהירה מ-1% בשבוע — כדאי לציין בביקור"
    override val noWeight = "אין נתוני משקל בתקופה"

    override fun eatingAverages(kcal: Int, protein: Int, days: Int) =
        "ממוצע ליום מלא: $kcal קק״ל, $protein ג׳ חלבון ($days ימים מלאים)"

    override val noCompleteDays = "אין ימים מלאים בתקופה"

    override fun proteinDays(n: Int, of: Int) = "חלבון ביעד או מעליו: $n מתוך $of ימים"

    override fun lowDays(n: Int) = "ימים עם אכילה נמוכה מאוד: $n"

    override fun loggedPerWeek(perWeek: String) = "ימי רישום בשבוע: $perWeek"

    override fun water(avg: Int, goal: Int?) = if (goal ==
        null
    ) {
        "ממוצע $avg מ״ל ביום"
    } else {
        "ממוצע $avg מ״ל ביום (יעד $goal)"
    }

    override val noWater = "אין נתוני מים בתקופה"

    override fun walking(avg: Int, goal: Int?) =
        if (goal == null) "הליכה: $avg דק׳ בשבוע" else "הליכה: $avg דק׳ בשבוע (יעד $goal)"

    override val noWalking = "אין נתוני הליכה בתקופה"

    override fun workouts(perWeek: String, strength: String) = "אימונים: $perWeek בשבוע, כוח $strength בשבוע"

    override fun steps(avg: Int) = "צעדים: $avg ביום בממוצע"

    override val noSteps = "אין נתוני צעדים בתקופה"

    override fun symptom(s: Symptom) = when (s) {
        Symptom.NAUSEA -> "בחילה"
        Symptom.CONSTIPATION -> "עצירות"
        Symptom.DIARRHEA -> "שלשול"
        Symptom.VOMITING -> "הקאה"
        Symptom.LOW_APPETITE -> "תיאבון נמוך"
        Symptom.HEARTBURN -> "צרבת"
        Symptom.FATIGUE -> "עייפות"
        Symptom.BLOATING -> "נפיחות"
        Symptom.HEADACHE -> "כאב ראש"
        Symptom.DIZZINESS -> "סחרחורת"
        Symptom.STOMACH_PAIN -> "כאב בטן"
        Symptom.INJECTION_SITE -> "אזור הזריקה"
        Symptom.OTHER -> "אחר"
    }

    override fun severity(s: Severity) = when (s) {
        Severity.MILD -> "קל"
        Severity.MODERATE -> "בינוני"
        Severity.SEVERE -> "חזק"
    }

    override fun symptomRow(name: String, days: Int, worst: String) =
        "$name: ${if (days == 1) "יום אחד" else "$days ימים"}, עוצמה מרבית: $worst"

    override val noSymptoms = "לא נרשמו תופעות לוואי"

    override fun task(kind: MedTaskKind, title: String?) = title ?: when (kind) {
        MedTaskKind.BLOOD_TEST -> "בדיקת דם"
        MedTaskKind.DIETITIAN -> "דיאטנית"
        MedTaskKind.FOLLOW_UP -> "ביקור מעקב"
        MedTaskKind.RENEWAL -> "חידוש מרשם"
        MedTaskKind.OTHER -> "אחר"
    }

    override fun taskDone(task: String, day: String) = "בוצע: $task · $day"

    override fun taskOpen(task: String, day: String?) = if (day == null) "פתוח: $task" else "פתוח: $task · $day"

    override val noTasks = "אין משימות רפואיות"
    override val footer = "מסמך זה נוצר מרישום עצמי באפליקציה ואינו ייעוץ רפואי."
}
