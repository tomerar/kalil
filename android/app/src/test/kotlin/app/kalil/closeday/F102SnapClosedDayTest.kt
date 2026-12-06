package app.kalil.closeday

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayClock
import app.kalil.food.PhotoStore
import app.kalil.ui.closeday.SnapShot
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

/**
 * F1-02 (H2-1, S1): „שמור לאחר כך“ and „צלם לאחר כך“ on a closed day. The photo leaves `cache/capture/` only once its
 * entry is written: „ביטול“ leaves it where it came from (the preview stays open with it), „פתח והוסף“ writes exactly
 * one entry with that photo. TestDb: Sat 2026-11-07 13:00 (lunch NOW).
 */
@RunWith(AndroidJUnit4::class)
class F102SnapClosedDayTest {
    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val asks get() = rig.food.changes.dayLockAsks

    @After fun close() {
        scope.cancel()
        rig.close()
    }

    private fun cameraFile(): File = File(PhotoStore.captureDir(ctx).apply { mkdirs() }, "snap-${DayClock.newId()}.jpg")
        .also { f ->
            val b = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 120, 40)) }
            f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }

    private fun closeToday() = runBlocking { rig.days.setState("2026-11-07", DayStateKind.COMPLETE) }

    private fun pending() = rig.live().filter { it.entry.aiStatus == AiStatus.PENDING }

    private fun until(check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!check()) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < end) { "condition still false after 10000 ms" }
            Thread.sleep(20)
        }
    }

    /** „פתח והוסף“, as DayLockViewModel runs it (off the test's main thread, which the view models use). */
    private fun answer() {
        val ask = asks.take()!!
        runBlocking { rig.days.reopen(ask.day) }
        scope.launch { ask.then() }
    }

    private fun claudeFood(): app.kalil.ui.claudemeal.ClaudeFoodViewModel {
        val dir = tmp.newFolder()
        com.google.crypto.tink.aead.AeadConfig.register()
        val aead = com.google.crypto.tink.KeysetHandle
            .generateNew(com.google.crypto.tink.aead.PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(com.google.crypto.tink.RegistryConfiguration.get(), com.google.crypto.tink.Aead::class.java)
        val store = { name: String ->
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) { File(dir, name) }
        }
        val local = app.kalil.data.testLocal()
        return app.kalil.ui.claudemeal.ClaudeFoodViewModel(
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
    }

    @Test
    fun `F1-02 Save for later on a closed day - Cancel keeps photo and preview, Reopen and add saves it once`() {
        closeToday()
        val vm = claudeFood()
        val preview = cameraFile()
        var closed = 0
        vm.saveForLater(preview) { closed++ }
        until { asks.ask.value != null }
        asks.cancel()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertThat(pending()).isEmpty()
        assertThat(preview.isFile).isTrue() // the photo stays where it came from
        assertThat(closed).isEqualTo(0) // the preview stays open with it: Save for later again is the retry

        vm.saveForLater(preview) { closed++ }
        until { asks.ask.value != null }
        answer()
        until { pending().size == 1 }
        val e = pending().single()
        assertThat(PhotoStore(ctx, rig.t.dayClock).file(e.entry.photoPath!!)!!.isFile).isTrue()
        until { closed == 1 }
        assertThat(preview.exists()).isFalse() // moved into the photo store only now
    }

    @Test
    fun `F1-02 a snap-later shot on a closed day - Cancel keeps the shot, Reopen and add logs it once`() {
        closeToday()
        val raw = cameraFile()
        val shot = SnapShot.Taken(DayClock.newId(), MealSlot.LUNCH, raw)
        rig.vm.snapNow(shot)
        until { asks.ask.value != null }
        asks.cancel()
        assertThat(raw.isFile).isTrue()
        assertThat(pending()).isEmpty()

        rig.vm.snapNow(shot) // the same shot again (its id), e.g. from the retry
        until { asks.ask.value != null }
        answer()
        until { pending().size == 1 }
        assertThat(pending().single().entry.id).isEqualTo(shot.entryId)
        assertThat(PhotoStore(ctx, rig.t.dayClock).file(pending().single().entry.photoPath!!)!!.isFile).isTrue()
        assertThat(raw.exists()).isFalse()
    }
}
