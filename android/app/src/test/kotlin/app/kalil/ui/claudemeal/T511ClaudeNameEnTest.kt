package app.kalil.ui.claudemeal

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.food.search.SearchFood
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.MyFoods
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemAmount
import app.kalil.ui.add.ReviewItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

/** 006 T511 D6-02 (FR-B08, A-14): Claude's English name reaches the library as an alias. */
@RunWith(AndroidJUnit4::class)
class T511ClaudeNameEnTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { block() } }

    private val soup = "מרק של אמא.\n\n```kalil\n" +
        "{\"kalil\":\"meal\",\"v\":1,\"ref\":\"soup-a1b2c3\",\"slot\":null,\"time\":null," +
        "\"items\":[{\"name\":\"מרק של אמא\"," +
        "\"nameEn\":\"Mom's soup\",\"qty\":1,\"unit\":\"serving\",\"grams\":350,\"kcal\":210,\"proteinG\":9," +
        "\"carbsG\":28,\"fatG\":7,\"confidence\":0.7}],\"hiddenFatLikely\":false,\"notes\":\"\"}\n```"

    @Test
    fun `T511 D6-02 a Claude import with nameEn Mom's soup - the learned row has it as an alias, search finds soup`() =
        runTest {
            val settings = SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(ctx.cacheDir, "t511-${System.nanoTime()}.preferences_pb")
                },
            )
            val vm = ClaudeMealViewModel(
                SavedStateHandle(),
                ClaudeMealInbox().apply { put(soup) },
                food,
                settings,
                t.dayClock,
                UndoEvents(),
                app.kalil.claude.testSnapLoop(),
            )
            real { vm.state.first { !it.loading } }
            vm.confirm("Oil")
            real { vm.state.first { it.review.done } }
            val row = t.db.libraryFoodDao().all().single { it.deletedAt == null }
            assertThat(row.name).isEqualTo("מרק של אמא")
            assertThat(MyFoods.aliases(row.aliasesJson)).contains("Mom's soup")
            val index = FoodSearch(listOf(SearchFood(row.id, row.name, MyFoods.aliases(row.aliasesJson))), emptyList())
            assertThat(index.search("soup", 0).yours).containsExactly(row.id)
        }

    @Test
    fun `T511 D6-02 the English name survives the saved review form (process death), old forms read as none`() {
        val item = ReviewItem(
            app.kalil.core.food.NutritionItem("מרק", 350.0, 210.0, 9.0, 28.0, 7.0, 0.7),
            lowConfidence = false,
            matchedLibraryId = null,
            amount = ItemAmount(1.0, "serving"),
            nameEn = "Mom's soup",
        )
        assertThat(SavedItem.of(item).toReview().nameEn).isEqualTo("Mom's soup")
        val old = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString<SavedItem>(
            "{\"name\":\"מרק\",\"grams\":null,\"kcal\":1,\"proteinG\":0,\"carbsG\":0,\"fatG\":0,\"confidence\":null," +
                "\"lowConfidence\":false,\"matchedLibraryId\":null,\"qty\":null,\"unit\":null}",
        )
        assertThat(old.nameEn).isNull()
    }
}
