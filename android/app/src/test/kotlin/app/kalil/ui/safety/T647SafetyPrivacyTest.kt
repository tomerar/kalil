package app.kalil.ui.safety

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.coach.CoachContextLoader
import app.kalil.coach.FoodKnowledge
import app.kalil.core.coach.CoachContextBuilder
import app.kalil.core.target.Mode
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyOffer
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.diagnostics.CrashLog
import app.kalil.food.PhotoStore
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.sync.DataRepoExporter
import app.kalil.target.SafetyApplier
import app.kalil.target.WeeklyTarget
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.File
import java.util.Locale

/**
 * 013 SC-C4 (FR-C03, A-12, F75 S1): after every path — onboarding accept, decline, Settings (the way back and an undo),
 * the home card's ✕, and a process death mid-check — no answer exists in Room (every table, the change journal
 * included), the settings DataStore, the device-local files (only `safetyCheckDone`), a format-4 backup, the data-repo
 * export, Claude's coach context, the log or a crash report. Searched: every [SafetyAnswer] name, every answer
 * label and explanation word in he and en. The saved-instance Bundle is searched in [T647SafetyAppTest].
 */
@RunWith(AndroidJUnit4::class)
class T647SafetyPrivacyTest {
    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val profiles = ProfileRepository(t.db.profileDao(), t.dayClock, stamps)
    private val applier =
        SafetyApplier(
            t.db,
            profiles,
            WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock, stamps),
            t.dayClock,
            stamps,
        )
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()
    private lateinit var settingsFile: File
    private lateinit var settings: SettingsStore
    private lateinit var localDir: File
    private lateinit var local: DeviceLocalStore

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made) // BUG-156: before Main is reset
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun CoroutineScope.seed() {
        settingsFile = File(tmp.newFolder("prefs"), "s.preferences_pb")
        settings = SettingsStore(PreferenceDataStoreFactory.create(scope = this) { settingsFile })
        settings.setOnboardingDone(true) // a real file to search
        localDir = tmp.newFolder("local")
        local = DeviceLocalStore(localDir)
        local.ready()
        BackupSeed.seed(t.db)
        ShadowLog.clear()
    }

    private fun vm() = SafetyCheckViewModel(applier, local).also { made += it }

    private fun SafetyCheckViewModel.until(check: (SafetyUiState) -> Boolean) {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check(state.value) && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertThat(check(state.value)).isTrue()
    }

    private fun SafetyCheckViewModel.answerAll() {
        SafetyAnswer.entries.forEach(::toggle)
        next()
        until { it.stage == SafetyStage.RESULT }
        state.value.offers.filterIsInstance<SafetyOffer.Change>().forEach { accept(it, true) }
    }

    /** Every name and every label / explanation word an answer could leave behind (he + en). */
    private val needles: List<String> by lazy {
        val ids = listOf(
            R.string.safety_pregnant,
            R.string.safety_breastfeeding,
            R.string.safety_ed,
            R.string.safety_insulin,
            R.string.safety_kidney,
        )

        fun res(tag: String) = ctx.createConfigurationContext(
            android.content.res.Configuration(ctx.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(tag))
            },
        ).resources
        SafetyAnswer.entries.map { it.name } +
            listOf("en", "iw").flatMap { tag -> ids.map { res(tag).getString(it) } } +
            listOf(
                "SafetyAnswer",
                "pregnan",
                "breastfeed",
                "kidney",
                "eating disorder",
                "insulin",
                "low sugar",
                "הריון",
                "מניקה",
                "הנקה",
                "כליות",
                "הפרעת אכילה",
                "אינסולין",
                "סוכר נמוך",
            )
    }

    private fun assertNoAnswer(where: String, text: String) {
        needles.forEach { assertWithMessage("$where holds „$it“").that(text.contains(it, ignoreCase = true)).isFalse() }
    }

    /** Every column name and every text value of [table], as (column, text). */
    private fun textOf(table: String): List<Pair<String, String>> =
        t.db.query(SimpleSQLiteQuery("SELECT * FROM `$table`")).use { c ->
            val names = c.columnNames.map { it to it }
            val values = buildList {
                while (c.moveToNext()) {
                    (0 until c.columnCount).filter { c.getType(it) == android.database.Cursor.FIELD_TYPE_STRING }
                        .forEach { add(c.columnNames[it] to c.getString(it)) }
                }
            }
            names + values
        }

    /** All of it, after a path. */
    private suspend fun assertNothingStored(path: String) {
        // Room: every table, every text value (the change journal included).
        val tables = t.db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type = 'table'")).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertThat(tables).containsAtLeast("profile", "target_history", "change_journal")
        tables.forEach { table ->
            textOf(table).forEach { (column, text) -> assertNoAnswer("$path: $table.$column", text) }
        }
        assertWithMessage("$path: nothing journaled (A-2)")
            .that(
                t.db.query(SimpleSQLiteQuery("SELECT COUNT(*) FROM change_journal")).use {
                    it.moveToFirst()
                    it.getInt(0)
                },
            )
            .isEqualTo(0)
        // DataStore: the file as bytes, in both encodings a string could take.
        val bytes = settingsFile.readBytes()
        assertNoAnswer("$path: settings file", String(bytes, Charsets.UTF_8))
        assertNoAnswer("$path: settings file", String(bytes, Charsets.ISO_8859_1))
        // DeviceLocalStore: only the flag was added.
        val files = localDir.walkTopDown().filter { it.isFile }.toList()
        files.forEach { assertNoAnswer("$path: ${it.name}", it.readText()) }
        val keys = files.flatMap { f -> f.readLines().filterNot { it.startsWith("#") }.map { it.substringBefore('=') } }
        keys.filter { it.contains("safety", ignoreCase = true) }.forEach { assertThat(it).isEqualTo("safetyCheckDone") }
        // A format-4 backup.
        val backup = BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") }
        val json = backup.exportJson()
        // on purpose (016 T722): the current format (5 since 1.9.7).
        assertThat(json).contains("\"formatVersion\":${app.kalil.backup.FormatConverters.CURRENT}")
        assertNoAnswer("$path: backup", json)
        // The data-repo export.
        val exporter = DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            backup,
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val exported = exporter.export(sinceMillis = null)
        assertThat(exported.map { it.path }).contains("state/now.json")
        exported.forEach { f -> f.bytes?.let { assertNoAnswer("$path: ${f.path}", String(it)) } }
        // Claude's coach context and prompt.
        val loader = CoachContextLoader(
            t.db,
            FoodRepository(t.db, t.dayClock),
            HabitsRepository(t.db, t.dayClock),
            MovementRepository(t.db, t.dayClock),
            InsightsLoader(t.db, t.dayClock),
            FoodKnowledge(ctx),
            t.dayClock,
        )
        listOf("en", "he").forEach { lang ->
            val text = CoachContextBuilder.build(loader.load(lang)!!)
            assertThat(text).isNotEmpty()
            assertNoAnswer("$path: coach $lang", text)
            assertNoAnswer("$path: prompt $lang", CoachContextBuilder.systemPrompt(lang))
        }
        // The log and a crash report built from it.
        val log = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable ?: ""}" }
        assertNoAnswer("$path: log", log)
        val report = CrashLog.report("main", RuntimeException("boom").apply { stackTrace = emptyArray() }, log)
        assertThat(report).contains("Kalil crash report")
        assertNoAnswer("$path: crash report", report)
    }

    @Test
    fun `F75_E3 SCC4_onboarding_accept every answer, every offer accepted and applied`() = runTest {
        seed()
        val vm = vm()
        vm.answerAll()
        vm.apply()
        vm.until { it.stage == SafetyStage.APPLIED }
        assertThat(t.db.profileDao().get()!!.mode).isEqualTo(Mode.MAINTENANCE)
        vm.continueAfterApply()
        vm.until { it.finished }
        assertThat(local.safetyCheckDone()).isTrue()
        assertNothingStored("accept")
    }

    @Test
    fun `F75_E3 SCC4_decline every answer, every offer ticked, then „לא עכשיו“`() = runTest {
        seed()
        val vm = vm()
        vm.answerAll()
        vm.decline()
        vm.until { it.finished }
        assertNothingStored("decline")
    }

    @Test
    fun `F75_E3 SCC4_settings the way back, then kidney and breastfeeding applied and undone`() = runTest {
        seed()
        profiles.save(t.db.profileDao().get()!!.copy(mode = Mode.MAINTENANCE))
        val back = vm()
        back.next()
        back.until { it.stage == SafetyStage.RESULT }
        back.accept(SafetyOffer.BackToLoss, true)
        back.apply()
        back.until { it.stage == SafetyStage.APPLIED }
        back.continueAfterApply()
        back.until { it.finished }
        val again = vm()
        again.toggle(SafetyAnswer.KIDNEY)
        again.toggle(SafetyAnswer.BREASTFEEDING)
        again.next()
        again.until { it.stage == SafetyStage.RESULT }
        again.state.value.offers.filterIsInstance<SafetyOffer.Change>().forEach { again.accept(it, true) }
        again.apply()
        again.until { it.stage == SafetyStage.APPLIED }
        again.undo()
        again.until { it.stage == SafetyStage.RESULT && !it.busy }
        again.decline()
        again.until { it.finished }
        assertNothingStored("settings")
    }

    @Test
    fun `F75_E3 SCC4_card ✕ writes the flag only, the card stays away`() = runTest {
        seed()
        val card = SafetyCardViewModel(profiles, local).also { made += it }
        card.refresh()
        val end = System.currentTimeMillis() + WAIT_MS
        while (!card.show.value && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertThat(card.show.value).isTrue()
        card.dismiss()
        assertThat(card.show.value).isFalse()
        while (!local.safetyCheckDone() && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertThat(local.safetyCheckDone()).isTrue()
        card.refresh()
        Thread.sleep(POLL_MS * 10)
        assertThat(card.show.value).isFalse()
        assertNothingStored("card")
    }

    @Test
    fun `F75_E3 SCC4_process_death answers chosen, offers ticked, the process ends - nothing was written`() = runTest {
        seed()
        val before = t.db.profileDao().get()
        val vm = vm()
        vm.answerAll()
        // The process dies here: the view model is never finished (no onCleared on a killed process).
        assertThat(local.safetyCheckDone()).isFalse()
        assertThat(t.db.profileDao().get()).isEqualTo(before)
        assertNothingStored("process death")
        assertThat(vm().state.value).isEqualTo(SafetyUiState()) // the restarted check starts clean
    }

    @Test
    fun `F75_E3 SCC4 the search finds a planted answer - in Room and in the device-local files`() = runTest {
        seed()
        local.markSafetyCheckDone()
        val note = t.db.foodEntryDao().all().first().copy(note = "Kidney disease")
        t.db.foodEntryDao().upsert(note)
        assertThat(
            runCatching {
                assertNothingStored("planted")
            }.exceptionOrNull(),
        ).isInstanceOf(AssertionError::class.java)
        t.db.foodEntryDao().upsert(note.copy(note = null))
        File(localDir, "planted.properties").writeText("x=BREASTFEEDING\n")
        assertThat(
            runCatching {
                assertNothingStored("planted")
            }.exceptionOrNull(),
        ).isInstanceOf(AssertionError::class.java)
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val POLL_MS = 10L
    }
}
