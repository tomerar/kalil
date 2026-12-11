package app.kalil.ui.med

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.med.SummarySection
import app.kalil.core.med.VisitSummary
import app.kalil.core.med.VisitSummaryText
import app.kalil.data.repo.DayClock
import app.kalil.med.ResSummaryStrings
import app.kalil.med.SummaryLanguage
import app.kalil.med.SummaryPdf
import app.kalil.med.SummaryRange
import app.kalil.med.SummaryShare
import app.kalil.med.SummarySource
import app.kalil.med.summaryResources
import app.kalil.ui.theme.CardShape
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/** The summary screen's choices (kept across process death, F52 I1) and the rendered text. */
data class SummaryUi(
    val range: SummaryRange = SummaryRange.SINCE_LAST,
    val language: SummaryLanguage? = null,
    val name: String = "",
    val questions: String = "",
    val text: String = "",
    /** A summary was shared before: „מאז הסיכום הקודם“ is offered (D9-05). */
    val hasLast: Boolean = false,
)

/**
 * 009 T572 (FR-RX44…RX47): the summary built on the phone from [SummarySource] and `:core`, rendered in the chosen
 * language; shared as text or as a PDF from `cache/summary/` (swept after 24 h and when the module goes off).
 */
@HiltViewModel
class VisitSummaryViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val source: SummarySource,
        private val clock: DayClock,
        private val handle: SavedStateHandle,
    ) : ViewModel() {
        private val range = handle.getStateFlow(KEY_RANGE, SummaryRange.SINCE_LAST.name)
        private val language = handle.getStateFlow<String?>(KEY_LANG, null)
        private val name = handle.getStateFlow(KEY_NAME, "")
        private val questions = handle.getStateFlow(KEY_QUESTIONS, "")
        private val text = MutableStateFlow("")
        private val hasLast = MutableStateFlow(false)

        @OptIn(kotlinx.coroutines.FlowPreview::class)
        val state: StateFlow<SummaryUi> = combine(
            combine(range, language, name, questions, text) { r, l, n, q, t ->
                SummaryUi(SummaryRange.valueOf(r), l?.let(SummaryLanguage::valueOf), n, q, t)
            },
            hasLast,
        ) { ui, last -> ui.copy(hasLast = last) }
            .stateIn(
                viewModelScope,
                kotlinx.coroutines.flow.SharingStarted.Eagerly,
                SummaryUi(range = SummaryRange.valueOf(range.value)),
            )

        init {
            viewModelScope.launch { hasLast.value = source.lastShared() != null }
            viewModelScope.launch {
                @OptIn(kotlinx.coroutines.FlowPreview::class)
                combine(range, language, name, questions) { _, _, _, _ -> }.debounce(TYPING_MS).collect {
                    text.value = render(languageOr(SummaryLanguage.EN))
                }
            }
        }

        fun setRange(r: SummaryRange) = handle.set(KEY_RANGE, r.name)

        fun setLanguage(l: SummaryLanguage) = handle.set(KEY_LANG, l.name)

        fun setName(n: String) = handle.set(KEY_NAME, n.take(MAX_NAME))

        fun setQuestions(q: String) = handle.set(KEY_QUESTIONS, q.take(MAX_QUESTIONS))

        /** The screen's language before he picks one (the app's). */
        fun defaultLanguage(l: SummaryLanguage) {
            if (language.value == null) handle[KEY_LANG] = l.name
        }

        private fun languageOr(l: SummaryLanguage) = language.value?.let(SummaryLanguage::valueOf) ?: l

        private suspend fun render(lang: SummaryLanguage): String = withContext(Dispatchers.IO) {
            val input = source.input(SummaryRange.valueOf(range.value), name.value, questions.value)
            val strings = ResSummaryStrings(summaryResources(context, lang), Locale.forLanguageTag(lang.tag))
            VisitSummaryText.render(VisitSummary.build(input), strings, clock.zone())
        }

        /** „שתף כטקסט“: the same lines as the PDF; the next summary starts where this one ends (D9-05). */
        suspend fun shareText(): String = render(languageOr(SummaryLanguage.EN)).also { markShared() }

        private suspend fun markShared() {
            runCatching { source.shared(SummaryRange.valueOf(range.value)) }
            hasLast.value = true
        }

        /** „שתף כ-PDF“: a new file in `cache/summary/`; null when it could not be written. */
        suspend fun writePdf(): java.io.File? = withContext(Dispatchers.IO) {
            runCatching {
                val lang = languageOr(SummaryLanguage.EN)
                val res = summaryResources(context, lang)
                val strings = ResSummaryStrings(res, Locale.forLanguageTag(lang.tag))
                val file = SummaryShare.pdfFile(context, clock.nowMillis())
                SummaryPdf.write(
                    context,
                    render(lang),
                    SummarySection.entries.map(strings::heading).toSet(),
                    strings.footer,
                    { n, of -> res.getString(R.string.sum_page, n, of) },
                    rtl = lang == SummaryLanguage.HE,
                    file = file,
                )
                file
            }.getOrNull()?.also { markShared() }
        }

        private companion object {
            const val KEY_RANGE = "range"
            const val KEY_LANG = "lang"
            const val KEY_NAME = "name"
            const val KEY_QUESTIONS = "questions"
            const val TYPING_MS = 300L
            const val MAX_NAME = 60
            const val MAX_QUESTIONS = 1_000
        }
    }

