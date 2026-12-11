package app.kalil.ui.med

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.ZoneProvider
import app.kalil.di.TimeModule
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * 010 T592 (FR-L32, K-27), QA F56_B2: he turned off only the „medication“ notification channel. 1.8.0 kept arming the
 * dose reminder and said nothing; the medication screen now says the reminders are off and opens that channel's
 * settings. Hebrew UI, Saturday 2026-11-07 13:00 Bangkok, invented names only.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@UninstallModules(TimeModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "iw-w411dp-h891dp-xxhdpi")
class F56MedChannelTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private val bangkok = ZoneId.of("Asia/Bangkok")

    @BindValue @JvmField
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok)

    @BindValue @JvmField
    val zone: ZoneProvider = ZoneProvider { bangkok }

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun setUp() {
        hilt.inject()
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runBlocking {
            BackupSeed.seed(db)
            module.setEnabled(true)
            repo.markIntroSeen()
            repo.saveMedication(MedDraft("תרופה לדוגמה", MedForm.PILL, MedSchedule.DAILY, null, 20 * 60, "כפי שנרשם"))
        }
    }

    private fun open() = compose.setContent {
        // 016 T734d: the area says it first (FR-MA11), with the fix.
        KalilTheme { app.kalil.ui.med.area.MedAreaHost(onBack = {}, onOpenChanges = {}) }
    }

    private fun turnOffMedChannel() {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(ModuleState.CHANNEL)
        nm.createNotificationChannel(
            NotificationChannel(ModuleState.CHANNEL, "Medication", NotificationManager.IMPORTANCE_NONE),
        )
    }

    @Test
    fun `F56_B2 FR-L32 the medication channel turned off - the screen says so and offers the fix`() {
        turnOffMedChannel()
        open()
        compose.waitUntilAtLeastOneExists(hasTestTag(app.kalil.ui.med.area.MED_NOTIF_OFF_TAG), 10_000)
        compose.onNodeWithText("ההתראות כבויות בטלפון", substring = true).assertExists()
    }

    @Test
    fun `F56_B2 channel on - no card`() {
        open()
        compose.waitUntilAtLeastOneExists(
            hasTestTag(app.kalil.ui.med.area.MED_ROWS_TAG) or hasTestTag("med_hero"),
            10_000,
        )
        compose.waitForIdle()
        compose.onNodeWithTag(app.kalil.ui.med.area.MED_NOTIF_OFF_TAG).assertDoesNotExist()
    }
}
