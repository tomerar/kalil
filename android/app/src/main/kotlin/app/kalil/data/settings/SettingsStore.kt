package app.kalil.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.kalil.core.messages.DeliveryConfig
import app.kalil.core.model.NotificationIntensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Settings that are part of the backup envelope (`data.settings`, optional; v2 fields added in 1.4.0). */
@kotlinx.serialization.Serializable
data class PortableSettings(
    val aiEnabled: Boolean = true,
    val geminiModel: String = AppSettings.DEFAULT_GEMINI_MODEL,
    val theme: String = "SYSTEM",
    /** DR-34: the true-black setting is gone (002 clarification); kept so backups keep their shape, never read. */
    val trueBlack: Boolean = false,
    val includePhotosInFolderBackup: Boolean = true,
    /** Added T254 (optional): absent in older backups → the phone keeps its own value. */
    val claudeHourlyLimit: Int? = null,
    val healthConnectSteps: Boolean? = null,
    /** 003 re-audit R-05 (optional): the Claude data repo name ("owner/kalil-data") — not a secret; the token isn't. */
    val dataRepo: String? = null,
    /** v2 (B9, D-57): food at or under this many kcal doesn't break a fast; absent = the phone keeps its own. */
    val fastBreakKcal: Int? = null,
    /** v2 (G14): the drink cups; absent = defaults (stored by T414core). */
    val cups: List<CupSetting>? = null,
    /** v2 (G12): the owner's drink catalog changes, drink code → per 100 ml (stored by T414core). */
    val drinkOverrides: Map<String, DrinkNutrition>? = null,
    /** v2 (DR-02): CALM | NORMAL | INTENSE; absent or unknown = the phone keeps its own. */
    val notificationIntensity: String? = null,
)

/** DR-02: where the planners read Calm / Normal / Intense (SettingsStore in the app; a fixed value in tests). */
fun interface IntensitySource {
    suspend fun intensity(): NotificationIntensity

    companion object {
        /** Intense = the owner's own reminder settings, unscaled (the default). */
        val DEFAULT = IntensitySource { NotificationIntensity.INTENSE }
    }
}

/** One drink cup (backup-format v2 `settings.cups`). */
@kotlinx.serialization.Serializable
data class CupSetting(
    val id: String,
    val name: String,
    val drink: String = "water",
    val ml: Int,
    val order: Int = 0,
    val hidden: Boolean = false,
) {
    fun toCup() = app.kalil.core.food.Cup(id, name, drink, ml, order, hidden)

    companion object {
        fun of(c: app.kalil.core.food.Cup) = CupSetting(c.id, c.name, c.drink, c.ml, c.order, c.hidden)
    }
}

/** A drink's nutrition per 100 ml (backup-format v2 `settings.drinkOverrides`). */
@kotlinx.serialization.Serializable
data class DrinkNutrition(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
) {
    fun toOverride() =
        app.kalil.core.food.DrinkOverride(per100Ml = app.kalil.core.food.Nutrients(kcal, proteinG, carbsG, fatG))
}

/**
 * Settings › Appearance (002 US-D2): theme KALIL|FOREST|OCEAN|SUNSET|MONO, mode SYSTEM|LIGHT|DARK, contrast
 * SYSTEM|STANDARD|MEDIUM|HIGH, in-app reduce motion. Stored as names; unknown values fall back to defaults.
 * Travels in backups as the optional `data.appearance` object (backup-format.md).
 */
@kotlinx.serialization.Serializable
data class AppearanceSettings(
    val theme: String = "KALIL",
    val mode: String = "SYSTEM",
    val contrast: String = "SYSTEM",
    val reduceMotion: Boolean = false,
) {
    fun sanitized() = AppearanceSettings(
        theme = theme.takeIf { it in THEMES } ?: "KALIL",
        mode = mode.takeIf { m -> ThemeMode.entries.any { it.name == m } } ?: "SYSTEM",
        contrast = contrast.takeIf { it in CONTRASTS } ?: "SYSTEM",
        reduceMotion = reduceMotion,
    )

    companion object {
        val THEMES = listOf("KALIL", "FOREST", "OCEAN", "SUNSET", "MONO")
        val CONTRASTS = listOf("SYSTEM", "STANDARD", "MEDIUM", "HIGH")
    }
}

/** Backup layers (plan.md §1). L1 is the database itself. */
enum class BackupLayer { FOLDER, AUTO_BACKUP, GITHUB }

