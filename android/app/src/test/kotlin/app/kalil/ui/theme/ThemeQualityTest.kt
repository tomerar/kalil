package app.kalil.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * T203 (FR-D04): every scheme (5 themes × light/dark × 3 contrast) keeps text readable (WCAG AA) and
 * every data color distinct from the theme primary (CIEDE2000 ΔE ≥ 12).
 * 013 T642 (FR-B06, A-9, F73): the default Kalil theme carries the brand (ink, cream, mint, night) in all six schemes;
 * mint is never text on cream; its medium/high levels never read weaker than standard; data colours are unchanged.
 * 014 T661 (FR-V01, SC-V2, A-33): every area role pair reaches its contrast in all 30 schemes, the notification
 * resources carry the same light accents, and the old data fields delegate to the area roles.
 */
class ThemeQualityTest {
    private val specs = KalilThemeName.entries.flatMap { t ->
        KalilContrast.entries.flatMap { c -> listOf(false, true).map { d -> KalilThemeSpec(t, d, c) } }
    }

    @Test
    fun `F14_G3 F73_G1 30 schemes - text pairs reach AA 4,5 to 1`() {
        assertWithMessage("schemes").that(specs).hasSize(30)
        specs.forEach { spec ->
            val s = spec.colorScheme()
            listOf(
                "onSurface/surface" to (s.onSurface to s.surface),
                "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface),
                "onBackground/background" to (s.onBackground to s.background),
                "onPrimary/primary" to (s.onPrimary to s.primary),
                "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
                "onSecondaryContainer/secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
                "onTertiaryContainer/tertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
                "primary/surface (green text, links)" to (s.primary to s.surface),
                "onError/error" to (s.onError to s.error),
            ).forEach { (name, pair) ->
                assertWithMessage("$spec $name").that(contrast(pair.first, pair.second)).isAtLeast(AA)
            }
        }
    }

    @Test
    fun `F14_G2 F73_E1 data colors stay distinct from the theme primary in every scheme`() {
        specs.forEach { spec ->
            val primary = spec.colorScheme().primary
            // weightTrend is the brand green on purpose (v1 §3.2).
            spec.dataColors().all().filterNot { it.first in SHADES }.forEach { (name, color) ->
                assertWithMessage("$spec primary vs $name").that(deltaE2000(primary, color)).isAtLeast(MIN_DELTA_E)
            }
        }
    }

    @Test
    fun `F73_E1 data graphics reach 3 to 1 on the card surface, AA-safe text tones reach 4,5 to 1`() {
        listOf(false, true).forEach { dark ->
            val spec = KalilThemeSpec(dark = dark)
            val surface = spec.colorScheme().surfaceContainerLow
            val data = spec.dataColors()
            if (!dark) {
                listOf("calories" to data.calories, "protein" to data.protein, "carbs" to data.carbs, "fat" to data.fat)
                    .forEach { (n, c) ->
                        assertWithMessage("$n on card").that(contrast(c, surface)).isAtLeast(GRAPHICS)
                    }
                assertWithMessage("white on waterStrong").that(contrast(Color.White, data.waterStrong)).isAtLeast(AA)
                assertWithMessage("movementStrong text").that(contrast(data.movementStrong, surface)).isAtLeast(AA)
            }
        }
    }

    @Test
    fun `F73_E1 data colors are distinct from each other - spec pairs below 12 are tracked, never get worse`() {
        listOf(KalilDataColorsLight, KalilDataColorsDark).forEach { data ->
            val all = data.all().filterNot { it.first in SHADES }
            all.forEachIndexed { i, (a, ca) ->
                all.drop(i + 1).forEach { (b, cb) ->
                    val pair = setOf(a, b)
                    val floor = if (pair in KNOWN_CLOSE) KNOWN_CLOSE_FLOOR else MIN_DELTA_E
                    assertWithMessage("$a vs $b").that(deltaE2000(ca, cb)).isAtLeast(floor)
                }
            }
        }
    }

