package app.kalil.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 014 T662 (FR-V02, FR-V03; plan §1.2–1.3; A-23, A-29, A-30): the shape scale, Kalil's own type roles with nothing
 * below 12 sp, the expressive motion scheme, and data marks that never overshoot.
 */
class T662FoundationsTest {
    private val density = Density(1f)

    private fun RoundedCornerShape.radiusDp(): Float = topStart.toPx(Size(400f, 400f), density)

    @Test
    fun `FR-V02 A-29 the shape scale - card and tile 28, sheet 32, fab 22, hero 40`() {
        assertThat(CardShape).isEqualTo(KalilShapeScale.largeIncreased)
        assertThat(KalilShapeScale.largeIncreased.radiusDp()).isEqualTo(28f)
        assertThat(KalilShapeScale.extraLarge.radiusDp()).isEqualTo(32f)
        assertThat(KalilShapeScale.fab.radiusDp()).isEqualTo(22f)
        assertThat(KalilShapeScale.hero.radiusDp()).isEqualTo(40f)
        assertThat(HeroShape).isEqualTo(KalilShapeScale.largeIncreased)
        assertThat(SheetShape.topStart.toPx(Size(400f, 400f), density)).isEqualTo(32f)
    }

    @Test
    fun `FR-V02 Kalil type roles - sizes and weights of plan 1,2`() {
        val t = KalilTypeRoles

        fun TextStyle.sw() = fontSize.value to fontWeight
        assertThat(t.heroNumber.sw()).isEqualTo(40f to FontWeight.ExtraBold)
        assertThat(t.display.sw()).isEqualTo(56f to FontWeight.ExtraBold)
        assertThat(t.screenTitle.sw()).isEqualTo(26f to FontWeight.ExtraBold)
        assertThat(t.cardTitle.sw()).isEqualTo(20f to FontWeight.Bold)
        assertThat(t.axis.sw()).isEqualTo(12f to FontWeight.Normal)
        assertWithMessage("axis tabular").that(t.axis.fontFeatureSettings).isEqualTo("tnum")
        assertWithMessage("hero number proportional").that(t.heroNumber.fontFeatureSettings).isNull()
        listOf(t.heroNumber, t.display, t.screenTitle, t.cardTitle, t.axis).forEach {
            assertThat(it.fontFamily).isEqualTo(Rubik)
        }
    }

    @Test
    fun `FR-V02 nothing below 12 sp - labelSmall is 12, every M3 and Kalil role at least 12`() {
        assertThat(KalilTypography.labelSmall.fontSize.value).isEqualTo(12f)
        val m3 = KalilTypography.all()
        val kalil = with(KalilTypeRoles) { listOf(heroNumber, display, screenTitle, cardTitle, axis) }
        (m3 + kalil).forEach { assertThat(it.fontSize.value).isAtLeast(12f) }
    }

    @Test
    fun `FR-V02 no fixed text size below 12 sp in ui`() {
        val root = File("src/main/kotlin/app/kalil/ui")
        val small = Regex("""(?<![\w.])(\d{1,2}(?:\.\d+)?)\.sp\b""")
        val files = root.walkTopDown().filter { it.extension == "kt" && it.relativeTo(root).path !in SHRINK_FLOORS }
        val found = files.flatMap { f ->
            small.findAll(f.readText()).filter { it.groupValues[1].toDouble() < 12 }
                .map { "${f.relativeTo(root).path}: ${it.value}" }
        }.toList()
        assertWithMessage("12 sp is the floor (FR-V02)").that(found).isEmpty()
    }

