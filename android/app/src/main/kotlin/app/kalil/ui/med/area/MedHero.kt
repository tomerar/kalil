package app.kalil.ui.med.area

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTile
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.STACK_FONT_SCALE
import app.kalil.ui.components.byContent
import app.kalil.ui.components.isolate
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The hero's buttons (each opens or writes; FR-MA20, FR-MA43, FR-MA44). */
class MedHeroActions(
    /** DUE „שעה או מקום אחר“ and BETWEEN „לקחתי מוקדם“: the mark sheet (T731). */
    val onSheet: () -> Unit = {},
    /** LATE „לא לקחתי“ (FR-MA44). */
    val onSkip: () -> Unit = {},
    /** FR-MA21: „פתח את העלון“ (his own link). */
    val onLeaflet: (String) -> Unit = {},
    /** 1.9.8 BUG-209: the site chip („האחרונה: …“, „מקום: …“) opens Tools › History, where a dose is corrected. */
    val onHistory: () -> Unit = {},
)

/** One hero's words (FR-MA20 table, FR-MA30). */
private class HeroWords(
    val kicker: String?,
    val big: String,
    val lines: List<String>,
    val chip: String? = null,
)

/**
 * 016 T730b (FR-MA20…MA35, A-3, A-4, A-24, A-26): the hero — kicker, the big line, the facts, the site chip, its one
 * secondary button and, for a weekly plan, the 118 dp week ring with its centred block (FR-MA23). The instructions box
 * shows in LATE, and in DUE after a late previous mark (A-26) — his own words, never a rule of Kalil's (D-80).
 * At ≥ 150 %
 * font the ring stacks under the words (A-21). No bubble (FR-MA05).
 */
@Composable
fun MedHero(
    hero: MedHeroUi,
    now: Long,
    zone: ZoneId,
    dsh: Int,
    actions: MedHeroActions,
    modifier: Modifier = Modifier,
) {
    val roles = KalilTheme.area.med
    val words = heroWords(hero, now, zone, dsh)
    val weekly = hero.schedule == MedSchedule.WEEKLY
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val kind = hero.state.kind
    val instructions = kind == HeroKind.LATE || (kind == HeroKind.DUE && hero.state.previousLate != null)
    Surface(
        color = roles.container,
        contentColor = roles.onContainer,
        shape = KalilShapeScale.extraLarge,
        modifier = modifier.fillMaxWidth().testTag(MED_HERO_TAG),
    ) {
        Column(Modifier.padding(20.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val text: @Composable (Modifier) -> Unit = { m -> HeroText(words, kind, m) }
            if (weekly && !stacked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    text(Modifier.weight(1f))
                    HeroRing(hero)
                }
            } else {
                text(Modifier.fillMaxWidth())
                if (weekly) HeroRing(hero)
            }
            if (hero.schedule == MedSchedule.DAILY) DailyDots(hero.dots)
            words.chip?.let { SiteChip(it, actions.onHistory) }
            if (instructions) Instructions(hero.med.instructions, hero.med.leafletUrl, actions.onLeaflet)
            HeroButton(hero, actions)
        }
    }
}

@Composable
private fun HeroText(words: HeroWords, kind: HeroKind, modifier: Modifier) {
    val reduced = app.kalil.ui.theme.rememberReduceMotion()
    val shift = with(LocalDensity.current) { SWAP_SHIFT.roundToPx() }
    androidx.compose.animation.AnimatedContent(
        targetState = kind to words,
        contentKey = { it.first },
        transitionSpec = {
            if (reduced) {
                androidx.compose.animation.fadeIn(app.kalil.ui.theme.KalilMotion.Tween.fade()) togetherWith
                    androidx.compose.animation.fadeOut(app.kalil.ui.theme.KalilMotion.Tween.fade())
            } else {
                (
                    androidx.compose.animation.slideInVertically(app.kalil.ui.theme.KalilMotion.Spatial.default()) {
                        shift
                    } + androidx.compose.animation.fadeIn()
                ) togetherWith (
                    androidx.compose.animation.slideOutVertically { -shift } + androidx.compose.animation.fadeOut()
                )
            }
        },
        label = "medHeroWords",
        modifier = modifier,
    ) { (_, shown) -> HeroWordsColumn(shown) }
}

@Composable
private fun HeroWordsColumn(words: HeroWords) {
    val roles = KalilTheme.area.med
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        words.kicker?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = roles.onContainer) }
        Text(
            words.big,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black),
            color = roles.onContainer,
            modifier = Modifier.semantics { heading() },
        )
        words.lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = roles.onContainer) }
    }
}

