package app.kalil.ui.med

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.ZoneProvider
import app.kalil.di.TimeModule
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.med.area.MED_FORM_DOSE_TAG
import app.kalil.ui.med.area.MED_FORM_NAME_TAG
import app.kalil.ui.med.area.MED_FORM_NEXT_TAG
import app.kalil.ui.med.area.MED_FORM_SAVE_TAG
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * 010 T585 (FR-L42, FR-L43, K-9, K-16, A-11), QA F53: „כבר לקחת את המנה של <יום>?“ right after a new medication is
 * saved past its due, and „רשום מנה שלקחתי“ while the history is empty. Hebrew UI, text typed one character at a time.
 * Clock: Saturday 2026-11-07 13:00 Bangkok. Invented names only. Kalil asks *when*, never how much (D-80).
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@UninstallModules(TimeModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "iw-w411dp-h891dp-xxhdpi")
class F53FirstDoseTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val saturday = LocalDate.of(2026, 11, 7)

    @BindValue @JvmField
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok)

    @BindValue @JvmField
    val zone: ZoneProvider = ZoneProvider { bangkok }

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @Inject lateinit var journal: app.kalil.data.journal.ChangeJournalRepository

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            module.setEnabled(true)
            repo.markIntroSeen()
        }
    }

    private fun at(d: LocalDate, hh: Int) = LocalDateTime.of(d, java.time.LocalTime.of(hh, 0)).atZone(bangkok)
        .toInstant().toEpochMilli()

    private fun waitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun waitTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 10_000)

    private fun type(tag: String, text: String) = text.forEach {
        compose.onNodeWithTag(tag).performTextInput(it.toString())
    }

    /** 016 T734d: the area (its empty pill, the 3-step form and the first-dose question after the save). */
    private fun open() = compose.setContent {
        KalilTheme { app.kalil.ui.med.area.MedAreaHost(onBack = {}, onOpenChanges = {}) }
    }

    private fun click(tag: String) = compose.onNodeWithTag(tag).also {
        runCatching { it.performScrollTo() }
    }.performClick()

    /** The 3-step form from the empty area: a name, [weekday] for a weekly one, then the dose text and „סיום“. */
    private fun addThroughForm(weekday: Int? = null) {
        waitText("הוסף תרופה")
        compose.onNode(hasText("הוסף תרופה")).performClick()
        waitTag(MED_FORM_NAME_TAG)
        type(MED_FORM_NAME_TAG, "תרופה לדוגמה")
        click(MED_FORM_NEXT_TAG)
        waitText("שלב 2 מתוך 3")
        weekday?.let { click("med_form_day_$it") }
        click(MED_FORM_NEXT_TAG)
        waitText("שלב 3 מתוך 3")
        type(MED_FORM_DOSE_TAG, "כפי שנרשם")
        click(MED_FORM_SAVE_TAG)
    }

    @Test
    fun `F53_G1 a new weekly medication saved after today's 09_00 asks once - yes at 09_00 answers today's due`() {
        open()
        addThroughForm()
        waitTag("med_first")
        waitText("כבר לקחת את המנה של היום?")
        compose.onNodeWithText("כן, ב-", substring = true).assertExists()
        compose.onNodeWithTag("med_first_yes").performClick()
        compose.waitUntil(10_000) { runBlocking { repo.doses() }.size == 1 }
        val m = runBlocking { repo.medications().single() }
        val row = runBlocking { repo.doses().single() }
        assertThat(row.id).isEqualTo(DoseIds.scheduled(m.id, saturday)) // the scheduled answer, never an extra
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.takenAt).isEqualTo(at(saturday, 9))
        // Asked once: the question is gone and doesn't come back on its own.
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("med_first")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `F53_B1 not yet writes nothing and the question is not asked again`() {
        open()
        addThroughForm()
        waitTag("med_first")
        compose.onNodeWithText("עדיין לא").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("med_first")).fetchSemanticsNodes().isEmpty() }
        assertThat(runBlocking { repo.doses() }).isEmpty()
        waitTag(app.kalil.ui.med.area.MED_HERO_TAG) // back in the area
    }

    @Test
    fun `F53_M1_R1 A-11 first-dose question - a Thursday med added Saturday answers Thursday, Undo restores both`() {
        open()
        addThroughForm(weekday = 4)
        waitTag("med_first")
        waitText("כבר לקחת את המנה של יום חמישי?")
        compose.onNodeWithTag("med_first_yes").performClick()
        val thursday = saturday.minusDays(2)
        compose.waitUntil(10_000) { runBlocking { repo.doses() }.size == 1 }
        val id = runBlocking { repo.medications().single().id }
        runBlocking {
            assertThat(repo.doses().single().id).isEqualTo(DoseIds.scheduled(id, thursday))
            assertThat(repo.medications().single().startDay).isEqualTo(thursday.toString()) // A-11: a due, not extra
        }
        // The answer's own change: Undo (the bar's „בטל“ reverts this group) restores both.
        runBlocking {
            val group = db.changeJournalDao().latestGroupOf("med_dose", DoseIds.scheduled(id, thursday))!!
            journal.revert(group)
        }
        compose.waitUntil(10_000) { runBlocking { repo.doses() }.isEmpty() }
        runBlocking { assertThat(repo.medications().single().startDay).isEqualTo(saturday.toString()) }
    }

    @Test
    fun `F53_E2 FR-L43 an extra dose logs now by default`() {
        runBlocking {
            val draft = MedDraft("כדור לדוגמה", MedForm.PILL, MedSchedule.NONE, null, null, "כפי שנרשם")
            (repo.saveMedication(draft) as MedSave.Saved).id
        }
        open()
        waitText("רשום מנה")
        compose.onNode(hasText("רשום מנה")).also { runCatching { it.performScrollTo() } }.performClick()
        waitTag(app.kalil.ui.med.area.MED_MARK_SHEET_TAG)
        click(app.kalil.ui.med.area.MED_MARK_DONE_TAG)
        compose.waitUntil(10_000) { runBlocking { repo.doses() }.size == 1 }
        assertThat(runBlocking { repo.doses().single().takenAt }).isEqualTo(clock.millis())
    }
}
