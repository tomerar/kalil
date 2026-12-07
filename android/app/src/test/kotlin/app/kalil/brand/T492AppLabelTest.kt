package app.kalil.brand

import android.content.Context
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
    fun `F71_M1 T492 the alpha's home-screen name is Kalil (alpha), not the daily app's`() {
        assertThat(ctx.applicationInfo.labelRes).isEqualTo(R.string.app_name_alpha)
        assertThat(ctx.applicationInfo.loadLabel(ctx.packageManager).toString()).isEqualTo("Kalil (alpha)")
    }

    @Test
    fun `F71_M1 T492 the alpha's icon sits on slate, the daily app's on the ink gradient`() {
        // 013 FR-B01 (D-99): the colour layer became per-density WebP gradients (T641); the alpha keeps the slate.
        val pkg = ctx.packageName
        val bg = ctx.resources.getIdentifier("ic_launcher_background", "mipmap", pkg)
        assertThat(bg).isNotEqualTo(0)
        val alpha = File("src/debug/res/mipmap-xxxhdpi/ic_launcher_background.webp").readBytes()
        val main = File("src/main/res/mipmap-xxxhdpi/ic_launcher_background.webp").readBytes()
        assertThat(alpha.contentEquals(main)).isFalse()
    }

    @Test
    fun `F71_B1 T492 beta and release use the plain app name, the themed icon has its own monochrome layer`() {
        val gradle = File("build.gradle.kts").readText()
        assertThat(gradle).contains("""manifestPlaceholders["appLabel"] = "@string/app_name"""")
        // Only test builds (debug, benchmark) override it — never release (the beta is a release build).
        assertThat(Regex("""appLabel"\] = "@string/app_name_alpha"""").findAll(gradle).count()).isEqualTo(2)
        val icon = File("src/main/res/mipmap-anydpi/ic_launcher.xml").readText()
        assertThat(icon).contains("@mipmap/ic_launcher_monochrome")
    }
}
