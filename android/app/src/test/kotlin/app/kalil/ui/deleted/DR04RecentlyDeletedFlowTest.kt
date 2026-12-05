package app.kalil.ui.deleted

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.toFoodTab
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** DR-04: a deleted meal comes back from Recently deleted (Today's menu) and is on Today again. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class DR04RecentlyDeletedFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var food: FoodRepository

    @Inject lateinit var dayClock: DayClock

    @Before fun inject() = hilt.inject()

    @Test
    fun `DR04 tap restore and the meal is back on Today`() {
        val id = runBlocking {
            food.log(
                FoodSource.MANUAL,
                listOf(NewItem("Lentil soup", 350.0, 280.0, 16.0, 40.0, 5.0, ItemOrigin.MANUAL)),
            ).also { food.softDelete(it) }
        }
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }

        compose.waitUntilAtLeastOneExists(hasContentDescription("Settings and life mode"), timeoutMillis = 10_000)
        compose.onNodeWithContentDescription("Settings and life mode").performClick()
        compose.onNodeWithText("Recently deleted").performClick()
        // 011 T605: the change bar also names the soup ("Deleted: …"): wait for the screen's own Restore.
        compose.waitUntilAtLeastOneExists(
            hasContentDescription("Restore Lentil soup", substring = true),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithContentDescription("Restore Lentil soup", substring = true).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Restored", substring = true), timeoutMillis = 10_000)
        assertThat(runBlocking { food.get(id)!!.entry.deletedAt }).isNull()
        compose.onNodeWithText("Nothing here").assertExists()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.toFoodTab() // 011 T611: the day's meals live in Food
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), timeoutMillis = 10_000)
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lentil soup"))
            }.isSuccess
        }
        compose.onNodeWithText("Lentil soup").assertExists()
        assertThat(runBlocking { food.observeDay(dayClock.today()).first().map { it.entry.id } }).containsExactly(id)
    }

    @Test
    fun `DR04 empty state is supportive`() {
        compose.setContent {
            KalilTheme { RecentlyDeletedScreen(RecentlyDeletedUiState(loading = false), onBack = {}, onRestore = {}) }
        }
        compose.onNodeWithText("Nothing here").assertExists()
        compose.onNodeWithText("Anything you delete stays here for 30 days", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `DR04 in Hebrew the row reads naturally`() {
        var restored: DeletedRow? = null
        val row = DeletedRow(DeletedKind.WATER, "w1", "2026-11-07", 1L, ml = 250)
        compose.setContent {
            KalilTheme {
                RecentlyDeletedScreen(
                    RecentlyDeletedUiState(false, listOf(row)),
                    onBack = {},
                    onRestore = { restored = it },
                )
            }
        }
        compose.onNodeWithText("מים", substring = true).assertExists()
        compose.onNodeWithText("שחזר").performClick()
        assertThat(restored).isEqualTo(row)
    }
}
