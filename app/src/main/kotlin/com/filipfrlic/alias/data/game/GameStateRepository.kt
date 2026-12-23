package com.filipfrlic.alias.data.game

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.GameState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val GAME_JSON = stringPreferencesKey("game_json")

class GameStateRepository(private val dataStore: DataStore<Preferences>) {
    private val format = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * null when none saved or the stored JSON is unparsable (corrupt data must never crash the
     * app).
     *
     * A state that parses but cannot be played counts as corrupt too, because every one of these
     * throws the moment the game is resumed rather than when it is read:
     * - an empty word `pool`, because `WordDeck.draw` rebuilds the deck from the pool once the deck
     *   runs out and would have nothing to deal;
     * - no `teams`, or a `currentTeamIndex` outside their indices, because `GameState.currentTeam`
     *   indexes straight into the list.
     *
     * No state this app writes ever looks like this, so rejecting it only ever costs a game that was
     * already unplayable.
     *
     * The `catch` covers the layer below the JSON: DataStore surfaces an unreadable file as an
     * [IOException] (a `CorruptionException` when the bytes are not a valid proto), and an
     * unhandled one here would tear down whichever screen is collecting. "Cannot read it" and
     * "cannot make sense of it" both mean the same thing to the player — there is no game to
     * resume — so both end at null. Anything that is not an [IOException] is a real bug and is
     * rethrown.
     */
    val saved: Flow<GameState?> = dataStore.data.catch { cause ->
        if (cause is IOException) emit(emptyPreferences()) else throw cause
    }.map { prefs ->
        val raw = prefs[GAME_JSON] ?: return@map null
        val decoded = try {
            format.decodeFromString<GameState>(raw)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
        decoded?.takeIf {
            it.pool.isNotEmpty() && it.teams.isNotEmpty() && it.currentTeamIndex in it.teams.indices
        }
    }

    suspend fun save(state: GameState) {
        dataStore.edit { prefs -> prefs[GAME_JSON] = format.encodeToString(state) }
    }

    suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(GAME_JSON) }
    }
}
