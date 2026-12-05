package com.filipfrlic.alias.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.WordLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val POINTS_TO_WIN = intPreferencesKey("points_to_win")
private val ROUND_SECONDS = intPreferencesKey("round_seconds")
private val SKIP_PENALTY = booleanPreferencesKey("skip_penalty")
private val SOUND_ON = booleanPreferencesKey("sound_on")
private val WORD_LANGUAGE = stringPreferencesKey("word_language")
private val CUSTOM_WORDS = stringPreferencesKey("custom_words")
private val CUSTOM_WORDS_ONLY = booleanPreferencesKey("custom_words_only")

private val defaults = GameSettings()

private fun Preferences.toGameSettings(defaultLanguage: WordLanguage): GameSettings = GameSettings(
    pointsToWin = this[POINTS_TO_WIN] ?: defaults.pointsToWin,
    roundSeconds = this[ROUND_SECONDS] ?: defaults.roundSeconds,
    skipPenalty = this[SKIP_PENALTY] ?: defaults.skipPenalty,
    soundOn = this[SOUND_ON] ?: defaults.soundOn,
    wordLanguage = this[WORD_LANGUAGE]
        ?.let { stored -> WordLanguage.entries.firstOrNull { it.name == stored } }
        ?: defaultLanguage,
    // Newline-separated; parseCustomWords already guarantees no entry contains a newline.
    customWords = this[CUSTOM_WORDS]?.split('\n')?.filter { it.isNotBlank() } ?: defaults.customWords,
    customWordsOnly = this[CUSTOM_WORDS_ONLY] ?: defaults.customWordsOnly,
)

/**
 * @param defaultLanguage the word language until the player picks one; the app container guesses it
 *   from the device (see [WordLanguage.guess]). Not stored, so a later better guess still applies.
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val defaultLanguage: WordLanguage = WordLanguage.HR,
) {
    /**
     * An unreadable store file surfaces as an [IOException] (a `CorruptionException` when the bytes
     * are not a valid proto) and would otherwise tear down whichever screen is collecting — and
     * `newGame` reads this flow, so it would take the start of every game with it. Every setting
     * has a default, so falling back to no stored preferences costs the player their tuning and
     * nothing else. Anything that is not an [IOException] is a real bug and is rethrown.
     */
    val settings: Flow<GameSettings> = dataStore.data.catch { cause ->
        if (cause is IOException) emit(emptyPreferences()) else throw cause
    }.map { it.toGameSettings(defaultLanguage) }

    suspend fun update(transform: (GameSettings) -> GameSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toGameSettings(defaultLanguage))
            prefs[POINTS_TO_WIN] = updated.pointsToWin
            prefs[ROUND_SECONDS] = updated.roundSeconds
            prefs[SKIP_PENALTY] = updated.skipPenalty
            prefs[SOUND_ON] = updated.soundOn
            prefs[WORD_LANGUAGE] = updated.wordLanguage.name
            prefs[CUSTOM_WORDS] = updated.customWords.joinToString("\n")
            prefs[CUSTOM_WORDS_ONLY] = updated.customWordsOnly
        }
    }
}