/** FR-MA23: the 118 dp ring and its one centred block; the centre keeps its size at any font. */
@Composable
private fun HeroRing(hero: MedHeroUi) {
    val roles = KalilTheme.area.med
    val state = hero.state
    val k = state.day
    val spoken = when (state.kind) {
        HeroKind.DUE -> stringResource(R.string.medx_ring_today)
        HeroKind.EVE, HeroKind.BETWEEN -> k?.let { stringResource(R.string.medx_ring_a11y, it) }
        else -> null
    }
    val density = LocalDensity.current
    val small = with(density) { RING_SMALL.toSp() }
    val large = with(density) { RING_LARGE.toSp() }
    WeekRing(
        MedTile.ringFill(state),
        roles.accent,
        roles.track,
        Modifier.testTag(MED_RING_TAG).semantics { spoken?.let { contentDescription = it } },
        size = HERO_RING,
    ) {
        // The centre's words are said by the ring's description (or by the hero's words); never twice.
        Column(
            Modifier.testTag(MED_RING_CENTRE_TAG).clearAndSetSemantics {
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Sizes and line heights in dp-equivalent sp: the block never meets the stroke at any font.
            val big = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                fontSize = large,
                lineHeight = large * LINE,
            )
            val tiny = MaterialTheme.typography.labelMedium.copy(fontSize = small, lineHeight = small * LINE)
            when (state.kind) {
                HeroKind.LATE -> Text("?", style = big, color = roles.text)
                HeroKind.DUE -> Text(
                    stringResource(R.string.medx_ring_today),
                    style = big.copy(fontSize = small * TODAY_SCALE, lineHeight = small * TODAY_SCALE * LINE),
                    color = roles.text,
                )
                HeroKind.TAKEN, HeroKind.EARLY -> Text("✓", style = big, color = roles.text)
                HeroKind.SKIPPED -> Text("—", style = big, color = roles.text)
                else -> if (k != null) {
                    Text(stringResource(R.string.medx_ring_day), style = tiny, color = roles.onContainer)
                    Text(k.toString(), style = big, color = roles.text)
                    Text(stringResource(R.string.medx_ring_of), style = tiny, color = roles.onContainer)
                }
            }
        }
    }
}

/**
 * FR-MA30: one dot per day for the last 7 days, newest on the right (R-02): TAKEN filled, SKIPPED hollow, a day not
 * marked a track-coloured dot (design review DS-10: never an invisible gap — as a missing chart day, D-106).
 */
@Composable
private fun DailyDots(dots: List<DoseStatus?>) {
    val roles = KalilTheme.area.med
    val taken = dots.count { it == DoseStatus.TAKEN }
    val skipped = dots.count { it == DoseStatus.SKIPPED }
    val spoken = stringResource(R.string.medx_daily_dots_a11y, taken, skipped)
    // R-02: today on the right in both directions.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        Row(
            Modifier.testTag(MED_DOTS_TAG).clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            dots.forEach { status ->
                val fill = when (status) {
                    DoseStatus.TAKEN -> roles.accent
                    null -> roles.track
                    else -> androidx.compose.ui.graphics.Color.Transparent
                }
                val ring = if (status ==
                    DoseStatus.SKIPPED
                ) {
                    Modifier.border(2.dp, roles.accent, CircleShape)
                } else {
                    Modifier
                }
                Box(Modifier.size(DOT).clip(CircleShape).then(ring).background(fill, CircleShape))
            }
        }
    }
}

