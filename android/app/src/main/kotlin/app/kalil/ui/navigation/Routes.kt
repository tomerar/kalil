package app.kalil.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.ui.graphics.vector.ImageVector
import app.kalil.R
import kotlinx.serialization.Serializable

/** Type-safe routes (Navigation Compose). Information architecture: ux-flows §1. */
@Serializable data object TodayRoute

/** 011 T608 (FR-H20): the Food area — the day's full food diary (the day Today shows). */
@Serializable data object FoodRoute

/** 011 T610 (FR-H11): the other areas — each its own destination with 🕒 „שינויים“. */
@Serializable data object WaterDest

@Serializable data object WeightDest

@Serializable data object MovementDest

/** 014 T691 (D-110, A-8): the fasting area — only while a fasting plan is on (it leaves at once when off). */
@Serializable data object FastingDest

/** P13: only while the medication module is on (the destination leaves at once when it is off). */
@Serializable data object MedDest

/**
 * 016 T734a (FR-MA94): the area's „כלים“, on top of [MedDest]; [target] a notification's TOOLS_TASKS / TOOLS_SUMMARY
 * (`MedTarget.name`), null = the list.
 */
@Serializable data class MedToolsDest(val target: String? = null)

@Serializable data object ProgressRoute

/** 011 T612 (FR-H10): Claude is no longer a tab — it opens from More, the add sheet and the Food FAB long-press. */
@Serializable data object ClaudeRoute

/** 011 T612 (ux §8): the More list (Claude, the areas, fasting, changes, My foods, Settings, About). */
@Serializable data object MoreRoute

/** Settings, opened at [section] (003 FR-E06: every "fix it" lands on the exact place). */
@Serializable data class SettingsRoute(val section: String? = null)

/** The Settings sections a banner, notification or button can open directly. */
enum class SettingsSection {
    LANGUAGE,
    APPEARANCE,
    BACKUP,
    MY_DAY,
    WORKOUTS,
    REMINDERS,
    HEALTH,
    PHOTO_AI,
    CLAUDE,
    STEPS,

    /** 009 (FR-RX02): resolves only while the module is on; off → Advanced with the switch highlighted. */
    MEDICATION,
}

/** Deep links from notifications into Settings sections (FR-E06). */
object SettingsLinks {
    const val ACTION_OPEN_SETTINGS = "app.kalil.OPEN_SETTINGS"
    const val EXTRA_SECTION = "settings_section"

    /** 009 FR-RX46: open the medication place on the visit summary. */
    const val EXTRA_MED_SUMMARY = "med_summary"

    fun intent(context: android.content.Context, section: SettingsSection): android.content.Intent =
        android.content.Intent(context, app.kalil.MainActivity::class.java)
            .setAction(ACTION_OPEN_SETTINGS)
            .putExtra(EXTRA_SECTION, section.name)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

/** Onboarding (ux-flows §9): restore first, then backup folder, then setup steps. */
@Serializable data object OnboardingRestoreRoute

@Serializable data object OnboardingFolderRoute

@Serializable data object OnboardingSetupRoute

/** 013 FR-C03 (A-5): the safety check, right after the profile is saved and before „היום שלי“. No argument. */
@Serializable data object OnboardingSafetyRoute

/** Notifications + battery (T065/T066), last onboarding step. */
@Serializable data object OnboardingDayRoute

@Serializable data object OnboardingRemindersRoute

/** Optional last step: "Claude recognizes food for you" (D-52; was the photo-key step, 003 FR-E08). */
@Serializable data object OnboardingPhotoRoute

/** Add Food hub; [slot] = MealSlot name or null for automatic. */
@Serializable data class AddFoodDest(val slot: String? = null, val day: String? = null)

/** Review an AI-analysed (or pending) entry. */
@Serializable data class ReviewDest(val entryId: String)

/** 002 T235: one stored Weekly Story. */
@Serializable data class StoryDest(val id: String)

/**
 * 013 FR-I01/I02 (A-6): „על קליל“ — [page] is an `AboutPage` name; [section] a `CalcSection` name that page 2 opens at
 * (the „איך זה מחושב?“ links).
 */
@Serializable data class AboutDest(val page: String = "WHAT", val section: String? = null)

/**
 * 014 T670 (FR-G07, plan §3.4, A-15): a chart's full view — [topic] and [range] are `ChartTopic` / `ChartRange` names
 * (kept as strings like the other routes, so process death restores them); [section] = `TARGET` scrolls to
 * „איך נקבע היעד“ on first composition.
 */
@Serializable data class ChartFullDest(val topic: String, val range: String, val section: String? = null) {
    companion object {
        const val TARGET = "TARGET"

        /** 015 A-14: „פתח את הטבלה“ opens the full view at „כל הנתונים“. */
        const val TABLE = "TABLE"
    }
}

/** 013 FR-C03 (A-15, A-32): the safety check from Settings › „היעד שלי“ or the home card. No argument (SC-C4). */
@Serializable data object SafetyCheckDest

/** DR-04: meals, water, weights and workouts deleted in the last 30 days, with Restore. */
@Serializable data object RecentlyDeletedDest

/** Barcode scan + lookup. */
@Serializable data class BarcodeDest(val slot: String? = null, val day: String? = null)

/** 003 T351 "Meal from Claude": the answer waits in ClaudeMealInbox (Share, clipboard banner, paste). */
@Serializable data object ClaudeMealDest

/**
 * T412 My foods; [slot] = the meal to log into (MealSlot name), null = by the time. [day]: opened from Add food on an
 * earlier day — a log goes onto it (T408, F1-12); null = now.
 */
@Serializable data class MyFoodsDest(val slot: String? = null, val day: String? = null)

/**
 * T412/T413/T415 My food form: [id] to edit ([copy] = Duplicate & edit), [kind] = MyFoodKind name, [barcode] = T413
 * create from the label (saved, then logged into [slot]).
 */
@Serializable
data class MyFoodEditDest(
    val id: String? = null,
    val kind: String = "FOOD",
    val copy: Boolean = false,
    val barcode: String? = null,
    val slot: String? = null,
    /** F1-12: the barcode scan's day (an earlier day from Add food); the label food is logged onto it. */
    val day: String? = null,
)

/** Manual entry of a new meal (editing a logged one is Today's edit sheet, T403). */
@Serializable data class ManualEntryDest(
    val slot: String? = null,
    val day: String? = null,
    /** 007 FR-M05: the name typed in Add food („לא מצאת? הוסף „…“ ידנית“). */
    val name: String? = null,
    /** 007 A-14: the kcal typed in Add food (a number-only query). */
    val kcal: String? = null,
    /** 007 A-2: a barcode not found — carried to the saved food. */
    val barcode: String? = null,
)

/** The 4 bottom-navigation destinations, in ux-flows §1 order. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    TODAY(TodayRoute, R.string.nav_today, Icons.Rounded.Home, Icons.Outlined.Home),

    // 011 T608 (D-87): Food replaces the Diary tab; the history calendar opens from Food's 📅.
    FOOD(FoodRoute, R.string.nav_food, Icons.Rounded.Restaurant, Icons.Outlined.Restaurant),
    PROGRESS(
        ProgressRoute,
        R.string.nav_progress,
        // 1.9.8 T739: bars, not a line — a mirrored line read as falling in Hebrew; charts keep today on the right.
        Icons.Rounded.BarChart,
        Icons.Outlined.BarChart,
    ),

    // 011 T612 (D-87): More replaces the Claude tab; Claude's unread mark shows on More.
    MORE(MoreRoute, R.string.nav_more, Icons.Rounded.Menu, Icons.Outlined.Menu),
}
