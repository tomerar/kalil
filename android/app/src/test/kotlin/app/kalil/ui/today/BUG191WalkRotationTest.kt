package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.components.KalilScaffold
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** BUG-191 (acceptance #17, H-6; F78 interruption): a rotation mid-walk keeps the walk on its step. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BUG191WalkRotationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun s(id: Int) = compose.activity.getString(id)

    @Test
    fun `BUG-191 the walk stays on step 2 after a rotation`() {
        val tester = StateRestorationTester(compose)
        var walk: WalkState? = null
        tester.setContent {
            KalilTheme {
                // The app's frame keeps its own walk (no walk passed in, as in KalilApp).
                KalilScaffold(selected = TopLevelDestination.TODAY, onSelect = {}) { padding ->
                    walk = LocalWalk.current
                    Box(Modifier.padding(padding)) {
                        Button(onClick = {}, modifier = Modifier.height(64.dp).then(walkAnchor(WalkAnchor.FOOD_PART))) {
                            Text("Food part")
                        }
                    }
                }
            }
        }
        compose.runOnIdle { walk!!.start() }
        compose.onNodeWithText(s(R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(s(R.string.coach_2)).assertExists()
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(s(R.string.coach_2)).assertExists()
        assertThat(compose.runOnIdle { walk!!.step }).isEqualTo(2)
    }
}
