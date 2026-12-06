package app.kalil.qa

import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.core.model.Language
import app.kalil.data.repo.ProfileRepository
import app.kalil.i18n.AppLanguage
import app.kalil.med.MedicationRepository
import app.kalil.med.testModuleState
import app.kalil.ui.settings.LanguageViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * F12 I1 (added 1.9.1 finish): the process dies right after he switches the language in Settings — the choice is
 * saved before the switch (profile.language, in the backup and the Claude export), and Android keeps the app locale
 * across the restart (AppCompat's autoStoreLocales below API 33; the system's per-app language from 33).
 */
@RunWith(AndroidJUnit4::class)
class F12LanguageRestartTest : FlowTest() {
    @Test
    fun `F12_I1 process death right after switching to Hebrew - saved first, kept across the restart`() {
        runBlocking { BackupSeed.seed(t.db) }
        val profiles = ProfileRepository(t.db.profileDao(), t.dayClock)
        runBlocking { profiles.save(profiles.get()!!.copy(language = Language.EN)) }
        AppLanguage.apply(AppLanguage.ENGLISH)
        val vm = LanguageViewModel(profiles, testModuleState(ctx, t), MedicationRepository(t.db, t.dayClock))
        vm.choose(AppLanguage.HEBREW) // Settings › Language › עברית
        val deadline = System.currentTimeMillis() + WAIT_MS
        while (AppLanguage.lastApplied != AppLanguage.HEBREW) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < deadline) { "the language was never applied" }
            Thread.sleep(POLL_MS)
        }
        // The process dies here: what a fresh start reads.
        val restarted = ProfileRepository(t.db.profileDao(), t.dayClock)
        assertThat(runBlocking { restarted.get() }!!.language).isEqualTo(Language.HE)
        val backup = runBlocking { BackupSerializer(t.db, t.clock, "1.9.1", "d").export() }
        assertThat(backup).contains("\"language\":\"HE\"")
        // The app locale itself survives the restart: stored by AppCompat on API < 33.
        val holder = ctx.packageManager.getServiceInfo(
            ComponentName(ctx, "androidx.appcompat.app.AppLocalesMetadataHolderService"),
            PackageManager.GET_META_DATA or PackageManager.MATCH_DISABLED_COMPONENTS,
        )
        assertThat(holder.metaData.getBoolean("autoStoreLocales")).isTrue()
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val POLL_MS = 20L
    }
}
