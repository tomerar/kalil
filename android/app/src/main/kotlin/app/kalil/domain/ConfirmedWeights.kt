package app.kalil.domain

import app.kalil.core.model.MeasureSource
import app.kalil.data.entity.WeightEntryEntity
import java.time.LocalDate

/**
 * Which weigh-ins count even when far off the trend (plan.md §2 "confirm"): the ones the owner typed
 * (the dialog asks before saving an unusual value). Imports stay unconfirmed. One rule for the weekly
 * update and Progress, so both always see the same trend.
 */
object ConfirmedWeights {
    fun days(rows: List<WeightEntryEntity>): Set<LocalDate> =
        rows.filter {
            it.deletedAt == null && it.source == MeasureSource.MANUAL
        }.map { LocalDate.parse(it.logicalDay) }.toSet()
}
