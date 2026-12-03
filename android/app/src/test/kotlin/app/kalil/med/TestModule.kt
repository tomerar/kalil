package app.kalil.med

import android.content.Context
import app.kalil.data.TestDb
import app.kalil.notify.AlarmCoordinator

/** A [ModuleState] over a [TestDb] without Hilt (the coordinator is a local one). */
fun testModuleState(ctx: Context, t: TestDb) =
    ModuleState(ctx, t.db, MedicationRepository(t.db, t.dayClock)) { AlarmCoordinator.local(ctx, t.db, t.dayClock) }
