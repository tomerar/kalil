package app.kalil.food

import android.content.Context
import app.kalil.data.repo.DayClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/** What a camera or gallery pick gave the Snap handoff (T471). */
sealed interface HandoffPhoto {
    /** A re-encoded `cache/capture/handoff-<uuid>.jpg`, ready for the preview. */
    data class Ready(val file: File) : HandoffPhoto

    /** He backed out (or the camera wrote nothing): back to Snap, no file left. */
    data object Cancelled : HandoffPhoto

    /** It couldn't be read or written (a broken file, no storage): said plainly, the 1.4.1 route offered. */
    data object Failed : HandoffPhoto
}

/**
 * 005 T471 (FR-P03, A-13, A-14, R33): the photo Snap hands to Claude. Camera and gallery both go through
 * [PhotoStore.compress] (re-encoded: no EXIF/GPS, ≤ 1024 px / 300 KB) into `cache/capture/handoff-<uuid>.jpg` — the
 * only folder the FileProvider shares. Never in `files/photos/`, the log or a backup. An unsent photo is deleted at
 * once ([discard]); everything in the folder older than 24 h goes at start ([sweep]); a sent one is never deleted
 * early (Claude may still be reading it).
 */
@Singleton
class HandoffPhotos(private val dir: File, private val now: () -> Long) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        clock: DayClock,
    ) :
        this(File(context.cacheDir, CAPTURE_DIR), clock::nowMillis)

    /** Where the system camera (TakePicture) writes the full-size photo; [fromCamera] re-encodes and deletes it. */
    fun newRawTarget(): File = File(dir.apply { mkdirs() }, "$RAW${DayClock.newId()}.jpg")

    /** A-14: a cancelled camera (or one that wrote 0 bytes) leaves no file. */
    fun fromCamera(raw: File, taken: Boolean): HandoffPhoto {
        if (!taken || !raw.isFile || raw.length() == 0L) {
            raw.delete()
            return HandoffPhoto.Cancelled
        }
        return encode(raw)
    }

    /** A-13: a gallery photo is read once and copied; his original is never touched or shared. */
    fun fromGallery(open: () -> InputStream?): HandoffPhoto {
        val raw = newRawTarget()
        val copied = runCatching { open()?.use { input -> raw.outputStream().use { input.copyTo(it) } } != null }
            .getOrDefault(false)
        if (!copied) {
            raw.delete()
            return HandoffPhoto.Failed
        }
        return encode(raw)
    }

    /** "לא עכשיו": the photo he didn't send is deleted now (only files in our folder). */
    fun discard(file: File) {
        if (file.parentFile?.canonicalPath == dir.canonicalPath) file.delete()
    }

    /** At app start, off the main thread: everything in `cache/capture/` older than 24 h (incl. C-10 `share-*`). */
    fun sweep(): Int {
        val cutoff = now() - MAX_AGE_MS
        return dir.listFiles().orEmpty().count { it.isFile && it.lastModified() < cutoff && it.delete() }
    }

    /** Re-encode into a temp file, then rename: a failure never leaves half a photo. The raw file always goes. */
    private fun encode(raw: File): HandoffPhoto {
        val target = File(dir, "$PREFIX${DayClock.newId()}.jpg")
        val part = File(dir, "${target.name}.part")
        // Not an image, an I/O error or no space left: all mean "this photo can't be sent" (F30 E1).
        val written = runCatching {
            part.writeBytes(PhotoStore.compress(raw))
            check(part.renameTo(target)) { "rename" }
        }.isSuccess
        raw.delete()
        if (written) return HandoffPhoto.Ready(target)
        part.delete()
        target.delete()
        return HandoffPhoto.Failed
    }

    companion object {
        const val CAPTURE_DIR = "capture"
        const val PREFIX = "handoff-"
        private const val RAW = "raw-"
        const val MAX_AGE_MS = 24 * 60 * 60_000L
    }
}
