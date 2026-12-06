package app.kalil.ui.today

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.qa.journalGroups
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F08 U1 (added 1.9.1 finish): the first weigh-in. Before it, home's Weight card says plainly there is none; after it,
 * the card shows the trend at that one weigh-in and no week's change (never a made-up trend); one journaled weigh-in.
 */
@RunWith(AndroidJUnit4::class)
class F08FirstWeighInHomeTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    /** The Weight card's spoken summary, without the bidi isolates around numbers. */
    private fun weightCard(): String? = compose.onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription),
    ).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.ContentDescription] }
        .map { d -> d.filterNot { c -> c in "\u2066\u2067\u2068\u2069\u200E\u200F" } }
        .firstOrNull { it.startsWith(card) }

    private var card = "Weight, "

    private fun firstWeighIn(weight: String, none: String, trend: String, week: String) {
        card = "$weight, "
        assertThat(runBlocking { rig.t.db.weightEntryDao().all() }).isEmpty()
        compose.setContent { rig.Today() }
        compose.eventually { rig.screenLoaded() && weightCard() != null }
        assertThat(weightCard()).contains(none)
        rig.vm.logWeight(92.0)
        compose.eventually { weightCard()?.contains(trend) == true }
        assertThat(weightCard()).doesNotContain(week)
        assertThat(weightCard()).doesNotContain(none)
        assertThat(runBlocking { rig.t.db.weightEntryDao().all() }.map { it.kg }).containsExactly(92.0)
        assertThat(runBlocking { rig.t.db.journalGroups() }.map { it.kind to it.area })
            .containsExactly(Kind.ADD to Area.WEIGHT)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F08_U1 first weigh-in - no weigh-in said plainly, then the trend at 92 and no week's change`() =
        firstWeighIn("Weight", "Not weighed in today", "Trend 92", "this week")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F08_U1 Hebrew - first weigh-in on home's Weight card`() =
        firstWeighIn("משקל", "עוד לא נשקלת היום", "מגמה 92", "השבוע")
}
