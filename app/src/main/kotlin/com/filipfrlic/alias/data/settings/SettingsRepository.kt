package com.filipfrlic.alias.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.Difficulty
import com.filipfrlic.alias.domain.model.GameSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val POINTS_TO_WIN = intPreferencesKey("points_to_win")
private val ROUND_SECONDS = intPreferencesKey("round_seconds")
private val DIFFICULTY = stringPreferencesKey("difficulty")
private val SKIP_PENALTY = booleanPreferencesKey("skip_penalty")

private val defaults = GameSettings()

private fun Preferences.toGameSettings(): GameSettings = GameSettings(
    pointsToWin = this[POINTS_TO_WIN] ?: defaults.pointsToWin,
    roundSeconds = this[ROUND_SECONDS] ?: defaults.roundSeconds,
    difficulty = this[DIFFICULTY]?.let { name ->
        runCatching { Difficulty.valueOf(name) }.getOrDefault(Difficulty.MIXED)
    } ?: defaults.difficulty,
    skipPenalty = this[SKIP_PENALTY] ?: defaults.skipPenalty,
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<GameSettings> = dataStore.data.map { it.toGameSettings() }

    suspend fun update(transform: (GameSettings) -> GameSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toGameSettings())
            prefs[POINTS_TO_WIN] = updated.pointsToWin
            prefs[ROUND_SECONDS] = updated.roundSeconds
            prefs[DIFFICULTY] = updated.difficulty.name
            prefs[SKIP_PENALTY] = updated.skipPenalty
        }
    }
}
