package app.kalil.qa

import app.kalil.core.model.AiStatus
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Mode
import app.kalil.core.target.Sex
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.StepDayEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.entity.WorkoutLogEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * T103 persona fixtures (qa-strategy §8): deterministic owner-like histories, never real data.
 * Same seed → same rows → same backup file (`fixtures/personas/<name>.json`).
 * "Today" for every persona is [TODAY] (2026-11-07, Bangkok +07:00).
 */
object Personas {
    val TODAY: LocalDate = LocalDate.of(2026, 11, 7)
    const val BANGKOK = 420

    enum class Persona(val file: String) {
        NEW_USER("new-user-day1"),
        STEADY_30("steady-30-days"),
        MESSY_LOGGER("messy-logger"),
        FASTING_16_8("fasting-16-8"),
        TRAVELLER("traveller"),
        GOAL_TO_MAINTENANCE("goal-to-maintenance"),
    }

    suspend fun seed(db: KalilDatabase, persona: Persona) {
        val b = Builder(db, Random(persona.ordinal + SEED))
        when (persona) {
            Persona.NEW_USER -> b.profile(Mode.LOSS)
            Persona.STEADY_30 -> b.steady(DAYS_30)
            Persona.MESSY_LOGGER -> b.messy()
            Persona.FASTING_16_8 -> b.fasting()
            Persona.TRAVELLER -> b.traveller()
            Persona.GOAL_TO_MAINTENANCE -> b.maintenance()
        }
    }

    private const val SEED = 2026
    private const val DAYS_30 = 30

    private class Builder(val db: KalilDatabase, val rnd: Random) {
        private var n = 0

        private fun id(p: String) = "$p-${++n}"

        private fun at(day: LocalDate, minute: Int, offset: Int = BANGKOK): Long =
            day.atTime(LocalTime.of((minute / 60) % 24, minute % 60))
                .plusDays((minute / (24 * 60)).toLong())
                .toInstant(ZoneOffset.ofTotalSeconds(offset * 60)).toEpochMilli()

        suspend fun profile(mode: Mode, language: Language = Language.EN) {
            val t = at(TODAY.minusDays(60), 9 * 60)
            db.profileDao().upsert(
                ProfileEntity(
                    createdAt = t,
                    updatedAt = t,
                    sex = Sex.MALE,
                    birthYear = 1988,
                    heightCm = 178.0,
                    activityLevel = ActivityLevel.LIGHT,
                    goalWeightKg = 85.0,
                    paceKgPerWeek = 0.5,
                    proteinTargetG = 140,
                    manualTargetKcal = null,
                    mode = mode,
                    language = language,
                ),
            )
            listOf(
                Triple(MealSlot.BREAKFAST, 7 * 60 + 30, 9 * 60),
                Triple(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60),
                Triple(MealSlot.DINNER, 19 * 60, 20 * 60 + 30),
            ).forEach { (slot, from, to) ->
                db.mealWindowDao().upsert(MealWindowEntity(id("mw"), t, t, null, slot.name, slot, from, to, ALL_DAYS))
            }
        }

        suspend fun meal(
            day: LocalDate,
            minute: Int,
            slot: MealSlot,
            kcal: Int,
            offset: Int = BANGKOK,
            off: Boolean = false,
        ): String {
            val t = at(day, minute, offset)
            val e = id("e")
            db.foodEntryDao().upsert(
                FoodEntryEntity(
                    e,
                    t,
                    t,
                    null,
                    t,
                    offset,
                    day.toString(),
                    slot,
                    FoodSource.MANUAL,
                    null,
                    AiStatus.NONE,
                    off,
                ),
            )
            val p = (kcal * PROTEIN_SHARE / 4).roundToInt().toDouble()
            db.foodItemDao().upsert(
                FoodItemEntity(
                    id("i"),
                    t,
                    t,
                    null,
                    e,
                    "${slot.name.lowercase()} plate",
                    350.0,
                    kcal.toDouble(),
                    p,
                    kcal * 0.45 / 4,
                    kcal * 0.3 / 9,
                    ItemOrigin.MANUAL,
                ),
            )
            return e
        }

        suspend fun water(day: LocalDate, ml: Int, offset: Int = BANGKOK) {
            val t = at(day, 15 * 60, offset)
            db.waterEntryDao().upsert(WaterEntryEntity(id("w"), t, t, null, t, offset, day.toString(), ml))
        }

        suspend fun weight(day: LocalDate, kg: Double, source: MeasureSource = MeasureSource.MANUAL) {
            val t = at(day, 7 * 60 + 10)
            db.weightEntryDao().upsert(
                WeightEntryEntity(
                    id("kg"),
                    t,
                    t,
                    null,
                    day.toString(),
                    (kg * 10).roundToInt() / 10.0,
                    source,
                ),
            )
        }

        suspend fun steady(days: Int) {
            profile(Mode.LOSS)
            for (k in days downTo 1) {
                val day = TODAY.minusDays(k.toLong())
                meal(day, 8 * 60, MealSlot.BREAKFAST, 450 + rnd.nextInt(80))
                meal(day, 13 * 60, MealSlot.LUNCH, 650 + rnd.nextInt(120))
                meal(day, 19 * 60 + 30, MealSlot.DINNER, 600 + rnd.nextInt(150))
                water(day, 2000 + rnd.nextInt(6) * 100)
                weight(day, 93.0 - (days - k) * 0.05 + rnd.nextDouble(-0.3, 0.3))
                if (day.dayOfWeek.value % 2 == 0) {
                    val t = at(day, 18 * 60)
                    db.workoutLogDao().upsert(
                        WorkoutLogEntity(id("wl"), t, t, null, day.toString(), WorkoutType.GYM, 45),
                    )
                }
                db.stepDayDao().upsert(
                    StepDayEntity(
                        id("s"),
                        at(day, 23 * 60),
                        at(day, 23 * 60),
                        null,
                        day.toString(),
                        6000 + rnd.nextInt(4000),
                    ),
                )
            }
        }

