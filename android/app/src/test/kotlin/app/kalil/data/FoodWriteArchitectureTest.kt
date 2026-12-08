package app.kalil.data

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * T439 architecture guards (004 Goldfish builder review, binding):
 * - B4: `food_entry` / `food_item` / `library_food` are written only by FoodRepository, LibraryRepository and restore —
 *   so every food write runs its side effects (fast recompute, fingerprint, library deltas, Undo snapshot).
 * - B1: `updatedAt` comes from the one injected WriteClock, never a raw `clock…` / `now` stamp.
 */
class FoodWriteArchitectureTest {
    private val root = File("src/main/kotlin/app/kalil")
    private val sources = root.walkTopDown().filter {
        it.extension == "kt"
    }.associateBy { it.relativeTo(root).invariantSeparatorsPath }

    /** The one write path (B4) plus restore (BackupSerializer) and the DI/Room declarations. */
    private val foodWriters = setOf(
        "data/repo/FoodRepository.kt",
        "data/repo/FoodFastStep.kt",
        // T414b (G13, B4): the drink side of a food write, run only inside FoodRepository's transaction.
        "data/repo/FoodDrinkStep.kt",
        "food/LibraryRepository.kt",
        "backup/BackupSerializer.kt",
        // B4: restore is the third allowed food writer (its AiStatus sweep, SM-F-15).
        "backup/RestoreService.kt",
        "data/KalilDatabase.kt",
        "data/dao/Daos.kt",
        "di/DatabaseModule.kt",
    )

    private val chainedWrite =
        Regex("""(foodEntryDao|foodItemDao|libraryFoodDao)\(\)\s*\.\s*(upsert|upsertAll|clear)\b""")
    private val daoType = Regex("""\b(FoodEntryDao|FoodItemDao|LibraryFoodDao)\b""")

    @Test
    fun `B4 food rows are written only through FoodRepository, LibraryRepository or restore`() {
        val offenders = sources.filterKeys { it !in foodWriters }.filterValues {
            val text = it.readText()
            chainedWrite.containsMatchIn(text) || daoType.containsMatchIn(text)
        }.keys
        assertWithMessage("write food through FoodRepository (B4)").that(offenders).isEmpty()
    }

    @Test
    fun `B4 the rule catches a direct DAO write`() {
        assertWithMessage("chained").that(chainedWrite.containsMatchIn("db.foodEntryDao().upsert(e)")).isTrue()
        assertWithMessage("injected").that(daoType.containsMatchIn("private val dao: FoodItemDao,")).isTrue()
        assertWithMessage("a read is fine").that(chainedWrite.containsMatchIn("db.foodEntryDao().all()")).isFalse()
    }

    /** 007 A-9 (D7-03): the one `library_food` writer is LibraryWrites; restore (BackupSerializer) replaces it. */
    private val libraryWriters = setOf(
        "food/LibraryRepository.kt",
        "backup/BackupSerializer.kt",
        "data/KalilDatabase.kt",
        "data/dao/Daos.kt",
        "di/DatabaseModule.kt",
    )
    private val libraryWrite = Regex("""libraryFoodDao\(\)\s*\.\s*(upsert|upsertAll|clear|delete)\b""")
    private val libraryDaoType = Regex("""\bLibraryFoodDao\b""")
    private val daoWrite = Regex("""\bdao\s*\.\s*(upsert|upsertAll|clear|delete)\b""")

    @Test
    fun `A-9 library_food rows are written only by LibraryWrites - and restore`() {
        val outside = sources.filterKeys { it !in libraryWriters }.filterValues {
            val text = it.readText()
            libraryWrite.containsMatchIn(text) || libraryDaoType.containsMatchIn(text)
        }.keys
        assertWithMessage("write library_food through LibraryWrites (A-9)").that(outside).isEmpty()
        // inside LibraryRepository.kt: every DAO write is in `class LibraryWrites`, none in `class LibraryRepository`
        val text = sources.getValue("food/LibraryRepository.kt").readText()
        val writes = text.substring(text.indexOf("class LibraryWrites("), text.indexOf("class LibraryRepository"))
        val repository = text.substring(text.indexOf("class LibraryRepository"))
        assertWithMessage("LibraryWrites holds the writes").that(daoWrite.containsMatchIn(writes)).isTrue()
        assertWithMessage("LibraryRepository goes through LibraryWrites (A-9)")
            .that(daoWrite.findAll(repository).map { it.value }.toList()).isEmpty()
    }

    @Test
    fun `A-9 the rule catches a second library writer`() {
        assertWithMessage("chained").that(libraryWrite.containsMatchIn("db.libraryFoodDao().upsert(f)")).isTrue()
        assertWithMessage("injected").that(libraryDaoType.containsMatchIn("private val dao: LibraryFoodDao,")).isTrue()
        assertWithMessage("a read is fine").that(libraryWrite.containsMatchIn("db.libraryFoodDao().get(id)")).isFalse()
        assertWithMessage("a repository write").that(daoWrite.containsMatchIn("dao.upsert(row)")).isTrue()
    }

    private val rawStamp =
        Regex("""updatedAt\s*=\s*(clock\.|now\b|nowMillis|System\.|Instant\.|restoredAt\(|maxOf\(|s\.epochMillis)""")

    /** Not converted yet. Empty since T448c (BUG-023: a raw stamp hid the edit from push after a clock set back). */
    private val legacy = emptySet<String>()

    @Test
    fun `B1 no raw updatedAt stamps - every repository write uses the WriteClock`() {
        val offenders = sources.filterKeys { it !in legacy }.filterValues { rawStamp.containsMatchIn(it.readText()) }
        assertWithMessage("stamp updatedAt with WriteClock (B1)").that(offenders.keys).isEmpty()
        // The converted areas stay converted.
        listOf("data/repo/", "food/", "ui/add/", "ui/claudemeal/", "notify/", "target/").forEach { dir ->
            assertWithMessage(dir).that(legacy.none { it.startsWith(dir) }).isTrue()
        }
    }

    @Test
    fun `B1 the rule catches every raw stamp`() {
        listOf(
            "row.copy(updatedAt = clock.nowMillis())",
            "it.copy(deletedAt = now, updatedAt = now)",
            "updatedAt = restoredAt(now, row.updatedAt)",
            "updatedAt = maxOf(clock.nowMillis(), row.updatedAt + 1)",
        ).forEach { assertWithMessage(it).that(rawStamp.containsMatchIn(it)).isTrue() }
        assertWithMessage("a WriteClock stamp").that(rawStamp.containsMatchIn("updatedAt = at")).isFalse()
    }
}
