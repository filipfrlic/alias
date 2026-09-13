package com.filipfrlic.alias.data.game

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.GameState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val GAME_JSON = stringPreferencesKey("game_json")

class GameStateRepository(private val dataStore: DataStore<Preferences>) {
    private val format = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** null when none saved or the stored JSON is unparsable (corrupt data must never crash the app). */
    val saved: Flow<GameState?> = dataStore.data.map { prefs ->
        val raw = prefs[GAME_JSON] ?: return@map null
        try {
            format.decodeFromString<GameState>(raw)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    suspend fun save(state: GameState) {
        dataStore.edit { prefs -> prefs[GAME_JSON] = format.encodeToString(state) }
    }

    suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(GAME_JSON) }
    }
}
