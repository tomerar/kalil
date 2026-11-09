package app.kalil.core.backup

/**
 * May this install write its backup file F in the folder? (G3 as amended by B6, D-56; SM-D-01.) Checked in this
 * order, for this app id's own file only:
 * 1. F is from a newer Kalil → never write ("update Kalil").
 * 2. No F → write.
 * 3. F was written by this install, or is the file this install adopted (restore, adopt) → write.
 * 4. F has no installId (≤ 1.3) and this is a real upgrade → adopt it once, then write.
 * 5. Anything else (fresh install or reinstall that finds data) → don't write; ask once.
 */
object FolderOverwrite {
    /** What the folder's file says about itself. [checksum] is the envelope checksum (null when unknown). */
    data class Existing(val newerFormat: Boolean, val installId: String?, val checksum: String?)

    enum class Decision { WRITE, ADOPT_AND_WRITE, UPDATE_KALIL, ASK }

    fun decide(f: Existing?, ourInstallId: String, adoptedFromChecksum: String?, realUpgrade: Boolean): Decision =
        when {
            f == null -> Decision.WRITE
            f.newerFormat -> Decision.UPDATE_KALIL
            f.installId == ourInstallId -> Decision.WRITE
            f.checksum != null && f.checksum == adoptedFromChecksum -> Decision.WRITE
            f.installId == null && realUpgrade -> Decision.ADOPT_AND_WRITE
            else -> Decision.ASK
        }
}
