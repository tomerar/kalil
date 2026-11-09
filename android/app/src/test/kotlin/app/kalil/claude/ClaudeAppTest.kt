package app.kalil.claude

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** 003 T353: "Snap in Claude" never dead-ends — Claude, else its Play Store page. */
@RunWith(AndroidJUnit4::class)
class ClaudeAppTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun `F20_B1 Claude isn't installed - its Play Store page opens`() {
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).addResolveInfoForIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ClaudeApp.PACKAGE}")),
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = "com.android.vending"
                    name = "Store"
                }
            },
        )
        assertThat(ClaudeApp.installed(app)).isFalse()
        assertThat(ClaudeApp.open(app)).isTrue()
        assertThat(shadowOf(app).nextStartedActivity.data.toString())
            .isEqualTo("market://details?id=com.anthropic.claude")
    }
}
