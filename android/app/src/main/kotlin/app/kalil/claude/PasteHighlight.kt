package app.kalil.claude

import android.content.ClipboardManager
import android.content.Context
import app.kalil.core.claude.PasteHint
import app.kalil.data.repo.DayClock
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 007 A-22: the clipboard seam — only its description (MIME types, sensitive flag, when it was copied). It never asks
 * for the clip itself (`getPrimaryClip`), so nothing he copied is read to decide a highlight.
 */
fun interface ClipSource {
    fun description(): PasteHint.Clip?
}

/** The phone's clipboard, through `primaryClipDescription` only. */
class AndroidClipSource
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ClipSource {
        override fun description(): PasteHint.Clip? {
            val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
            val d = runCatching { cm.primaryClipDescription }.getOrNull() ?: return null
            val sensitive = d.extras?.getBoolean(EXTRA_IS_SENSITIVE) == true
            return PasteHint.Clip(d.hasMimeType("text/*"), sensitive, d.timestamp.takeIf { it > 0 })
        }

        private companion object {
            /** `ClipDescription.EXTRA_IS_SENSITIVE` (API 33); the plain key works on every version. */
            const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
        }
    }

/** 007 T526 (FR-M17): is „הדבק“ highlighted now (the Snap-loop events + the clip's description)? */
@Singleton
class PasteHighlight(private val loop: SnapLoop, private val clip: ClipSource, private val now: () -> Long) {
    @Inject
    constructor(loop: SnapLoop, clip: ClipSource, clock: DayClock) : this(loop, clip, clock::nowMillis)

    suspend fun highlighted(): Boolean =
        runCatching { PasteHint.highlighted(loop.events(), clip.description(), now()) }.getOrDefault(false)
}
