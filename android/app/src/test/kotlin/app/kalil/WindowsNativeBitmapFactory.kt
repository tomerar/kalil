package app.kalil

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowNativeBitmapFactory
import org.robolectric.util.reflector.Direct
import org.robolectric.util.reflector.ForType
import org.robolectric.util.reflector.Reflector.reflector
import java.io.File
import java.io.FileInputStream

/**
 * BUG-201: under Robolectric's NATIVE graphics, `BitmapFactory.decodeFile` keeps the file open on Windows (seen in a
 * probe: `decodeFile` then `File.delete()` → false, for an image and for a non-image alike), so a test that checks a
 * photo was removed fails there — a host quirk: Android closes the stream (`BitmapFactory.decodeFile` closes it in
 * `finally`). Where the separator is `/` the library runs unchanged; on Windows the file is decoded as a stream that
 * is closed after (a probe showed `decodeStream(FileInputStream)` lets go of the file), any failure → null, as
 * `decodeFile` does.
 *
 * For NATIVE-graphics test classes that check a decoded file is deleted:
 * `@Config(shadows = [WindowsNativeBitmapFactory::class])`.
 */
@Implements(value = BitmapFactory::class, isInAndroidSdk = false, callNativeMethodsByDefault = true)
class WindowsNativeBitmapFactory : ShadowNativeBitmapFactory() {
    @ForType(BitmapFactory::class)
    interface Original {
        @Direct fun decodeFile(pathName: String?, opts: BitmapFactory.Options?): Bitmap?
    }

    companion object {
        @JvmStatic
        @Implementation
        fun decodeFile(pathName: String?, opts: BitmapFactory.Options?): Bitmap? {
            if (File.separatorChar == '/') return reflector(Original::class.java).decodeFile(pathName, opts)
            return runCatching { FileInputStream(pathName!!).use { BitmapFactory.decodeStream(it, null, opts) } }
                .getOrNull()
        }
    }
}
