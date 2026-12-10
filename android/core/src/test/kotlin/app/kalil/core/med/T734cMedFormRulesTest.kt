package app.kalil.core.med

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 016 T734c: the form's rules — the ingredient (FR-MA102), the mg number (FR-MA104), counters (FR-MA103). */
class T734cMedFormRulesTest {
    @Test
    fun `a listed name suggests its ingredient, any case and either geresh`() {
        listOf("Mounjaro", "zepbound", " TIRZEPATIDE ", "מונג׳רו", "מונג'רו", "טירזפטייד").forEach {
            assertEquals(Ingredient.TIRZEPATIDE, MedFormRules.ingredientOf(it), it)
        }
        listOf("Wegovy", "ozempic", "Rybelsus", "Semaglutide", "וגובי", "אוזמפיק", "סמגלוטייד").forEach {
            assertEquals(Ingredient.SEMAGLUTIDE, MedFormRules.ingredientOf(it), it)
        }
    }

    @Test
    fun `an unlisted, partial or empty name suggests nothing`() {
        listOf("", "  ", "Saxenda", "Liraglutide", "Orlistat", "Moun", "Mounjaro 2.5", "my pen").forEach {
            assertNull(MedFormRules.ingredientOf(it), it)
        }
    }

    @Test
    fun `the mg number takes a dot or a comma and stays above 0 and below 1000`() {
        assertEquals(2.5, MedFormRules.parseMg("2.5"))
        assertEquals(2.5, MedFormRules.parseMg("2,5"))
        assertEquals(15.0, MedFormRules.parseMg(" 15 "))
        assertEquals(0.25, MedFormRules.parseMg("0.25"))
        assertEquals(999.9, MedFormRules.parseMg("999.9"))
        listOf("", "0", "0.0", "1000", "1000.5", "-1", "2.5.1", "2,5,1", "2.5mg", "abc", ".", ",", "NaN").forEach {
            assertNull(MedFormRules.parseMg(it), it)
        }
    }

    @Test
    fun `typing the mg keeps only a number shape - digits and one separator, never letters`() {
        assertTrue(MedFormRules.mgTyping(""))
        assertTrue(MedFormRules.mgTyping("2"))
        assertTrue(MedFormRules.mgTyping("2."))
        assertTrue(MedFormRules.mgTyping("2,"))
        assertTrue(MedFormRules.mgTyping("12.25"))
        assertFalse(MedFormRules.mgTyping("2.5."))
        assertFalse(MedFormRules.mgTyping("2,5."))
        assertFalse(MedFormRules.mgTyping("2a"))
        assertFalse(MedFormRules.mgTyping("-2"))
        assertFalse(MedFormRules.mgTyping("1234567"))
    }

    @Test
    fun `a counter shows from 80 percent of the limit`() {
        assertFalse(MedFormRules.counterShown(47, 60))
        assertTrue(MedFormRules.counterShown(48, 60))
        assertTrue(MedFormRules.counterShown(60, 60))
        assertFalse(MedFormRules.counterShown(799, 1000))
        assertTrue(MedFormRules.counterShown(800, 1000))
        assertFalse(MedFormRules.counterShown(0, 40))
        assertTrue(MedFormRules.counterShown(32, 40))
    }
}
