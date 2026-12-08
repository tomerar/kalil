package app.kalil.ui.claudemeal

import android.content.ClipData
import android.content.ClipboardManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 003 T352: copy instead of share — when the clipboard banner offers a Claude meal, and when it never does. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ClaudeClipboardViewModelTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)
    private val food = app.kalil.data.repo.FoodRepository(t.db, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /**
     * BUG-155: the view models this test makes and the DataStores it opens. A `check()` still reading Room when @After
     * closed the database threw „connection pool has been closed“ on Room's thread; kotlinx-coroutines kept it and
     * failed the next `runTest` test in the fork (UncaughtExceptionsBeforeTest — T608 J15 / F65_G4 in full runs).
     * They end here, before Main is reset and the database is closed (the QA-23 shape).
     */
    private val made = mutableListOf<ClaudeClipboardViewModel>()
    private val stores = mutableListOf<kotlinx.coroutines.CoroutineScope>()

    private fun clipboardVm(settings: SettingsStore, inbox: ClaudeMealInbox) =
        ClaudeClipboardViewModel(ctx, settings, inbox, t.dayClock, food).also { made += it }

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        stores.forEach { it.cancel() }
        Dispatchers.resetMain()
        t.close()
    }

    private val meal = "4 תפוחים — כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[{\"name\":\"תפוח\"," +
        "\"kcal\":380,\"proteinG\":2,\"carbsG\":100,\"fatG\":1,\"confidence\":0.85}]}\n```"

    private fun store(): SettingsStore {
        val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO).also { stores += it }
        return SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) {
                File(ctx.cacheDir, "clip-${System.nanoTime()}.preferences_pb")
            },
        )
    }

    private fun copy(text: String) = clipboard.setPrimaryClip(ClipData.newPlainText("Claude", text))

    private fun <T> real(block: suspend () -> T): T = runBlocking {
        withContext(Dispatchers.Default) { withTimeout(5_000) { block() } }
    }

    private fun ClaudeClipboardViewModel.settle(expectOffer: Boolean) = real {
        offer.first { (it != null) == expectOffer }
    }

    @Test
    fun `F05_G4 copied instead of shared - offered once, Import hands it to the review, no auto-save`() {
        val settings = store()
        val inbox = ClaudeMealInbox()
        val vm = clipboardVm(settings, inbox)
        copy(meal)
        vm.check()
        vm.settle(expectOffer = true)
        assertThat(vm.accept()).isTrue()
        assertThat(inbox.take()).isEqualTo(meal)
        assertThat(t.db.foodEntryDao().let { real { it.all() } }).isEmpty() // never saved by itself
        confirmImport() // he confirmed it on the review screen
        vm.check() // same clip again (Kalil came back to the front): imported → not offered again
        vm.settle(expectOffer = false)
    }

    private val fingerprint =
        (app.kalil.core.claude.ClaudeMealParser.parse(meal) as app.kalil.core.claude.ClaudeMealParse.Meal).fingerprint

    /** What Confirm on the review writes: the meal with its fingerprint on the row (G9). */
    private fun confirmImport() = real {
        food.log(
            app.kalil.data.repo.LogRequest(
                app.kalil.core.model.FoodSource.TEXT,
                listOf(
                    app.kalil.data.repo.NewItem(
                        "תפוח",
                        null,
                        380.0,
                        2.0,
                        100.0,
                        1.0,
                        app.kalil.core.model.ItemOrigin.AI,
                    ),
                ),
                fingerprint = fingerprint,
            ),
        )
    }

    @Test
    fun `SM-F-07 a meal imported by Share or Paste stops being offered on the next focus`() {
        val vm = clipboardVm(store(), ClaudeMealInbox())
        copy(meal)
        vm.check()
        vm.settle(expectOffer = true)
        confirmImport() // imported another way (Share) while the banner was up
        vm.check() // Kalil comes back to the front, same clip
        vm.settle(expectOffer = false)
    }

    @Test
    fun `SM-F-07 Import then Back without Confirm - the banner comes back on the next focus`() {
        val vm = clipboardVm(store(), ClaudeMealInbox())
        copy(meal)
        vm.check()
        vm.settle(expectOffer = true)
        assertThat(vm.accept()).isTrue()
        assertThat(vm.offer.value).isNull()
        vm.check() // back on Today, nothing was confirmed
        vm.settle(expectOffer = true)
    }

    @Test
    fun `SM-F-07 an imported meal that was undone is offered again`() {
        val vm = clipboardVm(store(), ClaudeMealInbox())
        copy(meal)
        val logged = confirmImport()
        vm.check()
        vm.settle(expectOffer = false)
        real { food.softDelete(logged.entryId) }
        vm.check()
        vm.settle(expectOffer = true)
    }

    @Test
    fun `F05_B2 No - never offered again for that meal, even when copied again later`() {
        val settings = store()
        val vm = clipboardVm(settings, ClaudeMealInbox())
        copy(meal)
        vm.check()
        vm.settle(expectOffer = true)
        vm.decline()
        // Root cause of a load-only flake: decline() stores the "no" asynchronously; wait until it is stored.
        real { while (settings.claudeDismissed().isEmpty()) kotlinx.coroutines.delay(10) }
        copy(meal) // a new clip with the same meal
        val again = clipboardVm(settings, ClaudeMealInbox())
        again.check()
        Thread.sleep(300)
        assertThat(again.offer.value).isNull()
    }

    @Test
    fun `F05_E1 not a meal, a question, an already imported meal - no banner`() {
        val settings = store()
        listOf("buy milk", "רואה חומוס. מה יש מעל?").forEach { text ->
            copy(text)
            val vm = clipboardVm(settings, ClaudeMealInbox())
            vm.check()
            Thread.sleep(300)
            assertThat(vm.offer.value).isNull()
        }
        val fp = (app.kalil.core.claude.ClaudeMealParser.parse(meal) as app.kalil.core.claude.ClaudeMealParse.Meal)
            .fingerprint
        real { settings.rememberLegacyClaudeImport(fp, t.clock.millis()) }
        copy(meal)
        val vm = clipboardVm(settings, ClaudeMealInbox())
        vm.check()
        Thread.sleep(300)
        assertThat(vm.offer.value).isNull()
    }
}
