package app.kalil.claude

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeHandoff.Outcome
import app.kalil.clearFileProviderCache
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

/** 005 T470 (FR-P01, A-8, A-9, D-64): one photo and the instructions to Claude in one share, with ordered fallbacks. */
@RunWith(AndroidJUnit4::class)
class ClaudeHandoffTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val bundled = app.assets.open(ClaudeInstructions.ASSET).bufferedReader().use { it.readText() }

    @org.junit.Before
    @org.junit.After
    fun freshFileProvider() = clearFileProviderCache()

    private fun photo(name: String = "handoff-test.jpg"): Uri {
        val file = File(File(app.cacheDir, "capture").apply { mkdirs() }, name).apply { writeBytes(byteArrayOf(1, 2)) }
        return ClaudeHandoff.uriFor(app, file)
    }

    /** A-9 with a fake Android: what is installed, what resolves, which starts work. */
    private class FakeLauncher(
        val installed: Boolean = true,
        val resolves: Boolean = true,
        val directStarts: Boolean = true,
        val chooserStarts: Boolean = true,
        val store: Boolean = true,
    ) : ClaudeHandoff.Launcher {
        val started = mutableListOf<Intent>()
        var storeOpened = false

        override fun installed() = installed

        override fun resolves(intent: Intent) = resolves

        override fun start(intent: Intent): Boolean {
            val chooser = intent.action == Intent.ACTION_CHOOSER
            val ok = if (chooser) chooserStarts else directStarts
            if (ok) started += intent
            return ok
        }

        override fun openStore(): Boolean = store.also { storeOpened = it }
    }

    private fun Intent.target(): Intent =
        @Suppress("DEPRECATION")
        getParcelableExtra(Intent.EXTRA_INTENT)!!

    @Test
    fun `T470 F30_G1 the share - jpeg, Claude's package, a content uri, the instructions, ClipData, the grant`() {
        val uri = photo()
        val intent = ClaudeHandoff.direct(ClaudeHandoff.build(uri, ClaudeInstructions.text(app)))
        assertThat(intent.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(intent.type).isEqualTo("image/jpeg")
        assertThat(intent.`package`).isEqualTo("com.anthropic.claude")
        @Suppress("DEPRECATION")
        val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        assertThat(stream.scheme).isEqualTo("content") // never file://
        assertThat(stream.authority).isEqualTo("${app.packageName}.files")
        assertThat(intent.clipData!!.getItemAt(0).uri).isEqualTo(uri)
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(intent.getStringExtra(Intent.EXTRA_TEXT)).isEqualTo(bundled)
    }

    @Test
    fun `T470 F30_E2 a long instructions text goes as EXTRA_TEXT byte for byte`() {
        val text = ClaudeInstructions.text(app)
        assertThat(text.length).isGreaterThan(4_000)
        val sent = ClaudeHandoff.build(photo(), text).getStringExtra(Intent.EXTRA_TEXT)!!
        assertThat(sent.toByteArray(Charsets.UTF_8)).isEqualTo(bundled.toByteArray(Charsets.UTF_8))
    }

    @Test
    fun `T470 C-10 a photo without text has no EXTRA_TEXT but keeps ClipData and the grant`() {
        val intent = ClaudeHandoff.build(photo(), null)
        assertThat(intent.hasExtra(Intent.EXTRA_TEXT)).isFalse()
        assertThat(intent.clipData).isNotNull()
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun `T470 A-9 installed and SEND resolves - straight to Claude`() {
        val fake = FakeLauncher()
        assertThat(ClaudeHandoff.send(fake, photo(), bundled, storeIfMissing = true)).isEqualTo(Outcome.CLAUDE)
        assertThat(fake.started.single().`package`).isEqualTo(ClaudeApp.PACKAGE)
    }

    @Test
    fun `T470 F30_B2 installed but SEND doesn't resolve - the chooser with the same extras`() {
        val fake = FakeLauncher(resolves = false)
        val uri = photo()
        assertThat(ClaudeHandoff.send(fake, uri, bundled, storeIfMissing = true)).isEqualTo(Outcome.CHOOSER)
        val target = fake.started.single().target()
        assertThat(target.getStringExtra(Intent.EXTRA_TEXT)).isEqualTo(bundled)
        @Suppress("DEPRECATION")
        assertThat(target.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)).isEqualTo(uri)
        assertThat(target.`package`).isNull()
        assertThat(fake.started.single().flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun `T470 F30_B2 installed but the start throws ActivityNotFound - the chooser`() {
        val fake = FakeLauncher(directStarts = false)
        assertThat(ClaudeHandoff.send(fake, photo(), bundled, storeIfMissing = true)).isEqualTo(Outcome.CHOOSER)
    }

    @Test
    fun `T470 F30_B2 neither Claude nor the chooser - NONE, the caller runs the 1_4_1 route`() {
        val fake = FakeLauncher(directStarts = false, chooserStarts = false)
        assertThat(ClaudeHandoff.send(fake, photo(), bundled, storeIfMissing = true)).isEqualTo(Outcome.NONE)
        assertThat(fake.started).isEmpty()
    }

    @Test
    fun `T470 F30_B1 Claude not installed - the Play Store, nothing shared`() {
        val fake = FakeLauncher(installed = false)
        assertThat(ClaudeHandoff.send(fake, photo(), bundled, storeIfMissing = true)).isEqualTo(Outcome.STORE)
        assertThat(fake.storeOpened).isTrue()
        assertThat(fake.started).isEmpty()
    }

    @Test
    fun `T470 C-10 an old photo with Claude not installed - the share sheet, as before`() {
        val fake = FakeLauncher(installed = false)
        assertThat(ClaudeHandoff.send(fake, photo(), null, storeIfMissing = false)).isEqualTo(Outcome.CHOOSER)
        assertThat(fake.storeOpened).isFalse()
    }

    @Test
    fun `T470 A-8 sharePhoto (C-10) uses the same share - ClipData and the read grant`() {
        val old = File(app.filesDir, "photos/2026/11/meal.jpg").apply {
            parentFile!!.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        assertThat(ClaudeApp.sharePhoto(app, old)).isTrue() // Claude isn't installed here → the share sheet
        val chooser = shadowOf(app).nextStartedActivity
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        val target = chooser.target()
        assertThat(target.clipData).isNotNull()
        assertThat(target.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(target.type).isEqualTo("image/jpeg")
        assertThat(target.hasExtra(Intent.EXTRA_TEXT)).isFalse()
    }
}
