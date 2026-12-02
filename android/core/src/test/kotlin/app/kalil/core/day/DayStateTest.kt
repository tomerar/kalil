package app.kalil.core.day

import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T540 (FR-E40, FR-E41, FR-E60, A-4, A-14): the one reading of a day and the one "logged day" rule. */
class DayStateTest {
    private val windows = listOf(
        WindowSpec(MealSlot.BREAKFAST, 8 * 60, 9 * 60 + 30),
        WindowSpec(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60),
        WindowSpec(MealSlot.SNACK, 16 * 60 + 30, 17 * 60 + 30),
        WindowSpec(MealSlot.DINNER, 19 * 60, 20 * 60 + 30),
    )

    private fun entry(
        slot: MealSlot,
        status: AiStatus = AiStatus.NONE,
        photo: Boolean = false,
        id: String = slot.name,
        loggedAt: Long = 0,
        photoMissing: Boolean = false,
    ) = DayEntry(id, slot, status, photo, loggedAt, photoMissing)

    private fun of(
        row: DayRowState? = null,
        entries: List<DayEntry> = emptyList(),
        nowMin: Int? = 21 * 60,
        snackDays: Int = 0,
    ) = DayState.of(row, entries, windows, nowMin, snackDays)

    @Test
    fun `F45 SkippedSlots codec - sorted, comma separated, unknown and duplicate names dropped`() {
        assertThat(SkippedSlots.encode(setOf(MealSlot.DINNER, MealSlot.BREAKFAST))).isEqualTo("BREAKFAST,DINNER")
        assertThat(SkippedSlots.encode(emptySet())).isEqualTo("")
        assertThat(SkippedSlots.decode("")).isEmpty()
        assertThat(SkippedSlots.decode("DINNER,FUTURE,DINNER, LUNCH"))
            .containsExactly(MealSlot.DINNER, MealSlot.LUNCH)
        assertThat(SkippedSlots.encode(SkippedSlots.decode("LUNCH,BREAKFAST"))).isEqualTo("BREAKFAST,LUNCH")
    }

    @Test
    fun `F45_G2 a v3 row marked complete with no state reads as COMPLETE`() {
        val v3 = DayRowState(state = null, skipped = emptySet(), markedComplete = true)
        assertThat(of(v3).state).isEqualTo(DayStateKind.COMPLETE)
        assertThat(of(v3).kind).isEqualTo(DayKind.COMPLETE)
        assertThat(of(DayRowState(null, emptySet(), markedComplete = false)).state).isNull()
    }

    @Test
    fun `T540 every state reads as itself, no row and nothing logged is NONE, something logged is OPEN`() {
        DayStateKind.entries.forEach { k ->
            val day = of(DayRowState(k, emptySet(), k != DayStateKind.PARTIAL))
            assertThat(day.state).isEqualTo(k)
            assertThat(day.kind.name).isEqualTo(k.name)
        }
        assertThat(of().kind).isEqualTo(DayKind.NONE)
        assertThat(of(entries = listOf(entry(MealSlot.BREAKFAST))).kind).isEqualTo(DayKind.OPEN)
    }

    @Test
    fun `F41 open meals - started windows with no entry, not skipped, in window order, OTHER never`() {
        val day = of(
            row = DayRowState(null, setOf(MealSlot.LUNCH), false),
            entries = listOf(entry(MealSlot.BREAKFAST), entry(MealSlot.OTHER)),
        )
        assertThat(day.open).containsExactly(MealSlot.DINNER)
        assertThat(day.skipped).containsExactly(MealSlot.LUNCH)
    }