    @Test
    fun `F73_G1 FR-B06 the default Kalil theme wears the brand - ink on cream by day, mint on night`() {
        KalilContrast.entries.forEach { c ->
            val light = KalilThemeSpec(KalilThemeName.KALIL, dark = false, contrast = c).colorScheme()
            val dark = KalilThemeSpec(KalilThemeName.KALIL, dark = true, contrast = c).colorScheme()
            assertWithMessage("$c light surface").that(light.surface).isEqualTo(BrandCream)
            assertWithMessage("$c light background").that(light.background).isEqualTo(BrandCream)
            assertWithMessage("$c light primary").that(light.primary).isEqualTo(BrandInk)
            assertWithMessage("$c dark surface").that(dark.surface).isEqualTo(BrandNight)
            assertWithMessage("$c dark background").that(dark.background).isEqualTo(BrandNight)
        }
        val light = KalilThemeSpec(KalilThemeName.KALIL, dark = false).colorScheme()
        assertWithMessage("onPrimary").that(light.onPrimary).isEqualTo(BrandCream)
        assertWithMessage("primaryContainer").that(light.primaryContainer).isEqualTo(BrandMint)
        assertWithMessage("onPrimaryContainer").that(light.onPrimaryContainer).isEqualTo(BrandInk)
        val dark = KalilThemeSpec(KalilThemeName.KALIL, dark = true).colorScheme()
        assertWithMessage("dark primary").that(dark.primary).isEqualTo(BrandMint)
        assertWithMessage("dark onPrimary").that(dark.onPrimary).isEqualTo(BrandInk)
        assertWithMessage("v1 names follow the generator").that(KalilLightColors.toString()).isEqualTo(light.toString())
        assertWithMessage("v1 dark names too").that(KalilDarkColors.toString()).isEqualTo(dark.toString())
    }

    @Test
    fun `F73_E2 FR-B06 mint is never text on cream - no Kalil light text role is mint, each reaches AA`() {
        // Why the rule exists: mint on cream is far below AA.
        assertWithMessage("mint on cream").that(contrast(BrandMint, BrandCream)).isLessThan(GRAPHICS)
        KalilContrast.entries.forEach { c ->
            val s = KalilThemeSpec(KalilThemeName.KALIL, dark = false, contrast = c).colorScheme()
            listOf(
                "primary" to s.primary,
                "secondary" to s.secondary,
                "tertiary" to s.tertiary,
                "onSurface" to s.onSurface,
                "onSurfaceVariant" to s.onSurfaceVariant,
                "onBackground" to s.onBackground,
                "error" to s.error,
            ).forEach { (role, color) ->
                assertWithMessage("$c $role is not mint").that(color).isNotEqualTo(BrandMint)
                assertWithMessage("$c $role on cream").that(contrast(color, s.surface)).isAtLeast(AA)
            }
        }
    }

    @Test
    fun `F73_E2 FR-B06 the Kalil theme's medium and high contrast never read weaker than standard`() {
        listOf(false, true).forEach { dark ->
            val levels = KalilContrast.entries.map { KalilThemeSpec(KalilThemeName.KALIL, dark, it).colorScheme() }
            levels.zipWithNext().forEach { (lower, higher) ->
                listOf<(androidx.compose.material3.ColorScheme) -> Pair<Color, Color>>(
                    { it.onSurface to it.surface },
                    { it.onSurfaceVariant to it.surface },
                    { it.onBackground to it.background },
                    { it.onPrimary to it.primary },
                    { it.primary to it.surface },
                    { it.secondary to it.surface },
                    { it.tertiary to it.surface },
                    { it.onError to it.error },
                ).forEachIndexed { i, pair ->
                    val (a, b) = pair(lower)
                    val (x, y) = pair(higher)
                    assertWithMessage("dark=$dark pair $i").that(contrast(x, y)).isAtLeast(contrast(a, b) - EPSILON)
                }
            }
        }
    }

    @Test
    fun `SC-V2 F84_E3 every area role pair reaches its contrast in all five themes, light and dark`() {
        specs.forEach { spec ->
            val s = spec.colorScheme()
            // The real surfaces: the screen, the cards (white / #12221D in Kalil) and the card containers.
            val surfaces = listOf(
                "surface" to s.surface,
                "background" to s.background,
                "card" to s.surfaceContainerLow,
                "surfaceContainer" to s.surfaceContainer,
            )
            // 016 FR-MA110: medication's berry reaches the same pairs as the five areas.
            (spec.areaColors().roles() + ("med" to spec.areaColors().med)).forEach { (area, r) ->
                val where = "$spec $area"
                (surfaces + ("container" to r.container)).forEach { (name, bg) ->
                    assertWithMessage("$where text on $name").that(contrast(r.text, bg)).isAtLeast(AA)
                    assertWithMessage("$where accent on $name").that(contrast(r.accent, bg)).isAtLeast(GRAPHICS)
                }
                assertWithMessage("$where onContainer").that(contrast(r.onContainer, r.container)).isAtLeast(AA)
                assertWithMessage("$where onButton").that(contrast(r.onButton, r.button)).isAtLeast(AA)
                assertWithMessage("$where accent on track").that(contrast(r.accent, r.track)).isAtLeast(GRAPHICS)
            }
        }
    }

