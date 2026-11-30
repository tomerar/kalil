package app.kalil.claude

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.PasteHint
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowClipboardManager

/** The clipboard, counting every read of the clip itself (A-22: the highlight may read the description only). */
@Implements(ClipboardManager::class)
class CountingClipboard : ShadowClipboardManager() {
    @Implementation
    override fun getPrimaryClip(): ClipData? {
        reads++
        return super.getPrimaryClip()
    }

    companion object {
        var reads = 0
    }
}

/**
 * 007 F39 G2 (review R10, A-22): the real [AndroidClipSource] on Robolectric's ClipboardManager — it reads
 * `primaryClipDescription` only (never `getPrimaryClip`), and passes on its mime type, the sensitive flag and the
 * description's own timestamp.
 */
@RunWith(AndroidJUnit4::class)
@Config(shadows = [CountingClipboard::class])
class AndroidClipSourceTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val cm = ctx.getSystemService(ClipboardManager::class.java)

    @Before fun reset() {
        CountingClipboard.reads = 0
    }

    /** A clip copied at [at] (the system stamps it; the stamp is hidden API, set here as the system would). */
    private fun copy(
        text: String,
        at: Long,
        mime: String = ClipDescription.MIMETYPE_TEXT_PLAIN,
        sensitive: Boolean = false,
    ) {
        val clip = ClipData("Claude", arrayOf(mime), ClipData.Item(text))
        if (sensitive) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }
        cm.setPrimaryClip(clip)
        // the copy time, as the system stamps it (hidden API; the stored description is the one the source reads)
        val stored = checkNotNull(cm.primaryClipDescription)
        stored.javaClass.getMethod("setTimestamp", Long::class.javaPrimitiveType).invoke(stored, at)
    }

    @Test
    fun `F39_G2 the real clip source reads the description only - text, not sensitive, its timestamp`() {
        copy("```kalil\n{}\n```", at = 1_794_000_000_000)
        val d = AndroidClipSource(ctx).description()
        assertThat(d).isEqualTo(PasteHint.Clip(true, false, 1_794_000_000_000))
        assertThat(CountingClipboard.reads).isEqualTo(0) // the clip itself is never read
        cm.primaryClip // the counter works: a real read is counted
        assertThat(CountingClipboard.reads).isEqualTo(1)
    }

    @Test
    fun `F39_G2 a sensitive clip, a non-text clip and an empty clipboard - passed on as such, still no read`() {
        copy("1234", at = 5, sensitive = true)
        assertThat(AndroidClipSource(ctx).description()!!.sensitive).isTrue()
        copy("x", at = 5, mime = "image/png")
        assertThat(AndroidClipSource(ctx).description()!!.hasText).isFalse()
        copy("x", at = 0)
        assertThat(AndroidClipSource(ctx).description()!!.copiedAt).isNull() // no stamp = never "after the open"
        cm.clearPrimaryClip()
        assertThat(AndroidClipSource(ctx).description()).isNull()
        assertThat(CountingClipboard.reads).isEqualTo(0)
    }
}
