package app.kalil.med

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.kalil.R
import app.kalil.core.med.DoseLineKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.Severity
import app.kalil.core.med.SummarySection
import app.kalil.core.med.SummaryStrings
import app.kalil.core.med.Symptom
import app.kalil.notify.MedAlarmPlanner
import java.io.File
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** The summary's two languages (FR-RX45): the app's by default, the other for a doctor who reads it. */
enum class SummaryLanguage(val tag: String) { HE("iw"), EN("en") }

/** Resources in [language] (the screen stays in the app's language). */
fun summaryResources(context: Context, language: SummaryLanguage): Resources {
    val config = Configuration(context.resources.configuration)
    config.setLocale(Locale.forLanguageTag(language.tag))
    return context.createConfigurationContext(config).resources
}

/** 009 FR-RX44: the summary's words from the app's resources (he / en), the `:core` renderer's [SummaryStrings]. */
@Suppress("TooManyFunctions")
class ResSummaryStrings(private val res: Resources, private val locale: Locale) : SummaryStrings {
    override fun title(range: String) = res.getString(R.string.sum_title, range)

    override val madeBy: String get() = res.getString(R.string.sum_made_by)

    override fun forName(name: String) = res.getString(R.string.sum_for, app.kalil.ui.components.isolate(name))

    override fun heading(section: SummarySection) = res.getString(
        when (section) {
            SummarySection.MEDICATIONS -> R.string.sum_h_medications
            SummarySection.DOSES -> R.string.sum_h_doses
            SummarySection.WEIGHT -> R.string.sum_h_weight
            SummarySection.EATING -> R.string.sum_h_eating
            SummarySection.WATER -> R.string.sum_h_water
            SummarySection.ACTIVITY -> R.string.sum_h_activity
            SummarySection.SIDE_EFFECTS -> R.string.sum_h_side_effects
            SummarySection.TASKS -> R.string.sum_h_tasks
            SummarySection.QUESTIONS -> R.string.sum_h_questions
        },
    )

    override fun form(form: MedForm) = res.getString(
        when (form) {
            MedForm.INJECTION -> R.string.med_form_INJECTION
            MedForm.PILL -> R.string.med_form_PILL
            MedForm.OTHER -> R.string.med_form_OTHER
        },
    )

    override fun schedule(schedule: MedSchedule, weekday: Int?, time: String?) = when (schedule) {
        MedSchedule.WEEKLY -> res.getString(
            R.string.sum_weekly,
            weekday?.let { DayOfWeek.of(it).getDisplayName(TextStyle.FULL, locale) }.orEmpty(),
            time.orEmpty(),
        )
        MedSchedule.DAILY -> res.getString(R.string.sum_daily, time.orEmpty())
        MedSchedule.NONE -> res.getString(R.string.sum_no_time)
    }

    override val asWritten: String get() = res.getString(R.string.sum_as_written)

    override fun ended(day: String) = res.getString(R.string.sum_ended, day)

    override fun doseFrom(day: String, text: String) = res.getString(R.string.sum_dose_from, day, text)

    override fun dosesTaken(taken: Int, due: Int) = res.getString(R.string.sum_doses_taken, taken, due)

    override fun doseLine(kind: DoseLineKind, day: String, time: String?, site: InjectionSite?): String {
        val what = res.getString(
            when (kind) {
                DoseLineKind.TAKEN -> R.string.sum_dose_taken
                DoseLineKind.SKIPPED -> R.string.sum_dose_not_taken
                DoseLineKind.UNMARKED -> R.string.sum_dose_unmarked
                DoseLineKind.UNKNOWN -> R.string.sum_dose_unknown
                DoseLineKind.EXTRA -> R.string.sum_dose_extra
            },
        )
        return listOfNotNull(day, time, what, site?.let { res.getString(MedAlarmPlanner.siteName(it)) })
            .joinToString(" · ")
    }

    override fun offRange(from: String, to: String?) =
        if (to == null) res.getString(R.string.sum_off_from, from) else res.getString(R.string.sum_off_range, from, to)

    override fun weight(first: String, last: String, changeKg: String, changePct: String) =
        res.getString(R.string.sum_weight, first, last, changeKg, changePct)

    override fun weeklyChange(kg: String) = res.getString(R.string.sum_weekly_change, kg)

    override val fastLoss: String get() = res.getString(R.string.sum_fast_loss)
    override val noWeight: String get() = res.getString(R.string.sum_no_weight)

    override fun eatingAverages(kcal: Int, protein: Int, days: Int) =
        res.getString(R.string.sum_eating_avg, kcal, protein, days)

    override val noCompleteDays: String get() = res.getString(R.string.sum_no_complete)

    override fun proteinDays(n: Int, of: Int) = res.getString(R.string.sum_protein_days, n, of)

    override fun lowDays(n: Int) = res.getString(R.string.sum_low_days, n)

    override fun loggedPerWeek(perWeek: String) = res.getString(R.string.sum_logged_week, perWeek)

    override fun water(avg: Int, goal: Int?) =
        if (goal == null) res.getString(R.string.sum_water, avg) else res.getString(R.string.sum_water_goal, avg, goal)

    override val noWater: String get() = res.getString(R.string.sum_no_water)

    override fun walking(avg: Int, goal: Int?) = if (goal == null) {
        res.getString(R.string.sum_walking, avg)
    } else {
        res.getString(R.string.sum_walking_goal, avg, goal)
    }

    override val noWalking: String get() = res.getString(R.string.sum_no_walking)

    override fun workouts(perWeek: String, strength: String) = res.getString(R.string.sum_workouts, perWeek, strength)

    override fun steps(avg: Int) = res.getString(R.string.sum_steps, avg)

    override val noSteps: String get() = res.getString(R.string.sum_no_steps)