        /** Gaps, edits, a deletion, late-night and after-midnight snacks with check-ins. */
        suspend fun messy() {
            profile(Mode.LOSS, Language.HE)
            for (k in 21 downTo 1) {
                if (k % 4 == 0) continue // a day without logging
                val day = TODAY.minusDays(k.toLong())
                meal(day, 13 * 60, MealSlot.LUNCH, 700 + rnd.nextInt(200))
                if (k % 3 == 0) {
                    val late = meal(day, 23 * 60 + 30, MealSlot.SNACK, 300, off = true)
                    db.checkInDao().upsert(
                        CheckInEntity(
                            id("c"),
                            at(day, 23 * 60 + 31),
                            at(day, 23 * 60 + 31),
                            null,
                            at(
                                day,
                                23 * 60 + 31,
                            ),
                            CheckInReason.BORED,
                            late,
                        ),
                    )
                }
                // 01:00 the next morning — still the same logical day
                if (k % 5 == 0) meal(day, 25 * 60, MealSlot.SNACK, 250, off = true)
                if (k % 7 == 0) weight(day, 94.0 - k * 0.02)
            }
            // An edited entry and a deleted one (tombstone).
            val edited = meal(TODAY.minusDays(1), 20 * 60, MealSlot.DINNER, 900)
            db.foodEntryDao().get(edited)?.let {
                db.foodEntryDao().upsert(it.copy(updatedAt = it.updatedAt + EDIT, note = "less rice"))
            }
            val gone = meal(TODAY.minusDays(1), 16 * 60, MealSlot.SNACK, 200)
            db.foodEntryDao().get(gone)?.let {
                db.foodEntryDao().upsert(
                    it.copy(
                        updatedAt = it.updatedAt + EDIT,
                        deletedAt =
                            it.updatedAt + EDIT,
                    ),
                )
            }
        }

        suspend fun fasting() {
            steady(21)
            val t = at(TODAY.minusDays(21), 9 * 60)
            db.fastingConfigDao().upsert(
                FastingConfigEntity(
                    createdAt = t,
                    updatedAt = t,
                    mode = FastingMode.INTERMITTENT,
                    windowStartMin =
                        12 * 60,
                    windowEndMin = 20 * 60,
                    preset = "16:8",
                ),
            )
            for (k in 21 downTo 1) {
                val day = TODAY.minusDays(k.toLong())
                val start = at(day, 20 * 60)
                val planned = start + FAST_16H
                val broken = k % 9 == 0
                db.fastLogDao().upsert(
                    FastLogEntity(
                        id("f"),
                        start,
                        planned,
                        null,
                        start,
                        planned,
                        if (broken) start + 10 * HOUR else planned,
                        if (broken) FastStatus.BROKEN_EARLY else FastStatus.COMPLETED,
                    ),
                )
            }
        }

        /** Bangkok → London → Tel Aviv: entries keep their own offset and logical day. */
        suspend fun traveller() {
            profile(Mode.LOSS)
            for (k in 9 downTo 1) {
                val day = TODAY.minusDays(k.toLong())
                val offset = when {
                    k > 6 -> BANGKOK
                    k > 3 -> 0
                    else -> 120
                }
                meal(day, 8 * 60, MealSlot.BREAKFAST, 450, offset)
                meal(day, 13 * 60, MealSlot.LUNCH, 700, offset)
                water(day, 1800, offset)
            }
        }

        /** Reached the goal 2 weeks ago, switched to maintenance; a small regain this week. */
        suspend fun maintenance() {
            profile(Mode.MAINTENANCE)
            for (k in 28 downTo 1) {
                val day = TODAY.minusDays(k.toLong())
                meal(day, 13 * 60, MealSlot.LUNCH, 900 + rnd.nextInt(100))
                meal(day, 19 * 60 + 30, MealSlot.DINNER, 900 + rnd.nextInt(100))
                weight(day, if (k > 14) 86.0 - (28 - k) * 0.08 else 84.9 + (14 - k) * 0.05)
            }
            listOf(TODAY.minusDays(20), TODAY.minusDays(13), TODAY.minusDays(6)).forEachIndexed { i, week ->
                val t = at(week, 9 * 60)
                db.targetHistoryDao().upsert(
                    TargetHistoryEntity(
                        id("t"),
                        t,
                        t,
                        null,
                        week.toString(),
                        2450,
                        if (i ==
                            0
                        ) {
                            1950
                        } else {
                            2450
                        },
                        13,
                        if (i == 0) "UPDATED" else "MAINTENANCE",
                        1,
                    ),
                )
            }
        }

        companion object {
            const val ALL_DAYS = 127
            const val PROTEIN_SHARE = 0.25
            const val EDIT = 3_600_000L
            const val HOUR = 3_600_000L
            const val FAST_16H = 16 * HOUR
        }
    }
}
