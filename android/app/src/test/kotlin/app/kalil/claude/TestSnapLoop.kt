package app.kalil.claude

import app.kalil.data.local.DeviceLocalStore
import kotlin.io.path.createTempDirectory

/** P-04: a real [SnapLoop] on a throw-away folder, for view models built by hand in tests. */
fun testSnapLoop(): SnapLoop = SnapLoop(DeviceLocalStore(createTempDirectory("snap-loop").toFile())) { 0L }
