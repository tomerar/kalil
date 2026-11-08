package app.kalil.qa

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.BuildConfig
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.KalilDatabaseFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Properties

/**
 * QA F13 (updates & signing, D-04, P0-02). The versionCode scheme is the one documented in
 * android/version.properties (re-stated here, never read from the build script), so a change to
 * app/build.gradle.kts that breaks "every update installs in place" fails here. The device half of G1
 * (adb install over the previous build) and E1 stay manual (ops/manual-tests.md).
 */
@RunWith(AndroidJUnit4::class)
class F13UpdateFlowTest {
    private fun base(major: Int, minor: Int, patch: Int) = major * 10_000 + minor * 100 + patch

    private fun release(base: Int) = base * 1000 + 999

    /** [tagged] = tag v<base> already exists (KALIL_VERSION_RELEASED): dev builds count as the next patch. */
    private fun dev(base: Int, run: Int, tagged: Boolean = false) =
        (if (tagged) base + 1 else base) * 1000 + minOf(run, 998)

    private fun local(base: Int) = base * 1000

    /** Android refuses only a lower versionCode (INSTALL_FAILED_VERSION_DOWNGRADE). */
    private fun assertEachInstallsOverThePrevious(codes: List<Int>) =
        codes.zipWithNext().forEach { (old, new) -> assertThat(new).isAtLeast(old) }

    @Test
    fun `F13_G1 the owner's real update path installs in place at every step`() {
        val v060 = base(0, 6, 0)
        val v070 = base(0, 7, 0)
        val v080 = base(0, 8, 0)
        assertEachInstallsOverThePrevious(
            listOf(
                release(v060), // tag v0.6.0
                dev(v070, run = 41), // main after the bump to 0.7.0
                dev(v070, run = 57),
                release(v070), // tag v0.7.0 over dev builds of the same version
                dev(v070, run = 58, tagged = true), // dev build over the release it came after
                dev(v070, run = 90, tagged = true),
                release(base(0, 7, 1)), // a patch release
                dev(v080, run = 91),
                release(v080),
            ),
        )
        assertThat(release(v070)).isGreaterThan(dev(v070, run = 998)) // the tag beats every dev build of it
    }

    @Test
    fun `F13_G1 data survives an update - the on-disk database reopens with every row (no destructive fallback)`() =
        runTest {
            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            val before = KalilDatabaseFactory.create(ctx)
            BackupSeed.seed(before)
            val counts = counts(before)
            before.close() // the old process dies when the update is installed

            val after = KalilDatabaseFactory.create(ctx) // the new version opens the same file
            assertThat(counts(after)).isEqualTo(counts)
            assertThat(after.profileDao().get()).isNotNull()
            after.close()
            assertThat(ctx.getDatabasePath(KalilDatabase.NAME).exists()).isTrue()
        }

    private suspend fun counts(db: KalilDatabase) = mapOf(
        "food" to db.foodEntryDao().all().size,
        "water" to db.waterEntryDao().all().size,
        "weight" to db.weightEntryDao().all().size,
        "messages" to db.claudeMessageDao().all().size,
    )

    @Test
    fun `F13_B1 versionCode ordering across dev, release and local builds`() {
        val v070 = base(0, 7, 0)
        // Dev builds of one version only grow with the CI run number and are clamped below the tag.
        assertThat((1..2000).map { dev(v070, it) }).isInOrder()
        assertThat(dev(v070, 999)).isEqualTo(dev(v070, 998))
        assertThat(dev(v070, 5000)).isLessThan(release(v070))
        // After the tag: dev builds count as the next patch → above the tag, below that patch's release.
        assertThat(dev(v070, 1, tagged = true)).isGreaterThan(release(v070))
        assertThat(dev(v070, 5000, tagged = true)).isLessThan(release(base(0, 7, 1)))
        // Minor / major bumps always win; local builds sit below every CI build of the same version.
        assertThat(release(base(0, 7, 98))).isLessThan(dev(base(0, 8, 0), 1))
        assertThat(release(base(0, 99, 98))).isLessThan(dev(base(1, 0, 0), 1))
        assertThat(local(v070)).isLessThan(dev(v070, 1))
        assertThat(local(v070)).isGreaterThan(release(base(0, 6, 99)))
        // Google Play's ceiling (2,100,000,000) leaves room for 200 major versions.
        assertThat(release(base(200, 99, 98)).toLong()).isLessThan(2_100_000_000L)
    }

    @Test
    fun `F13_B1 this build's versionCode follows the documented scheme`() {
        assumeTrue(
            "checks local builds; CI dev/release builds set KALIL_CHANNEL",
            System.getenv("KALIL_CHANNEL") == null,
        )
        val props = Properties().apply { File("../version.properties").inputStream().use { load(it) } }
        val (major, minor, patch) = listOf("MAJOR", "MINOR", "PATCH").map { props.getProperty(it).toInt() }
        assertThat(minor).isLessThan(100)
        assertThat(patch).isLessThan(99)
        assertThat(BuildConfig.VERSION_CODE).isEqualTo(local(base(major, minor, patch)))
        assertThat(BuildConfig.VERSION_NAME).startsWith("$major.$minor.$patch-local")
    }
}
