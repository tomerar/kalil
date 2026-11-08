package app.kalil.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** The two supported UI languages (FR-070). English is the default. */
enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    HEBREW("iw"),
    ;

    companion object {
        /** Current in-app language; empty app locales = system default, which falls back to English. */
        fun current(): AppLanguage = fromTag(AppCompatDelegate.getApplicationLocales()[0]?.language)

        /** Language actually shown (in-app choice or system locale). Use with LocalConfiguration. */
        fun fromTag(tag: String?): AppLanguage = if (tag == "iw" || tag == "he") HEBREW else ENGLISH

        /** Applies the language app-wide; AppCompat recreates activities and persists the choice. */
        fun apply(language: AppLanguage) {
            lastApplied = language
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
        }

        /** The last language applied in this process (tests: Robolectric doesn't keep app locales). */
        @Volatile
        var lastApplied: AppLanguage? = null
            private set
    }
}
