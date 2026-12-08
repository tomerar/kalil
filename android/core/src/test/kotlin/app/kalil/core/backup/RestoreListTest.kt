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
    fun `V1-06 the newest regular backup is pre-selected, not a newer safety or earlier copy`() {
        val safety = Entry("safety", RestoreList.millis("2026-11-09T12:00:00Z"), false, "s", RestoreList.Kind.SAFETY)
        val earlier = Entry("prev", RestoreList.millis("2026-11-09T11:00:00Z"), false, "p", RestoreList.Kind.EARLIER)
        val list = RestoreList.order(listOf(e("daily", "2026-11-08T00:00:00Z"), earlier, safety))
        assertThat(list.map { it.key }).containsExactly("safety", "prev", "daily").inOrder()
        assertThat(RestoreList.preselect(list)).isEqualTo("daily")
        // Only copies there: the newest restorable copy, so Continue still works.
        assertThat(RestoreList.preselect(RestoreList.order(listOf(earlier, safety)))).isEqualTo("safety")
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

    /** 012 A-2 (e): after a corruption, the newest backup at or before it is pre-selected — a later one never is. */
    @Test
    fun `F70_G1 A-2 the newest backup at or before the corruption is pre-selected, later ones are not`() {
        val list = RestoreList.order(
            listOf(
                e("after", "2026-12-06T10:00:00Z"), // written from the empty database after the corruption
                e("at", "2026-12-06T08:00:00Z"),
                e("before", "2026-12-05T08:00:00Z"),
            ),
        )
        val at = RestoreList.millis("2026-12-06T08:00:00Z")
        assertThat(RestoreList.preselect(list, atOrBefore = at)).isEqualTo("at")
        assertThat(RestoreList.preselect(list, atOrBefore = at - 1)).isEqualTo("before")
        assertThat(RestoreList.preselect(list, atOrBefore = RestoreList.millis("2026-12-01T00:00:00Z"))).isNull()
        assertThat(RestoreList.preselect(list, atOrBefore = null)).isEqualTo("after") // no time known: as before
    }

    /** BUG-178: a shared folder — this app's (then this install's) own file wins over a newer one of another. */
    @Test
    fun `BUG-178 this app's own backup is pre-selected over another app's newer one, others only when none is ours`() {
        fun f(key: String, at: String, app: String, install: String?) =
            Entry(key, RestoreList.millis(at), false, key, appId = app, installId = install)
        val beta = f("beta", "2026-12-08T09:00:00Z", "app.kalil.beta", "i-beta")
        val otherInstall = f("other", "2026-12-08T08:00:00Z", "app.kalil", "i-old")
        val mine = f("mine", "2026-12-07T08:00:00Z", "app.kalil", "i-me")
        val list = RestoreList.order(listOf(beta, otherInstall, mine))
        assertThat(RestoreList.preselect(list, appId = "app.kalil", installId = "i-me")).isEqualTo("mine")
        assertThat(RestoreList.preselect(list, appId = "app.kalil", installId = "i-new")).isEqualTo("other")
        // None of ours: the newest restorable one, as before.
        assertThat(RestoreList.preselect(listOf(beta), appId = "app.kalil", installId = "i-me")).isEqualTo("beta")
        // Not told who we are: unchanged (Settings' list).
        assertThat(RestoreList.preselect(list)).isEqualTo("beta")
        // The corruption time still applies first (A-2 e): this install's only file is after it → this app's other.
        assertThat(
            RestoreList.preselect(list, RestoreList.millis("2026-12-07T00:00:00Z"), "app.kalil", "i-me"),
        ).isNull()
        val mineLater = f("mine2", "2026-12-08T10:00:00Z", "app.kalil", "i-me")
        assertThat(
            RestoreList.preselect(
                RestoreList.order(listOf(mineLater, beta, otherInstall)),
                RestoreList.millis("2026-12-08T09:30:00Z"),
                "app.kalil",
                "i-me",
            ),
        ).isEqualTo("other")
    }

    /** Review R1 (BUG-178): this install's only file is a safety copy — another install's regular backup wins. */
    @Test
    fun `BUG-178 a regular backup of this app beats this install's own safety copy`() {
        val safety = Entry(
            "safety",
            RestoreList.millis("2026-12-08T10:00:00Z"),
            false,
            "safety",
            kind = RestoreList.Kind.SAFETY,
            appId = "app.kalil",
            installId = "i-me",
        )
        val regular = Entry(
            "regular",
            RestoreList.millis("2026-12-07T10:00:00Z"),
            false,
            "regular",
            appId = "app.kalil",
            installId = "i-old",
        )
        val list = RestoreList.order(listOf(safety, regular))
        assertThat(RestoreList.preselect(list, appId = "app.kalil", installId = "i-me")).isEqualTo("regular")
        // Only copies: this install's copy.
        assertThat(RestoreList.preselect(listOf(safety), appId = "app.kalil", installId = "i-me")).isEqualTo("safety")
    }
}
