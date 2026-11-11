package app.kalil.claude

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * T460 (D-60): the instructions for Claude, generated at build time from `skills/kalil-meal/SKILL.md` (buildSrc,
 * `kalil-instructions.txt` asset). Snap copies them before opening Claude; he pastes them at the start of a new chat
 * (or once into a Claude Project). The first line is the `KALIL-INSTRUCTIONS` marker, so Kalil never imports them.
 */
object ClaudeInstructions {
    const val ASSET = "kalil-instructions.txt"
    private const val LABEL = "Kalil instructions"

    @Volatile private var cached: String? = null

    fun text(context: Context): String = cached ?: context.assets.open(ASSET).bufferedReader(Charsets.UTF_8)
        .use { it.readText() }.also { cached = it }

    /** Puts them on the clipboard. No own toast: Android 13+ confirms a copy itself (Goldfish #12). */
    fun copy(context: Context): Boolean = runCatching {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(LABEL, text(context)))
        true
    }.getOrDefault(false)
}
