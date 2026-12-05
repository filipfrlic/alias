package com.filipfrlic.alias.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.WordLanguage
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
            it.copy(pointsToWin = 30, roundSeconds = 45, skipPenalty = true)
        }

        val settings = repository.settings.first()
        assertEquals(
            GameSettings(pointsToWin = 30, roundSeconds = 45, skipPenalty = true),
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

    @Test fun `a stale difficulty preference from an older build is ignored`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs -> prefs[stringPreferencesKey("difficulty")] = "HARD" }

        val repository = SettingsRepository(dataStore)

        assertEquals(GameSettings(), repository.settings.first())
    }

    @Test fun `the word language defaults to the device guess until one is chosen`() = runTest {
        val repository = SettingsRepository(newDataStore(), defaultLanguage = WordLanguage.SL)

        assertEquals(WordLanguage.SL, repository.settings.first().wordLanguage)

        repository.update { it.copy(wordLanguage = WordLanguage.EN) }
        assertEquals(WordLanguage.EN, repository.settings.first().wordLanguage)
    }

    @Test fun `sound and word language survive a round-trip`() = runTest {
        val repository = SettingsRepository(newDataStore())

        repository.update { it.copy(soundOn = false, wordLanguage = WordLanguage.SR) }

        val settings = repository.settings.first()
        assertEquals(false, settings.soundOn)
        assertEquals(WordLanguage.SR, settings.wordLanguage)
    }

    @Test fun `an unknown stored language falls back to the default`() = runTest {
        val dataStore = newDataStore()
        dataStore.edit { prefs -> prefs[stringPreferencesKey("word_language")] = "XX" }

        val repository = SettingsRepository(dataStore, defaultLanguage = WordLanguage.HR)

        assertEquals(WordLanguage.HR, repository.settings.first().wordLanguage)
    }

    @Test fun `own words survive a round-trip in order`() = runTest {
        val repository = SettingsRepository(newDataStore())

        repository.update { it.copy(customWords = listOf("teta Marija", "Jarun"), customWordsOnly = true) }

        val settings = repository.settings.first()
        assertEquals(listOf("teta Marija", "Jarun"), settings.customWords)
        assertEquals(true, settings.customWordsOnly)
    }
}