    @Test
    fun `F41_E4 a window that has not started is not open`() {
        assertThat(of(nowMin = 13 * 60).open).containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH).inOrder()
        // An earlier day (no clock): every window has started.
        assertThat(of(nowMin = null, snackDays = 3).open)
            .containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER).inOrder()
    }

    @Test
    fun `F41_E3 NC-3 snack is listed only when he snacked on at least 3 of the 7 days before`() {
        assertThat(of(snackDays = 2).open).doesNotContain(MealSlot.SNACK)
        assertThat(of(snackDays = 3).open).contains(MealSlot.SNACK)
    }

    @Test
    fun `F42 T555 D8-03 a pending photo is an entry - listed under photos, not as open - PENDING and FAILED, not PROPOSED`() {
        val day = of(
            entries = listOf(
                entry(MealSlot.LUNCH, AiStatus.PENDING, photo = true, id = "p1", loggedAt = 2),
                entry(MealSlot.DINNER, AiStatus.FAILED, photo = true, id = "p0", loggedAt = 1),
                entry(MealSlot.BREAKFAST, AiStatus.PROPOSED, photo = true, id = "p2", loggedAt = 3),
            ),
        )
        assertThat(day.open).isEmpty()
        // D8-03 (architect): a ≤ 1.2 PROPOSED photo has proposed numbers and its own REVIEW badge — not "waiting".
        assertThat(day.pendingPhotos.map { it.id }).containsExactly("p0", "p1").inOrder()
        assertThat(DayState.waitingPhoto(AiStatus.PROPOSED, hasPhoto = true)).isFalse()
        assertThat(DayState.waitingPhoto(AiStatus.FAILED, hasPhoto = true)).isTrue()
        assertThat(DayState.waitingPhoto(AiStatus.PENDING, hasPhoto = false)).isFalse()
        // The SQL form the queries use is the same set.
        assertThat(DayState.PHOTO_WAITING_SQL)
            .isEqualTo(DayState.PHOTO_WAITING.joinToString(", ", "(", ")") { "'${it.name}'" })
        // A PENDING row with no photo is not "a photo that needs details".
        assertThat(of(entries = listOf(entry(MealSlot.LUNCH, AiStatus.PENDING))).pendingPhotos).isEmpty()
    }

    @Test
    fun `F41_E4 R10 a window after midnight is not open in the morning, and sorts last`() {
        val late = listOf(
            WindowSpec(MealSlot.SNACK, 30, 90), // 00:30–01:30, the end of the logical day
            WindowSpec(MealSlot.BREAKFAST, 8 * 60, 9 * 60 + 30),
        )
        val morning = DayState.of(null, emptyList(), late, 10 * 60, snackDays = 7)
        assertThat(morning.open).containsExactly(MealSlot.BREAKFAST)
        // 00:45 of the same logical day (a raw minute or one already counted from the day start): both meals, in order.
        listOf(45, 45 + 24 * 60).forEach { now ->
            assertThat(DayState.of(null, emptyList(), late, now, snackDays = 7).open)
                .containsExactly(MealSlot.BREAKFAST, MealSlot.SNACK).inOrder()
        }
        assertThat(DayState.DAY_START_MIN).isEqualTo(4 * 60)
        assertThat(DayState.rel(30)).isEqualTo(30 + 24 * 60)
        assertThat(DayState.rel(10 * 60)).isEqualTo(10 * 60)
    }

    @Test
    fun `A-14 a pending entry whose file is missing stays pending, flagged`() {
        val day = of(entries = listOf(entry(MealSlot.LUNCH, AiStatus.PENDING, photo = true, photoMissing = true)))
        assertThat(day.pendingPhotos.single().photoMissing).isTrue()
    }

    @Test
    fun `A-4 a skip under a live entry is not effective, and a FASTED day with food has no state`() {
        val skippedButLogged = of(
            row = DayRowState(null, setOf(MealSlot.LUNCH, MealSlot.DINNER), false),
            entries = listOf(entry(MealSlot.LUNCH)),
        )
        assertThat(skippedButLogged.skipped).containsExactly(MealSlot.DINNER)
        val fastedWithFood = of(
            row = DayRowState(DayStateKind.FASTED, setOf(MealSlot.BREAKFAST, MealSlot.LUNCH), true),
            entries = listOf(entry(MealSlot.LUNCH)),
        )
        assertThat(fastedWithFood.state).isNull()
        assertThat(fastedWithFood.kind).isEqualTo(DayKind.OPEN)
        assertThat(of(DayRowState(DayStateKind.FASTED, emptySet(), true)).state).isEqualTo(DayStateKind.FASTED)
    }

    @Test
    fun `F44_M1 one logged-day rule - entries up to now, a state or a skip, water alone no`() {
        val now = 1_000L
        assertThat(LoggedDay.isLogged(listOf(999L), now, null)).isTrue()
        // A planned entry ahead counts once its time has come.
        assertThat(LoggedDay.isLogged(listOf(1_001L), now, null)).isFalse()
        assertThat(LoggedDay.isLogged(listOf(1_001L), 1_001L, null)).isTrue()
        // A pending-only day is logged: the caller passes every live entry, whatever its aiStatus.
        assertThat(LoggedDay.isLogged(listOf(5L), now, null)).isTrue()
        // A skipped-only day and a state-only day are logged; a water-only day (no entry, no row) is not.
        assertThat(LoggedDay.isLogged(emptyList(), now, DayRowState(null, setOf(MealSlot.LUNCH), false))).isTrue()
        assertThat(LoggedDay.isLogged(emptyList(), now, DayRowState(DayStateKind.FASTED, emptySet(), true))).isTrue()
        assertThat(LoggedDay.isLogged(emptyList(), now, DayRowState(null, emptySet(), true))).isTrue()
        assertThat(LoggedDay.isLogged(emptyList(), now, DayRowState(null, emptySet(), false))).isFalse()
        assertThat(LoggedDay.isLogged(emptyList(), now, null)).isFalse()
    }
}
