package com.filipfrlic.alias.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.Difficulty
import com.filipfrlic.alias.domain.model.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun newDataStore(): DataStore<Preferences> {
        val dispatcher = UnconfinedTestDispatcher()
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(dispatcher + Job()),
            produceFile = { File(tmpFolder.root, "settings.preferences_pb") },
        )
    }

    @Test fun `default settings equal GameSettings defaults`() = runTest {
        val repository = SettingsRepository(newDataStore())

        assertEquals(GameSettings(), repository.settings.first())
    }

    @Test fun `update persists a full round-trip`() = runTest {
        val repository = SettingsRepository(newDataStore())

        repository.update {
            it.copy(pointsToWin = 30, roundSeconds = 45, difficulty = Difficulty.HARD, skipPenalty = true)
        }

        val settings = repository.settings.first()
        assertEquals(
            GameSettings(pointsToWin = 30, roundSeconds = 45, difficulty = Difficulty.HARD, skipPenalty = true),
            settings,
        )
    }

    @Test fun `update transform sees previously persisted value`() = runTest {
        val repository = SettingsRepository(newDataStore())

        repository.update { it.copy(pointsToWin = 30) }
        repository.update { it.copy(roundSeconds = it.roundSeconds + 15) }

        val settings = repository.settings.first()
        assertEquals(30, settings.pointsToWin)
        assertEquals(75, settings.roundSeconds)
    }

    @Test fun `unknown stored difficulty falls back to MIXED`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs -> prefs[stringPreferencesKey("difficulty")] = "NOT_A_REAL_DIFFICULTY" }

        val repository = SettingsRepository(dataStore)

        assertEquals(Difficulty.MIXED, repository.settings.first().difficulty)
    }
}