/** Non-secret app settings (not domain data). Included in Auto Backup (L3). */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val backupFolderUri: String? = null,
    val aiEnabled: Boolean = true,
    /** D-52: unused since in-app recognition is gone; kept only so backups keep the same `settings` shape. */
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val includePhotosInFolderBackup: Boolean = true,
    val lastBackupAt: Map<BackupLayer, Long> = emptyMap(),
    /** Error code of the last failed folder backup (BackupErrorCode name), null when OK. */
    val lastBackupError: String? = null,
    /** Claude sync (US8): "owner/repo" of the private data repo, null = off. Token is in SecretStore. */
    val dataRepo: String? = null,
    /** Send compressed meal photos with each day (FR-080). 010 A-16: off unless he chose it (or synced in 1.8.0). */
    val sharePhotosWithClaude: Boolean = false,
    /** When the last push landed (shown in Settings; the push cursor itself is device-local, G4). */
    val lastPushAt: Long? = null,
    val lastPullAt: Long? = null,
    /** When Claude's hourly review last ran (review/last-run.json). */
    val lastClaudeRunAt: Long? = null,
    val syncError: String? = null,
    /** Claude notifications per hour, 1–10 (FR-083), scaled by intensity. */
    val claudeHourlyLimit: Int = DeliveryConfig.DEFAULT_LIMIT,
    /** The notification permission prompt was shown once (never nag). */
    val notificationsAsked: Boolean = false,
    /** Import weigh-ins from Health Connect (T073, optional). */
    val healthConnectWeight: Boolean = false,
    /** Steps from Health Connect (T086, device-local like the weight import). */
    val healthConnectSteps: Boolean = false,
    /** R02: the fine-grained GitHub token's expiry date (yyyy-MM-dd), as the owner entered it. */
    val tokenExpiresOn: String? = null,
    /** R02: the last reminder threshold sent (14, 3, 0 days left). */
    val tokenReminderSent: Int? = null,
    /** F02 R1: after a restore, Today asks to add the GitHub token again (never in backups). */
    val keysPrompt: Boolean = false,
    /** First-Today coach-marks (A8): 0..2 = the tip to show; null = none (done, or not a fresh setup). */
    val coachMark: Int? = null,
    /** 005 T478 (A-6): the one-time "tap the rings" hint was seen (a tap on the rings or on the hint). */
    val ringsHintSeen: Boolean = false,
    /** R07: keep meal photos on the phone this many days; null = forever (default). */
    val photoKeepDays: Int? = null,
    /** Base version whose "What's new" the owner has seen (T093); null before the first run. */
    val whatsNewSeen: String? = null,
) {
    companion object {
        /** D-52: no in-app model any more; the value backups of ≤ 1.2 carried (backup-format v1 compatibility). */
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    }
}

