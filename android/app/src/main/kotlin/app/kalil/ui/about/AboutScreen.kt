package app.kalil.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.target.ActivityLevel
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.KalilWordmark
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** 013 FR-I01: the three pages of „על קליל“ (one More row, A-6). */
enum class AboutPage { WHAT, CALC, BRAND }

/** 013 FR-I01/I02: the sections of „איך קליל מחשב“; a „איך זה מחושב?“ link opens the page at its section. */
enum class CalcSection { CALORIES, WEEKLY, PROTEIN, TREND, WATER_STEPS, BMI }

fun calcSectionTag(section: CalcSection) = "calc_${section.name.lowercase()}"

/** 013 A-22 (placement-map row 23): the brand page's static mood row — the one exception to one bubble per screen. */
val BRAND_MOODS = listOf(
    BubbleKind.WELCOME,
    BubbleKind.MORNING,
    BubbleKind.NICE_JOB,
    BubbleKind.NUDGE,
    BubbleKind.OOPS,
    BubbleKind.CLOSED,
    BubbleKind.GLOW,
    BubbleKind.SLEEPY,
)

/** Where the pages go: another page of About, or Back. */
class AboutActions(
    val onBack: () -> Unit = {},
    val onOpenPage: (AboutPage) -> Unit = {},
)

@Composable
fun AboutRoute(
    page: AboutPage,
    section: CalcSection?,
    actions: AboutActions,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    val calc by viewModel.calc.collectAsStateWithLifecycle()
    // A-6: page 1 ends with the existing About content unchanged
    // (version, What's new, crash share, credits, diagnostics).
    AboutScreen(page, calc, section, actions) {
        app.kalil.ui.settings.AboutSection(Modifier.padding(vertical = 8.dp))
    }
}

/**
 * 013 FR-I01 (A-6, A-22, placement-map rows 21–23): „מה זה קליל“ (WELCOME LARGE + wordmark + tagline, then [footer]),
 * „איך קליל מחשב“ (his own numbers, no bubble) and „על המותג“ (the static row of eight moods).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    page: AboutPage,
    /** Null while the numbers are read (the sections appear with his numbers, never a flash of the example). */
    calc: CalcExplainUi?,
    section: CalcSection? = null,
    actions: AboutActions = AboutActions(),
    footer: @Composable () -> Unit = {},
) {
    val title = when (page) {
        AboutPage.WHAT -> R.string.about_what_title
        AboutPage.CALC -> R.string.calc_title
        AboutPage.BRAND -> R.string.about_brand_title
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val list = rememberLazyListState()
        // FR-I02: a link lands on its section (once; Back and rotation keep his own scroll).
        var landed by rememberSaveable { mutableStateOf(false) }
        val target = section?.takeIf { page == AboutPage.CALC && calc != null }
        LaunchedEffect(target) {
            if (target != null && !landed) {
                list.scrollToItem(CALC_HEADER_ITEMS + target.ordinal)
                landed = true
            }
        }
        // R-14: the list scrolls behind the bars — the Scaffold's padding is content padding, not a frame.
        val layout = LocalLayoutDirection.current
        LazyColumn(
            Modifier.fillMaxSize().consumeWindowInsets(padding).testTag("about_${page.name.lowercase()}"),
            state = list,
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layout) + 16.dp,
                end = padding.calculateEndPadding(layout) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                AboutPage.WHAT -> whatPage(actions, footer)
                AboutPage.CALC -> calcPage(calc)
                AboutPage.BRAND -> brandPage()
            }
        }
    }
}

private fun LazyListScope.whatPage(actions: AboutActions, footer: @Composable () -> Unit) {
    item(key = "hero") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            KalilBubble(BubbleKind.WELCOME, BubbleSize.LARGE)
            // R-14: one node — TalkBack's heading jump lands on „קליל“ and the tagline, not on an empty container.
            KalilWordmark(Modifier.semantics(mergeDescendants = true) { heading() })
        }
    }
    item(key = "body") { Text(stringResource(R.string.about_what_body), style = MaterialTheme.typography.bodyLarge) }
    item(key = "pages") {
        Column {
            PageRow(R.string.calc_title, "about_open_calc") { actions.onOpenPage(AboutPage.CALC) }
            HorizontalDivider()
            PageRow(R.string.about_brand_title, "about_open_brand") { actions.onOpenPage(AboutPage.BRAND) }
        }
    }
    item(key = "footer") { footer() }
}

