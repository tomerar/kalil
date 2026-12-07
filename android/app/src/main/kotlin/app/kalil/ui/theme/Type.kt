package app.kalil.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.kalil.R

/** Rubik (Hebrew + Latin), bundled variable font — works offline, renders instantly (§4). */
private fun rubik(weight: FontWeight) = Font(
    R.font.rubik_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Rubik = FontFamily(
    rubik(FontWeight.Normal),
    rubik(FontWeight.Medium),
    rubik(FontWeight.SemiBold),
    rubik(FontWeight.Bold),
    rubik(FontWeight.ExtraBold), // 013 FR-B07: the wordmark (the bundled variable font; no new font)
)

/** Tabular figures so animated counters don't jitter. */
private const val TABULAR = "tnum"

private val base = Typography()

private fun TextStyle.rubik(size: Int, line: Int, weight: FontWeight, tabular: Boolean = false) = copy(
    fontFamily = Rubik,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    fontFeatureSettings = if (tabular) TABULAR else null,
)

private fun TextStyle.withRubik() = copy(fontFamily = Rubik)

/** Type scale per design-system §4; unlisted roles keep M3 metrics with Rubik. */
val KalilTypography = Typography(
    displayLarge = base.displayLarge.rubik(57, 64, FontWeight.Medium, tabular = true),
    displayMedium = base.displayMedium.withRubik(),
    displaySmall = base.displaySmall.rubik(36, 44, FontWeight.Medium, tabular = true),
    headlineLarge = base.headlineLarge.withRubik(),
    headlineMedium = base.headlineMedium.withRubik(),
    headlineSmall = base.headlineSmall.rubik(24, 32, FontWeight.Medium),
    titleLarge = base.titleLarge.withRubik(),
    titleMedium = base.titleMedium.rubik(16, 24, FontWeight.Medium),
    titleSmall = base.titleSmall.withRubik(),
    bodyLarge = base.bodyLarge.rubik(16, 24, FontWeight.Normal),
    bodyMedium = base.bodyMedium.rubik(14, 20, FontWeight.Normal),
    bodySmall = base.bodySmall.withRubik(),
    labelLarge = base.labelLarge.rubik(14, 20, FontWeight.Medium),
    labelMedium = base.labelMedium.withRubik(),
    labelSmall = base.labelSmall.rubik(11, 16, FontWeight.Medium),
)
