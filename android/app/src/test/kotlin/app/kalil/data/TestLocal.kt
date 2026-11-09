package app.kalil.data

import app.kalil.data.local.DeviceLocalStore

/** A fresh install's device-local store (noBackupFilesDir) in a temp folder. */
fun testLocal(): DeviceLocalStore = DeviceLocalStore(kotlin.io.path.createTempDirectory("kalil-local").toFile())
