package app.kalil.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import app.kalil.data.repo.DayClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Meal photos (T040, FR-006): the system camera writes a full-size temp file; we keep a
 * compressed JPEG ≤ 300 KB with a 1024 px long side under files/photos/yyyy/MM/<uuid>.jpg.
 * Photos stay app-private (excluded from Auto Backup; mirrored only to the owner's folder).
 */
@Singleton
class PhotoStore
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val clock: DayClock,
    ) {
        /** A content:// URI for ActivityResultContracts.TakePicture plus the temp file behind it. */
        fun newCaptureTarget(): Pair<Uri, File> {
            val file = File(captureDir(context).apply { mkdirs() }, "${DayClock.newId()}.jpg")
            return captureUri(context, file) to file
        }

        /** Compresses [source] into the photo store; returns the path relative to filesDir. Deletes [source]. */
        suspend fun keep(source: File): String = copyIn(source).also { source.delete() }

        /**
         * F1-02: compresses [source] into the photo store and leaves [source] where it is — the caller deletes it once
         * the entry that uses the copy is written (on a closed day „ביטול“ leaves the photo where it came from).
         */
        suspend fun copyIn(source: File): String = withContext(Dispatchers.IO) {
            val date = Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone() as ZoneId)
            val relative = "photos/%04d/%02d/%s.jpg".format(date.year, date.monthValue, DayClock.newId())
            val target = File(context.filesDir, relative).apply { parentFile?.mkdirs() }
            target.writeBytes(compress(source))
            relative
        }

        /** F1-01: the file behind [relativePath], or null when it is not a photo inside `files/photos`. */
        fun file(relativePath: String): File? = resolve(context.filesDir, relativePath)

        companion object {
            const val MAX_SIDE_PX = 1024
            const val MAX_BYTES = 300 * 1024
            private const val CAPTURE_DIR = "capture"
            private val SAFE_PATH = Regex("^photos/\\d{4}/\\d{2}/[A-Za-z0-9-]+\\.jpg$")

            /**
             * F1-01 (H6-1): a `photoPath` that came from outside (a backup, a GitHub snapshot) — only the shape [keep]
             * writes, `photos/yyyy/MM/<id>.jpg`. Anything else is dropped on restore (the meal stays, without a photo).
             */
            fun isSafePath(path: String?): Boolean = path != null && SAFE_PATH.matches(path)

            /**
             * F1-01: every read or write of a stored photo goes through here — the file only when its canonical path is
             * a `.jpg` inside `files/photos` (never `../databases/…`); null otherwise, and the caller ignores it.
             */
            fun resolve(filesDir: File, path: String?): File? {
                if (path.isNullOrEmpty() || !path.endsWith(".jpg")) return null
                return runCatching {
                    val root = File(filesDir, "photos").canonicalFile
                    File(filesDir, path).canonicalFile.takeIf { it.path.startsWith(root.path + File.separator) }
                }.getOrNull()
            }

            /**
             * P-01: the one capture folder — `cache/capture/`, the only path `res/xml/file_paths.xml` shares. The
             * camera temp files, the 005 handoff photos and the C-10 `share-*` copies all live here.
             */
            fun captureDir(context: Context): File = File(context.cacheDir, CAPTURE_DIR)

            /** Our FileProvider's content:// URI for a file in [captureDir] — never a file:// one. */
            fun captureUri(context: Context, file: File): Uri =
                FileProvider.getUriForFile(context, "${context.packageName}.files", file)

            private const val START_QUALITY = 85
            private const val MIN_QUALITY = 40
            private const val QUALITY_STEP = 10

            /** Decode with subsampling, apply EXIF rotation, scale to ≤ [MAX_SIDE_PX], JPEG ≤ [MAX_BYTES]. */
            fun compress(source: File): ByteArray {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(source.path, bounds)
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE_PX) sample *= 2
                val decoded =
                    BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?: error("Not an image")
                val rotated =
                    rotate(decoded, runCatching { ExifInterface(source.path).rotationDegrees }.getOrDefault(0))
                val scale = MAX_SIDE_PX.toFloat() / max(rotated.width, rotated.height)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        rotated,
                        (rotated.width * scale).toInt(),
                        (rotated.height * scale).toInt(),
                        true,
                    )
                } else {
                    rotated
                }
                var quality = START_QUALITY
                var bytes: ByteArray
                do {
                    bytes =
                        ByteArrayOutputStream().also {
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, it)
                        }.toByteArray()
                    quality -= QUALITY_STEP
                } while (bytes.size > MAX_BYTES && quality >= MIN_QUALITY)
                return bytes
            }

            private fun rotate(b: Bitmap, degrees: Int): Bitmap =
                if (degrees ==
                    0
                ) {
                    b
                } else {
                    Bitmap.createBitmap(
                        b,
                        0,
                        0,
                        b.width,
                        b.height,
                        Matrix().apply {
                            postRotate(degrees.toFloat())
                        },
                        true,
                    )
                }
        }
    }
