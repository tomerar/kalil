package app.kalil.core.reminders

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 T320 (U-D-08): whatever he types into the weigh-in notification is saved or explained. */
class WeighInReplyTest {
    @Test
    fun `plain numbers, a comma, and a unit are all fine`() {
        listOf(
            "92.4",
            "92,4",
            " 92.4 ",
            "92.4kg",
            "92,4 kg",
            "92.4 KG",
            "92.4 ק״ג",
            "92.4 ק\"ג",
            "92.4 קילו",
            "92",
        ).forEach {
            assertThat(WeighInReply.parse(it)).isEqualTo(
                WeighInReply.Result.Saved(if (it.trim() == "92") 92.0 else 92.4),
            )
        }
    }

    @Test
    fun `nothing typed, words, or two numbers are not saved - and say why`() {
        assertThat(WeighInReply.parse(null)).isEqualTo(WeighInReply.Result.NotANumber)
        assertThat(WeighInReply.parse("  ")).isEqualTo(WeighInReply.Result.NotANumber)
        assertThat(WeighInReply.parse("about ninety")).isEqualTo(WeighInReply.Result.NotANumber)
        assertThat(WeighInReply.parse("92 93")).isEqualTo(WeighInReply.Result.NotANumber)
        assertThat(WeighInReply.parse("92.4.1")).isEqualTo(WeighInReply.Result.NotANumber)
    }

    @Test
    fun `outside the app's weight range - not saved, with the range`() {
        assertThat(WeighInReply.parse("924")).isEqualTo(WeighInReply.Result.OutOfRange)
        assertThat(WeighInReply.parse("9.24")).isEqualTo(WeighInReply.Result.OutOfRange)
        assertThat(WeighInReply.MIN_KG).isEqualTo(25)
        assertThat(WeighInReply.MAX_KG).isEqualTo(350)
    }

    @Test
    fun `a saved weight keeps one decimal`() {
        assertThat(WeighInReply.parse("92.46")).isEqualTo(WeighInReply.Result.Saved(92.5))
    }

    @Test
    fun `A-05 a reply far from the last weight is not saved silently - unusual, asked in the app`() {
        val typo = WeighInReply.check(WeighInReply.parse("82.4"), previousKg = 92.4)
        assertThat(typo).isEqualTo(WeighInReply.Result.Unusual(82.4, 92.4))
        assertThat(WeighInReply.check(WeighInReply.parse("92.1"), previousKg = 92.4))
            .isEqualTo(WeighInReply.Result.Saved(92.1))
        assertThat(
            WeighInReply.check(WeighInReply.parse("80"), previousKg = null),
        ).isEqualTo(WeighInReply.Result.Saved(80.0))
        assertThat(WeighInReply.check(WeighInReply.Result.NotANumber, 92.4)).isEqualTo(WeighInReply.Result.NotANumber)
    }
}
