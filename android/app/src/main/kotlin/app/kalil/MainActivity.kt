package app.kalil

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.components.dismissKeyboardOnTapOutside
import app.kalil.ui.theme.KalilTheme
import app.kalil.work.SyncScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single activity. Extends [AppCompatActivity] so per-app language switching
 * (AppCompatDelegate.setApplicationLocales) works on every API level (design-system §11).
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var syncScheduler: SyncScheduler

    @Inject lateinit var claudeActions: app.kalil.claude.ClaudeActions

    @Inject lateinit var claudeMeals: app.kalil.claude.ClaudeMealInbox

    /** T583 (A-6): reminders re-arm when notifications become allowed again (no system broadcast for a grant). */
    @Inject lateinit var alarms: app.kalil.notify.AlarmCoordinator

    /** 012 FR-W03 (a), A-7: workouts from the watch come in when Kalil comes to the foreground. */
    @Inject lateinit var watchWorkouts: app.kalil.health.HealthConnectWorkouts

    @Inject lateinit var watchSleep: app.kalil.health.HealthConnectSleep

    /** Set in onCreate: a newer Kalil's data is on the phone — nothing touches the database. */
    private var newerData = false

    /** 013 FR-B03 (A-14): a launcher cold start may blink once; onboarding and reduce-motion drop it in AppContent. */
    private var blinkCandidate = false

    /** G18: Today's chosen day resets after a long time in the background, whatever screen was open. */
    @Inject lateinit var selectedDay: app.kalil.ui.today.SelectedDay

    /** 016 FR-MA03: a module notification opens the medication area (counter, target). */
    private val openMed = androidx.compose.runtime.mutableStateOf(0 to app.kalil.ui.navigation.MedTarget.AREA)

    /** 016 FR-MA03: a stale intent with the module off opens nothing — the app stays where it was. */
    @Inject lateinit var medModule: app.kalil.med.ModuleState

    /** E-07: a weekly summary / target notification opens Progress, where the week is. */
    private val openProgress = androidx.compose.runtime.mutableIntStateOf(0)

    /** Bumped by Share → Kalil with a Claude answer (003 T351). */
    private val claudeMeal = androidx.compose.runtime.mutableIntStateOf(0)

    /** Bumped by a tap on a Claude notification (cold start or onNewIntent). */
    private val openFeed = androidx.compose.runtime.mutableIntStateOf(0)
    private val weight = androidx.compose.runtime.mutableIntStateOf(0)

    /** Bumped by "📷 Snap" on a meal reminder. */
    private val snap = androidx.compose.runtime.mutableStateOf(0 to (null as app.kalil.core.model.MealSlot?))

    /** 008 FR-E20: bumped by the launcher shortcut „צלם ארוחה“ → Today opens the camera, meal by the clock. */
    private val snapNow = androidx.compose.runtime.mutableIntStateOf(0)

    /** 008 FR-E04: bumped by the evening check (tap or „לסגור את היום“) with its logical day. */
    private val closeDay = androidx.compose.runtime.mutableStateOf(0 to (null as String?))

    /** Bumped by a notification that opens a Settings section (FR-E06). */
    private val settingsSection = androidx.compose.runtime.mutableStateOf(
        0 to (null as app.kalil.ui.navigation.SettingsSection?),
    )

    private fun handle(intent: android.content.Intent?) {
        // 012 A-13: Health Connect's "why does Kalil read this" opens Settings › Health, which says it.
        HealthRationale.section(intent?.action)?.let { section ->
            settingsSection.value = (settingsSection.value.first + 1) to section
            return
        }
        // 016 FR-MA03, A-11: Kalil's own module intents (and a 1.9.6 MEDICATION reminder) open the area.
        app.kalil.ui.navigation.MedLinks.targetOf(this, intent)?.let { target ->
            lifecycleScope.launch {
                if (medModule.isOn()) openMed.value = (openMed.value.first + 1) to target
            }
            return
        }
        when (intent?.action) {
            // 003 T351: whatever was shared goes to the review screen; it says plainly if it isn't a Claude meal.
            android.content.Intent.ACTION_SEND -> {
                // Review L12: a malformed share from another app must not crash Kalil — it reads as "nothing shared".
                val text = runCatching { intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT)?.toString() }
                claudeMeals.put(text.getOrNull().orEmpty())
                claudeMeal.intValue += 1
            }
            app.kalil.ui.navigation.SettingsLinks.ACTION_OPEN_SETTINGS -> {
                val name = intent.getStringExtra(app.kalil.ui.navigation.SettingsLinks.EXTRA_SECTION)
                val section = app.kalil.ui.navigation.SettingsSection.entries.firstOrNull { it.name == name }
                // 016 A-11: Kalil's own MEDICATION link (with its summary flag) is handled by MedLinks above;
                // what reaches here is untrusted and only opens the section, never the summary (010 FR-L52).
                settingsSection.value = (settingsSection.value.first + 1) to section
            }
            app.kalil.widget.ACTION_LOG_WEIGHT -> weight.intValue += 1 // Today opens the weight dialog (widgets)
            ACTION_OPEN_PROGRESS -> openProgress.intValue += 1
            app.kalil.notify.ReminderScheduler.ACTION_SNAP -> {
                val slot = intent.getStringExtra(app.kalil.notify.ReminderScheduler.EXTRA_SLOT)
                    ?.let { s -> app.kalil.core.model.MealSlot.entries.firstOrNull { it.name == s } }
                snap.value = (snap.value.first + 1) to slot
            }
            app.kalil.ui.closeday.SnapShortcut.ACTION -> snapNow.intValue += 1
            app.kalil.notify.CloseDayPlanner.ACTION_OPEN -> {
                val day = app.kalil.notify.CloseDayPlanner.requestedDay(this, intent) // BUG-182: no foreign day
                closeDay.value = (closeDay.value.first + 1) to day
            }
            app.kalil.notify.ClaudeNotifier.ACTION_OPEN_FEED -> {
                // 010 FR-L52 (A-21): "opened" is a write — only from Kalil's own notification.
                intent.getStringExtra(app.kalil.notify.ClaudeNotifier.EXTRA_MESSAGE_ID)
                    ?.takeIf { app.kalil.diagnostics.InternalIntents.trusted(this, intent) }?.let { id ->
                        lifecycleScope.launch { claudeActions.opened(id) } // tapping the notification = acted (FR-086)
                    }
                openFeed.intValue += 1
            }
        }
    }

    /**
     * F1-09: Today (and KalilApp) compare these counters with the last one they handled, which is saved — so the
     * counters are saved too. Started again from 0 after a recreate, the next tap would read as already handled.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_WEIGHT, weight.intValue)
        outState.putInt(KEY_SNAP_NOW, snapNow.intValue)
        outState.putInt(KEY_CLOSE_DAY, closeDay.value.first)
        outState.putString(KEY_CLOSE_DAY_DAY, closeDay.value.second)
    }

    private fun restoreRequests(saved: Bundle) {
        weight.intValue = saved.getInt(KEY_WEIGHT)
        snapNow.intValue = saved.getInt(KEY_SNAP_NOW)
        closeDay.value = saved.getInt(KEY_CLOSE_DAY) to
            app.kalil.notify.CloseDayPlanner.validDay(saved.getString(KEY_CLOSE_DAY_DAY))
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (app.kalil.data.corrupt.CorruptionState.marked(filesDir)) return // 012 A-2: the recovery screen is shown
        handle(intent)
    }

    /**
     * Android Auto Backup can restore the settings (onboarding done + folder URI) but never the
     * folder permission. Then the newer folder backup must still be offered: route to restore-first
     * onboarding (Merge is the default with local data) instead of Today (review US2 #6).
     */
    private suspend fun folderAccessOk(): Boolean {
        val uri = settings.current().backupFolderUri ?: return true
        val granted = contentResolver.persistedUriPermissions.any { it.uri.toString() == uri && it.isWritePermission }
        if (!granted) settings.setBackupFolder(null)
        return granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 012 A-2, A-3: the damage marker alone decides the recovery screen — at start and mid-session. F70 M1: it
        // comes before the newer-data screen, which shows once the marker is cleared.
        val corruption = app.kalil.data.corrupt.CorruptionState
        corruption.attach(filesDir)
        newerData = app.kalil.data.DatabaseVersionGuard.isNewerThanApp(this)
        if (newerData && !corruption.marked(filesDir)) {
            setContent { KalilTheme { app.kalil.ui.NewerDataScreen() } }
            return
        }
        if (savedInstanceState == null) {
            if (!corruption.marked(filesDir)) handle(intent)
            blinkCandidate = app.kalil.ui.ColdStartBlink.isLauncherColdStart(intent?.action, intent?.categories) &&
                app.kalil.ui.ColdStartBlink.claim()
        } else {
            restoreRequests(savedInstanceState)
        }
        setContent {
            val damaged by corruption.observe(filesDir).collectAsState(initial = corruption.marked(filesDir))
            when {
                damaged -> KalilTheme { app.kalil.ui.corrupt.CorruptDataRoute(onRecovered = ::recovered) }
                newerData -> KalilTheme { app.kalil.ui.NewerDataScreen() } // the marker was cleared over newer data
                else -> AppContent()
            }
        }
    }

    /** The app itself: Today or onboarding, in the chosen appearance. */
    @androidx.compose.runtime.Composable
    private fun AppContent() {
        val appearance by settings.appearanceFlow.collectAsState(initial = null)
        val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
        val a = appearance ?: app.kalil.data.settings.AppearanceSettings()
        val reveal = androidx.compose.runtime.remember { app.kalil.ui.theme.ThemeRevealState() }
        var blinking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(blinkCandidate) }
        val dark = when (a.mode) {
            "LIGHT" -> false
            "DARK" -> true
            else -> systemDark
        }
        // R-12, R-7 (a): the bar icons follow the app's own Light/Dark, and stay light over the blink's ink.
        app.kalil.ui.components.SystemBarIcons(dark, overInk = blinking)
        KalilTheme(
            darkTheme = dark,
            theme = app.kalil.ui.theme.KalilThemeName.valueOf(a.theme),
            contrast = app.kalil.ui.theme.resolveContrast(a.contrast, this),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.theme.LocalReduceMotion provides a.reduceMotion,
                app.kalil.ui.theme.LocalThemeReveal provides reveal,
                app.kalil.ui.LocalColdStartBlinking provides blinking,
            ) {
                Box(Modifier.fillMaxSize().dismissKeyboardOnTapOutside()) {
                    // Local DataStore read (no network) — Today, or onboarding at the saved step (SM-F-01).
                    val start by produceState<Start?>(null) {
                        value = Start(
                            app.kalil.ui.onboarding.onboardingStart(
                                settings.current().onboardingDone,
                                settings.onboardingProgress(),
                                folderAccessOk(),
                            ),
                        )
                    }
                    when (val s = start) {
                        // 013 A-14: a blink candidate keeps the splash's ink until it knows where the app opens.
                        null -> if (blinking) {
                            app.kalil.ui.SplashInk()
                        } else {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        }
                        // R-7 (c): the ink stays until the appearance is read too, so no frame of Today shows first.
                        else -> if (blinking && appearance == null) {
                            app.kalil.ui.SplashInk()
                        } else {
                            KalilApp(
                                startInOnboarding = s.onboarding != null,
                                onboardingResume = s.onboarding,
                                openFeedRequest = openFeed.intValue,
                                openProgressRequest = openProgress.intValue,
                                openMedRequest = openMed.value,
                                snapRequest = snap.value,
                                snapNowRequest = snapNow.intValue,
                                closeDayRequest = closeDay.value,
                                claudeMealRequest = claudeMeal.intValue,
                                weightRequest = weight.intValue,
                                settingsRequest = settingsSection.value,
                            )
                        }
                    }
                    app.kalil.ui.theme.ThemeRevealOverlay(reveal)
                    val s = start
                    if (blinking && s != null && appearance != null) {
                        val reduced = app.kalil.ui.theme.rememberReduceMotion()
                        if (app.kalil.ui.ColdStartBlink.shows(onboarding = s.onboarding != null, reduced)) {
                            app.kalil.ui.ColdStartBlinkOverlay(onDone = { blinking = false })
                        } else {
                            androidx.compose.runtime.SideEffect { blinking = false }
                        }
                    }
                }
            }
        }
    }

    /** 012 A-2 (f): restored or started over — the app starts what it held back (once per process). */
    private fun recovered() {
        if (newerData) return // the newer-data screen follows; nothing starts (G6)
        (application as? KalilApplication)?.start()
    }

    override fun onStart() {
        super.onStart()
        selectedDay.onAppStart()
        if (app.kalil.data.DatabaseVersionGuard.isNewerThanApp(this)) return
        if (app.kalil.data.corrupt.CorruptionState.marked(filesDir)) return // 012 A-2: nothing reads or imports
        syncScheduler.pullNow() // fresh Claude messages on app open (no-op until sync is set up)
        // 012 FR-W03 (a), A-7: the watch's workouts, at most once per 10 min (off = nothing is read, SC-W2).
        lifecycleScope.launch { watchWorkouts.onForeground() }
        // 012 FR-W32, A-16: last night's sleep, after 05:00, at most once per 30 min (kept in memory only, FR-W33).
        lifecycleScope.launch { watchSleep.onForeground() }
    }

    override fun onResume() {
        super.onResume()
        // T583 (A-6): back in the foreground, from the permission dialog or from system settings — if what can be
        // shown changed (notifications or a channel turned on/off), one recompute re-arms or drops the reminders.
        if (!newerData && !app.kalil.data.corrupt.CorruptionState.marked(filesDir)) {
            lifecycleScope.launch {
                runCatching { alarms.recompute(onlyIfNotifyChanged = true) }
                    .onFailure { app.kalil.util.KLog.w("KalilAlarms", "resume recompute failed", it) }
            }
        }
    }

    /** Where the app opens: [onboarding] null = Today. */
    private data class Start(val onboarding: app.kalil.core.onboarding.OnboardingProgress?)

    override fun onStop() {
        super.onStop()
        selectedDay.onAppStop()
    }

    companion object {
        const val ACTION_OPEN_PROGRESS = "app.kalil.OPEN_PROGRESS"
        private const val KEY_WEIGHT = "request_weight"
        private const val KEY_SNAP_NOW = "request_snap_now"
        private const val KEY_CLOSE_DAY = "request_close_day"
        private const val KEY_CLOSE_DAY_DAY = "request_close_day_day"
    }
}

/** 012 A-13: Health Connect's permission-rationale and permission-usage intents open Settings › Health. */
internal object HealthRationale {
    const val ACTION_RATIONALE = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
    const val ACTION_USAGE = "android.intent.action.VIEW_PERMISSION_USAGE"

    fun section(action: String?): app.kalil.ui.navigation.SettingsSection? = when (action) {
        ACTION_RATIONALE, ACTION_USAGE -> app.kalil.ui.navigation.SettingsSection.HEALTH
        else -> null
    }
}
