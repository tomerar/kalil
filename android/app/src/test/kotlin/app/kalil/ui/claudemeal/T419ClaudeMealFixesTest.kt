package app.kalil.ui.claudemeal

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.data.TestDb
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** T419 fixes A, CR-10: a water-only Claude block with two glasses, one of which he already logged by hand. */
@RunWith(AndroidJUnit4::class)
class T419ClaudeMealFixesTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun TestScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(ctx.cacheDir, "t419a-${System.nanoTime()}.preferences_pb")
        },
    )

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { block() } }

    private suspend fun dayMl() = t.db.waterEntryDao().observeTotal("2026-11-07").first()

    private fun glass(ml: Int) = "{\"name\":\"כוס מים\",\"qty\":1,\"unit\":\"cup\",\"drink\":\"water\",\"ml\":$ml," +
        "\"kcal\":0,\"proteinG\":0,\"carbsG\":0,\"fatG\":0,\"confidence\":0.9}"

    @Test
    fun `CR-10 two glasses of water, one already logged by hand - that one is linked, the other is logged`() =
        runTest {
            food.logDrink(DrinkRequest("water", 300, "Water")) as DrinkOutcome.Logged
            val block = "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"ref\":\"water-k2k2k2\",\"items\":[" +
                glass(300) + "," + glass(200) + "]}\n```"
            val vm = ClaudeMealViewModel(
                SavedStateHandle(),
                ClaudeMealInbox().apply { put(block) },
                food,
                settings(),
                t.dayClock,
                undo,
                app.kalil.claude.testSnapLoop(),
            )
            real { vm.state.first { !it.loading } }
            assertThat(vm.state.value.waterOnly).isTrue()
            assertThat(vm.state.value.drinkLinks.keys).containsExactly("water")
            vm.confirm("Oil")
            real { vm.state.first { it.review.done } }
            assertThat(dayMl()).isEqualTo(500) // 300 he logged (linked) + the second glass, never dropped
            assertThat(t.db.waterEntryDao().all().filter { it.deletedAt == null }).hasSize(2)
        }
}
