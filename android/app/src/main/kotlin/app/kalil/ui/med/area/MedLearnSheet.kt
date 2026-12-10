package app.kalil.ui.med.area

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme

/** FR-MA91 / copy §I: card n's title, text and source (`medx_learn_{n}_*`). */
private class LearnCard(val title: Int, val text: Int, val src: Int)

private val CARDS = mapOf(
    1 to LearnCard(R.string.medx_learn_1_title, R.string.medx_learn_1_text, R.string.medx_learn_1_src),
    2 to LearnCard(R.string.medx_learn_2_title, R.string.medx_learn_2_text, R.string.medx_learn_2_src),
    3 to LearnCard(R.string.medx_learn_3_title, R.string.medx_learn_3_text, R.string.medx_learn_3_src),
    4 to LearnCard(R.string.medx_learn_4_title, R.string.medx_learn_4_text, R.string.medx_learn_4_src),
    5 to LearnCard(R.string.medx_learn_5_title, R.string.medx_learn_5_text, R.string.medx_learn_5_src),
    6 to LearnCard(R.string.medx_learn_6_title, R.string.medx_learn_6_text, R.string.medx_learn_6_src),
    7 to LearnCard(R.string.medx_learn_7_title, R.string.medx_learn_7_text, R.string.medx_learn_7_src),
)

/** FR-MA92: the „ידע קצר“ row's subtitle — the card the sheet opens on. */
fun learnTitle(card: Int): Int = CARDS.getValue(card).title

/**
 * 016 T733 (FR-MA91…MA93, A-15): „ידע קצר“ — [cards] one per page, swiped, with page dots; it opens on [start]. All
 * text is bundled (offline); TalkBack reads each card's „1 מתוך 7“, title, text and source.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedLearnSheet(cards: List<Int>, start: Int, onDismiss: () -> Unit) {
    KalilSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag(MED_LEARN_SHEET_TAG),
    ) {
        LearnContent(cards, start)
    }
}

/** The sheet's content (the goldens draw it without the sheet). */
@Composable
fun LearnContent(cards: List<Int>, start: Int) {
    val pager = rememberPagerState(initialPage = cards.indexOf(start).coerceAtLeast(0)) { cards.size }
    Column {
        Column(
            Modifier.padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.medx_learn_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.medx_learn_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(start = 24.dp, end = 48.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.padding(top = 16.dp).testTag(MED_LEARN_PAGER_TAG),
        ) { page ->
            Page(cards[page], page + 1, cards.size)
        }
        Dots(cards.size, pager.currentPage)
    }
}

@Composable
private fun Page(card: Int, index: Int, count: Int) {
    val c = CARDS.getValue(card)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = KalilShapeScale.extraLarge,
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).testTag(learnCardTag(card)),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.medx_learn_page, index, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(c.title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(c.text), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.medx_src, stringResource(c.src)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The page dots (the current one in the area colour; the page text already tells TalkBack where it is). */
@Composable
private fun Dots(count: Int, current: Int) {
    val roles = KalilTheme.area.med
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 32.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { i ->
            Box(
                Modifier.size(if (i == current) 10.dp else 8.dp).background(
                    if (i == current) roles.accent else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape,
                ),
            )
        }
    }
}

fun learnCardTag(card: Int) = "med_learn_card_$card"

const val MED_LEARN_SHEET_TAG = "med_learn_sheet"
const val MED_LEARN_PAGER_TAG = "med_learn_pager"
