package app.kalil.ui.changes

import android.content.res.Resources
import app.kalil.R
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.DayAction
import app.kalil.core.journal.Kind
import app.kalil.core.model.WorkoutType
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.isolate
import app.kalil.ui.today.drinkNameRes
import app.kalil.ui.today.slotName
import java.time.LocalDate
import java.util.Locale

/**
 * 011 T605 (data-model §2, copy.md): a change group's sentence, rendered at display time from its locale-free
 * [ChangeSummary] — plurals, names and amounts bidi-isolated, at most two names then „ועוד N“. Unknown data reads as
 * „בוצע שינוי“. D-80: a medication sentence holds only the medication's name.
 */
object ChangeSentence {
    /**
     * [madeDay] (the group's, A-3): a change made that day to another day names the day it affects — „מאתמול“ or
     * „מ-<d.M>“; closing or reopening another day says which („נסגר: אתמול“), and a copy into that day says
     * „להיום“ (011 drift D11-02, round 5 Q8, C1). Null = no day words (a sentence about the same day).
     */
    fun of(res: Resources, summary: ChangeSummary?, madeDay: String? = null): String {
        val s = summary ?: return res.getString(R.string.change_generic)
        val made = madeDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (made != null) onOtherDay(res, s, made)?.let { return it }
        val sentence = sentence(res, s)
        val affected = s.day?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        // BUG-077: a copy's rows know only the day it landed on, which its sentence already names („to 5.12“).
        val namesItsDay = s.kind == Kind.COPY && s.toDay == s.day
        val otherDay = affected?.takeIf { made != null && it != made && sentence != generic(res) && !namesItsDay }
        return if (otherDay == null || made == null) sentence else sentence + SEPARATOR + fromWords(res, otherDay, made)
    }

    private fun fromWords(res: Resources, affected: LocalDate, made: LocalDate): String =
        if (affected == made.minusDays(1)) {
            res.getString(R.string.change_from_yesterday)
        } else {
            res.getString(R.string.change_from_day, shortDate(affected))
        }

    /** The sentences that are about a day itself: a close/reopen of another day, a copy into [made]. */
    private fun onOtherDay(res: Resources, s: ChangeSummary, made: LocalDate): String? =
        closedOrReopened(res, s, made) ?: copiedInto(res, s, made)

    /** CLOSE / REOPEN as the user sees it (an undo of a close reads as a reopen). */
    private fun dayActionOf(s: ChangeSummary): DayAction? = when {
        s.kind == Kind.DAY -> s.dayAction
        s.kind != Kind.REVERT || s.revertsKind != Kind.DAY -> null
        s.dayAction == DayAction.CLOSE -> DayAction.REOPEN
        s.dayAction == DayAction.REOPEN -> DayAction.CLOSE
        else -> null
    }

    private fun closedOrReopened(res: Resources, s: ChangeSummary, made: LocalDate): String? {
        val day = s.day?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.takeIf { it != made } ?: return null
        val id = when (dayActionOf(s)) {
            DayAction.CLOSE -> R.string.change_day_closed_on
            DayAction.REOPEN -> R.string.change_day_reopened_on
            else -> return null
        }
        val label = if (day == made.minusDays(1)) res.getString(R.string.change_day_yesterday) else shortDate(day)
        return res.getString(id, label)
    }

    private fun copiedInto(res: Resources, s: ChangeSummary, made: LocalDate): String? {
        if (s.kind != Kind.COPY || s.toDay != made.toString()) return null
        return s.toSlot?.let {
            res.getQuantityString(R.plurals.copied_today, s.count, s.count, res.getString(slotName(it)))
        } ?: res.getQuantityString(R.plurals.change_copied, s.count, s.count, res.getString(R.string.change_today))
    }

    private fun generic(res: Resources) = res.getString(R.string.change_generic)

    private fun shortDate(day: LocalDate) = isolate(app.kalil.ui.components.shortDate(day))

