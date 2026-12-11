package app.kalil.ui.med

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.med.SummaryFiles
import app.kalil.med.SummaryLanguage
import app.kalil.med.SummaryPdf
import app.kalil.med.SummaryRange
import app.kalil.med.SummarySource
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import javax.inject.Inject

/**
 * 009 T572 (FR-RX44…RX47; F52): the visit summary from the medication screen — the PDF share in 2 taps (budget ≤ 3),
 * the file only in `cache/summary/` (never in a backup: the backup is Room rows), the 24 h sweep, the pages, the
 * choices kept across a process death (I1), no weight → the plain line (B1). TestDb: Sat 2026-11-07. Invented names.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F52VisitSummaryTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @Inject lateinit var source: SummarySource

    @Inject lateinit var clock: DayClock

    @Inject lateinit var backup: app.kalil.backup.BackupService

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private var taps = 0

    @Before fun setUp() {
        hilt.inject()
        MedSummaryRequest.pending.value = false
        runBlocking {
            BackupSeed.seed(db)
            module.setEnabled(true)
            repo.markIntroSeen()
            repo.saveMedication(
                MedDraft(
                    "Example injection",
                    MedForm.INJECTION,
                    MedSchedule.WEEKLY,
                    4,
                    18 * 60,
                    "as prescribed",
                    startDay = "2026-10-01",
                ),
            )
        }
    }

    private fun tap(tag: String) {
        taps++
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private val summaryRow = app.kalil.ui.med.area.toolsRowTag(app.kalil.ui.med.area.ToolsRow.SUMMARY)

    private fun open() {
        // 016 T734d: the summary is Tools › „סיכום לביקור“ (FR-MA94 row 6); its row is the first tap.
        compose.setContent { KalilTheme { app.kalil.ui.med.area.MedToolsRoute(onBack = {}, onOpenChanges = {}) } }
        compose.waitUntilAtLeastOneExists(hasTestTag(summaryRow), 10_000)
    }

    private fun pageHas(text: String) = compose.waitUntilAtLeastOneExists(
        hasTestTag("sum_page") and androidx.compose.ui.test.hasAnyDescendant(hasText(text, substring = true)),
        10_000,
    )

    @Test
    fun `F52_G1 budget 2 - Summary, then Share as PDF - the file only in cache summary, else the plain fallback`() {
        open()
        taps = 0
        tap(summaryRow) // 1
        compose.waitUntilAtLeastOneExists(hasTestTag("sum_screen"), 10_000)
        pageHas("Example injection")
        tap("sum_share_pdf") // 2
        assertThat(taps).isAtMost(3)
        // Robolectric has no native PdfDocument: the write fails and he is offered the text instead (M-PDF covers the
        // real file on the phone). Either way, nothing is written outside `cache/summary/`.
        var chooser: Intent? = null
        compose.waitUntil(10_000) {
            chooser = chooser ?: shadowOf(ctx as android.app.Application).nextStartedActivity
            chooser != null ||
                compose.onAllNodes(hasText("Share as text instead", substring = true))
                    .fetchSemanticsNodes().isNotEmpty()
        }
        chooser?.let {
            @Suppress("DEPRECATION")
            val send = it.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
            assertThat(send.type).isEqualTo("application/pdf")

            @Suppress("DEPRECATION")
            val uri = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
            assertThat(uri.authority).endsWith(".files")
        }
        SummaryFiles.dir(ctx).listFiles().orEmpty().forEach {
            assertThat(it.canonicalPath).startsWith(ctx.cacheDir.canonicalPath) // never in a backup or the repo
        }
    }

    @Test
    fun `F52_G1 F52_E1 Share as text - the same lines, the range and the other language change the page`() {
        open()
        tap(summaryRow)
        pageHas("Example injection")
        tap("sum_range_W12")
        tap("sum_lang_HE")
        pageHas("12") // the period line
        tap("sum_share_text")
        var chooser: Intent? = null
        compose.waitUntil(10_000) {
            chooser = chooser ?: shadowOf(ctx as android.app.Application).nextStartedActivity
            chooser != null
        }

        @Suppress("DEPRECATION")
        val send = chooser!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        val text = send.getStringExtra(Intent.EXTRA_TEXT)!!
        assertThat(text).contains("Example injection")
        assertThat(text).doesNotContain("No weight") // Hebrew, and there is a weight
        assertThat(SummaryFiles.dir(ctx).listFiles().orEmpty()).isEmpty() // text makes no file
    }

    @Test
    fun `D9-05 the default range - since the start, then since the last shared summary, which sharing writes`() {
        val first = VisitSummaryViewModel(ctx, source, clock, SavedStateHandle())
        assertThat(first.state.value.range).isEqualTo(SummaryRange.SINCE_LAST)
        runBlocking {
            assertThat(source.days(SummaryRange.SINCE_LAST).first).isEqualTo(java.time.LocalDate.parse("2026-10-01"))
            first.shareText()
            val today = clock.today()
            compose.waitUntil(10_000) { runBlocking { repo.settings()!!.lastSummaryTo } == today }
            assertThat(source.days(SummaryRange.SINCE_LAST))
                .isEqualTo(java.time.LocalDate.parse(today) to java.time.LocalDate.parse(today))
        }
        val next = VisitSummaryViewModel(ctx, source, clock, SavedStateHandle())
        compose.waitUntil(10_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle() // the view model's own launch (Room → main)
            next.state.value.hasLast
        }
        assertThat(next.state.value.range).isEqualTo(SummaryRange.SINCE_LAST)
    }

    @Test
    fun `F52_R1 module off - the summary files are removed at once and are never in a backup file`() {
        val dir = SummaryFiles.dir(ctx).apply { mkdirs() }
        val pdf = File(dir, "kalil-summary-test.pdf").apply { writeText("summarymarker") }
        runBlocking { module.setEnabled(false) }
        assertThat(pdf.exists()).isFalse()
        assertThat(dir.exists()).isFalse()
        val full = runBlocking { backup.exportJson() }
        assertThat(full).doesNotContain("summarymarker")
        assertThat(full).doesNotContain("kalil-summary")
    }

    @Test
    fun `F52_B1 no weight in the range - the plain line, nothing invented`() {
        runBlocking { db.weightEntryDao().clear() }
        open()
        tap(summaryRow)
        pageHas("No weight data in this period")
    }

    @Test
    fun `F52_I1 the range, the language, the name and the questions survive a process death`() {
        val handle = SavedStateHandle()
        val first = VisitSummaryViewModel(ctx, source, clock, handle)
        first.setRange(SummaryRange.W8)
        first.setLanguage(SummaryLanguage.HE)
        first.setName("Example Name")
        first.setQuestions("Example question?")
        val again =
            VisitSummaryViewModel(ctx, source, clock, SavedStateHandle(handle.keys().associateWith { handle[it] }))
        compose.waitUntil(10_000) { again.state.value.questions == "Example question?" }
        val ui = again.state.value
        assertThat(ui.range).isEqualTo(SummaryRange.W8)
        assertThat(ui.language).isEqualTo(SummaryLanguage.HE)
        assertThat(ui.name).isEqualTo("Example Name")
    }

    @Test
    fun `F52_E2 the 12-week golden - several A4 pages, the footer line not counted as body`() {
        val text = (1..12 * 7).joinToString("\n") { "Line $it · Example injection · as prescribed" }
        val footer = "Made by Kalil from what you logged. Not a medical record."
        val pages = SummaryPdf.pageCount(ctx, text, emptySet(), footer, rtl = false)
        assertThat(pages).isAtLeast(2)
        assertThat(SummaryPdf.pageCount(ctx, "$text\n$footer", emptySet(), footer, rtl = false)).isEqualTo(pages)
        assertThat(SummaryPdf.pageCount(ctx, "Title\nOne line", emptySet(), footer, rtl = true)).isEqualTo(1)
    }

    @Test
    fun `F52_E2 paginate - a page holds what fits, a too-tall line gets a page of its own, nothing is dropped`() {
        assertThat(SummaryPdf.paginate(listOf(40, 40, 40), bodyHeight = 100)).containsExactly(0..1, 2..2).inOrder()
        assertThat(SummaryPdf.paginate(listOf(150, 10), bodyHeight = 100)).containsExactly(0..0, 1..1).inOrder()
        assertThat(SummaryPdf.paginate(emptyList(), bodyHeight = 100)).hasSize(1)
    }

    @Test
    fun `F52_R1 the sweep - a file older than 24 h goes, a fresh one stays`() {
        val dir = SummaryFiles.dir(ctx).apply { mkdirs() }
        val now = 2_000_000_000_000L
        val old = File(dir, "old.pdf").apply { writeText("x") }.also {
            it.setLastModified(
                now - SummaryFiles.MAX_AGE_MS - 1,
            )
        }
        val fresh = File(dir, "fresh.pdf").apply { writeText("x") }.also { it.setLastModified(now - 60_000) }
        SummaryFiles.sweep(ctx, now)
        assertThat(old.exists()).isFalse()
        assertThat(fresh.exists()).isTrue()
    }

    @Test
    fun `F52_D1 a reminder's Prepare a summary opens the screen straight away`() {
        MedSummaryRequest.pending.value = true
        compose.setContent { KalilTheme { app.kalil.ui.med.area.MedToolsRoute(onBack = {}, onOpenChanges = {}) } }
        compose.waitUntilAtLeastOneExists(hasTestTag("sum_screen"), 10_000)
        assertThat(MedSummaryRequest.pending.value).isFalse()
    }

    @Test
    fun `F52_U1 the dose labelled as written by him, the footer last, no name unless typed`() {
        val en = app.kalil.med.summaryResources(ctx, SummaryLanguage.EN)
        val strings = app.kalil.med.ResSummaryStrings(en, java.util.Locale.ENGLISH)

        fun text(name: String?) = runBlocking {
            app.kalil.core.med.VisitSummaryText.render(
                app.kalil.core.med.VisitSummary.build(source.input(SummaryRange.W4, name, null)),
                strings,
                clock.zone(),
            )
        }
        val plain = text(null)
        assertThat(plain).contains(en.getString(app.kalil.R.string.sum_as_written))
        assertThat(plain.trimEnd().lines().last()).isEqualTo(strings.footer)
        assertThat(plain).doesNotContain(en.getString(app.kalil.R.string.sum_for, "").trim())
        assertThat(text("Example Name")).contains("Example Name")
    }
}