@Composable
private fun PageRow(label: Int, tag: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The intro (and the example note) before the sections: [CalcSection.ordinal] + this = the section's item. */
private const val CALC_HEADER_ITEMS = 1

private fun LazyListScope.calcPage(calc: CalcExplainUi?) {
    item(key = "intro") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.calc_intro), style = MaterialTheme.typography.bodyLarge)
            if (calc?.example == true) {
                Text(
                    stringResource(R.string.calc_example),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("calc_example"),
                )
            }
        }
    }
    if (calc == null) return
    CalcSection.entries.forEach { s -> item(key = s.name) { CalcCard(s, calc) } }
    item(key = "disclaimer") {
        Text(
            stringResource(R.string.calc_disclaimer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CalcCard(section: CalcSection, calc: CalcExplainUi) {
    var why by rememberSaveable(section) { mutableStateOf(false) }
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag(calcSectionTag(section)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(section.heading()),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            calcLines(section, calc).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            TextButton(
                onClick = { why = !why },
                modifier = Modifier.heightIn(min = 48.dp).testTag("${calcSectionTag(section)}_why"),
            ) {
                Text(stringResource(R.string.calc_why))
                Icon(
                    if (why) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (why) {
                Text(stringResource(section.why()), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.calc_source, stringResource(section.source())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun CalcSection.heading() = when (this) {
    CalcSection.CALORIES -> R.string.calc_h_calories
    CalcSection.WEEKLY -> R.string.calc_h_weekly
    CalcSection.PROTEIN -> R.string.calc_h_protein
    CalcSection.TREND -> R.string.calc_h_trend
    CalcSection.WATER_STEPS -> R.string.calc_h_water_steps
    CalcSection.BMI -> R.string.calc_h_bmi
}

private fun CalcSection.why() = when (this) {
    CalcSection.CALORIES -> R.string.calc_why_calories
    CalcSection.WEEKLY -> R.string.calc_why_weekly
    CalcSection.PROTEIN -> R.string.calc_why_protein
    CalcSection.TREND -> R.string.calc_why_trend
    CalcSection.WATER_STEPS -> R.string.calc_why_water_steps
    CalcSection.BMI -> R.string.calc_why_bmi
}

private fun CalcSection.source() = when (this) {
    CalcSection.CALORIES -> R.string.calc_src_calories
    CalcSection.WEEKLY -> R.string.calc_src_weekly
    CalcSection.PROTEIN -> R.string.calc_src_protein
    CalcSection.TREND -> R.string.calc_src_trend
    CalcSection.WATER_STEPS -> R.string.calc_src_water_steps
    CalcSection.BMI -> R.string.calc_src_bmi
}

/** A number of his, bidi-isolated (P7). */
@Composable
private fun n(v: Int): String = ltr(formatNumber(v))

/** The section's lines with his numbers (each bidi-isolated); every number comes from [CalcExplainUi]. */
@Composable
private fun calcLines(section: CalcSection, c: CalcExplainUi): List<String> {
    return when (section) {
        CalcSection.CALORIES -> buildList {
            add(stringResource(R.string.calc_bmr, n(c.bmrKcal)))
            add(stringResource(R.string.calc_activity, stringResource(c.activity.label()), n(c.maintenanceKcal)))
            if (c.manualTargetKcal == null && c.deficitKcal > 0) {
                add(
                    stringResource(
                        R.string.calc_deficit,
                        ltr(app.kalil.ui.today.formatKg(c.paceKgPerWeek)),
                        n(c.deficitKcal),
                    ),
                )
            }
            add(
                if (c.atMaintenance) {
                    stringResource(R.string.calc_at_maintenance, n(c.capKcal))
                } else {
                    stringResource(R.string.calc_floor, n(c.floorKcal))
                },
            )
            add(
                if (c.manualTargetKcal != null) {
                    stringResource(R.string.calc_manual, n(c.targetKcal))
                } else {
                    stringResource(R.string.calc_target, n(c.targetKcal))
                },
            )
        }
        CalcSection.WEEKLY -> buildList {
            add(stringResource(R.string.calc_weekly))
            c.learnedKcal?.let { add(stringResource(R.string.calc_learned, n(it))) }
            // calc_early (T646 A-8: one text, one key) — R-11: only a plan started with 1.9.3 skips the first weeks.
            if (c.newPlan) add(stringResource(R.string.reason_early_weeks))
            add(stringResource(R.string.calc_rest_days))
        }
        CalcSection.PROTEIN -> listOf(
            if (c.proteinG == c.proteinRuleG) {
                stringResource(R.string.calc_protein, n(c.proteinG))
            } else {
                stringResource(R.string.calc_protein_set, n(c.proteinG))
            },
        )
        CalcSection.TREND -> listOf(stringResource(R.string.calc_trend))
        CalcSection.WATER_STEPS -> listOf(stringResource(R.string.calc_water_steps, n(c.waterMl), n(c.steps)))
        CalcSection.BMI -> listOf(stringResource(R.string.calc_bmi))
    }
}

private fun ActivityLevel.label() = when (this) {
    ActivityLevel.SEDENTARY -> R.string.activity_sedentary
    ActivityLevel.LIGHT -> R.string.activity_light
    ActivityLevel.MODERATE -> R.string.activity_moderate
    ActivityLevel.ACTIVE -> R.string.activity_active
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.brandPage() {
    item(key = "moods") {
        // A-22: static (no float, no pulse), decorative — TalkBack skips them; no number on this page.
        FlowRow(
            Modifier.fillMaxWidth().testTag("about_moods"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BRAND_MOODS.forEach { KalilBubble(it, BubbleSize.SMALL, animate = false) }
        }
    }
    item(key = "body") {
        Text(
            stringResource(R.string.about_brand_body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Start,
        )
    }
}

@KalilPreviews
@Composable
private fun AboutCalcPreview() = KalilTheme { AboutScreen(AboutPage.CALC, CalcExplain.example()) }
