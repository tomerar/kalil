package app.kalil.ui.today

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T613 (FR-H60, A-16, ux §11): „מסך „היום“ התחדש“ shows once whenever the data is from before 1.9 — an in-place
 * update or a restore — and never on an empty fresh install (onboarding's own writes don't count). „הבנתי“ ends it;
 * „הראה לי“ walks three tips (cards → the Food tab → the change bar) and then ends it.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T613WhatMovedTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val local by lazy { DeviceLocalStore(tmp.newFolder()) }
    private val source by lazy { WhatMovedSource(t.db, local, t.dayClock) }
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val day = 24 * 60 * 60_000L

    @After fun close() = t.close()

    /** A 1.8 weigh-in, written straight to the table (no journal), a month ago. */
    private fun oldWeight(at: Long = t.clock.millis() - 30 * day) = runBlocking {
        t.db.weightEntryDao().upsert(WeightEntryEntity("w-old", at, at, null, "2026-10-08", 92.0))
    }

    private fun logNow() = runBlocking {
        val rice = NewItem("Rice", 100.0, 130.0, 3.0, 28.0, 0.5, ItemOrigin.MANUAL)
        food.log(FoodSource.MANUAL, listOf(rice), MealSlot.LUNCH)
    }

    private fun shows() = runBlocking { source.shouldShow() }

    @Test
    fun `F65_R1 F13_R1 A-16 an in-place update with 1_8 data shows it once - Got it ends it for good`() {
        oldWeight()
        assertThat(shows()).isTrue()
        assertThat(shows()).isTrue() // until he answers
        runBlocking { source.done() }
        assertThat(shows()).isFalse()
        assertThat(WhatMovedSource(t.db, local, t.dayClock).let { runBlocking { it.shouldShow() } }).isFalse()
    }

    @Test
    fun `R5 the check runs off the main thread - a database that forbids main-thread queries still shows it`() {
        val strict = androidx.room.Room.inMemoryDatabaseBuilder(ctx, app.kalil.data.KalilDatabase::class.java).build()
        try {
            val at = t.clock.millis() - 30 * day
            runBlocking { strict.weightEntryDao().upsert(WeightEntryEntity("w-old", at, at, null, "2026-10-08", 92.0)) }
            assertThat(runBlocking { WhatMovedSource(strict, local, t.dayClock).shouldShow() }).isTrue()
        } finally {
            strict.close()
        }
    }

    @Test
    fun `A-16 an empty fresh install never sees it - its own journaled writes and later days never count`() {
        logNow() // onboarding / first day: journaled
        assertThat(shows()).isFalse()
        // 40 days later the first days' journal is pruned: still nothing to relearn.
        t.advance(40 * day)
        runBlocking { t.db.openHelper.writableDatabase.execSQL("DELETE FROM change_journal") }
        logNow()
        assertThat(shows()).isFalse()
    }

    @Test
    fun `A-16 a restore of older data on a fresh install shows it`() {
        assertThat(shows()).isFalse() // first open: empty
        t.advance(60_000)
        oldWeight(t.clock.millis() - 300 * day) // the restore brings rows from before 1.9…
        runBlocking { local.markJournalReset(t.clock.millis()) } // …and empties the journal (A-23)
        assertThat(shows()).isTrue()
    }

    @Test
    fun `F65_U2 FR-H60 the card - Got it, and Show me walks the three tips in his language`() {
        var done = 0
        compose.setContent { KalilTheme { WhatMovedCard(onDone = { done++ }) } }
        compose.onNodeWithText(ctx.getString(R.string.moved_title)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.moved_body)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.moved_show)).performClick()
        compose.onNodeWithText(ctx.getString(R.string.coach_1)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(ctx.getString(R.string.coach_2)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(ctx.getString(R.string.coach_3)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.coach_done)).performClick()
        compose.eventually { done == 1 }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FR-H60 Hebrew copy`() {
        var done = 0
        compose.setContent { KalilTheme { WhatMovedCard(onDone = { done++ }) } }
        compose.onNodeWithText("מסך „היום“ התחדש").assertExists()
        compose.onNodeWithText("הבנתי").performClick()
        compose.eventually { done == 1 }
    }
}
