package app.kalil.med

import app.kalil.core.med.Severity
import app.kalil.core.med.SideEffects
import app.kalil.core.med.Symptom
import app.kalil.core.med.SymptomLog
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** A logged chip: its Undo (P9) and whether the care card opens by itself now (FR-RX34). */
data class SymptomLogged(val undo: MedUndo, val openCareCard: Boolean)

/**
 * 009 T569 (FR-RX30, RX31, RX34): one chip write for both places (the medication screen and Today's link). The care
 * card's self-opening triggers are remembered on this device only, so each opens it once.
 */
@Singleton
class SideEffectWrites
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val local: DeviceLocalStore,
        private val clock: DayClock,
    ) {
        suspend fun log(symptom: Symptom, severity: Severity, note: String? = null): SymptomLogged {
            val (_, undo) = repo.logSymptom(symptom, severity, note)
            val today = LocalDate.parse(clock.today())
            val logs = repo.sideEffectsSince(today.minusDays(1).toString()).map { it.log() }
            val key = SideEffects.careCardDue(logs, SymptomLog(today, symptom, severity), local.careCardShown())
            key?.let { local.markCareCardShown(it) }
            return SymptomLogged(undo, openCareCard = key != null)
        }
    }

fun MedSideEffectEntity.log(): SymptomLog = SymptomLog(LocalDate.parse(logicalDay), symptom, severity)
