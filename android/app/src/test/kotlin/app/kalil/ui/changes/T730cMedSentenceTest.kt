package app.kalil.ui.changes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.Kind
import app.kalil.core.journal.MedPart
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

/**
 * 016 T730c (A-8, copy §C/§F/§H): the area's bar lines — a mark „נרשם 10:03 · ירך ימין“, „נרשם: לא נלקח“, a hunger
 * answer, a bought pen and a supply correction, a medication's own add; never a dose value (D-80). English and Hebrew.
 */
@RunWith(AndroidJUnit4::class)
class T730cMedSentenceTest {
    private val res get() = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private val zone = ZoneId.of("Asia/Jerusalem")
    private var before: TimeZone? = null

    @Before fun zone() {
        before = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
    }

    @After fun restore() {
        before?.let(TimeZone::setDefault)
        RuntimeEnvironment.setQualifiers("en")
    }

    private fun plain(s: ChangeSummary) = ChangeSentence.of(res, s).filterNot { it in "⁦⁧⁨⁩" }

    private val at = ZonedDateTime.of(2026, 12, 10, 10, 3, 0, 0, zone).toInstant().toEpochMilli()

    private fun dose(status: String, site: String? = null, kind: Kind = Kind.ADD) = ChangeSummary(
        area = Area.MED,
        kind = kind,
        names = listOf("Example injection"),
        medPart = MedPart.DOSE,
        medStatus = status,
        takenAt = if (status == "TAKEN") at else null,
        site = site,
    )

    @Test
    fun `copy C a mark - the real time and the site, or not taken`() {
        assertThat(plain(dose("TAKEN", "THIGH_R"))).isEqualTo("Recorded 10:03 · Thigh right")
        assertThat(plain(dose("TAKEN"))).isEqualTo("Recorded 10:03")
        assertThat(plain(dose("SKIPPED"))).isEqualTo("Recorded: not taken")
        // An edit keeps the 1.9.6 words (History, T734b).
        assertThat(plain(dose("TAKEN", "THIGH_R", Kind.EDIT))).isEqualTo("Dose updated: Example injection")
        // A dose group without its facts (a summary from 1.9.6) keeps „Logged: <name>“.
        assertThat(plain(ChangeSummary(area = Area.MED, kind = Kind.ADD, names = listOf("Example injection"))))
            .isEqualTo("Logged: Example injection")
    }

    @Test
    fun `copy F and H - hunger, a bought pen, a correction, a medication's add`() {
        val hunger = ChangeSummary(area = Area.MED, kind = Kind.ADD, medPart = MedPart.HUNGER, medValue = 4)
        assertThat(plain(hunger)).isEqualTo("Saved: hunger 4")
        val bought =
            ChangeSummary(area = Area.MED, kind = Kind.EDIT, medPart = MedPart.SUPPLY, medValue = 4, medNow = 5)
        assertThat(plain(bought)).isEqualTo("Added 4 doses · now 5")
        assertThat(plain(bought.copy(medValue = 1, medNow = 1))).isEqualTo("Added 1 dose · now 1")
        assertThat(plain(bought.copy(medValue = -1, medNow = 3))).isEqualTo("I have 3 doses now")
        val added = ChangeSummary(
            area = Area.MED,
            kind = Kind.ADD,
            names = listOf("Example injection"),
            medPart = MedPart.MEDICATION,
        )
        assertThat(plain(added)).isEqualTo("Added: Example injection")
    }

    @Test
    fun `Hebrew - the same lines`() {
        RuntimeEnvironment.setQualifiers("iw")
        assertThat(plain(dose("TAKEN", "THIGH_R"))).isEqualTo("נרשם 10:03 · ירך ימין")
        assertThat(plain(dose("SKIPPED"))).isEqualTo("נרשם: לא נלקח")
        assertThat(plain(ChangeSummary(area = Area.MED, kind = Kind.ADD, medPart = MedPart.HUNGER, medValue = 4)))
            .isEqualTo("נשמר: רעב 4")
        val bought =
            ChangeSummary(area = Area.MED, kind = Kind.EDIT, medPart = MedPart.SUPPLY, medValue = 1, medNow = 5)
        assertThat(plain(bought)).isEqualTo("נוספה מנה אחת · עכשיו 5")
        assertThat(plain(bought.copy(medValue = 4))).isEqualTo("נוספו 4 מנות · עכשיו 5")
    }
}
