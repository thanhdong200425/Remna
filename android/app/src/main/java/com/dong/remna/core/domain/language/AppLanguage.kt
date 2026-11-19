package com.dong.remna.core.domain.language

/**
 * The languages the app UI can show. Since 2026-11-19 (see PLAN.md, "Vietnamese").
 *
 * [tag] is the BCP-47 language tag. It is also the value the backend accepts as `language`
 * (`"en"` or `"vi"`) and the value of the Firebase user property `app_language`.
 */
enum class AppLanguage(val tag: String) {
    English("en"),
    Vietnamese("vi"),
    ;

    companion object {
        /** Vietnamese for a `vi` language, English for every other one. */
        fun fromLanguageCode(code: String?): AppLanguage = if (code == "vi") Vietnamese else English

        /**
         * The first language in [codes] that the app has, in the order of the list. English when
         * none of them is supported.
         *
         * Android picks string resources the same way: with the device list `[fr, vi]` it shows
         * the `values-vi` strings, so the app must say Vietnamese too, not English.
         */
        fun firstSupported(codes: List<String?>): AppLanguage =
            codes.firstNotNullOfOrNull { code -> entries.firstOrNull { it.tag == code } } ?: English
    }
}

/**
 * The language of the app.
 *
 * Until the user picks one (on the first intro page or in Profile), the app follows the device:
 * a Vietnamese device shows Vietnamese, every other device shows English.
 */
interface AppLanguageRepository {
    /** Read fresh on every call: the user or the system settings can change it at any time. */
    fun current(): AppLanguage

    /** Saves the choice and applies it. Android then recreates the Activity. */
    fun set(language: AppLanguage)
}
