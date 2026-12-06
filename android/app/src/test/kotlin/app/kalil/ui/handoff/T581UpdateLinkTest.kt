package app.kalil.ui.handoff

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeApp
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T581 (FR-L02, A-15): every in-app "update Kalil" link opens the one place that always has the newest public APK —
 * the Latest release page (notes + kalil.apk + SHA-256) — from ONE constant.
 */
@RunWith(AndroidJUnit4::class)
class T581UpdateLinkTest {
    @Test
    fun `F57_G2 F13_U1 T581 the update link is the Latest release page of the public repo`() {
        assertThat(SystemIntents.UPDATE_URL).isEqualTo("https://github.com/tomerar/kalil/releases/latest")
    }

    @Test
    fun `T581 the Claude screen and the backup and restore screens use the same constant`() {
        assertThat(ClaudeApp.UPDATE_URL).isSameInstanceAs(SystemIntents.UPDATE_URL)
        assertThat(SystemIntents.updateKalil().map { it.data.toString() }).containsExactly(SystemIntents.UPDATE_URL)
    }
}
