package app.kalil.food

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `large noisy photo becomes at most 1024 px and 300 KB`() {
        val big = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(big)
        val paint = Paint()
        val rnd = Random(7)
        repeat(4000) {
            paint.color = Color.rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256))
            canvas.drawCircle(rnd.nextFloat() * 4000, rnd.nextFloat() * 3000, 20f + rnd.nextFloat() * 60, paint)
        }
        val source = tmp.newFile("camera.jpg")
        source.outputStream().use { big.compress(Bitmap.CompressFormat.JPEG, 95, it) }

        val bytes = PhotoStore.compress(source)
        val out = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertThat(maxOf(out.width, out.height)).isAtMost(PhotoStore.MAX_SIDE_PX)
        assertThat(maxOf(out.width, out.height)).isAtLeast(900) // not over-shrunk
        assertThat(bytes.size).isAtMost(PhotoStore.MAX_BYTES)
        assertThat(out.width.toFloat() / out.height).isWithin(0.02f).of(4f / 3f)
    }
}
