package app.kalil.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.notify.ReminderScheduler

/** ux-flows §11: 4×2 — kcal left + water +250 + camera. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = context.widgetEntryPoint().widgetData()
        val initial = data.snapshot()
        val colors = kalilGlanceColors(context)
        // Read inside the session: a tap updates the same running session (review M4).
        provideContent {
            val s by data.observe().collectAsState(initial)
            GlanceTheme(colors) { TodayContent(context, s) }
        }
    }
}

/** ux-flows §11: 2×1 — water only. */
class WaterWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = context.widgetEntryPoint().widgetData()
        val initial = data.snapshot()
        provideContent {
            val s by data.observe().collectAsState(initial)
            GlanceTheme { WaterContent(context, s) }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class WaterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterWidget()
}

object Widgets {
    suspend fun updateAll(context: Context) {
        TodayWidget().updateAll(context)
        WaterWidget().updateAll(context)
        ToolbarWidget().updateAll(context)
        ChecklistWidget().updateAll(context)
    }
}

/** A cup from the widget or the tile, then "✓ saved" with Undo (T414e, B7). */
internal suspend fun cupFromOutside(
    drinks: app.kalil.notify.QuickDrink,
    scheduler: ReminderScheduler,
    drink: String,
    ml: Int,
) {
    val id = try {
        drinks.log(drink, ml, null)
    } catch (_: app.kalil.data.journal.DayClosedException) {
        // F1-21 (H2-6, D-94): a calorie cup on a closed day — nothing saved. The widget and the tile have no question
        // of their own that outlives the process: a notification says so and opens Kalil (which asks while it runs).
        scheduler.drinkNotSaved()
        return
    }
    id?.let { scheduler.answerWater(ml, it, drink) }
}

/**
 * A cup straight from the widget (no app launch): logged like any drink (a caloric one with its calories, G13), then
 * "✓ saved" with Undo in a notification (T414e: נשמר · בטל, B7), then refresh.
 */
class AddWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ml = parameters[ML] ?: ReminderScheduler.SMALL_ML
        val drink = parameters[DRINK] ?: app.kalil.core.food.DrinkCatalog.WATER
        val graph = context.widgetEntryPoint()
        // 011 A-5: journaled with its source (FR-H47).
        kotlinx.coroutines.withContext(app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.WIDGET)) {
            cupFromOutside(graph.quickDrink(), graph.scheduler(), drink, ml)
        }
        Widgets.updateAll(context)
    }

    companion object {
        val ML = ActionParameters.Key<Int>("ml")
        val DRINK = ActionParameters.Key<String>("drink")

        fun params(cup: app.kalil.core.food.Cup) = actionParametersOf(ML to cup.ml, DRINK to cup.drink)
    }
}

/** T414e: "+250 ml" for water, "Coffee +200" for another drink or a cup he named. */
fun cupLabel(context: Context, cup: app.kalil.core.food.Cup): String =
    if (cup.drink == app.kalil.core.food.DrinkCatalog.WATER && cup.name.isBlank()) {
        context.getString(R.string.widget_add_water, num(cup.ml))
    } else {
        val name = cup.name.ifBlank { context.getString(app.kalil.ui.today.drinkNameRes(cup.drink)) }
        context.getString(R.string.widget_add_cup, num(cup.ml), name)
    }

/** T414e: his two usual cups as one-tap buttons. */
@Composable
private fun CupButtons(context: Context, s: WidgetSnapshot) {
    s.cups.forEachIndexed { i, cup ->
        if (i > 0) Spacer(GlanceModifier.width(8.dp))
        Button(cupLabel(context, cup), actionRunCallback<AddWaterAction>(AddWaterAction.params(cup)))
    }
}

@Composable
private fun TodayContent(context: Context, s: WidgetSnapshot) {
    Column(
        GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(12.dp)
            .clickable(
                actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)),
            ),
    ) {
        Text(
            if (!s.hasProfile) {
                context.getString(R.string.app_name)
            } else if (!s.showTargets) {
                context.getString(R.string.calm_title)
            } else if (s.overKcal > 0) {
                context.getString(R.string.widget_over, num(s.overKcal))
            } else {
                context.getString(R.string.widget_left, num(s.kcalLeft))
            },
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface),
        )
        // Canonical "Text" layout (002 US-D6 #3): kcal left + the next action.
        nextActionText(context, s)?.let {
            Text(it, style = TextStyle(fontSize = 14.sp, color = GlanceTheme.colors.onSurfaceVariant))
        }
        Spacer(GlanceModifier.padding(top = 4.dp))
        WaterLine(context, s)
        Spacer(GlanceModifier.padding(top = 8.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CupButtons(context, s)
            Spacer(GlanceModifier.width(8.dp))
            Button(
                context.getString(R.string.widget_snap),
                actionStartActivity(
                    Intent(context, MainActivity::class.java).setAction(ReminderScheduler.ACTION_SNAP)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                ),
            )
        }
    }
}

@Composable
private fun WaterContent(context: Context, s: WidgetSnapshot) {
    Column(
        GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WaterLine(context, s)
        Row(verticalAlignment = Alignment.CenterVertically) { CupButtons(context, s) }
    }
}

@Composable
private fun WaterLine(context: Context, s: WidgetSnapshot) {
    Text(
        context.getString(R.string.widget_water, num(s.waterMl), num(s.waterGoalMl)),
        style = TextStyle(fontSize = 14.sp, color = GlanceTheme.colors.onSurfaceVariant),
    )
    LinearProgressIndicator(
        progress = if (s.waterGoalMl > 0) (s.waterMl.toFloat() / s.waterGoalMl).coerceIn(0f, 1f) else 0f,
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
        color = GlanceTheme.colors.primary,
        backgroundColor = GlanceTheme.colors.surfaceVariant,
    )
}

/** Locale-grouped number, isolated LTR so "+250" / "1,250" read right inside Hebrew (design-system §10–11). */
fun num(value: Int): String = androidx.core.text.BidiFormatter.getInstance()
    .unicodeWrap(
        java.text.NumberFormat.getIntegerInstance().format(value),
        androidx.core.text.TextDirectionHeuristicsCompat.LTR,
    )

private fun nextActionText(context: Context, s: WidgetSnapshot): String? = when (val a = s.nextAction) {
    app.kalil.core.today.NextAction.SnapFirstMeal -> context.getString(R.string.next_snap_first)
    is app.kalil.core.today.NextAction.SnapMeal ->
        context.getString(R.string.next_snap_meal, context.getString(app.kalil.ui.today.slotName(a.slot)))
    is app.kalil.core.today.NextAction.LogMissed ->
        context.getString(R.string.next_log_missed, context.getString(app.kalil.ui.today.slotName(a.slot)))
    app.kalil.core.today.NextAction.SuggestLifeMode -> context.getString(R.string.next_life_mode_title)
    // DR-B02: the widget's snapshot doesn't feed these sources yet; the texts match Today's card if it ever does.
    is app.kalil.core.today.NextAction.FastClosesSoon -> context.getString(
        if (a.cutOff) R.string.next_cutoff_closes else R.string.next_fast_closes,
        num(a.minutes),
    )
    is app.kalil.core.today.NextAction.DrinkWater ->
        context.getString(R.string.next_water, num(a.ml) + "/" + num(a.goalMl))
    is app.kalil.core.today.NextAction.ClaudeNudge -> a.title
    // 008 FR-E50: the yesterday card is Today's morning hero only; the widget's snapshot never carries it.
    is app.kalil.core.today.NextAction.Yesterday -> null
    app.kalil.core.today.NextAction.None -> null
}