    /** [top] at [alpha] drawn over the opaque [bottom] (source-over), as the band sits on the card. */
    private fun over(top: Color, alpha: Float, bottom: Color) = Color(
        top.red * alpha + bottom.red * (1 - alpha),
        top.green * alpha + bottom.green * (1 - alpha),
        top.blue * alpha + bottom.blue * (1 - alpha),
    )

    @Test
    fun `F90 E3 the calorie bars over the band and the dashed burn line on the card reach 3 to 1, light and dark`() {
        val measured = mutableListOf<String>()
        specs.forEach { spec ->
            val s = spec.colorScheme()
            val food = spec.areaColors().food
            // The chart's card on Progress and the full view's page (where the burn line's halo is drawn).
            listOf("card" to s.surfaceContainerLow, "page" to s.background).forEach { (name, card) ->
                val band = over(food.container, app.kalil.ui.components.BAND_ALPHA, card)
                val bars = contrast(food.accent, band)
                val dash = contrast(food.text, card)
                measured += "$spec $name bars/band %.2f dash %.2f".format(bars, dash)
                assertWithMessage("$spec bars over the band on the $name").that(bars).isAtLeast(GRAPHICS)
                assertWithMessage("$spec dashed burn line on the $name").that(dash).isAtLeast(GRAPHICS)
            }
            // A-26: where the dash crosses a bar, its halo (the page colour) parts the two.
            val halo = s.background
            val crossing = minOf(contrast(food.text, halo), contrast(food.accent, halo))
            measured += "$spec halo crossing %.2f".format(crossing)
            assertWithMessage("$spec the halo between the dash and a bar").that(crossing).isAtLeast(GRAPHICS)
        }
        println(measured.joinToString("\n"))
    }

    @Test
    fun `FR-V01 the area roles are the same in every theme and follow plan 1,1`() {
        specs.forEach { spec ->
            val expected = if (spec.dark) KalilAreaColorsDark else KalilAreaColorsLight
            assertWithMessage("$spec").that(spec.areaColors()).isEqualTo(expected)
        }
        val light = KalilAreaColorsLight
        assertWithMessage("food accent").that(light.food.accent).isEqualTo(Color(0xFFB5631C))
        assertWithMessage("text tones").that(light.roles().map { it.second.text }).containsExactly(
            Color(0xFF9A5214),
            Color(0xFF1A63AD),
            Color(0xFF1A6E51),
            Color(0xFFB8323F),
            Color(0xFF4354C4),
        ).inOrder()
        light.roles().forEach { (area, r) ->
            assertWithMessage("$area light button = text").that(r.button).isEqualTo(r.text)
            assertWithMessage("$area light onButton").that(r.onButton).isEqualTo(Color.White)
        }
        KalilAreaColorsDark.roles().forEach { (area, r) ->
            assertWithMessage("$area dark text = accent").that(r.text).isEqualTo(r.accent)
            assertWithMessage("$area dark button = accent").that(r.button).isEqualTo(r.accent)
            assertWithMessage("$area dark onButton = ink").that(r.onButton).isEqualTo(BrandInk)
        }
    }

    @Test
    fun `FR-MA110 the berry roles follow the 016 table, the same in every theme`() {
        specs.forEach { spec ->
            assertWithMessage("$spec med").that(spec.areaColors().med)
                .isEqualTo(if (spec.dark) KalilAreaColorsDark.med else KalilAreaColorsLight.med)
        }
        val light = KalilAreaColorsLight.med
        assertThat(
            listOf(light.accent, light.onContainer, light.track, light.text, light.button, light.onButton),
        ).containsExactly(
            Color(0xFFA23670),
            Color(0xFF5E1A40),
            Color(0xFFEEC3D7),
            Color(0xFF8A1E58),
            Color(0xFFA23670),
            Color.White,
        ).inOrder()
        val dark = KalilAreaColorsDark.med
        assertThat(
            listOf(dark.accent, dark.container, dark.onContainer, dark.track, dark.text, dark.button, dark.onButton),
        ).containsExactly(
            Color(0xFFF29BC9),
            Color(0xFF3A1A2D),
            Color(0xFFFFD9EC),
            Color(0xFF5A2645),
            Color(0xFFF29BC9),
            Color(0xFFF29BC9),
            Color(0xFF3A0E26),
        ).inOrder()
    }

