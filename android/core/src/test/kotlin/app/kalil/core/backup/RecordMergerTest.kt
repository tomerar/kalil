package app.kalil.core.backup

import app.kalil.core.model.Versioned
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class RecordMergerTest {
    private data class Rec(
        override val id: String,
        override val updatedAt: Long,
        override val deletedAt: Long? = null,
        val value: String = "",
        override val createdAt: Long = 0,
    ) : Versioned

    @Test
    fun `unknown ids are inserted`() {
        val result = RecordMerger.merge(local = listOf(Rec("a", 10)), incoming = listOf(Rec("b", 5)))
        assertThat(result.map { it.id }).containsExactly("b")
    }

    @Test
    fun `newer incoming edit wins, older incoming edit is ignored`() {
        val local = listOf(Rec("a", 10, value = "local"), Rec("b", 20, value = "local"))
        val incoming = listOf(Rec("a", 11, value = "backup"), Rec("b", 19, value = "backup"))
        val result = RecordMerger.merge(local, incoming)
        assertThat(result).containsExactly(Rec("a", 11, value = "backup"))
    }

    @Test
    fun `equal timestamps keep local (no write)`() {
        assertThat(RecordMerger.merge(listOf(Rec("a", 10, value = "x")), listOf(Rec("a", 10, value = "y")))).isEmpty()
    }

    @Test
    fun `tombstone wins over an older edit`() {
        val result = RecordMerger.merge(listOf(Rec("a", 10, value = "edit")), listOf(Rec("a", 12, deletedAt = 12)))
        assertThat(result.single().deletedAt).isEqualTo(12)
    }

    @Test
    fun `tombstone wins a tie with a live edit`() {
        val result = RecordMerger.merge(listOf(Rec("a", 10)), listOf(Rec("a", 10, deletedAt = 10)))
        assertThat(result.single().deletedAt).isEqualTo(10)
    }

    @Test
    fun `local tombstone is not resurrected by an older live backup copy`() {
        val result = RecordMerger.merge(listOf(Rec("a", 15, deletedAt = 15)), listOf(Rec("a", 9, value = "old")))
        assertThat(result).isEmpty()
    }

    @Test
    fun `a newer edit after the deletion revives the record (owner undid the delete)`() {
        val result = RecordMerger.merge(listOf(Rec("a", 15, deletedAt = 15)), listOf(Rec("a", 20, value = "undo")))
        assertThat(result).containsExactly(Rec("a", 20, value = "undo"))
    }

    @Test
    fun `deletedAt later than updatedAt still counts as the record time`() {
        // Defensive: a tombstone whose updatedAt was not bumped still beats edits older than the deletion.
        val result = RecordMerger.merge(listOf(Rec("a", 12, value = "edit")), listOf(Rec("a", 5, deletedAt = 13)))
        assertThat(result.single().deletedAt).isEqualTo(13)
    }

    @Test
    fun `duplicate ids in incoming collapse to the newest`() {
        val result = RecordMerger.merge(emptyList(), listOf(Rec("a", 1, value = "old"), Rec("a", 3, value = "new")))
        assertThat(result).containsExactly(Rec("a", 3, value = "new"))
    }
}
