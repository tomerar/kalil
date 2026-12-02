package app.kalil.core.claude

import kotlin.random.Random

/**
 * 008 FR-E27 (D-77, D-59 rules): the Claude round — every pending photo gets a Kalil ref `photo-` + 6 of [a-z0-9]
 * (never `ex-`), and the text he hands Claude says one line per photo and asks for one block per photo with its ref.
 */
object ClaudeRound {
    const val PREFIX = "photo-"
    private const val LENGTH = 6
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val REF = Regex("$PREFIX[a-z0-9]{$LENGTH}")

    /** One photo of the round: its meal's name in the app language, its time „13:10“ and its ref. */
    data class Photo(val meal: String, val time: String, val ref: String)

    fun ref(random: Random = Random.Default): String =
        PREFIX + String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

    /** A ref Kalil issued for a photo (the import matches only these against pending entries). */
    fun isRound(ref: String?): Boolean = ref != null && REF.matches(ref)

    /** „1 · ארוחת צהריים · 13:10 · ref photo-k7q2xz“ ([index] from 1). */
    fun line(index: Int, photo: Photo): String = "$index · ${photo.meal} · ${photo.time} · ref ${photo.ref}"

    /** The bundled [instructions] first when his Claude Project isn't set up (null = set up), the lines, the [ask]. */
    fun text(instructions: String?, photos: List<Photo>, ask: String): String {
        val lines = photos.mapIndexed { i, p -> line(i + 1, p) } + ask
        return listOfNotNull(instructions, lines.joinToString("\n")).joinToString("\n\n")
    }
}