    @Test
    fun `A-19 the berry container hue is at least 20 degrees from Movement's, light and dark`() {
        val measured = mutableListOf<String>()
        listOf("light" to KalilAreaColorsLight, "dark" to KalilAreaColorsDark).forEach { (name, colors) ->
            colors.roles().forEach { (area, r) ->
                measured += "$name med vs $area %.1f".format(hueDistance(colors.med.container, r.container))
            }
            val movement = hueDistance(colors.med.container, colors.movement.container)
            assertWithMessage("$name berry vs Movement").that(movement).isAtLeast(MIN_HUE_DEGREES)
        }
        // A-19: the light container moved from #F7DCE8 (18.7°) toward violet; the accent stays #A23670.
        assertThat(KalilAreaColorsLight.med.container).isEqualTo(Color(0xFFF7DCEC))
        println(measured.joinToString("\n"))
    }

    /** The HSL hue distance in degrees (0–180). */
    private fun hueDistance(a: Color, b: Color): Double {
        fun hue(c: Color): Double {
            val max = maxOf(c.red, c.green, c.blue)
            val min = minOf(c.red, c.green, c.blue)
            val d = (max - min).toDouble()
            if (d == 0.0) return 0.0
            val h = when (max) {
                c.red -> ((c.green - c.blue) / d).mod(6.0)
                c.green -> (c.blue - c.red) / d + 2
                else -> (c.red - c.green) / d + 4
            }
            return h * 60
        }
        val diff = kotlin.math.abs(hue(a) - hue(b))
        return minOf(diff, 360 - diff)
    }

    @Test
    fun `A-33 the data colour area fields delegate to the area roles`() {
        listOf(KalilDataColorsLight to KalilAreaColorsLight, KalilDataColorsDark to KalilAreaColorsDark)
            .forEach { (data, area) ->
                assertWithMessage("calories").that(data.calories).isEqualTo(area.food.accent)
                assertWithMessage("water").that(data.water).isEqualTo(area.water.accent)
                assertWithMessage("weightTrend").that(data.weightTrend).isEqualTo(area.weight.accent)
                assertWithMessage("movement").that(data.movement).isEqualTo(area.movement.accent)
                assertWithMessage("fasting").that(data.fasting).isEqualTo(area.fasting.accent)
                assertWithMessage("waterStrong").that(data.waterStrong).isEqualTo(area.water.button)
                assertWithMessage("movementStrong").that(data.movementStrong).isEqualTo(area.movement.text)
            }
        assertWithMessage("dark macros").that(
            listOf(KalilDataColorsDark.protein, KalilDataColorsDark.carbs, KalilDataColorsDark.fat),
        ).containsExactly(Color(0xFFA07CFF), Color(0xFF2FA8C8), Color(0xFFBE9220)).inOrder()
    }

    @Test
    fun `SC-V2 F84_E3 the notification colours in colors xml equal the light area accents`() {
        val xml = File("src/main/res/values/colors.xml").readText()

        fun res(name: String): Color {
            val hex = Regex("""<color name="$name">#([0-9A-Fa-f]{6})</color>""").find(xml)
            assertWithMessage("colors.xml has $name").that(hex).isNotNull()
            return Color(0xFF000000 or hex!!.groupValues[1].toLong(HEX))
        }
        assertWithMessage("data_water").that(res("data_water")).isEqualTo(KalilAreaColorsLight.water.accent)
        assertWithMessage("data_fasting").that(res("data_fasting")).isEqualTo(KalilAreaColorsLight.fasting.accent)
        // Claude is not an area: its notification accent equals the Compose Claude colour.
        assertWithMessage("data_claude").that(res("data_claude")).isEqualTo(KalilDataColorsLight.claude)
    }