    @Test
    fun `FR-V03 data never bounces - the value spring, ringFill and countUp never overshoot`() {
        listOf<Pair<String, AnimationSpec<Float>>>(
            "value" to KalilMotion.value(),
            "ringFill" to KalilMotion.ringFill(reduced = false),
            "countUp" to KalilMotion.countUp(reduced = false),
        ).forEach { (name, spec) ->
            listOf(0f to 1f, 1f to 0f, 0.2f to 0.9f).forEach { (from, to) ->
                val a = TargetBasedAnimation(spec, Float.VectorConverter, from, to)
                val lo = minOf(from, to)
                val hi = maxOf(from, to)
                var t = 0L
                while (t <= a.durationNanos) {
                    val v = a.getValueFromNanos(t)
                    assertWithMessage("$name $from→$to at ${t / 1_000_000} ms").that(v).isAtLeast(lo - EPS)
                    assertWithMessage("$name $from→$to at ${t / 1_000_000} ms").that(v).isAtMost(hi + EPS)
                    t += MS
                }
            }
        }
        assertThat((KalilMotion.value<Float>() as SpringSpec<Float>).dampingRatio).isAtLeast(1f)
    }

    @Test
    fun `FR-V03 countUp is a 600 to 900 ms EaseOutCubic tween, a snap under reduce motion`() {
        val spec = KalilMotion.countUp<Float>(reduced = false) as TweenSpec<Float>
        assertThat(spec.durationMillis).isIn(600..900)
        assertThat(spec.easing).isEqualTo(androidx.compose.animation.core.EaseOutCubic)
        assertThat(KalilMotion.countUp<Float>(reduced = true)).isInstanceOf(SnapSpec::class.java)
    }

    @Test
    fun `FR-V03 the kept tokens - ringFill is the value spring, stagger 40 ms capped at 6`() {
        assertThat(KalilMotion.ringFill<Float>(reduced = false)).isEqualTo(KalilMotion.value<Float>())
        assertThat(KalilMotion.ringFill<Float>(reduced = true)).isInstanceOf(SnapSpec::class.java)
        assertThat(KalilMotion.STAGGER_MILLIS).isEqualTo(40)
        assertThat(KalilMotion.STAGGER_MAX).isEqualTo(6)
    }

    @Test
    fun `FR-V03 A-30 data marks animate only with the value spring, ringFill or countUp`() {
        val root = File("src/main/kotlin/app/kalil/ui")
        val call = Regex("""animate(?:Float|Int|Dp)AsState\(|\.animateTo\(""")
        val allowed = Regex("""ringFill\(|KalilMotion\.value\(|countUp\(""")
        DATA_MARKS.forEach { path ->
            val text = File(root, path).readText()
            call.findAll(text).forEach { m ->
                val window = text.substring(m.range.first, minOf(text.length, m.range.first + WINDOW))
                assertWithMessage("$path at ${m.range.first}: a data mark uses the value spring").that(
                    allowed.containsMatchIn(window),
                ).isTrue()
            }
        }
    }

    @Test
    fun `FR-V03 the theme uses the expressive motion scheme`() {
        val theme = File("src/main/kotlin/app/kalil/ui/theme/KalilTheme.kt").readText()
        assertThat(theme).contains("motionScheme = MotionScheme.expressive()")
        assertThat(theme).doesNotContain("MotionScheme.standard()")
    }

    private fun Typography.all() = listOf(
        displayLarge,
        displayMedium,
        displaySmall,
        headlineLarge,
        headlineMedium,
        headlineSmall,
        titleLarge,
        titleMedium,
        titleSmall,
        bodyLarge,
        bodyMedium,
        bodySmall,
        labelLarge,
        labelMedium,
        labelSmall,
    )

    private companion object {
        const val MS = 1_000_000L
        const val EPS = 1e-4f
        const val WINDOW = 400

        /**
         * 1.9.3 autosize shrink floors at 200 % text (a label shrinks to fit instead of being cut, P5): Progress's
         * segmented tabs, replaced by the T675 topic selector.
         */
        val SHRINK_FLOORS = setOf("progress/ProgressScreen.kt")

        /** The files that draw data marks: rings, the counting number, the protein bar. */
        val DATA_MARKS = listOf(
            "components/KalilRing.kt",
            "components/RingCluster.kt",
            "today/TodayHero.kt",
            "components/Format.kt",
            "today/TodayScreen.kt",
        )
    }
}