@Composable
private fun SiteChip(text: String, onHistory: () -> Unit) {
    val roles = KalilTheme.area.med
    val action = stringResource(R.string.medx_t_history)
    Surface(
        onClick = onHistory,
        color = roles.track,
        contentColor = roles.onContainer,
        shape = CircleShape,
        modifier = Modifier.testTag(MED_HERO_SITE_CHIP_TAG).semantics {
            onClick(label = action) {
                onHistory()
                true
            }
        },
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Place, null, Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/** FR-MA21: his saved instructions in full (4 lines, then „עוד“), the leaflet link, or the one neutral line. */
@Composable
private fun Instructions(text: String?, leaflet: String?, onLeaflet: (String) -> Unit) {
    val roles = KalilTheme.area.med
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = KalilShapeScale.large,
        modifier = Modifier.fillMaxWidth().testTag(MED_INSTRUCTIONS_TAG),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (text.isNullOrBlank()) {
                Text(stringResource(R.string.medx_instr_none), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    stringResource(R.string.medx_instr_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = roles.text,
                )
                Text(
                    text,
                    // DS-3: his own words take their own direction (an English line ends with its period on the right).
                    style = MaterialTheme.typography.bodyMedium.byContent(),
                    maxLines = if (open) Int.MAX_VALUE else INSTRUCTION_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                val long = text.lines().size > INSTRUCTION_LINES || text.length > INSTRUCTION_CHARS
                if (!open && long) {
                    TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.medx_more), color = roles.text)
                    }
                }
            }
            leaflet?.takeIf { it.isNotBlank() }?.let { url ->
                TextButton(onClick = { onLeaflet(url) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.medx_leaflet), color = roles.text)
                }
            }
        }
    }
}

/** The hero's one secondary button (FR-MA20): white pill in DUE/LATE, a text button for the early mark. */
@Composable
private fun HeroButton(hero: MedHeroUi, actions: MedHeroActions) {
    val roles = KalilTheme.area.med
    val injection = hero.med.form == MedForm.INJECTION
    val (label, onClick) = when (hero.state.kind) {
        HeroKind.DUE -> stringResource(if (injection) R.string.medx_other else R.string.medx_other_time) to
            actions.onSheet
        HeroKind.LATE -> stringResource(R.string.medx_not_taken) to actions.onSkip
        HeroKind.BETWEEN -> if (hero.schedule == MedSchedule.WEEKLY) {
            stringResource(R.string.medx_early_btn) to actions.onSheet
        } else {
            return
        }
        else -> return
    }
    if (hero.state.kind == HeroKind.BETWEEN) {
        TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(MED_HERO_BUTTON_TAG)) {
            Text(label, color = roles.text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Button(
            onClick = onClick,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.heightIn(min = 56.dp).testTag(MED_HERO_BUTTON_TAG),
        ) { Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)) }
    }
}

@Composable
private fun heroWords(hero: MedHeroUi, now: Long, zone: ZoneId, dsh: Int): HeroWords {
    val f = HeroFormat(LocalConfiguration.current.locales[0], zone)
    val state = hero.state
    val dose = state.dose
    if (hero.schedule == MedSchedule.DAILY) return dailyWords(hero, f)
    val siteChip = hero.suggested?.let { stringResource(R.string.medx_site_suggested, siteText(it)) }
    val night = dose != null && f.hour(dose.at) < dsh
    val next = state.next?.let { n -> stringResource(R.string.medx_next_line, f.day(n.at), f.date(n.at), f.time(n.at)) }
    return when (state.kind) {
        HeroKind.LATE -> HeroWords(
            stringResource(R.string.medx_late_kick, f.day(dose!!.at), f.date(dose.at)),
            stringResource(R.string.medx_late_big),
            listOf(stringResource(R.string.medx_late_line)),
        )
        HeroKind.DUE -> HeroWords(
            if (night) {
                stringResource(R.string.medx_due_kick_night, f.time(dose!!.at))
            } else {
                stringResource(R.string.medx_due_kick, f.day(dose!!.at))
            },
            f.time(dose.at),
            listOfNotNull(
                hero.lastSite?.let { stringResource(R.string.medx_last_week, siteText(it)) },
                state.previousLate?.takenAt?.let { stringResource(R.string.medx_prev_late, f.day(it), f.time(it)) },
            ),
            siteChip,
        )
        HeroKind.EVE -> HeroWords(
            if (night) {
                stringResource(R.string.medx_due_kick_night, f.time(dose!!.at))
            } else {
                stringResource(R.string.medx_eve_kick, f.day(dose!!.at))
            },
            f.time(dose.at),
            listOf(stringResource(R.string.medx_eve_line)),
            siteChip,
        )
        HeroKind.TAKEN -> {
            val at = state.mark?.takenAt ?: now
            HeroWords(
                stringResource(R.string.medx_taken_kick),
                f.time(at),
                listOfNotNull(next),
                state.mark?.site?.let { stringResource(R.string.medx_site_chip, siteText(it)) },
            )
        }
        HeroKind.EARLY -> {
            val at = state.mark?.takenAt ?: now
            val day = f.day(dose!!.at)
            HeroWords(
                stringResource(R.string.medx_early_kick, f.day(at), f.time(at)),
                stringResource(R.string.medx_early_big, day),
                listOf(stringResource(R.string.medx_early_line, day, day)),
            )
        }
        HeroKind.SKIPPED -> HeroWords(
            stringResource(R.string.medx_skipped_kick),
            stringResource(R.string.medx_skipped_big),
            listOfNotNull(
                state.next?.let { n ->
                    stringResource(R.string.medx_skipped_line, f.day(n.at), f.date(n.at), f.time(n.at))
                },
            ),
        )
        else -> betweenWords(hero, f, now, dsh)
    }
}

