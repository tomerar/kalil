package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * T103: persona fixtures are generated deterministically and committed under
 * `src/test/resources/fixtures/personas/`. This test regenerates each one and compares; run with
 * `-Pkalil.writeFixtures=true` (system property `kalil.writeFixtures`) to rewrite them on purpose.
 * Every fixture also restores into a fresh database (contract: all fixtures restore).
 */
@RunWith(AndroidJUnit4::class)
class PersonaFixturesTest {
    private val dir = File("src/test/resources/fixtures/personas")

    private suspend fun generate(p: Personas.Persona): String {
        val t = TestDb()
        try {
            Personas.seed(t.db, p)
            return BackupSerializer(t.db, t.clock, appVersion = "0.7.0", deviceId = "persona").export()
        } finally {
            t.close()
        }
    }

    @Test
    fun `persona fixtures are deterministic, committed and restore`() = runTest {
        val write = System.getProperty("kalil.writeFixtures") == "true"
        for (p in Personas.Persona.entries) {
            val text = generate(p)
            assertWithMessage("${p.file}: same seed, same file").that(generate(p)).isEqualTo(text)
            val file = File(dir, "${p.file}.json")
            if (write) {
                dir.mkdirs()
                file.writeText(text)
            }
            assertWithMessage("${p.file}.json is committed and current (regenerate with kalil.writeFixtures)")
                .that(file.takeIf { it.exists() }?.readText()).isEqualTo(text)
            val target = TestDb()
            try {
                BackupSerializer(target.db, target.clock, appVersion = "0.7.0", deviceId = "t").run {
                    restore(parse(file.readText()), RestoreMode.REPLACE)
                }
                assertWithMessage("${p.file} restores").that(target.db.profileDao().get()).isNotNull()
            } finally {
                target.close()
            }
        }
    }
}