@Suppress("TooManyFunctions") // one cohesive key/value store; splitting it would only scatter keys
class SettingsStore(private val dataStore: DataStore<Preferences>) : IntensitySource {
    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        AppSettings(
            onboardingDone = p[ONBOARDING_DONE] ?: false,
            backupFolderUri = p[BACKUP_FOLDER],
            aiEnabled = p[AI_ENABLED] ?: true,
            geminiModel = p[GEMINI_MODEL] ?: AppSettings.DEFAULT_GEMINI_MODEL,
            theme = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            includePhotosInFolderBackup = p[FOLDER_PHOTOS] ?: true,
            lastBackupAt = BackupLayer.entries.mapNotNull { layer ->
                p[lastBackupKey(layer)]?.let { layer to it }
            }.toMap(),
            lastBackupError = p[LAST_BACKUP_ERROR],
            dataRepo = p[DATA_REPO],
            sharePhotosWithClaude = p[SHARE_PHOTOS] ?: false,
            lastPushAt = p[LAST_PUSH],
            lastPullAt = p[LAST_PULL],
            lastClaudeRunAt = p[LAST_CLAUDE_RUN],
            syncError = p[SYNC_ERROR],
            claudeHourlyLimit = p[CLAUDE_LIMIT] ?: DeliveryConfig.DEFAULT_LIMIT,
            notificationsAsked = p[NOTIFICATIONS_ASKED] ?: false,
            healthConnectWeight = p[HC_WEIGHT] ?: false,
            healthConnectSteps = p[HC_STEPS] ?: false,
            whatsNewSeen = p[WHATS_NEW_SEEN],
            photoKeepDays = p[PHOTO_KEEP_DAYS]?.takeIf { it > 0 },
            tokenExpiresOn = p[TOKEN_EXPIRES],
            keysPrompt = p[KEYS_PROMPT] ?: false,
            coachMark = p[COACH_MARK]?.takeIf { it in 0 until COACH_MARKS },
            ringsHintSeen = p[RINGS_HINT_SEEN] ?: false,
            tokenReminderSent = p[TOKEN_REMINDER]?.takeIf { it >= 0 },
        )
    }

    suspend fun current(): AppSettings = settings.first()

    /**
     * G9 (T439): the 1.3 set of imported Claude meals. The fingerprint now lives on the entry row and nothing adds to
     * this set any more; an import still counts for 24 h after it was stored, so the whole set ends within 24 h of
     * the upgrade — then the key is deleted.
     */
    suspend fun legacyClaudeImported(now: Long): Set<String> {
        val stored = dataStore.data.first()[CLAUDE_IMPORTED] ?: return emptySet()
        val fresh = stored.filter { (it.substringBefore('|').toLongOrNull() ?: 0L) > now - LEGACY_IMPORT_MS }
        if (fresh.isEmpty()) dataStore.edit { it.remove(CLAUDE_IMPORTED) }
        return fingerprints(fresh.toSet())
    }

    /** Claude meals he said "no" to on the clipboard banner — never offered again. */
    suspend fun claudeDismissed(): Set<String> = fingerprints(dataStore.data.first()[CLAUDE_DISMISSED])

    /** What 1.3 wrote on every Claude import; only tests seed the legacy set now (G9). */
    @androidx.annotation.VisibleForTesting
    internal suspend fun rememberLegacyClaudeImport(fingerprint: String, at: Long) = dataStore.edit {
        it[CLAUDE_IMPORTED] = remember(it[CLAUDE_IMPORTED], fingerprint, at)
    }

    suspend fun dismissClaudeMeal(fingerprint: String, at: Long) = dataStore.edit {
        it[CLAUDE_DISMISSED] = remember(it[CLAUDE_DISMISSED], fingerprint, at)
    }

    /** Stored as "millis|fingerprint" so the newest are kept (a set has no order). */
    private fun remember(stored: Set<String>?, fingerprint: String, at: Long): Set<String> =
        (stored.orEmpty().filterNot { it.substringAfter('|') == fingerprint } + "$at|$fingerprint")
            .sortedBy { it.substringBefore('|').toLongOrNull() ?: 0L }
            .takeLast(CLAUDE_MEMORY)
            .toSet()

    private fun fingerprints(stored: Set<String>?): Set<String> = stored.orEmpty().map {
        it.substringAfter('|')
    }.toSet()

    /** T353: the one-time "how to log with Claude" card was closed. */
    val claudeGuideSeen: Flow<Boolean> = dataStore.data.map { it[CLAUDE_GUIDE_SEEN] == true }

    suspend fun setClaudeGuideSeen() = dataStore.edit { it[CLAUDE_GUIDE_SEEN] = true }

    /**
     * T460c (D-60): "I set up the Project" — Claude already has the instructions, so Snap only opens Claude.
     * Not in [PortableSettings], so Kalil's own backup file never carries it (Goldfish #11). V1-09: Android Auto
     * Backup / device transfer does carry this DataStore file (only secrets are excluded), so a new phone restored
     * that way may start with it on — then Snap only opens Claude there too, and Settings › "Copy the instructions on
     * every Snap again" turns copying back on.
     */
    val claudeProjectSetUp: Flow<Boolean> = dataStore.data.map { it[CLAUDE_PROJECT_SET_UP] == true }

    suspend fun setClaudeProjectSetUp(on: Boolean) = dataStore.edit { it[CLAUDE_PROJECT_SET_UP] = on }

    /** 008 FR-E27 „שליחה מרובה“ (Settings › מתקדם): the round's photos in one share — an experiment, OFF by default. */
    val roundMultiShare: Flow<Boolean> = dataStore.data.map { it[ROUND_MULTI_SHARE] == true }

    suspend fun setRoundMultiShare(on: Boolean) = dataStore.edit { it[ROUND_MULTI_SHARE] = on }

    /** T433a (B6): the ≤ 1.3 install-specific keys, read for the one-time copy into the device-local store. */
    suspend fun legacyDeviceLocal(): app.kalil.data.local.LegacyDeviceLocal = dataStore.data.first().let { p ->
        app.kalil.data.local.LegacyDeviceLocal(
            adoptedFolder = p[ADOPTED_FOLDER],
            lastPush = p[LAST_PUSH],
            lastSnapshotPush = p[LAST_SNAPSHOT_PUSH],
            backupCounts = p[BACKUP_COUNTS].orEmpty().split(',').mapNotNull {
                it.split('=').takeIf { kv -> kv.size == 2 }?.let { kv -> kv[1].toIntOrNull()?.let { n -> kv[0] to n } }
            }.toMap(),
            deviceId = p[DEVICE_ID],
        )
    }

    /** G4: install-specific keys never stay in the DataStore (it travels in Auto Backup). */
    suspend fun clearLegacyDeviceLocal(fresh: Boolean) = dataStore.edit { p ->
        listOf(ADOPTED_FOLDER, LAST_SNAPSHOT_PUSH, BACKUP_COUNTS, DEVICE_ID).forEach { p.remove(it) }
        if (fresh) p.remove(LAST_PUSH)
    }

    suspend fun setOnboardingDone(done: Boolean) = dataStore.edit { it[ONBOARDING_DONE] = done }

    // T443 (SM-F-01, SM-F-18): onboarding progress and the coach-mark step — each change is one edit.

    /** Where onboarding stands; null = nothing saved (not started, or finished). */
    suspend fun onboardingProgress(): app.kalil.core.onboarding.OnboardingProgress? =
        app.kalil.core.onboarding.OnboardingProgress.decode(dataStore.data.first()[ONBOARDING_PROGRESS])

    suspend fun setOnboardingProgress(progress: app.kalil.core.onboarding.OnboardingProgress) =
        dataStore.edit { it[ONBOARDING_PROGRESS] = progress.encode() }

    /** Profile ↔ goal inside the profile step; a no-op on any other step and outside onboarding. */
    suspend fun setOnboardingProfileSubStep(sub: Int) = dataStore.edit { p ->
        val now = app.kalil.core.onboarding.OnboardingProgress.decode(p[ONBOARDING_PROGRESS]) ?: return@edit
        if (now.step == app.kalil.core.onboarding.OnboardingStep.PROFILE) {
            p[ONBOARDING_PROGRESS] = now.copy(profileSubStep = sub).encode()
        }
    }

    /**
     * 012 A-23: „התחל מחדש“ after a damaged database — onboarding again from its first step, the restore offer
     * (Constitution I), in one edit. Nothing else in the settings changes.
     */
    suspend fun restartOnboarding() = dataStore.edit {
        it[ONBOARDING_DONE] = false
        it[ONBOARDING_PROGRESS] = app.kalil.core.onboarding.OnboardingProgress().encode()
    }

    /** Leaving the last step: "done" and the progress cleared together. */
    suspend fun finishOnboarding() = dataStore.edit {
        it[ONBOARDING_DONE] = true
        it.remove(ONBOARDING_PROGRESS)
    }

    /** T478 (A-6): the rings hint was read — never shown again (a one-time UI hint, not a stat). */
    suspend fun markRingsHintSeen() = dataStore.edit { it[RINGS_HINT_SEEN] = true }

    /** Next tip, read and written in one edit (two taps never lose a step); past the last tip = done. */
    suspend fun advanceCoachMark() = dataStore.edit { p ->
        val step = p[COACH_MARK]?.takeIf { it in 0 until COACH_MARKS } ?: return@edit
        p[COACH_MARK] = step + 1
    }

    suspend fun setBackupFolder(uri: String?) = dataStore.edit {
        if (uri == null) it.remove(BACKUP_FOLDER) else it[BACKUP_FOLDER] = uri
    }

    suspend fun setIncludePhotos(on: Boolean) = dataStore.edit { it[FOLDER_PHOTOS] = on }

    suspend fun recordBackupSuccess(layer: BackupLayer, at: Long) = dataStore.edit {
        it[lastBackupKey(layer)] = at
        if (layer == BackupLayer.FOLDER) it.remove(LAST_BACKUP_ERROR)
    }

    suspend fun recordBackupError(code: String) = dataStore.edit { it[LAST_BACKUP_ERROR] = code }

    suspend fun setDataRepo(repo: String?) = dataStore.edit {
        if (repo.isNullOrBlank()) {
            it.remove(DATA_REPO)
        } else {
            it[DATA_REPO] =
                repo.trim()
        }
    }

    suspend fun setSharePhotos(on: Boolean) = dataStore.edit { it[SHARE_PHOTOS] = on }

    /**
     * 010 T591 (FR-L50, A-16): once per install. 1.8.0 read an absent key as "on"; an install that already syncs keeps
     * that (pinned on), every other one reads the new default "off". His own choice (a stored key) is never touched.
     */
    suspend fun pinPhotoDefault(local: app.kalil.data.local.DeviceLocalStore) {
        if (local.photoDefaultPinned()) return
        dataStore.edit { if (it[SHARE_PHOTOS] == null && it[DATA_REPO] != null) it[SHARE_PHOTOS] = true }
        local.markPhotoDefaultPinned()
    }

    suspend fun recordPush(at: Long) = dataStore.edit {
        it[LAST_PUSH] = at
        it.remove(SYNC_ERROR)
    }

    suspend fun recordPull(at: Long, claudeRunAt: Long?) = dataStore.edit {
        it[LAST_PULL] = at
        if (claudeRunAt != null) it[LAST_CLAUDE_RUN] = claudeRunAt
        // SM-D-05: a pull never clears what only the owner can resolve (Restore/Replace, the missing key).
        if (it[SYNC_ERROR] !in STICKY_SYNC_ERRORS) it.remove(SYNC_ERROR)
    }

    suspend fun recordSyncError(code: String) = dataStore.edit { it[SYNC_ERROR] = code }

    suspend fun setHealthConnectWeight(on: Boolean) = dataStore.edit { it[HC_WEIGHT] = on }

    /** N-08: he said no to Health Connect weight — the note with "open permissions" stays until resolved. */
    val healthWeightDenied: Flow<Boolean> = dataStore.data.map { it[HC_WEIGHT_DENIED] == true }

    suspend fun setHealthWeightDenied(on: Boolean) = dataStore.edit { it[HC_WEIGHT_DENIED] = on }

    suspend fun setHealthConnectSteps(on: Boolean) = dataStore.edit { it[HC_STEPS] = on }

    /**
     * 012 FR-W01 (A-14): workouts from the watch through Health Connect, off by default. Not in [PortableSettings]: a
     * Health Connect grant never travels with a backup, so backup format 4 and its fixtures stay as they are.
     */
    val healthConnectWorkouts: Flow<Boolean> = dataStore.data.map { it[HC_WORKOUTS] == true }

    suspend fun setHealthConnectWorkouts(on: Boolean) = dataStore.edit { it[HC_WORKOUTS] = on }

    /** 012 A-12 (as N-08): he said no to the workouts permission — the denied line stays until resolved. */
    val healthWorkoutsDenied: Flow<Boolean> = dataStore.data.map { it[HC_WORKOUTS_DENIED] == true }

    suspend fun setHealthWorkoutsDenied(on: Boolean) = dataStore.edit { it[HC_WORKOUTS_DENIED] = on }

    /**
     * 012 FR-W30 (A-14): the short-night line from the watch's sleep, off by default. Only the switch lives here (not
     * in [PortableSettings], so backup format 4 is unchanged); the night itself is never stored (FR-W33).
     */
    val healthConnectSleep: Flow<Boolean> = dataStore.data.map { it[HC_SLEEP] == true }

    suspend fun setHealthConnectSleep(on: Boolean) = dataStore.edit { it[HC_SLEEP] = on }

    /** 012 A-12: he said no to the sleep permission — the denied line stays until resolved. */
    val healthSleepDenied: Flow<Boolean> = dataStore.data.map { it[HC_SLEEP_DENIED] == true }

    suspend fun setHealthSleepDenied(on: Boolean) = dataStore.edit { it[HC_SLEEP_DENIED] = on }

    /** A new expiry date starts the reminders over. */
    suspend fun setTokenExpiry(date: String?) = dataStore.edit {
        if (date == null) it.remove(TOKEN_EXPIRES) else it[TOKEN_EXPIRES] = date
        it[TOKEN_REMINDER] = -1
    }

    suspend fun setKeysPrompt(on: Boolean) = dataStore.edit { it[KEYS_PROMPT] = on }

    /** null ends the tips for good. */
    suspend fun setCoachMark(step: Int?) = dataStore.edit {
        if (step == null || step !in 0 until COACH_MARKS) it[COACH_MARK] = COACH_MARKS else it[COACH_MARK] = step
    }

    suspend fun setTokenReminderSent(threshold: Int) = dataStore.edit { it[TOKEN_REMINDER] = threshold }

    suspend fun setPhotoKeepDays(days: Int?) = dataStore.edit { it[PHOTO_KEEP_DAYS] = days ?: 0 }

    suspend fun setWhatsNewSeen(version: String) = dataStore.edit { it[WHATS_NEW_SEEN] = version }

    /**
     * B9 / D-57: food and drinks under this many kcal don't break a fast (0 = strict, default 20). Device setting;
     * PortableSettings carries it in backups (T433b).
     */
    val fastBreakKcal: Flow<Int> = dataStore.data.map { it[FAST_BREAK_KCAL]?.coerceAtLeast(0) ?: DEFAULT_FAST_BREAK }

    suspend fun fastBreakKcal(): Int = fastBreakKcal.first()

    suspend fun setFastBreakKcal(kcal: Int) = dataStore.edit { it[FAST_BREAK_KCAL] = kcal.coerceAtLeast(0) }

    /** T414a (G14): his drink cups, cleaned by DrinkCups (none saved → the defaults). */
    val cups: Flow<List<app.kalil.core.food.Cup>> = dataStore.data.map { p ->
        app.kalil.core.food.DrinkCups.sanitize(decodeCups(p[CUPS])?.map { it.toCup() })
    }

    suspend fun cups(): List<app.kalil.core.food.Cup> = cups.first()

    suspend fun setCups(cups: List<app.kalil.core.food.Cup>) = dataStore.edit {
        it[CUPS] = SETTINGS_JSON.encodeToString(app.kalil.core.food.DrinkCups.sanitize(cups).map(CupSetting::of))
    }

    /** T414b (G12): his drink catalog changes, drink code → values per 100 ml (absent = the catalog's own). */
    val drinkOverrides: Flow<Map<String, DrinkNutrition>> = dataStore.data.map { decodeOverrides(it[DRINK_OVERRIDES]) }

    suspend fun drinkCatalog(): app.kalil.core.food.DrinkCatalog =
        app.kalil.core.food.DrinkCatalog(drinkOverrides.first().mapValues { (_, n) -> n.toOverride() })

    suspend fun setDrinkOverrides(overrides: Map<String, DrinkNutrition>) = dataStore.edit {
        it[DRINK_OVERRIDES] = SETTINGS_JSON.encodeToString(overrides)
    }

    private fun decodeCups(json: String?): List<CupSetting>? =
        json?.let { runCatching { SETTINGS_JSON.decodeFromString<List<CupSetting>>(it) }.getOrNull() }

    private fun decodeOverrides(json: String?): Map<String, DrinkNutrition> = json?.let {
        runCatching { SETTINGS_JSON.decodeFromString<Map<String, DrinkNutrition>>(it) }.getOrNull()
    }.orEmpty()

    /**
     * T418 (G14): when he said "no" to moving each meal ("להזיז?"), slot → epoch millis; not asked again for 14 days.
     * Device-local (a reinstall may ask once more — harmless).
     */
    val mealMoveDeclines: Flow<Map<app.kalil.core.model.MealSlot, Long>> = dataStore.data.map { p ->
        p[MEAL_MOVE_DECLINED].orEmpty().split(',').mapNotNull { pair ->
            val (slot, at) = pair.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val s = app.kalil.core.model.MealSlot.entries.firstOrNull { it.name == slot } ?: return@mapNotNull null
            at.toLongOrNull()?.let { s to it }
        }.toMap()
    }

    suspend fun declineMealMove(slot: app.kalil.core.model.MealSlot, at: Long) = dataStore.edit { p ->
        val current = p[MEAL_MOVE_DECLINED].orEmpty().split(',').filter { it.isNotBlank() }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        p[MEAL_MOVE_DECLINED] =
            (current + (slot.name to at.toString())).entries.joinToString(",") { "${it.key}=${it.value}" }
    }

    /** DR-02 (FR-086): Calm / Normal / Intense scale how often reminders come; Intense (the default) = unscaled. */
    val notificationIntensity: Flow<NotificationIntensity> =
        dataStore.data.map { intensityOf(it[NOTIFICATION_INTENSITY]) ?: NotificationIntensity.INTENSE }

    override suspend fun intensity(): NotificationIntensity = notificationIntensity.first()

    suspend fun setNotificationIntensity(value: NotificationIntensity) =
        dataStore.edit { it[NOTIFICATION_INTENSITY] = value.name }

    private fun intensityOf(name: String?) =
        NotificationIntensity.entries.firstOrNull { it.name == name }

    /** T445: 1.3's hand-ended fasts were re-encoded once (FastLog.markLegacyHandEnds); never again. */
    suspend fun legacyFastsMarked(): Boolean = dataStore.data.first()[LEGACY_FASTS_MARKED] == true

    /**
     * NEW-04: the cut-off recorded with the flag (a WriteClock stamp): fast-log rows stamped before it are 1.3 rows.
     * Before the re-encoding ran, every row is one (Long.MAX_VALUE).
     */
    suspend fun legacyFastsMarkedAt(): Long? = dataStore.data.first()[LEGACY_FASTS_MARKED_AT]

    suspend fun legacyFastsCutoff(): Long = legacyFastsMarkedAt() ?: Long.MAX_VALUE

    suspend fun setLegacyFastsMarked(cutoff: Long) = dataStore.edit {
        it[LEGACY_FASTS_MARKED] = true
        it[LEGACY_FASTS_MARKED_AT] = cutoff
    }

    /** Milestones already celebrated (002 US-D8 #3: each once). Device-local; the newest few are kept. */
    suspend fun celebrated(): Set<String> = dataStore.data.first()[CELEBRATED].orEmpty()

    suspend fun markCelebrated(keys: Collection<String>) = dataStore.edit {
        it[CELEBRATED] = (it[CELEBRATED].orEmpty().toList() + keys).distinct().takeLast(CELEBRATED_KEEP).toSet()
    }

    suspend fun setNotificationsAsked() = dataStore.edit { it[NOTIFICATIONS_ASKED] = true }

    suspend fun setClaudeHourlyLimit(limit: Int) = dataStore.edit {
        it[CLAUDE_LIMIT] =
            limit.coerceIn(1, DeliveryConfig.MAX_LIMIT)
    }

    suspend fun appearance(): AppearanceSettings {
        val p = dataStore.data.first()
        return AppearanceSettings(
            theme = p[THEME_NAME] ?: "KALIL",
            mode = p[THEME] ?: "SYSTEM",
            contrast = p[CONTRAST] ?: "SYSTEM",
            reduceMotion = p[REDUCE_MOTION] ?: false,
        ).sanitized()
    }

    val appearanceFlow = dataStore.data.map { p ->
        AppearanceSettings(
            p[THEME_NAME] ?: "KALIL",
            p[THEME] ?: "SYSTEM",
            p[CONTRAST] ?: "SYSTEM",
            p[REDUCE_MOTION] ?: false,
        )
            .sanitized()
    }

    suspend fun setAppearance(a: AppearanceSettings) = applyAppearance(a)

    /** From the owner or a backup; unknown names become the defaults. */
    suspend fun applyAppearance(a: AppearanceSettings) = a.sanitized().let { s ->
        dataStore.edit {
            it[THEME_NAME] = s.theme
            it[THEME] = s.mode
            it[CONTRAST] = s.contrast
            it[REDUCE_MOTION] = s.reduceMotion
        }
    }

    /** Non-secret preferences that travel inside backups (spec US2: "settings except secrets"). */
    suspend fun portable(): PortableSettings = current().let {
        PortableSettings(
            it.aiEnabled,
            it.geminiModel,
            it.theme.name,
            trueBlack = false,
            it.includePhotosInFolderBackup,
            claudeHourlyLimit = it.claudeHourlyLimit,
            healthConnectSteps = it.healthConnectSteps,
            dataRepo = it.dataRepo,
            fastBreakKcal = dataStore.data.first()[FAST_BREAK_KCAL],
            cups = decodeCups(dataStore.data.first()[CUPS]),
            drinkOverrides = dataStore.data.first()[DRINK_OVERRIDES]?.let(::decodeOverrides),
            notificationIntensity = dataStore.data.first()[NOTIFICATION_INTENSITY],
        )
    }

    suspend fun applyPortable(p: PortableSettings) = dataStore.edit {
        it[AI_ENABLED] = p.aiEnabled
        it[GEMINI_MODEL] = p.geminiModel
        it[THEME] = p.theme
        it[FOLDER_PHOTOS] = p.includePhotosInFolderBackup
        p.claudeHourlyLimit?.let { limit ->
            it[CLAUDE_LIMIT] = limit.coerceIn(1, DeliveryConfig.MAX_LIMIT)
        }
        p.healthConnectSteps?.let { on -> it[HC_STEPS] = on }
        p.dataRepo?.takeIf { r -> r.contains('/') }?.let { repo -> it[DATA_REPO] = repo }
        p.fastBreakKcal?.let { kcal -> it[FAST_BREAK_KCAL] = kcal.coerceIn(0, MAX_FAST_BREAK_KCAL) }
        intensityOf(p.notificationIntensity)?.let { level -> it[NOTIFICATION_INTENSITY] = level.name }
        // T414a/b (G12, G14): absent = the phone keeps its own; cups are cleaned like the owner's own edit.
        p.cups?.let { cups ->
            val clean = app.kalil.core.food.DrinkCups.sanitize(cups.map { c -> c.toCup() }).map(CupSetting::of)
            it[CUPS] = SETTINGS_JSON.encodeToString(clean)
        }
        p.drinkOverrides?.let { o -> it[DRINK_OVERRIDES] = SETTINGS_JSON.encodeToString(o) }
    }

    private fun lastBackupKey(layer: BackupLayer) = longPreferencesKey("last_backup_${layer.name.lowercase()}")

    companion object {
        const val DATASTORE_NAME = "settings"
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val ONBOARDING_PROGRESS = stringPreferencesKey("onboarding_progress")
        private val CELEBRATED = androidx.datastore.preferences.core.stringSetPreferencesKey("celebrated")
        private const val CELEBRATED_KEEP = 60

        // ≤ 1.3 install-specific keys (G4): read once on a real upgrade, then removed (DeviceLocalStore).
        private val DEVICE_ID = stringPreferencesKey("device_id")
        private val BACKUP_FOLDER = stringPreferencesKey("backup_folder_uri")
        private val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        private val GEMINI_MODEL = stringPreferencesKey("gemini_model")

        /** Device-only: the model was set in this version (picker / fallback), not left over from ≤ 1.2.1. */
        private val THEME = stringPreferencesKey("theme")

        // DR-34: "true_black" may still sit in old installs' DataStore; nothing reads or writes it any more.
        private val THEME_NAME = stringPreferencesKey("theme_name")
        private val CONTRAST = stringPreferencesKey("contrast")
        private val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        private val FOLDER_PHOTOS = booleanPreferencesKey("folder_backup_photos")
        private val LAST_BACKUP_ERROR = stringPreferencesKey("last_backup_error")
        private val ADOPTED_FOLDER = stringPreferencesKey("adopted_folder_uri")
        private val DATA_REPO = stringPreferencesKey("data_repo")
        private val SHARE_PHOTOS = booleanPreferencesKey("share_photos_with_claude")
        private val LAST_PUSH = longPreferencesKey("last_push")
        private val LAST_PULL = longPreferencesKey("last_pull")
        private val LAST_CLAUDE_RUN = longPreferencesKey("last_claude_run")
        private val LAST_SNAPSHOT_PUSH = longPreferencesKey("last_snapshot_push")
        private val SYNC_ERROR = stringPreferencesKey("sync_error")
        private val STICKY_SYNC_ERRORS = setOf("remote_exists", "token_missing")
        private val CLAUDE_LIMIT = intPreferencesKey("claude_hourly_limit")
        private val NOTIFICATIONS_ASKED = booleanPreferencesKey("notifications_asked")
        private val HC_WEIGHT = booleanPreferencesKey("health_connect_weight")
        private val HC_WEIGHT_DENIED = booleanPreferencesKey("health_connect_weight_denied")
        private val HC_STEPS = booleanPreferencesKey("health_connect_steps")
        private val HC_WORKOUTS = booleanPreferencesKey("health_connect_workouts")
        private val HC_WORKOUTS_DENIED = booleanPreferencesKey("health_connect_workouts_denied")
        private val HC_SLEEP = booleanPreferencesKey("health_connect_sleep")
        private val HC_SLEEP_DENIED = booleanPreferencesKey("health_connect_sleep_denied")
        private val WHATS_NEW_SEEN = stringPreferencesKey("whats_new_seen")
        private val BACKUP_COUNTS = stringPreferencesKey("last_backup_counts")
        private val TOKEN_EXPIRES = stringPreferencesKey("token_expires_on")
        private val KEYS_PROMPT = booleanPreferencesKey("keys_prompt")
        private val CLAUDE_IMPORTED = androidx.datastore.preferences.core.stringSetPreferencesKey(
            "claude_meals_imported",
        )
        private val CLAUDE_DISMISSED = androidx.datastore.preferences.core.stringSetPreferencesKey(
            "claude_meals_dismissed",
        )
        private val CLAUDE_GUIDE_SEEN = booleanPreferencesKey("claude_meal_guide_seen")
        private val CLAUDE_PROJECT_SET_UP = booleanPreferencesKey("claude_project_set_up")
        private val ROUND_MULTI_SHARE = booleanPreferencesKey("round_multi_share")
        private const val CLAUDE_MEMORY = 50
        private const val LEGACY_IMPORT_MS = 24L * 60 * 60_000
        private val COACH_MARK = intPreferencesKey("coach_mark")
        const val COACH_MARKS = 3
        private val RINGS_HINT_SEEN = booleanPreferencesKey("rings_hint_seen")
        private val MEAL_MOVE_DECLINED = stringPreferencesKey("meal_move_declined")
        private val TOKEN_REMINDER = androidx.datastore.preferences.core.intPreferencesKey("token_reminder_sent")
        private val PHOTO_KEEP_DAYS = androidx.datastore.preferences.core.intPreferencesKey("photo_keep_days")
        private val FAST_BREAK_KCAL = intPreferencesKey("fast_break_kcal")
        const val DEFAULT_FAST_BREAK = app.kalil.core.habits.FastLog.DEFAULT_BREAK_KCAL
        private const val MAX_FAST_BREAK_KCAL = 200
        private val LEGACY_FASTS_MARKED = booleanPreferencesKey("legacy_fasts_marked")
        private val LEGACY_FASTS_MARKED_AT = longPreferencesKey("legacy_fasts_marked_at")
        private val NOTIFICATION_INTENSITY = stringPreferencesKey("notification_intensity")
        private val CUPS = stringPreferencesKey("drink_cups")
        private val DRINK_OVERRIDES = stringPreferencesKey("drink_overrides")
        private val SETTINGS_JSON = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    }
}
