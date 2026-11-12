package app.kalil.data

import app.kalil.data.local.DeviceLocalStore
import java.io.File
import kotlin.io.path.createTempDirectory

/** R2-10: one parent folder per test JVM, removed with everything in it when the JVM exits. */
private val testRoot: File by lazy {
    createTempDirectory("kalil-test").toFile().also { root ->
        Runtime.getRuntime().addShutdownHook(Thread { root.deleteRecursively() })
    }
}

/** A fresh throw-away folder under [testRoot] (never left behind in the system temp folder). */
fun testTempDir(prefix: String): File = createTempDirectory(testRoot.toPath(), prefix).toFile()

/** A fresh install's device-local store (noBackupFilesDir) in a temp folder. */
fun testLocal(): DeviceLocalStore = DeviceLocalStore(testTempDir("kalil-local"))