    override fun symptom(s: Symptom) = res.getString(app.kalil.ui.med.symptomRes(s))

    override fun severity(s: Severity) = res.getString(app.kalil.ui.med.severityRes(s))

    override fun symptomRow(name: String, days: Int, worst: String) =
        res.getQuantityString(R.plurals.sum_symptom_row, days, name, worst, days)

    override val noSymptoms: String get() = res.getString(R.string.sum_no_symptoms)

    override fun task(kind: MedTaskKind, title: String?): String {
        val k = res.getString(MedAlarmPlanner.taskKindName(kind))
        return title?.takeIf { it.isNotBlank() }?.let { "$k · $it" } ?: k
    }

    override fun taskDone(task: String, day: String) = res.getString(R.string.sum_task_done, task, day)

    override fun taskOpen(task: String, day: String?) =
        if (day ==
            null
        ) {
            res.getString(R.string.sum_task_open, task)
        } else {
            res.getString(R.string.sum_task_open_on, task, day)
        }

    override val noTasks: String get() = res.getString(R.string.sum_no_tasks)
    override val footer: String get() = res.getString(R.string.sum_footer)
}

/**
 * 009 FR-RX45 (D-84): the summary as an A4 PDF drawn as text (StaticLayout, never one bitmap), right to left in Hebrew,
 * Rubik, a page break between lines (a line is never split), the footer and „עמוד N מתוך M“ on every page.
 */
object SummaryPdf {
    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 48
    private const val FOOTER_SPACE = 56
    private const val BODY_SP = 11f
    private const val TITLE_SP = 15f
    private const val HEADING_SP = 13f
    private const val SMALL_SP = 9f

    /** One line of the text summary with its style (the first line is the title, section titles are headings). */
    private data class Block(val text: String, val size: Float, val bold: Boolean)

    /** The measured lines and the pages they fall on (the PDF's layout, without drawing). */
    private data class Measured(val layouts: List<StaticLayout>, val pages: List<IntRange>, val typeface: Typeface)

    private fun measure(context: Context, text: String, headings: Set<String>, footer: String, rtl: Boolean): Measured {
        val typeface = runCatching { ResourcesCompat.getFont(context, R.font.rubik_variable) }.getOrNull()
            ?: Typeface.DEFAULT
        val lines = text.trimEnd().lines().let { if (it.lastOrNull() == footer) it.dropLast(1) else it }
        val blocks = lines.mapIndexed { i, l ->
            when {
                i == 0 -> Block(l, TITLE_SP, true)
                l in headings -> Block(l, HEADING_SP, true)
                else -> Block(l, BODY_SP, false)
            }
        }
        val layouts = blocks.map { layout(it.text, it.size, it.bold, typeface, A4_W - 2 * MARGIN, rtl) }
        return Measured(layouts, paginate(layouts.map { it.height }), typeface)
    }

    /** How many A4 pages [write] makes for [text] (F52 E1: the 12-week golden). */
    fun pageCount(context: Context, text: String, headings: Set<String>, footer: String, rtl: Boolean): Int =
        measure(context, text, headings, footer, rtl).pages.size

    /** Writes [text] (from `VisitSummaryText.render`) to [file]; returns the page count. */
    fun write(
        context: Context,
        text: String,
        headings: Set<String>,
        footer: String,
        page: (Int, Int) -> String,
        rtl: Boolean,
        file: File,
    ): Int {
        val (layouts, pages, typeface) = measure(context, text, headings, footer, rtl)
        val width = A4_W - 2 * MARGIN
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { index, range ->
                val p = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, index + 1).create())
                val canvas = p.canvas
                var y = MARGIN.toFloat()
                range.forEach { i ->
                    canvas.save()
                    canvas.translate(MARGIN.toFloat(), y)
                    layouts[i].draw(canvas)
                    canvas.restore()
                    y += layouts[i].height
                }
                val foot = layout(footer + "\n" + page(index + 1, pages.size), SMALL_SP, false, typeface, width, rtl)
                canvas.save()
                canvas.translate(MARGIN.toFloat(), (A4_H - MARGIN - foot.height).toFloat())
                foot.draw(canvas)
                canvas.restore()
                doc.finishPage(p)
            }
            file.parentFile?.mkdirs()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return pages.size
    }

    /** Lines (by height) into pages of the body's height; a line never splits; an empty page never happens. */
    fun paginate(heights: List<Int>, bodyHeight: Int = A4_H - 2 * MARGIN - FOOTER_SPACE): List<IntRange> {
        val pages = mutableListOf<IntRange>()
        var start = 0
        var used = 0
        heights.forEachIndexed { i, h ->
            if (used + h > bodyHeight && i > start) {
                pages += start until i
                start = i
                used = 0
            }
            used += h
        }
        pages += start until heights.size
        return pages
    }

    private fun layout(text: String, sp: Float, bold: Boolean, typeface: Typeface, width: Int, rtl: Boolean) =
        StaticLayout.Builder.obtain(
            text,
            0,
            text.length,
            TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = sp * POINTS_PER_SP
                this.typeface = Typeface.create(typeface, if (bold) Typeface.BOLD else Typeface.NORMAL)
            },
            width,
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(LINE_EXTRA, 1f)
            .build()

    private const val POINTS_PER_SP = 1f
    private const val LINE_EXTRA = 2f
}

/** FR-RX45/RX47: the share sheet for the text, or a PDF/text file in `cache/summary/` through the FileProvider. */
object SummaryShare {
    fun textIntent(text: String): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
        null,
    )

    fun fileIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            null,
        )
    }

    /** A fresh file name per share (an old one may still be open in a viewer). */
    fun pdfFile(context: Context, now: Long): File = File(SummaryFiles.dir(context), "summary-$now.pdf")
}
