package app.kalil.closeday

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.food.PhotoStore
import app.kalil.ui.closeday.LocalSnapNow
import app.kalil.ui.closeday.SnapNow
import app.kalil.ui.closeday.SnapShortcut
import app.kalil.ui.closeday.SnapShot
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayNotice
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** T547 (FR-E20, FR-E21, FR-E24, A-7, A-8): „צלם לאחר כך“ on Today. TestDb: Sat 2026-11-07 13:00 (lunch NOW). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F42SnapNowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() {
        // A sheet left open is a second window that keeps focus after the activity ends; Roborazzi's next capture in
        // the same JVM then draws an unfocused window without its sheet. Dismiss it before the rule closes the activity.
        runCatching {
            compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
        }
        rig.close()
    }

    /** A small JPEG where the system camera would have written it. */
    private fun cameraFile(): File = File(PhotoStore.captureDir(ctx).apply { mkdirs() }, "snap-${DayClock.newId()}.jpg")
        .also { f ->
            val b = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 120, 40)) }
            f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }

    /** The camera: what it hands back for each launch. */
    private var next: (MealSlot) -> SnapShot = { SnapShot.Taken(DayClock.newId(), it, cameraFile()) }
    private val launched = mutableListOf<MealSlot>()

    private fun show() = compose.setContent {
        CompositionLocalProvider(
            LocalSnapNow provides { onShot ->
                SnapNow { slot ->
                    launched += slot
                    onShot(next(slot))
                }
            },
        ) { rig.Today() }
    }

    /** The chip of one meal, by its TalkBack words (each NOW/MISSED meal has one), scrolled into view. */
    private fun chip(cd: String): androidx.compose.ui.test.SemanticsNodeInteraction {
        val m = androidx.compose.ui.test.hasContentDescription(cd)
        compose.eventually {
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(m)
            }.isSuccess
        }
        return compose.onNode(m)
    }

    private val lunchCd = "Snap Lunch now, details later"

    private fun pending() = rig.live().filter { it.entry.aiStatus == AiStatus.PENDING }

    private fun snapOnce(label: String) = with(rig) {
        show()
        chip(label).tap()
        compose.eventually { pending().isNotEmpty() }
    }

    @Test
    fun `F42_G1 1 tap on lunch - a PENDING photo entry, the dash, the line under the total, totals unchanged`() {
        snapOnce(lunchCd)
        assertThat(rig.taps).isEqualTo(1) // P10 budget: 1
        assertThat(launched).containsExactly(MealSlot.LUNCH)
        val e = pending().single()
        assertThat(e.entry.source).isEqualTo(FoodSource.PHOTO)
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(PhotoStore(ctx, rig.t.dayClock).file(e.entry.photoPath!!).isFile).isTrue()
        assertThat(e.items).isEmpty()
        compose.eventually { rig.vm.state.value.pendingPhotos == 1 }
        assertThat(rig.vm.state.value.energy.eatenKcal).isEqualTo(0)
        compose.scrollTo("+ 1 photo waiting")
        compose.scrollTo("Photo · 13:00")
        compose.onNodeWithText("Needs details").assertExists()
        compose.onNodeWithText("—").assertExists()
        assertThat((rig.lastUndo() as app.kalil.food.UndoEvent.Logged).snapSlot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `F42_G5 R2 a snapped lunch counts as logged - the hero and the widget stop asking about it`() {
        snapOnce(lunchCd)
        compose.eventually { rig.vm.state.value.pendingPhotos == 1 }
        val hero = rig.vm.state.value.nextAction
        assertThat(hero).isNotEqualTo(app.kalil.core.today.NextAction.SnapMeal(MealSlot.LUNCH))
        assertThat(hero).isNotEqualTo(app.kalil.core.today.NextAction.LogMissed(MealSlot.LUNCH))
        val widget = runBlocking {
            val now = rig.t.clock.millis()
            app.kalil.data.repo.ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
                app.kalil.data.entity.ProfileEntity(
                    createdAt = now,
                    updatedAt = now,
                    sex = app.kalil.core.target.Sex.MALE,
                    birthYear = 1988,
                    heightCm = 178.0,
                    activityLevel = app.kalil.core.target.ActivityLevel.LIGHT,
                    goalWeightKg = 80.0,
                    paceKgPerWeek = 0.5,
                    proteinTargetG = 140,
                ),
            )
            app.kalil.widget.WidgetData(
                rig.t.db,
                rig.food,
                app.kalil.data.repo.WaterRepository(rig.t.db.waterEntryDao(), rig.t.dayClock),
                rig.t.dayClock,
            ).snapshot()
        }
        assertThat(widget.loggedSlots).contains(MealSlot.LUNCH)
        assertThat(widget.nextAction).isNotEqualTo(app.kalil.core.today.NextAction.SnapMeal(MealSlot.LUNCH))
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F42_U1 Hebrew at 200 percent - the chip, its TalkBack words, still 1 tap`() {
        compose.mainClock.autoAdvance = true
        show()
        val he = chip("צלם את ארוחת צהריים עכשיו, פרטים אחר כך")
        he.assert(androidx.compose.ui.test.hasText("צלם לאחר כך"))
        with(rig) { he.tap() }
        compose.eventually { pending().isNotEmpty() }
        assertThat(rig.taps).isEqualTo(1)
        compose.scrollTo("+ תמונה אחת ממתינה")
    }

    @Test
    fun `F42_B1 a cancelled camera writes nothing, an unreadable file writes nothing and says so kindly`() {
        next = { SnapShot.Cancelled }
        show()
        with(rig) { chip(lunchCd).tap() }
        compose.waitForIdle()
        assertThat(rig.live()).isEmpty()
        val notices = mutableListOf<TodayNotice>()
        val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            rig.vm.notices.collect {
                notices +=
                    it
            }
        }
        val broken = File(PhotoStore.captureDir(ctx).apply { mkdirs() }, "snap-broken.jpg").apply { writeText("x") }
        next = { SnapShot.Taken("broken-1", it, broken) }
        with(rig) { chip(lunchCd).tap() }
        compose.eventually { TodayNotice.SNAP_FAILED in notices }
        assertThat(rig.live()).isEmpty()
        assertThat(broken.exists()).isFalse() // the temp file removed
        job.cancel()
    }

    @Test
    fun `F42_I1 process death with the camera open - the same entry id twice logs once`() {
        val shot = SnapShot.Taken("snap-same", MealSlot.LUNCH, cameraFile())
        rig.vm.snapNow(shot)
        compose.eventually { pending().size == 1 }
        rig.restart()
        rig.restarted!!.snapNow(shot.copy(raw = cameraFile()))
        compose.waitForIdle()
        Thread.sleep(300)
        assertThat(rig.live().count { it.entry.id == "snap-same" }).isEqualTo(1)
        assertThat(rig.live()).hasSize(1)
    }

    @Test
    fun `F42_G2 A-7 the launcher shortcut targets the running package and Today, the meal by the clock`() {
        val intent = SnapShortcut.intent(ctx)
        assertThat(intent.component!!.packageName).isEqualTo(ctx.packageName)
        assertThat(intent.component!!.className).isEqualTo(app.kalil.MainActivity::class.java.name)
        assertThat(intent.action).isEqualTo(SnapShortcut.ACTION)
        assertThat(SnapShortcut.publish(ctx)).isTrue()
        assertThat(
            androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(ctx).map { it.id },
        ).contains(SnapShortcut.ID)
        // 13:00 → lunch; 15:30 → „אחר“; 19:30 → dinner.
        assertThat(runBlocking { rig.vm.clockSlot() }).isEqualTo(MealSlot.LUNCH)
        rig.t.advance((2 * 60 + 30) * 60_000L)
        assertThat(runBlocking { rig.vm.clockSlot() }).isEqualTo(MealSlot.OTHER)
        rig.t.advance(4 * 60 * 60_000L)
        assertThat(runBlocking { rig.vm.clockSlot() }).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `no chip on an earlier day or on a logged meal`() {
        rig.log("Salad", 300.0, MealSlot.LUNCH)
        show()
        compose.waitForIdle()
        compose.eventually { !rig.vm.state.value.loading }
        // Lunch is logged; breakfast (08:00–09:30) was missed → its chip is there.
        assertThat(rig.vm.state.value.meals.first { it.slot == MealSlot.LUNCH }.state)
            .isEqualTo(app.kalil.core.today.SlotState.LOGGED)
        rig.vm.previousDay()
        compose.eventually { rig.vm.state.value.day == "2026-11-06" }
        compose.waitForIdle()
        compose.onNodeWithText("Snap for later").assertDoesNotExist()
    }

    @Test
    fun `F42_M2 handoff preview - Save for later keeps the photo as a pending entry, the same writer`() {
        val dir = tmp.newFolder()
        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
        )
        com.google.crypto.tink.aead.AeadConfig.register()
        val aead = com.google.crypto.tink.KeysetHandle
            .generateNew(com.google.crypto.tink.aead.PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(com.google.crypto.tink.RegistryConfiguration.get(), com.google.crypto.tink.Aead::class.java)
        val store = { name: String ->
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) { File(dir, name) }
        }
        val local = app.kalil.data.testLocal()
        val vm = app.kalil.ui.claudemeal.ClaudeFoodViewModel(
            ctx,
            app.kalil.data.settings.SettingsStore(store("s.preferences_pb")),
            app.kalil.claude.ClaudeMealInbox(),
            rig.t.dayClock,
            app.kalil.data.secrets.SecretStore(store("k.preferences_pb"), aead),
            local,
            app.kalil.food.HandoffPhotos(ctx, rig.t.dayClock),
            app.kalil.claude.SnapLoop(local, rig.t.dayClock),
            food = rig.food,
            photoStore = PhotoStore(ctx, rig.t.dayClock),
            undo = rig.undo,
        )
        val preview = cameraFile()
        compose.setContent {
            app.kalil.ui.theme.KalilTheme {
                app.kalil.ui.claudemeal.HandoffPreview(
                    image = null,
                    notInstalled = false,
                    onSend = {},
                    onNotNow = {},
                    onCopy = {},
                    onSaveLater = { vm.saveForLater(preview) },
                )
            }
        }
        compose.onNodeWithText("Send to Claude").assertExists()
        with(rig) { compose.onNodeWithText("Save for later").tap() }
        compose.eventually { pending().size == 1 }
        assertThat(pending().single().entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        compose.eventually { rig.lastUndo() != null }
        assertThat((rig.lastUndo() as app.kalil.food.UndoEvent.Logged).snapSlot).isEqualTo(MealSlot.LUNCH)
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }
}
