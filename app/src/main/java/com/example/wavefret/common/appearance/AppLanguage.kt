package com.example.wavefret.common.appearance

/**
 * The player's choice of language, chosen inside the app.
 *
 * @property tag Its language tag, empty to follow the phone. Type: String
 */
enum class AppLanguage(val tag: String) {
    /** Follow the phone's language. */
    SYSTEM(""),

    /** Always English. */
    ENGLISH("en"),

    /** Always Spanish. */
    SPANISH("es");

    companion object {
        /**
         * @param tag A language tag such as "es-MX", or empty. Type: String
         * @return The matching language, whatever its region, or [SYSTEM]. Type: AppLanguage
         */
        fun fromTag(tag: String): AppLanguage = entries.firstOrNull { it.tag == tag.substringBefore('-') } ?: SYSTEM
    }
}
