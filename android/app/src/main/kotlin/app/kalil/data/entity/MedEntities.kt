package app.kalil.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.Ingredient
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.core.model.Versioned
import kotlinx.serialization.Serializable

/*
 * 009 (D-81, schema 5, plan §1): the optional medication module's five tables. They are written only by
 * `MedicationRepository`, never exported to the data repo (BackupScope.REPO, FR-RX52), and listed in [MedTables].
 * No personal medical detail in the repo: fixtures use invented names only.
 */

/** The module's table names — the one list a scope filter or a privacy test reads. */
object MedTables {
    val ALL = listOf("med_settings", "medication", "med_dose", "med_side_effect", "med_task", "med_hunger")
}

/**
 * The singleton (`id = "med"`) that says the module is on (FR-RX08). Absent row = off. [offRangesJson] (A-10):
 * `[{from, to}]` epoch millis, the stretches it was off (`to` null while off). [summaryOffers]: the offers already
 * made (`week4`, `task:<id>`), comma-separated.
 */
@Serializable
@Entity(tableName = "med_settings")
data class MedSettingsEntity(
    @PrimaryKey override val id: String = ID,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val enabled: Boolean,
    val enabledAt: Long? = null,
    val introSeenAt: Long? = null,
    /** The end day (yyyy-MM-dd) of the last summary he shared — the next one starts there. */
    val lastSummaryTo: String? = null,
    @ColumnInfo(defaultValue = "") val summaryOffers: String = "",
    @ColumnInfo(defaultValue = "[]") val offRangesJson: String = "[]",
) : Versioned {
    companion object {
        const val ID = "med"
    }
}

/**
 * One medication (FR-RX10). [doseText] is his own words as prescribed — never parsed, compared or validated beyond
 * length (FR-RX70). [weekday] ISO 1–7 (WEEKLY), [timeMin] minutes of the day; [notifSlot] 0–4 the stable
 * notification slot; [sitesOff] the `SitesOff` codec; [doseChangesJson] the `DoseChanges` codec.
 */
@Serializable
@Entity(tableName = "medication")
data class MedicationEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val name: String,
    val form: MedForm,
    val schedule: MedSchedule,
    val weekday: Int? = null,
    val timeMin: Int? = null,
    val doseText: String,
    @ColumnInfo(defaultValue = "[]") val doseChangesJson: String = "[]",
    val instructions: String? = null,
    val leafletUrl: String? = null,
    val startDay: String,
    val endedDay: String? = null,
    @ColumnInfo(defaultValue = "") val sitesOff: String = "",
    val reminderOn: Boolean,
    val notifSlot: Int,
    val sortOrder: Int,
    /** 016 FR-MA102 (schema 7): the active ingredient he chose; null = other / not sure. Never parsed from text. */
    val ingredient: Ingredient? = null,
    /** 016 FR-MA104: the current amount in mg he typed, for the estimate chart only (D-120); null = not given. */
    val doseMg: Double? = null,
    /** 016 FR-MA51: the evening-before notice (weekly only) and its clock minute (default 20:00). */
    @ColumnInfo(defaultValue = "1") val eveOn: Boolean = true,
    @ColumnInfo(defaultValue = "1200") val eveMin: Int = DEFAULT_EVE_MIN,
    /** 016 FR-MA63: doses per pen / pack; null = not counting. */
    val supplyPerPack: Int? = null,
    /** 016 FR-MA63: the count he set at [supplySetAt]; doses left are derived (Supply.left), never a running number. */
    val supplyCount: Int? = null,
    val supplySetAt: Long? = null,
) : Versioned {
    companion object {
        const val DEFAULT_EVE_MIN = 20 * 60
    }
}

/**
 * A dose answer or log (FR-RX13). A scheduled answer's id is `dose-<medicationId>-<dueLocalDate>` (A-2, one row per due
 * on every device); an extra log gets a UUID. [status] null = an unknown status from a newer Kalil („לא ידוע“).
 * [doseText] is the text as it was when logged, so history never rewrites the past.
 */
@Serializable
@Entity(tableName = "med_dose", indices = [Index("medicationId", "dueAt")])
data class MedDoseEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val medicationId: String,
    val logicalDay: String,
    val dueAt: Long? = null,
    val takenAt: Long? = null,
    val status: DoseStatus? = null,
    val doseText: String,
    val site: InjectionSite? = null,
    val note: String? = null,
    /** 016 FR-MA104/A-17 (schema 7): the mg in effect for the due's date when marked; null = none given. */
    val doseMg: Double? = null,
) : Versioned

/**
 * 016 FR-MA82 (D-126, schema 7): how hungry he was on one logical day, 0–10, optional. Id `hunger-<yyyy-MM-dd>`: one
 * value per day, answering again replaces it (journaled). Module data: never in the data repo (D-79).
 */
@Serializable
@Entity(tableName = "med_hunger", indices = [Index("logicalDay")])
data class MedHungerEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    val value: Int,
) : Versioned {
    companion object {
        fun idOf(day: String) = "hunger-$day"
    }
}

/** One symptom on one day (FR-RX31): id `se-<day>-<SYMPTOM>`, OTHER a UUID. Never tied to a medication. */
@Serializable
@Entity(tableName = "med_side_effect", indices = [Index("logicalDay")])
data class MedSideEffectEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    val loggedAt: Long,
    val symptom: Symptom,
    val severity: Severity,
    val note: String? = null,
) : Versioned

/** A medical task (FR-RX60…RX63): an optional date, reminder (days before at a minute), repeat and done time. */
@Serializable
@Entity(tableName = "med_task", indices = [Index("dueDay")])
data class MedTaskEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val kind: MedTaskKind,
    val title: String? = null,
    val dueDay: String? = null,
    val remindDaysBefore: Int? = null,
    val remindAtMin: Int? = null,
    val repeatMonths: Int? = null,
    val doneAt: Long? = null,
    val note: String? = null,
) : Versioned
