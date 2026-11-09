package app.kalil.core.model

// Domain enums stored by name (Room TEXT, backup JSON). Never rename or remove a constant:
// old backups must keep restoring (Constitution I). Add new constants at the end only.

enum class MealSlot { BREAKFAST, LUNCH, DINNER, SNACK, OTHER }

/** CLAUDE (T420b, FR-L13): imported from the `kalil-meal` skill by Kalil ≥ 1.4; 1.3 imports stay TEXT (B13). */
enum class FoodSource { PHOTO, TEXT, LIBRARY, BARCODE, MANUAL, CLAUDE }

enum class AiStatus { NONE, PENDING, PROPOSED, CONFIRMED, FAILED }

enum class ItemOrigin { AI, LIBRARY, BARCODE, MANUAL }

enum class MeasureSource { MANUAL, HEALTH_CONNECT }

enum class WorkoutType { RUN, GYM, HOME, WALK, OTHER }

enum class ExerciseUnit { REPS, SECONDS }

enum class MicroStatus { DONE, SKIPPED }

enum class ReminderType { WATER, MEAL, WEIGH_IN, WORKOUT, WALK }

enum class CheckInReason { HUNGRY, BORED, STRESSED, TIRED, SOCIAL, CRAVING, OTHER }

enum class FastingMode { OFF, CUTOFF, INTERMITTENT }

enum class FastStatus { ACTIVE, COMPLETED, BROKEN_EARLY }

/** D-55: a fast started by the plan (window) or by "Start fast" before it. Schema v3. */
enum class FastKind { PLANNED, EARLY }

/** G23: a library food learned from logging, or one the owner made in My foods. Schema v3. */
enum class FoodOrigin { LEARNED, OWNER }

enum class MessageType { NUDGE, ALERT, CORRECTION, SUMMARY, INSIGHT, QUESTION }

enum class MessagePriority { LOW, NORMAL, HIGH }

enum class MessageState { NEW, NOTIFIED, READ, ACCEPTED, DISMISSED, EXPIRED }

enum class MessageFeedback { UP, DOWN }

enum class MessageOutcome { ACTED, IGNORED }

enum class CoachNoteSource { CLAUDE_REPO, IN_APP }

enum class Language { EN, HE }

enum class NotificationIntensity { CALM, NORMAL, INTENSE }
