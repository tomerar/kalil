package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 review R3 (found while fixing it): the running change's group never outlives the change on the caller's thread —
 * an Undo event built after a change (or by an unrelated action) must not carry a stale group, whose Undo would revert
 * the wrong change.
 */
@RunWith(AndroidJUnit4::class)
class CurrentGroupLeakTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @After fun close() = t.close()

    @Test
    fun `runBlocking leaves no group behind`() {
        runBlocking { food.log(FoodSource.MANUAL, listOf(rice)) }
        assertThat(ChangeWriter.currentGroupId()).isNull()
    }

    @Test
    fun `an unconfined main scope leaves no group behind`() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            var inside: String? = "unset"
            val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.Main)
            val job = scope.launch {
                food.log(FoodSource.MANUAL, listOf(rice))
                inside = ChangeWriter.currentGroupId()
            }
            runBlocking { job.join() }
            assertThat(inside).isNull()
            assertThat(ChangeWriter.currentGroupId()).isNull()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
