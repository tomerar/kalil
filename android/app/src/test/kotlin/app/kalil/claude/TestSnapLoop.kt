package app.kalil.claude

import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.testTempDir

/** P-04: a real [SnapLoop] on a throw-away folder, for view models built by hand in tests (R2-10: cleaned at exit). */
fun testSnapLoop(): SnapLoop = SnapLoop(DeviceLocalStore(testTempDir("snap-loop"))) { 0L }
