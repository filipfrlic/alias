package com.filipfrlic.alias.domain.model

import kotlinx.serialization.Serializable

/**
 * The language the game's words are drawn from. Independent of the phone's UI language: a Croatian
 * group with an English-language phone still wants Croatian words, and the setting lets them pick.
 *
 * [autonym] is the language's own name, shown as-is in every UI language.
 */
@Serializable
enum class WordLanguage(val code: String, val autonym: String) {
    HR("hr", "Hrvatski"),
    SR("sr", "Srpski"),
    SL("sl", "Slovenščina"),
    EN("en", "English"),
    ;

    companion object {
        /**
         * Best first guess for a fresh install. The country (from the SIM or network, else the
         * locale's region) wins over the UI language, because many people in the region run their
         * phones in English but play party games in their own language. Bosnia and Montenegro get
         * the ijekavian list.
         */
        fun guess(countryIso: String?, languageIso: String?): WordLanguage {
            when (countryIso?.lowercase()) {
                "hr", "ba", "me" -> return HR
                "rs" -> return SR
                "si" -> return SL
            }
            return when (languageIso?.lowercase()) {
                "hr", "bs", "cnr" -> HR
                "sr" -> SR
                "sl" -> SL
                else -> EN
            }
        }
    }
}