@Composable
private fun betweenWords(hero: MedHeroUi, f: HeroFormat, now: Long, dsh: Int): HeroWords {
    val dose = hero.state.dose ?: return HeroWords(null, "", emptyList())
    val days = ChronoUnit.DAYS.between(
        LogicalDay.of(now, f.zone, dsh),
        LogicalDay.of(dose.at, f.zone, dsh),
    ).toInt().coerceAtLeast(1)
    val kicker = when (hero.med.form) {
        MedForm.INJECTION -> R.string.medx_between_kick
        MedForm.PILL -> R.string.medx_between_kick_pill
        else -> R.string.medx_between_kick_dose
    }
    val last = hero.state.last?.takenAt?.let { at ->
        hero.lastSite?.let { stringResource(R.string.medx_last_chip, f.day(at), f.date(at), siteText(it)) }
            ?: stringResource(R.string.medx_last_chip_nosite, f.day(at), f.date(at))
    }
    return HeroWords(
        stringResource(kicker),
        f.day(dose.at),
        listOf(
            stringResource(
                R.string.medx_between_line,
                f.date(dose.at),
                f.time(dose.at),
                pluralStringResource(R.plurals.medx_between_days, days, days),
            ),
        ),
        last,
    )
}

/** FR-MA30: the daily hero's big line is the state; the time of the dose is in it. */
@Composable
private fun dailyWords(hero: MedHeroUi, f: HeroFormat): HeroWords {
    val state = hero.state
    val at = state.dose?.at
    val big = when (state.kind) {
        HeroKind.TAKEN, HeroKind.EARLY ->
            stringResource(R.string.medx_daily_taken, f.time(state.mark?.takenAt ?: at ?: 0L))
        HeroKind.LATE -> stringResource(R.string.medx_daily_late)
        HeroKind.SKIPPED -> stringResource(R.string.medx_daily_skipped)
        else -> stringResource(R.string.medx_daily_due, f.time(at ?: 0L))
    }
    val next = state.next?.takeIf { state.kind != HeroKind.DUE && state.kind != HeroKind.LATE }
        ?.let { n -> stringResource(R.string.medx_next_line, f.day(n.at), f.date(n.at), f.time(n.at)) }
    return HeroWords(null, big, listOfNotNull(next))
}

@Composable
internal fun siteText(site: InjectionSite): String = stringResource(MedAlarmPlanner.siteName(site))

/** Times HH:mm, dates d.M, weekdays in full — each bidi-isolated (copy rules). */
internal class HeroFormat(locale: Locale, val zone: ZoneId) {
    private val timeF = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val dateF = DateTimeFormatter.ofPattern("d.M", locale)
    private val dayF = DateTimeFormatter.ofPattern("EEEE", locale)

    private fun at(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

    fun time(millis: Long): String = isolate(at(millis).format(timeF))

    fun date(millis: Long): String = isolate(at(millis).format(dateF))

    fun day(millis: Long): String = at(millis).format(dayF)

    fun hour(millis: Long): Int = at(millis).hour
}

const val MED_HERO_TAG = "med_hero"
const val MED_RING_TAG = "med_ring"
const val MED_RING_CENTRE_TAG = "med_ring_centre"
const val MED_DOTS_TAG = "med_daily_dots"

/** FR-MA45: how far the new hero words rise in. */
private val SWAP_SHIFT = 14.dp
const val MED_INSTRUCTIONS_TAG = "med_instructions"
const val MED_HERO_BUTTON_TAG = "med_hero_button"
private const val INSTRUCTION_LINES = 4
private const val INSTRUCTION_CHARS = 160
private val RING_SMALL = 13.dp
private const val LINE = 1.15f
private const val TODAY_SCALE = 1.6f
private val RING_LARGE = 30.dp
private val DOT = 14.dp

/** 1.9.8 BUG-209: the hero's site chip — a tap opens Tools › History. */
const val MED_HERO_SITE_CHIP_TAG = "med_hero_site_chip"
