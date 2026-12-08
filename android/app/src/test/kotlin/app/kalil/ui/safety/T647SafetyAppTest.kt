package app.kalil.ui.safety

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.MainActivity
import app.kalil.backup.BackupSeed
import app.kalil.core.target.SafetyAnswer
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.clickWhenStill
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 013 SC-C4 (A-12, A-32, F75 I1/S1) in the real app: an existing user's home card opens the check; with answers and an
 * offer ticked, the activity's saved-instance Bundle holds no answer; a process death (every view model gone, the
 * activity rebuilt from that Bundle) brings the check back empty; „המשך“ then leaves it, the card is gone and the
 * profile is untouched.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T647SafetyAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var local: DeviceLocalStore

    @get:Rule(order = 1)
    val existingUser = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                BackupSeed.seed(db) // a profile from before 1.9.3: 92.4 kg, protein 140
                local.markWhatMovedDone() // one card at a time: the „מה זז“ card is not in the way
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), WAIT_MS)

    private fun tap(text: String) =
        compose.onNodeWithText(text).apply { runCatching { performScrollTo() } }.clickWhenStill()

    /** The Bundle Android would keep across a process death, as text (its parcel in UTF-16 and UTF-8, and walked). */
    private fun savedState(): String {
        var text = ""
        compose.activityRule.scenario.onActivity { activity ->
            val bundle = Bundle()
            InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(activity, bundle)
            val parcel = Parcel.obtain()
            try {
                bundle.writeToParcel(parcel, 0)
                val bytes = parcel.marshall()
                text = listOf(
                    String(bytes, Charsets.UTF_16LE),
                    String(bytes.copyOfRange(1, bytes.size), Charsets.UTF_16LE),
                    String(bytes, Charsets.UTF_8),
                    walk(bundle),
                ).joinToString("\n")
            } finally {
                parcel.recycle()
            }
        }
        // Saving state marks the activity CREATED (as on a real stop); bring it back to the front.
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertThat(text).contains("android:viewHierarchyState") // the search reads the real Bundle
        return text
    }

    private fun walk(value: Any?): String = when (value) {
        is Bundle -> value.keySet().joinToString("\n") { key ->
            "$key=${walk(@Suppress("DEPRECATION") value.get(key))}"
        }
        is Iterable<*> -> value.joinToString(",") { walk(it) }
        is Array<*> -> value.joinToString(",") { walk(it) }
        is android.util.SparseArray<*> -> (0 until value.size()).joinToString(",") { walk(value.valueAt(it)) }
        else -> value.toString()
    }

    private fun assertNoAnswer(where: String, text: String) {
        val labels = listOf(
            "Pregnant or trying",
            "Breastfeeding",
            "An eating disorder",
            "Insulin",
            "Kidney disease",
            "Change protein target",
            "Adjust pace and floor",
        )
        (SafetyAnswer.entries.map { it.name } + labels + "SafetyAnswer").forEach {
            assertWithMessage("$where holds „$it“").that(text.contains(it, ignoreCase = true)).isFalse()
        }
    }

    @Test
    fun `F75_E3 SCC4_bundle F75_I1 the home card, no answer in the Bundle, a process death restarts the check clean`() {
        val before = runBlocking { db.profileDao().get() }
        waitFor("A 30-second safety check for your target") // DS-7
        compose.onNode(hasTestTag(SAFETY_CARD_TAG)).clickWhenStill() // BUG-154: home still filling in
        waitFor("Does any of these apply to you?")
        compose.onNodeWithText("None of these").assertIsOn() // the default
        tap("Kidney disease")
        tap("Breastfeeding")
        compose.onNodeWithText("Kidney disease").assertIsOn()
        compose.onNodeWithText("None of these").assertIsOff()
        assertNoAnswer("Bundle on the question", savedState())

        tap("Continue")
        waitFor("Change protein target to 75 g") // 0.8 × 92.4 kg
        tap("Change protein target to 75 g")
        // before → after, nothing written yet
        compose.waitUntilAtLeastOneExists(hasTestTag(SAFETY_CHANGES_TAG), WAIT_MS)
        compose.waitUntilAtLeastOneExists(
            hasText("140", substring = true) and hasText("75 g", substring = true),
            WAIT_MS,
        )
        assertNoAnswer("Bundle on the offers", savedState())
        assertThat(runBlocking { db.profileDao().get() }).isEqualTo(before)

        // Process death: the saved state survives, no view model does.
        compose.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        compose.activityRule.scenario.recreate()
        waitFor("Does any of these apply to you?")
        compose.onNodeWithText("None of these").assertIsOn()
        compose.onNodeWithText("Kidney disease").assertIsOff()
        assertNoAnswer("Bundle after the restart", savedState())

        tap("Continue") // none of these → straight back home
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasText("Does any of these apply to you?")).fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(WAIT_MS) { runBlocking { local.safetyCheckDone() } }
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasTestTag(SAFETY_CARD_TAG)).fetchSemanticsNodes()).isEmpty()
        assertThat(runBlocking { db.profileDao().get() }).isEqualTo(before)
    }

    @Test
    fun `A-32 the card's ✕ puts it away for good`() {
        waitFor("A 30-second safety check for your target") // DS-7
        compose.onNode(hasContentDescription("Dismiss") and hasAnyAncestor(hasTestTag(SAFETY_CARD_TAG)))
            .clickWhenStill() // BUG-154: a lost ✕ while home still filled in
        compose.waitUntil(WAIT_MS) { runBlocking { local.safetyCheckDone() } }
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasTestTag(SAFETY_CARD_TAG)).fetchSemanticsNodes().isEmpty() }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasTestTag(SAFETY_CARD_TAG)).fetchSemanticsNodes()).isEmpty()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
