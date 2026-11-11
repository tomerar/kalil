package app.kalil.core.backup

import app.kalil.core.backup.RestoreList.Entry
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T462 (DR-08): the restore list — newest exportedAt first, the newest restorable one pre-selected. */
class RestoreListTest {
    private fun e(key: String, at: String, newer: Boolean = false, checksum: String? = key) =
        Entry(key, RestoreList.millis(at), newer, checksum)

    @Test
    fun `T462 newest exportedAt first, whatever the offset it was written in`() {
        val list = RestoreList.order(
            listOf(
                e("alpha", "2026-11-06T13:00:00+07:00"),
                e("beta", "2026-11-08T06:00:00Z"),
                e("daily", "2026-11-07T13:00:00+07:00"),
                e("old", "2026-11-08T12:59:00+07:00"), // 05:59Z: a minute before beta
            ),
        )
        assertThat(list.map { it.key }).containsExactly("beta", "old", "daily", "alpha").inOrder()
    }

    @Test
    fun `T462 the newest restorable one is pre-selected - a newer-format file never is`() {
        val list = RestoreList.order(
            listOf(e("future", "2026-11-09T00:00:00Z", newer = true), e("beta", "2026-11-08T00:00:00Z")),
        )
        assertThat(list.map { it.key }).containsExactly("future", "beta").inOrder()
        assertThat(RestoreList.preselect(list)).isEqualTo("beta")
        assertThat(RestoreList.preselect(listOf(e("future", "2026-11-09T00:00:00Z", newer = true)))).isNull()
        assertThat(RestoreList.preselect(emptyList())).isNull()
    }

    @Test
    fun `T462 the same export twice (today's daily = latest) is listed once, where it came first`() {
        val list = RestoreList.order(
            listOf(
                e("latest", "2026-11-08T00:00:00Z", checksum = "c1"),
                e("daily", "2026-11-08T00:00:00Z", checksum = "c1"),
                e("previous", "2026-11-07T00:00:00Z", checksum = "c2"),
            ),
        )
        assertThat(list.map { it.key }).containsExactly("latest", "previous").inOrder()
    }

    @Test
    fun `T462 the same data exported at another time is another backup - both listed`() {
        val list = RestoreList.order(
            listOf(
                e("today", "2026-11-08T00:00:00Z", checksum = "c1"),
                e("before", "2026-11-07T00:00:00Z", checksum = "c1"),
            ),
        )
        assertThat(list.map { it.key }).containsExactly("today", "before").inOrder()
    }

    @Test
    fun `T462 equal times keep their given order, an unreadable time goes last`() {
        val list = RestoreList.order(
            listOf(e("a", "garbage"), e("b", "2026-11-08T00:00:00Z"), e("c", "2026-11-08T00:00:00Z")),
        )
        assertThat(list.map { it.key }).containsExactly("b", "c", "a").inOrder()
        assertThat(RestoreList.millis("")).isEqualTo(Long.MIN_VALUE)
    }
}
