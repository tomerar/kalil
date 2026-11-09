package app.kalil.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.kalil.core.food.Cup
import app.kalil.core.food.DrinkCups
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** T414a/b (G12, G14, backup-format v2): his cups and drink values are stored, used and travel in backups. */
class DrinkSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun kotlinx.coroutines.test.TestScope.store(name: String) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile(name).also { it.delete() } },
    )

    @Test
    fun `T414a G14 no cups saved reads the defaults, his edit is saved cleaned`() = runTest {
        val s = store("a.preferences_pb")
        assertThat(s.cups()).isEqualTo(DrinkCups.DEFAULTS)
        s.setCups(listOf(Cup("m", " Mug ", "coffee", 300, order = 1), Cup("b", "Bottle", "water", 750, order = 0)))
        assertThat(s.cups()).containsExactly(
            Cup("b", "Bottle", "water", 750, 0),
            Cup("m", "Mug", "coffee", 300, 1),
        ).inOrder()
        assertThat(s.portable().cups!!.map { it.id }).containsExactly("b", "m").inOrder()
    }

    @Test
    fun `T414b G12 his drink values change the catalog and travel in backups`() = runTest {
        val s = store("b.preferences_pb")
        assertThat(s.portable().drinkOverrides).isNull() // never changed → absent, the restoring phone keeps its own
        s.setDrinkOverrides(mapOf("milk" to DrinkNutrition(kcal = 46.0, proteinG = 3.4, carbsG = 4.8, fatG = 1.5)))
        assertThat(s.drinkCatalog().nutrients("milk", 250.0).kcal).isWithin(1e-9).of(115.0)

        val fresh = store("c.preferences_pb")
        fresh.applyPortable(s.portable())
        assertThat(fresh.drinkCatalog().nutrients("milk", 100.0).kcal).isWithin(1e-9).of(46.0)
    }

    @Test
    fun `T414a backup v2 cups are restored cleaned, an older backup leaves his cups alone`() = runTest {
        val s = store("d.preferences_pb")
        s.setCups(listOf(Cup("x", "Mine", "tea", 200)))
        s.applyPortable(PortableSettings()) // ≤ 1.3 backup: no cups field
        assertThat(s.cups().single().name).isEqualTo("Mine")
        s.applyPortable(PortableSettings(cups = listOf(CupSetting("y", "Can", "cola", 9999))))
        assertThat(s.cups().single()).isEqualTo(Cup("y", "Can", "other", DrinkCups.MAX_ML, 0))
    }
}