    private fun sentence(res: Resources, s: ChangeSummary): String {
        val amount = amount(res, s)
        val subject = names(res, s) ?: amount.ifBlank { photo(res, s) }
        part(res, s, subject, amount)?.let { return it }
        return when (s.kind) {
            Kind.ADD -> added(res, s, subject, amount)
            Kind.DELETE -> if (s.area == Area.FOOD && s.count > 1) {
                res.getQuantityString(R.plurals.change_deleted_many, s.count, s.count)
            } else {
                pair(res, R.string.change_deleted, subject, amount)
            }
            Kind.EDIT -> edited(res, s, subject, amount)
            Kind.MOVE -> moved(res, s, subject)
            Kind.COPY -> res.getQuantityString(R.plurals.change_copied, s.count, s.count, place(res, s.toSlot, s.toDay))
            Kind.DAY -> day(res, s)
            Kind.REVERT -> reverted(res, s, subject, amount)
        }.ifBlank { res.getString(R.string.change_generic) }
    }

    /**
     * 011 T613 (A-19): the areas with their own words — a weigh-in, a workout, a check-in, a side effect, a medical
     * task, a dose's status (D-80: only the medication's name). Null = the general sentence.
     */
    private fun part(res: Resources, s: ChangeSummary, subject: String, amount: String): String? = when {
        s.kind == Kind.ADD && s.area == Area.WEIGHT && amount.isNotBlank() -> res.getString(
            R.string.change_weight,
            amount,
        )
        s.kind == Kind.ADD && s.area == Area.MOVEMENT -> pair(res, R.string.change_workout, subject, amount)
        s.kind == Kind.DAY && s.dayAction == DayAction.CHECK_IN -> res.getString(R.string.change_check_in)
        s.area == Area.MED && s.kind != Kind.REVERT -> medPart(res, s)
        else -> null
    }?.ifBlank { null }

    private fun medPart(res: Resources, s: ChangeSummary): String? = when (s.medPart) {
        app.kalil.core.journal.MedPart.SIDE_EFFECT -> res.getString(R.string.change_med_side_effect)
        app.kalil.core.journal.MedPart.TASK -> res.getString(
            if (s.kind == Kind.ADD) R.string.change_med_task_added else R.string.change_med_task,
        )
        app.kalil.core.journal.MedPart.DOSE -> when {
            s.kind == Kind.ADD -> marked(res, s) // else „נרשם: <name>“ (change_med_taken)
            s.kind == Kind.DELETE -> res.getString(R.string.medx_bar_entry_deleted) // 1.9.8 T738
            else -> names(res, s)?.let { res.getString(R.string.change_med_dose, it) }
        }
        // 016 A-8 (copy §H): „נשמר: רעב 4“.
        app.kalil.core.journal.MedPart.HUNGER -> s.medValue?.let {
            res.getString(R.string.medx_bar_feel, isolate("$it"))
        }
        // 016 A-8 (copy §F): „נוספו 4 מנות · עכשיו 5“; a correction „יש לי עכשיו 5 מנות“.
        app.kalil.core.journal.MedPart.SUPPLY -> supply(res, s)
        // A medication's add / edit / end: the general sentence with its name.
        app.kalil.core.journal.MedPart.MEDICATION, null -> null
    }

    /** 016 A-8 (copy §C): a new mark — „נרשם 10:03 · ירך ימין“, „נרשם: לא נלקח“. */
    private fun marked(res: Resources, s: ChangeSummary): String? = when (s.medStatus) {
        "TAKEN" -> s.takenAt?.let { at ->
            val time = isolate(
                java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
            )
            val site = s.site?.let { name -> app.kalil.core.med.InjectionSite.entries.firstOrNull { it.name == name } }
            site?.let {
                res.getString(
                    R.string.medx_bar_taken,
                    time,
                    res.getString(app.kalil.notify.MedAlarmPlanner.siteName(it)),
                )
            }
                ?: res.getString(R.string.medx_bar_taken_nosite, time)
        }
        "SKIPPED" -> res.getString(R.string.medx_bar_skipped)
        else -> null
    }

