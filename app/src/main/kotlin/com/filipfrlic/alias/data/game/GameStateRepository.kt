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

    /**
     * null when none saved or the stored JSON is unparsable (corrupt data must never crash the
     * app).
     *
     * A state whose word `pool` is empty counts as corrupt too: it parses, but there is nothing left
     * to deal from, and `WordDeck.draw` — which rebuilds the deck from the pool once the deck runs
     * out — would throw on the first word of the resumed round. No state this app writes ever has an
     * empty pool, so dropping it only ever costs a game that was already unplayable.
     */
    val saved: Flow<GameState?> = dataStore.data.map { prefs ->
        val raw = prefs[GAME_JSON] ?: return@map null
        val decoded = try {
            format.decodeFromString<GameState>(raw)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
        decoded?.takeIf { it.pool.isNotEmpty() }
    }

    suspend fun save(state: GameState) {
        dataStore.edit { prefs -> prefs[GAME_JSON] = format.encodeToString(state) }
    }

    suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(GAME_JSON) }
    }
}
