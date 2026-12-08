package app.kalil.di

import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** BUG-205: a Hilt test's settings write never touches a file, so there is no `.tmp` rename for the host to break. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class TestSettingsModuleTest {
    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Test
    fun `BUG-205 Hilt tests write settings in memory - no settings file appears`() {
        hilt.inject()
        runBlocking { settings.setOnboardingDone(true) }
        assertThat(runBlocking { settings.current() }.onboardingDone).isTrue()
        val file = ApplicationProvider.getApplicationContext<android.content.Context>()
            .preferencesDataStoreFile(SettingsStore.DATASTORE_NAME)
        assertThat(file.exists()).isFalse()
        assertThat(file.parentFile?.listFiles().orEmpty().map { it.name }).doesNotContain("settings.preferences_pb.tmp")
    }
}
