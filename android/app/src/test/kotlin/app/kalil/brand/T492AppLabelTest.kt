package app.kalil.brand

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * T492 (D-65): the alpha (debug, `app.kalil.dev`) and the daily app never look alike on the home screen.
 * Unit tests run on the merged **debug** manifest, so the alpha's label and slate background are checked here; the
 * beta's merged manifest is checked by `scripts/release_smoke.py` (label = `@string/app_name`).
 */
@RunWith(AndroidJUnit4::class)
class T492AppLabelTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `T492 the alpha's home-screen name is Kalil (alpha), not the daily app's`() {
        assertThat(ctx.applicationInfo.labelRes).isEqualTo(R.string.app_name_alpha)
        assertThat(ctx.applicationInfo.loadLabel(ctx.packageManager).toString()).isEqualTo("Kalil (alpha)")
    }

    @Test
    fun `T492 the alpha's icon sits on slate, the daily app's on brand green`() {
        assertThat(ContextCompat.getColor(ctx, R.color.kalil_launcher_background)).isEqualTo(0xFF3E4C47.toInt())
        val main = File("src/main/res/values/colors.xml").readText()
        assertThat(main).contains("""<color name="kalil_launcher_background">#2F8F6B</color>""")
    }

    @Test
    fun `T492 the beta and release builds use the plain app name, and the themed icon has its own monochrome layer`() {
        val gradle = File("build.gradle.kts").readText()
        assertThat(gradle).contains("""manifestPlaceholders["appLabel"] = "@string/app_name"""")
        // Only test builds (debug, benchmark) override it — never release (the beta is a release build).
        assertThat(Regex("""appLabel"\] = "@string/app_name_alpha"""").findAll(gradle).count()).isEqualTo(2)
        val icon = File("src/main/res/mipmap-anydpi/ic_launcher.xml").readText()
        assertThat(icon).contains("@drawable/ic_launcher_monochrome")
    }
}