    private fun KalilAreaColors.roles() = listOf(
        "food" to food,
        "water" to water,
        "weight" to weight,
        "movement" to movement,
        "fasting" to fasting,
    )

    private fun KalilDataColors.all() = listOf(
        "calories" to calories,
        "protein" to protein,
        "carbs" to carbs,
        "fat" to fat,
        "water" to water,
        "fasting" to fasting,
        "movement" to movement,
        "claude" to claude,
        "weightTrend" to weightTrend,
    )

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun lab(c: Color): DoubleArray {
        fun lin(v: Float) = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        val r = lin(c.red)
        val g = lin(c.green)
        val b = lin(c.blue)
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
        val y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
        val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883

        fun f(t: Double) = if (t > 216.0 / 24389) t.pow(1.0 / 3) else (24389.0 / 27 * t + 16) / 116
        return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    /** CIEDE2000 (Sharma et al. 2005). */
    @Suppress("LongMethod")
    private fun deltaE2000(c1: Color, c2: Color): Double {
        val (l1, a1, b1) = lab(c1).toList()
        val (l2, a2, b2) = lab(c2).toList()
        val cBar = (hypot(a1, b1) + hypot(a2, b2)) / 2
        val g = 0.5 * (1 - sqrt(cBar.pow(7) / (cBar.pow(7) + 25.0.pow(7))))
        val a1p = a1 * (1 + g)
        val a2p = a2 * (1 + g)
        val c1p = hypot(a1p, b1)
        val c2p = hypot(a2p, b2)

        fun hue(b: Double, a: Double) = (Math.toDegrees(atan2(b, a)) + 360) % 360
        val h1 = hue(b1, a1p)
        val h2 = hue(b2, a2p)
        val dL = l2 - l1
        val dC = c2p - c1p
        val dh = when {
            c1p * c2p == 0.0 -> 0.0
            kotlin.math.abs(h2 - h1) <= 180 -> h2 - h1
            h2 > h1 -> h2 - h1 - 360
            else -> h2 - h1 + 360
        }
        val dH = 2 * sqrt(c1p * c2p) * sin(Math.toRadians(dh / 2))
        val lBar = (l1 + l2) / 2
        val cBarP = (c1p + c2p) / 2
        val hBar = when {
            c1p * c2p == 0.0 -> h1 + h2
            kotlin.math.abs(h1 - h2) <= 180 -> (h1 + h2) / 2
            h1 + h2 < 360 -> (h1 + h2 + 360) / 2
            else -> (h1 + h2 - 360) / 2
        }
        val t = 1 - 0.17 * cos(Math.toRadians(hBar - 30)) + 0.24 * cos(Math.toRadians(2 * hBar)) +
            0.32 * cos(Math.toRadians(3 * hBar + 6)) - 0.20 * cos(Math.toRadians(4 * hBar - 63))
        val dTheta = 30 * exp(-((hBar - 275) / 25).pow(2))
        val rc = 2 * sqrt(cBarP.pow(7) / (cBarP.pow(7) + 25.0.pow(7)))
        val sl = 1 + 0.015 * (lBar - 50).pow(2) / sqrt(20 + (lBar - 50).pow(2))
        val sc = 1 + 0.045 * cBarP
        val sh = 1 + 0.015 * cBarP * t
        val rt = -sin(Math.toRadians(2 * dTheta)) * rc
        return sqrt((dL / sl).pow(2) + (dC / sc).pow(2) + (dH / sh).pow(2) + rt * (dC / sc) * (dH / sh))
    }

    private companion object {
        /** A-19: the berry container sits at least this far from Movement's. */
        const val MIN_HUE_DEGREES = 20.0

        const val AA = 4.5
        const val GRAPHICS = 3.0
        const val MIN_DELTA_E = 12.0
        const val EPSILON = 0.005
        const val HEX = 16

        /** Shades of the same metric (over target, trend) are meant to be close. */
        val SHADES = setOf("weightTrend")

        /**
         * design-system v2 §B tones that measure below 12 against each other (ops/questions.md, architect):
         * they never share one chart; tracked here so they can't drift closer.
         */
        val KNOWN_CLOSE = setOf(
            setOf("calories", "claude"),
            setOf("protein", "fasting"),
            setOf("carbs", "water"),
            setOf("water", "fasting"),
        )
        const val KNOWN_CLOSE_FLOOR = 7.5
    }
}
