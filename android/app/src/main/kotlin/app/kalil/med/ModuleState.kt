package app.kalil.med

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import app.kalil.R
import app.kalil.data.KalilDatabase
import app.kalil.notify.AlarmCoordinator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * 009 T562 (FR-RX01…RX08, P13, A-5, A-7): whether the medication module is on — the `med_settings` row, absent = off.
 * Every module entry point reads [enabled] (through `ModuleGate`). It also keeps what follows the state: the
 * notification channel (exists exactly while on, A-5), the in-memory names for crash reports (A-7), the summary
 * files (gone when off, FR-RX47) and the alarms (one recompute after each change).
 */
@Singleton
class ModuleState
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val repo: MedicationRepository,
        private val alarms: Provider<AlarmCoordinator>,
    ) {
        /** On or off; a restore or another writer changes it through Room, so every screen follows at once. */
        val enabled: Flow<Boolean> = db.medSettingsDao().observe().map { it?.enabled == true }.distinctUntilChanged()

        suspend fun isOn(): Boolean = db.medSettingsDao().get()?.enabled == true

        /** App start: the channel and the names follow the stored state, then every change of it (a restore too). */
        fun start(scope: CoroutineScope) {
            scope.launch { enabled.collect { on -> runCatching { syncChannel(on) } } }
            scope.launch {
                combine(
                    db.medicationDao().observeLive(),
                    db.medDoseDao().observeLive(),
                    db.medSideEffectDao().observeSince(""),
                    db.medTaskDao().observeLive(),
                ) { m, d, e, t -> MedNames.of(m, d, e, t) }.collect { MedNames.update(it) }
            }
            // A saved, ended or edited medication and every answer (Today's card, Undo, a restore) re-plan the dose
            // reminders at once: an early answer skips its due, an undone one is due again (F47 R1).
            scope.launch {
                combine(
                    db.medicationDao().observeLive(),
                    db.medDoseDao().observeLive(),
                    db.medTaskDao().observeLive(), // T571: a new, done or deleted task re-plans its reminder
                ) { m, d, t -> Triple(m, d, t) }
                    .distinctUntilChanged().drop(1)
                    .collect { (meds, doses, _) ->
                        // FR-MA57 (A-11): a mark anywhere clears that due's dose, follow-up and evening notices.
                        runCatching {
                            app.kalil.notify.MedAlarmPlanner.clearAnswered(context, doses.map { it.id }.toSet())
                        }
                        // Review R-5: ended, turned off or moved — its posted notices go too.
                        runCatching { app.kalil.notify.MedAlarmPlanner.clearStale(context, meds) }
                        runCatching { alarms.get().recompute() }
                    }
            }
        }

        /** The switch (FR-RX04, RX05): returns the Undo for the snackbar. */
        suspend fun setEnabled(on: Boolean): MedUndo {
            val undo = repo.setEnabled(on)
            settled(on)
            return undo
        }

        /** false = a medication stayed ended (A-20: 5 already active). */
        suspend fun undo(token: MedUndo): Boolean {
            val all = repo.undo(token)
            settled(isOn())
            return all
        }

        /**
         * FR-RX06 + A-8: every module row a scrubbed tombstone, the module off. [deleted] runs once the data is gone,
         * before the channel and the alarms settle (016 T734d: the area closes without waiting for them).
         */
        suspend fun deleteAll(deleted: suspend () -> Unit = {}) {
            repo.deleteAll()
            deleted()
            settled(false)
        }

        private suspend fun settled(on: Boolean) {
            runCatching { syncChannel(on) }
            if (!on) SummaryFiles.clear(context)
            runCatching { alarms.get().recompute() }
        }

        /**
         * A-5: creating an existing channel is a no-op; off deletes it, so the system list never shows it. 016 FR-MA51:
         * the quiet channel for the evening notice follows the same rule.
         */
        fun syncChannel(on: Boolean) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (on) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL,
                        context.getString(R.string.med_channel_name),
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE },
                )
                nm.createNotificationChannel(
                    NotificationChannel(
                        QUIET_CHANNEL,
                        context.getString(R.string.medx_ch_quiet),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply { lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE },
                )
            } else {
                nm.deleteNotificationChannel(CHANNEL)
                nm.deleteNotificationChannel(QUIET_CHANNEL)
            }
        }

        companion object {
            /** Design-system §10: fixed once created on a device. */
            const val CHANNEL = "medication"

            /** 016 FR-MA51: the evening notice's low channel (= `MedAlarmPlanner.QUIET_CHANNEL`). */
            const val QUIET_CHANNEL = app.kalil.notify.MedAlarmPlanner.QUIET_CHANNEL
        }
    }

/** FR-RX47: the visit summary's files live only in `cache/summary/` — swept after 24 h and when the module goes off. */
object SummaryFiles {
    private const val DIR = "summary"
    const val MAX_AGE_MS = 24 * 60 * 60 * 1000L

    fun dir(context: Context): File = File(context.cacheDir, DIR)

    fun clear(context: Context) {
        dir(context).deleteRecursively()
    }

    /** The start-of-app sweep (the `HandoffPhotos.sweep` pattern). */
    fun sweep(context: Context, now: Long) {
        dir(context).listFiles().orEmpty().filter { now - it.lastModified() > MAX_AGE_MS }.forEach { it.delete() }
    }
}