    private fun supply(res: Resources, s: ChangeSummary): String? {
        val now = s.medNow ?: return null
        val added = s.medValue
        return if (added != null && added > 0) {
            res.getQuantityString(R.plurals.medx_bar_bought, added, added, now)
        } else {
            res.getQuantityString(R.plurals.medx_supply_fix, now, now)
        }
    }

    /**
     * An Undo that could not run (nothing was written): „<name> נערך אחרי זה“, or for a medication rule its reason
     * (016 A-6, review R-3: „כבר יש 5 תרופות פעילות“).
     */
    fun refused(res: Resources, summary: ChangeSummary?, reason: app.kalil.data.journal.RevertRefusal?): String =
        when (reason) {
            app.kalil.data.journal.RevertRefusal.TOO_MANY_ACTIVE -> res.getString(R.string.medx_revert_too_many)
            null -> res.getString(R.string.change_changed_since, subjectOf(res, summary))
        }

    /** What the change was about — its names, else its amount (for „<name> נערך אחרי זה“). */
    fun subjectOf(res: Resources, summary: ChangeSummary?): String = summary
        ?.let { names(res, it) ?: amount(res, it) }
        ?.ifBlank { null }
        ?: res.getString(R.string.change_generic)

    private fun added(res: Resources, s: ChangeSummary, subject: String, amount: String): String = when {
        s.area == Area.MED && s.medPart != app.kalil.core.journal.MedPart.MEDICATION ->
            names(res, s)?.let { res.getString(R.string.change_med_taken, it) }
                ?: res.getString(R.string.change_generic)
        s.area == Area.FOOD && s.count > 1 && s.slot != null -> res.getQuantityString(
            R.plurals.change_added_many,
            s.count,
            s.count,
            res.getString(slotName(s.slot!!)),
            amount,
        ).removeSuffix(SEPARATOR)
        else -> pair(res, R.string.change_added, subject, amount)
    }

    private fun edited(res: Resources, s: ChangeSummary, subject: String, amount: String): String =
        if (s.kcal != null && s.kcalBefore != null) {
            res.getString(R.string.change_edited, subject, amount, isolate(s.kcalBefore.toString()))
        } else {
            res.getString(R.string.change_edited_short, subject.ifBlank { amount })
        }

    private fun moved(res: Resources, s: ChangeSummary, subject: String): String {
        val where = place(res, s.toSlot, s.toDay)
        return if (s.count > 1) {
            res.getQuantityString(R.plurals.change_moved_many, s.count, s.count, where)
        } else {
            res.getString(R.string.change_moved, subject, where)
        }
    }

    private fun day(res: Resources, s: ChangeSummary): String = when (s.dayAction) {
        DayAction.CLOSE -> res.getString(R.string.change_day_closed)
        DayAction.REOPEN -> res.getString(R.string.change_day_reopened)
        DayAction.SKIP_MEAL -> s.slot?.let { res.getString(R.string.change_meal_skipped, res.getString(slotName(it))) }
            ?: res.getString(R.string.change_generic)
        else -> res.getString(R.string.change_generic)
    }

    /** 1.9.8 BUG-210: an undone mark has no name to show (D-80) — „הסימון בוטל“, never „הוסר שוב:“ alone. */
    private fun removedAgain(res: Resources, s: ChangeSummary, subject: String): String = when {
        s.area == Area.MED && s.medPart == app.kalil.core.journal.MedPart.DOSE ->
            res.getString(R.string.medx_bar_mark_undone)
        subject.isBlank() -> res.getString(R.string.change_generic)
        else -> res.getString(R.string.change_reverted_add, subject)
    }

    /** A deletion undone: back in its meal, or „הוחזר: …“; a dose entry has no name (D-80) — „הרישום הוחזר“. */
    private fun restored(res: Resources, s: ChangeSummary, subject: String): String = when {
        s.area == Area.MED && s.medPart == app.kalil.core.journal.MedPart.DOSE ->
            res.getString(R.string.medx_bar_entry_back)
        s.slot != null -> res.getString(R.string.change_reverted, subject, res.getString(slotName(s.slot!!)))
        subject.isBlank() -> res.getString(R.string.change_generic)
        else -> res.getString(R.string.change_restored, subject)
    }

