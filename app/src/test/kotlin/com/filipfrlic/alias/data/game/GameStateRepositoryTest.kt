package com.filipfrlic.alias.data.game

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.TeamDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameStateRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun storeFile(): File = File(tmpFolder.root, "game.preferences_pb")

    private fun newDataStore(
        corruptionHandler: ReplaceFileCorruptionHandler<Preferences>? = null,
    ): DataStore<Preferences> {
        val dispatcher = UnconfinedTestDispatcher()
        return PreferenceDataStoreFactory.create(
            corruptionHandler = corruptionHandler,
            scope = CoroutineScope(dispatcher + Job()),
            produceFile = { storeFile() },
        )
    }

    private val drafts = listOf(TeamDraft("a", "Lisice"), TeamDraft("b", "Vukovi"))
    private val words = (1..20).map { "w$it" }

    @Test fun `saved is null when nothing stored`() = runTest {
        val repository = GameStateRepository(newDataStore())

        assertNull(repository.saved.first())
    }

    @Test fun `save round-trips a GameState built with GameEngine`() = runTest {
        val repository = GameStateRepository(newDataStore())
        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))

        repository.save(state)

        assertEquals(state, repository.saved.first())
    }

    @Test fun `clear removes stored state`() = runTest {
        val repository = GameStateRepository(newDataStore())
        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))
        repository.save(state)

        repository.clear()

        assertNull(repository.saved.first())
    }

    @Test fun `corrupt stored json is treated as no saved game`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs -> prefs[stringPreferencesKey("game_json")] = "{not valid json at all" }

        val repository = GameStateRepository(dataStore)

        assertNull(repository.saved.first())
    }

    /**
     * A parseable state with nothing left to deal is unplayable: resuming it would take
     * `WordDeck.draw` down the rebuild path with an empty source and throw on the first word.
     */
    @Test fun `state with an empty word pool is treated as no saved game`() = runTest {
        val repository = GameStateRepository(newDataStore())
        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))

        repository.save(state.copy(pool = emptyList(), deck = emptyList()))

        assertNull(repository.saved.first())
    }

    /**
     * `GameState.currentTeam` indexes straight into `teams`, so an index that survived a bad write
     * would throw on the first read of the resumed game rather than here.
     */
    @Test fun `state with an out-of-range currentTeamIndex is treated as no saved game`() = runTest {
        val repository = GameStateRepository(newDataStore())
        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))

        repository.save(state.copy(currentTeamIndex = state.teams.size))

        assertNull(repository.saved.first())
    }

    @Test fun `state with no teams is treated as no saved game`() = runTest {
        val repository = GameStateRepository(newDataStore())
        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))

        repository.save(state.copy(teams = emptyList(), currentTeamIndex = 0))

        assertNull(repository.saved.first())
    }

    @Test fun `json missing required fields is treated as no saved game`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs -> prefs[stringPreferencesKey("game_json")] = """{"teams": []}""" }

        val repository = GameStateRepository(dataStore)

        assertNull(repository.saved.first())
    }

    /**
     * A store file that is not a valid proto — a kill mid-write, a restored backup — makes
     * DataStore throw `CorruptionException` (an `IOException`) out of `data` on the *first* read.
     * Unhandled, that propagates into whichever screen is collecting; `saved` catches it and
     * reports what it means to the player: there is no game to resume.
     *
     * This is the bare store, with no corruption handler, so the exception really does reach the
     * repository's `catch` — that is the branch under test.
     */
    @Test fun `an unreadable store file is treated as no saved game`() = runTest {
        storeFile().writeBytes(GARBAGE)

        val repository = GameStateRepository(newDataStore())

        assertNull(repository.saved.first())
    }

    /**
     * The same corruption, through the store the app actually builds in `AppContainer`: the
     * handler replaces the file rather than letting the read fail, so the store stays usable and a
     * later save round-trips instead of throwing for the rest of the install.
     */
    @Test fun `the corruption handler replaces an unreadable store file`() = runTest {
        storeFile().writeBytes(GARBAGE)
        val dataStore = newDataStore(ReplaceFileCorruptionHandler { emptyPreferences() })
        val repository = GameStateRepository(dataStore)
        assertNull(repository.saved.first())

        val state = GameEngine.startGame(drafts, GameSettings(), words, Random(7))
        repository.save(state)

        assertEquals(state, repository.saved.first())
    }

    private companion object {
        /** Not a valid preferences proto, whichever way DataStore tries to read it. */
        val GARBAGE = ByteArray(64) { 0xFF.toByte() }
    }
}
