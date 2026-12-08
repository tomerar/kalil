package app.kalil.food

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/** 005 T471 (FR-P03, A-13, A-14, A-21): handoff photos are re-encoded, cache-only, swept, never logged or backed up. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(shadows = [app.kalil.WindowsNativeBitmapFactory::class]) // BUG-201
class HandoffPhotosTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 0L

    /** Files carry the disk's real mtime (Robolectric fakes currentTimeMillis): the fake clock starts there. */
    private val dir by lazy { tmp.newFolder("capture").also { now = it.lastModified() } }
    private val photos by lazy { HandoffPhotos(dir) { now } }
    private val hour = 60 * 60_000L

    private val db = TestDb()

    @After fun close() = db.close()

    /** A big noisy JPEG from a phone camera, with a GPS position in its EXIF. */
    private fun cameraJpeg(into: File, gps: Boolean = true): File {
        val big = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(big)
        val paint = Paint()
        val rnd = Random(3)
        repeat(3000) {
            paint.color = Color.rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256))
            canvas.drawCircle(rnd.nextFloat() * 4000, rnd.nextFloat() * 3000, 20f + rnd.nextFloat() * 60, paint)
        }
        into.outputStream().use { big.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (gps) {
            ExifInterface(into.path).apply {
                setLatLong(32.0853, 34.7818)
                setAttribute(ExifInterface.TAG_MAKE, "OnePlus")
                saveAttributes()
            }
            assertThat(ExifInterface(into.path).latLong).isNotNull() // the fixture really has a position
        }
        return into
    }

    private fun ready(gps: Boolean = true): HandoffPhoto.Ready =
        photos.fromCamera(cameraJpeg(photos.newRawTarget(), gps), taken = true) as HandoffPhoto.Ready

    private fun foodEntries(): Int = db.db.query("SELECT COUNT(*) FROM food_entry", null).use {
        it.moveToFirst()
        it.getInt(0)
    }

    private fun aged(name: String, ageMs: Long): File =
        File(dir, name).apply {
            writeBytes(byteArrayOf(1))
            setLastModified(now - ageMs)
        }

    @Test
    fun `T471 F30_E4 sweep - 23 h stays, 25 h goes, C-10 share- leftovers and raw captures too`() {
        val young = aged("handoff-a.jpg", 23 * hour)
        val old = aged("handoff-b.jpg", 25 * hour)
        val share = aged("share-meal.jpg", 25 * hour)
        val raw = aged("raw-c.jpg", 25 * hour)
        assertThat(photos.sweep()).isEqualTo(3)
        assertThat(young.exists()).isTrue()
        assertThat(old.exists()).isFalse()
        assertThat(share.exists()).isFalse()
        assertThat(raw.exists()).isFalse()
    }

    @Test
    fun `T471 F30_E3 a sent file survives a second Snap - only the sweep after 24 h takes it`() {
        val sent = ready(gps = false)
        // The second Snap: a cancelled camera, then a picked photo he doesn't send ("לא עכשיו").
        assertThat(photos.fromCamera(photos.newRawTarget(), taken = false)).isEqualTo(HandoffPhoto.Cancelled)
        val second = ready(gps = false)
        photos.discard(second.file)
        photos.sweep()
        assertThat(sent.file.exists()).isTrue()
        assertThat(second.file.exists()).isFalse()
        now += 25 * hour
        sent.file.setLastModified(now - 25 * hour)
        photos.sweep()
        assertThat(sent.file.exists()).isFalse()
    }

    @Test
    fun `T471 F30_B3 a cancelled camera leaves no file - also an empty one it wrote`() {
        val cancelled = photos.newRawTarget().apply { writeBytes(ByteArray(0)) }
        assertThat(photos.fromCamera(cancelled, taken = false)).isEqualTo(HandoffPhoto.Cancelled)
        val empty = photos.newRawTarget().apply { writeBytes(ByteArray(0)) }
        assertThat(photos.fromCamera(empty, taken = true)).isEqualTo(HandoffPhoto.Cancelled) // "OK" but 0 bytes
        val never = photos.newRawTarget() // the camera never wrote at all
        assertThat(photos.fromCamera(never, taken = false)).isEqualTo(HandoffPhoto.Cancelled)
        assertThat(dir.listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun `T471 F30_E6 A-13 the photo sent has no EXIF GPS and is at most 300 KB`() {
        val out = ready()
        assertThat(out.file.name).startsWith("handoff-")
        assertThat(out.file.parentFile).isEqualTo(dir)
        assertThat(out.file.length()).isAtMost(PhotoStore.MAX_BYTES.toLong())
        val exif = ExifInterface(out.file.path)
        assertThat(exif.latLong).isNull()
        assertThat(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)).isNull()
        assertThat(exif.getAttribute(ExifInterface.TAG_MAKE)).isNull()
        assertThat(dir.listFiles()!!.map { it.name }).containsExactly(out.file.name) // the raw capture is gone
    }

    @Test
    fun `T471 F30_G2 a gallery photo is read once, copied and re-encoded - only our file is shared`() {
        val gallery = cameraJpeg(tmp.newFile("DCIM-meal.jpg"))
        var reads = 0
        val out = photos.fromGallery {
            reads++
            gallery.inputStream()
        } as HandoffPhoto.Ready
        assertThat(reads).isEqualTo(1)
        assertThat(out.file.name).startsWith("handoff-")
        assertThat(ExifInterface(out.file.path).latLong).isNull()
        assertThat(out.file.length()).isAtMost(PhotoStore.MAX_BYTES.toLong())
        assertThat(dir.listFiles()!!.map { it.name }).containsExactly(out.file.name)
        assertThat(gallery.exists()).isTrue() // his gallery photo is never touched
    }

    @Test
    fun `T471 F30_E1 a photo that can't be read or written - Failed, nothing half-written`() {
        val broken = photos.newRawTarget().apply { writeBytes("not a jpeg".toByteArray()) }
        assertThat(photos.fromCamera(broken, taken = true)).isEqualTo(HandoffPhoto.Failed)
        assertThat(photos.fromGallery { null }).isEqualTo(HandoffPhoto.Failed)
        assertThat(photos.fromGallery { error("no storage") }).isEqualTo(HandoffPhoto.Failed)
        assertThat(dir.listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun `T471 FR-P03 Not now deletes the unsent photo at once`() {
        val out = ready(gps = false)
        photos.discard(out.file)
        assertThat(out.file.exists()).isFalse()
        photos.discard(File(tmp.root, "outside.jpg").apply { writeText("x") }.also { it.deleteOnExit() })
        assertThat(File(tmp.root, "outside.jpg").exists()).isTrue() // only files in cache/capture
    }

    @Test
    fun `T471 F30_E4 a handoff photo never reaches food_entry or the backup file`() = runTest {
        BackupSeed.seed(db.db)
        val serializer = BackupSerializer(db.db, db.clock, appVersion = "1.4.2", deviceId = "device-1")
        val before = serializer.export()
        val entries = foodEntries()
        val out = ready(gps = false)
        assertThat(foodEntries()).isEqualTo(entries)
        val after = serializer.export()
        assertThat(after).doesNotContain(out.file.name)
        assertThat(after).doesNotContain("capture")
        assertThat(after.length).isEqualTo(before.length)
    }

    @Test
    fun `T471 F30_E7 A-21 the merged manifest has no CAMERA permission - TakePicture would throw`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()

        @Suppress("DEPRECATION")
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        assertThat(info.requestedPermissions.orEmpty().toList()).doesNotContain(android.Manifest.permission.CAMERA)
    }
}
