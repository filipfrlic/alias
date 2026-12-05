package com.filipfrlic.alias.data.usage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey

private val COMPLETED_GAMES = intPreferencesKey("completed_games")

/**
 * Counts finished matches on this device, and nothing else. It never leaves the phone; its only
 * use is deciding when a player has enjoyed the game enough to be asked for a rating.
 *
 * Shares the settings store (one DataStore per file per process), under its own key: a
 * [androidx.datastore.preferences.core.edit] only touches the keys it writes, so the two
 * repositories cannot clobber each other.
 */
class UsageRepository(private val dataStore: DataStore<Preferences>) {
    /** Adds one finished match and returns the new total. */
    suspend fun recordCompletedGame(): Int {
        var total = 0
        dataStore.edit { prefs ->
            total = (prefs[COMPLETED_GAMES] ?: 0) + 1
            prefs[COMPLETED_GAMES] = total
        }
        return total
    }
}