    /** An Undo's sentence names the effect: back where it was, removed again, the old value back. */
    private fun reverted(res: Resources, s: ChangeSummary, subject: String, amount: String): String =
        when (s.revertsKind) {
            Kind.DELETE -> restored(res, s, subject)
            Kind.ADD, Kind.COPY -> removedAgain(res, s, subject)
            Kind.MOVE -> res.getString(R.string.change_moved, subject, place(res, s.slot, s.day))
            Kind.EDIT -> if (s.kcal != null && s.kcalBefore != null) {
                res.getString(R.string.change_edited, subject, kcal(res, s.kcalBefore!!), isolate(s.kcal.toString()))
            } else {
                res.getString(R.string.change_restored, subject.ifBlank { amount })
            }
            Kind.DAY -> when (s.dayAction) {
                DayAction.CLOSE -> res.getString(R.string.change_day_reopened)
                DayAction.REOPEN -> res.getString(R.string.change_day_closed)
                else -> res.getString(R.string.change_generic)
            }
            else -> res.getString(R.string.change_generic)
        }

    /**
     * BUG-196: a meal entry with no items and no kcal is a photo („צלם לאחר כך“, FoodRepository.snap) — its add,
     * delete, move or undo names the photo. An edit is left out: an entry-only edit of any meal looks the same.
     */
    private fun photo(res: Resources, s: ChangeSummary): String {
        val edit = s.kind == Kind.EDIT || s.revertsKind == Kind.EDIT
        return if (s.area == Area.FOOD && s.kcal == null && !edit) res.getString(R.string.change_photo) else ""
    }

    /** „נוסף: X · 150 קק״ל“, or without the second part when there is none. */
    private fun pair(res: Resources, id: Int, subject: String, amount: String): String = when {
        subject.isBlank() -> ""
        amount.isBlank() || amount == subject -> res.getString(id, subject, "").removeSuffix(SEPARATOR)
        else -> res.getString(id, subject, amount)
    }

    private fun names(res: Resources, s: ChangeSummary): String? {
        val shown = s.names.map { name ->
            when (s.area) {
                Area.WATER -> res.getString(drinkNameRes(name))
                Area.MOVEMENT -> runCatching { res.getString(workoutTypeName(WorkoutType.valueOf(name))) }
                    .getOrDefault(name)
                else -> name
            }
        }
        if (shown.isEmpty()) return null
        val joined = isolate(shown.joinToString(", "))
        val more = s.count - shown.size
        return if (s.area == Area.FOOD && more > 0) res.getString(R.string.change_more_names, joined, more) else joined
    }

    private fun amount(res: Resources, s: ChangeSummary): String = when {
        s.kcal != null -> kcal(res, s.kcal!!)
        // BUG-195: grouped as the water pill writes it (formatNumber) — „1,500“, not „1500“.
        s.ml != null -> isolate(
            "${android.icu.text.NumberFormat.getIntegerInstance(res.configuration.locales[0]).format(s.ml)} " +
                res.getString(R.string.unit_ml),
        )
        s.kg != null -> isolate("${String.format(Locale.ROOT, "%.1f", s.kg)} ${res.getString(R.string.unit_kg)}")
        s.minutes != null -> isolate(res.getString(R.string.movement_minutes, s.minutes))
        else -> ""
    }

    private fun kcal(res: Resources, kcal: Int) = isolate("$kcal ${res.getString(R.string.unit_kcal)}")

    private fun place(res: Resources, slot: app.kalil.core.model.MealSlot?, day: String?): String = slot
        ?.let { res.getString(slotName(it)) }
        ?: day?.let {
            runCatching { shortDate(LocalDate.parse(it)) }.getOrNull()
        }
        ?: ""

    private const val SEPARATOR = " · "
}
