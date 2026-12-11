package app.kalil.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One area's colour roles (014 FR-V01, D-103, D-108; plan §1.1, design-system §R).
 * - [accent]: marks — rings, bars, the over-lap (at 40 %), the search underline. Never text.
 * - [container] / [onContainer]: the tile and area-screen background, and text on it.
 * - [track]: the empty part of a ring or bar.
 * - [text]: numbers and words in the area's colour (darker than the accent in light, = the accent in dark).
 * - [button] / [onButton]: a filled area button (light: the text tone under white; dark: the accent under ink).
 */
@Immutable
data class AreaRoles(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val track: Color,
    val text: Color,
    val button: Color,
    val onButton: Color,
)

/**
 * The five areas and medication. The same values in every theme: only the brand roles change per theme (FR-V01).
 * 016 FR-MA110 (D-124): [med] = berry, its own table (light button = the accent; dark track and ink are berry).
 */
@Immutable
data class KalilAreaColors(
    val food: AreaRoles,
    val water: AreaRoles,
    val weight: AreaRoles,
    val movement: AreaRoles,
    val fasting: AreaRoles,
    val med: AreaRoles,
)

private val LightTrack = Color(0xFFEEE8DA)

/** design-system §P: the light calorie ring keeps its lighter track, so the arc reaches 3:1 against it. */
private val LightFoodTrack = Color(0xFFF8EEE5)
private val DarkTrack = Color(0xFF21382F)

/** Ink `#0F3B30` carries the text on a dark area button. */
private val DarkOnButton = Color(0xFF0F3B30)

private fun light(accent: Long, container: Long, onContainer: Long, text: Long, track: Color = LightTrack) = AreaRoles(
    accent = Color(accent),
    container = Color(container),
    onContainer = Color(onContainer),
    track = track,
    text = Color(text),
    button = Color(text),
    onButton = Color.White,
)

/** Dark: the text tone and the button fill both equal the accent; ink on the button. */
private fun dark(accent: Long, container: Long, onContainer: Long) = AreaRoles(
    accent = Color(accent),
    container = Color(container),
    onContainer = Color(onContainer),
    track = DarkTrack,
    text = Color(accent),
    button = Color(accent),
    onButton = DarkOnButton,
)

val KalilAreaColorsLight = KalilAreaColors(
    food = light(0xFFB5631C, 0xFFFBE7D3, 0xFF7A4313, 0xFF9A5214, track = LightFoodTrack),
    water = light(0xFF1D6FC2, 0xFFD9EAFB, 0xFF0D4A86, 0xFF1A63AD),
    weight = light(0xFF1E7A5A, 0xFFD3EEE2, 0xFF0F3B30, 0xFF1A6E51),
    movement = light(0xFFD9475A, 0xFFFBDDE1, 0xFF8A1F2B, 0xFFB8323F),
    fasting = light(0xFF4C5FD5, 0xFFE0E3FA, 0xFF2A3590, 0xFF4354C4),
    // A-19 (T730a): the container moved from #F7DCE8 (18.7° from Movement's) to #F7DCEC (27.6°); design-system §T.
    med = AreaRoles(
        accent = Color(0xFFA23670),
        container = Color(0xFFF7DCEC),
        onContainer = Color(0xFF5E1A40),
        track = Color(0xFFEEC3D7),
        text = Color(0xFF8A1E58),
        button = Color(0xFFA23670),
        onButton = Color.White,
    ),
)

val KalilAreaColorsDark = KalilAreaColors(
    food = dark(0xFFF0A35E, 0xFF3A2413, 0xFFFBD7B5),
    water = dark(0xFF5AA6F0, 0xFF12304D, 0xFFCFE4FB),
    weight = dark(0xFF6FD3A6, 0xFF133A2E, 0xFFCDEFDF),
    movement = dark(0xFFF07C88, 0xFF3E1A20, 0xFFFBD3D8),
    fasting = dark(0xFF8C9BFF, 0xFF1F2550, 0xFFD5DAFC),
    med = AreaRoles(
        accent = Color(0xFFF29BC9),
        container = Color(0xFF3A1A2D),
        onContainer = Color(0xFFFFD9EC),
        track = Color(0xFF5A2645),
        text = Color(0xFFF29BC9),
        button = Color(0xFFF29BC9),
        onButton = Color(0xFF3A0E26),
    ),
)

val LocalKalilAreaColors = staticCompositionLocalOf { KalilAreaColorsLight }