/** What the summary screen does outside itself (the share sheet; tests capture the intents). */
class SummaryActions(
    val onShare: (android.content.Intent) -> Unit,
    val onFailed: () -> Unit = {},
)

@Composable
fun VisitSummaryRoute(viewModel: VisitSummaryViewModel, actions: SummaryActions) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val hebrew = LocalConfiguration.current.locales[0].language.let { it == "iw" || it == "he" }
    LaunchedEffect(viewModel) { viewModel.defaultLanguage(if (hebrew) SummaryLanguage.HE else SummaryLanguage.EN) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    VisitSummaryScreen(
        ui,
        onRange = viewModel::setRange,
        onLanguage = viewModel::setLanguage,
        onName = viewModel::setName,
        onQuestions = viewModel::setQuestions,
        onShareText = { scope.launch { actions.onShare(SummaryShare.textIntent(viewModel.shareText())) } },
        onSharePdf = {
            scope.launch {
                val file = viewModel.writePdf()
                if (file == null) actions.onFailed() else actions.onShare(SummaryShare.fileIntent(context, file))
            }
        },
    )
}

/** 009 FR-RX44/RX45: the range, the language, the optional name and questions, the page itself, the two shares. */
@Composable
fun VisitSummaryScreen(
    ui: SummaryUi,
    onRange: (SummaryRange) -> Unit = {},
    onLanguage: (SummaryLanguage) -> Unit = {},
    onName: (String) -> Unit = {},
    onQuestions: (String) -> Unit = {},
    onShareText: () -> Unit = {},
    onSharePdf: () -> Unit = {},
) {
    app.kalil.ui.med.MedColors {
        Column(
            Modifier.padding(horizontal = 16.dp).testTag("sum_screen"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.sum_screen_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // D9-05: „מאז הסיכום הקודם“ only once one was shared; before that it is the same range as „מאז ההתחלה“.
                SummaryRange.entries.filter { it != SummaryRange.SINCE_LAST || ui.hasLast }.forEach { r ->
                    val chosen = ui.range == r ||
                        (r == SummaryRange.SINCE_START && ui.range == SummaryRange.SINCE_LAST && !ui.hasLast)
                    FilterChip(
                        selected = chosen,
                        onClick = { onRange(r) },
                        label = { Text(stringResource(rangeName(r))) },
                        leadingIcon = chosenMark(chosen),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("sum_range_${r.name}"),
                    )
                }
            }
            Text(stringResource(R.string.sum_language), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryLanguage.entries.forEach { l ->
                    FilterChip(
                        selected = ui.language == l,
                        onClick = { onLanguage(l) },
                        label = {
                            Text(
                                stringResource(
                                    if (l ==
                                        SummaryLanguage.HE
                                    ) {
                                        R.string.sum_lang_he
                                    } else {
                                        R.string.sum_lang_en
                                    },
                                ),
                            )
                        },
                        leadingIcon = chosenMark(ui.language == l),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("sum_lang_${l.name}"),
                    )
                }
            }
            OutlinedTextField(
                value = ui.name,
                onValueChange = onName,
                label = { Text(stringResource(R.string.sum_name_hint)) },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                modifier = Modifier.fillMaxWidth().testTag("sum_name"),
            )
            OutlinedTextField(
                value = ui.questions,
                onValueChange = onQuestions,
                label = { Text(stringResource(R.string.sum_questions_hint)) },
                minLines = 2,
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                modifier = Modifier.fillMaxWidth().testTag("sum_questions"),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSharePdf, modifier = Modifier.heightIn(min = 48.dp).testTag("sum_share_pdf")) {
                    Text(stringResource(R.string.sum_share_pdf))
                }
                OutlinedButton(
                    onClick = onShareText,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sum_share_text"),
                ) {
                    Text(stringResource(R.string.sum_share_text))
                }
            }
            Text(
                stringResource(R.string.sum_private_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SummaryPage(ui)
        }
    }
}

/** The summary as it will be shared, in its own language's direction. */
@Composable
fun SummaryPage(ui: SummaryUi) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("sum_page"),
    ) {
        SelectionContainer {
            Text(
                ui.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDirection = if (ui.language == SummaryLanguage.HE) TextDirection.Rtl else TextDirection.Ltr,
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

private fun rangeName(r: SummaryRange) = when (r) {
    SummaryRange.SINCE_LAST -> R.string.sum_range_SINCE_LAST
    SummaryRange.W4 -> R.string.sum_range_W4
    SummaryRange.W8 -> R.string.sum_range_W8
    SummaryRange.W12 -> R.string.sum_range_W12
    SummaryRange.SINCE_START -> R.string.sum_range_SINCE_START
}
