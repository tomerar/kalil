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
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.theme.KalilContrast
import app.kalil.ui.theme.KalilSchemes
import app.kalil.ui.theme.KalilThemeName

/** Widgets follow the owner's Kalil theme (002 US-D6 #3), light/dark by the system. */
internal suspend fun kalilGlanceColors(context: Context): ColorProviders {
    val chosen = runCatching { context.widgetEntryPoint().settings().appearance().theme }.getOrNull()
    val theme = KalilThemeName.entries.firstOrNull { it.name == chosen } ?: KalilThemeName.KALIL
    return androidx.glance.material3.ColorProviders(
        light = KalilSchemes.get(theme, KalilContrast.STANDARD, dark = false),
        dark = KalilSchemes.get(theme, KalilContrast.STANDARD, dark = true),
    )
}

private fun openApp(context: Context, action: String? = null, slot: MealSlot? = null): Action = actionStartActivity(
    Intent(context, MainActivity::class.java).apply {
        action?.let { setAction(it) }
        slot?.let { putExtra(ReminderScheduler.EXTRA_SLOT, it.name) }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    },
)

private fun addWater(): Action =
    actionRunCallback<AddWaterAction>(actionParametersOf(AddWaterAction.ML to ReminderScheduler.SMALL_ML))

/** Canonical "Expressive toolbar" layout: water · camera · weight, nothing else (US-D6 #3). */
class ToolbarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val colors = kalilGlanceColors(context)
        provideContent {
            GlanceTheme(colors) {
                Row(
                    GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(28.dp)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(context.getString(R.string.widget_add_water, num(ReminderScheduler.SMALL_ML)), addWater())
                    Spacer(GlanceModifier.width(8.dp))
                    Button(context.getString(R.string.widget_snap), openApp(context, ReminderScheduler.ACTION_SNAP))
                    Spacer(GlanceModifier.width(8.dp))
                    Button(context.getString(R.string.capture_weight), openApp(context, ACTION_LOG_WEIGHT))
                }
            }
        }
    }
}

/** Canonical "Checklist" layout: today's habits; tapping an open item logs it (US-D6 #3, F19 E2). */
class ChecklistWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = context.widgetEntryPoint().widgetData()
        val initial = data.snapshot()
        val colors = kalilGlanceColors(context)
        provideContent {
            val s by data.observe().collectAsState(initial)
            GlanceTheme(colors) { Checklist(context, s) }
        }
    }
}

@Composable
private fun Checklist(context: Context, s: WidgetSnapshot) {
    Column(
        GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(12.dp),
    ) {
        Text(
            context.getString(R.string.widget_checklist_title),
            style = TextStyle(fontSize = 16.sp, color = GlanceTheme.colors.onSurface),
        )
        listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER).forEach { slot ->
            Item(context, slot in s.loggedSlots, context.getString(app.kalil.ui.today.slotName(slot))) {
                openApp(context, ReminderScheduler.ACTION_SNAP, slot)
            }
        }
        Item(
            context,
            s.waterGoalMl > 0 && s.waterMl >= s.waterGoalMl,
            context.getString(R.string.widget_water, num(s.waterMl), num(s.waterGoalMl)),
        ) { addWater() }
        Item(context, s.weighedToday, context.getString(R.string.capture_weight)) {
            openApp(context, ACTION_LOG_WEIGHT)
        }
    }
}

@Composable
private fun Item(context: Context, done: Boolean, label: String, action: () -> Action) {
    val mark = context.getString(if (done) R.string.widget_done_mark else R.string.widget_open_mark)
    val text = "$mark  $label"
    val style = TextStyle(fontSize = 14.sp, color = GlanceTheme.colors.onSurfaceVariant)
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
        if (done) {
            Text(
                text,
                style = style,
            )
        } else {
            Text(text, style = style, modifier = GlanceModifier.clickable(action()))
        }
    }
}

class ToolbarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ToolbarWidget()
}

class ChecklistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChecklistWidget()
}

/** MainActivity: open Today with the weight dialog (widgets, US-D6 #3). */
const val ACTION_LOG_WEIGHT = "app.kalil.LOG_WEIGHT"
