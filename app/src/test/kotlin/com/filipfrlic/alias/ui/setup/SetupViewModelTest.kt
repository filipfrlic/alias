package com.filipfrlic.alias.ui.setup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.domain.model.Difficulty
import com.filipfrlic.alias.domain.model.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SetupViewModelTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val mainDispatcher = StandardTestDispatcher()
    private lateinit var settingsRepo: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        settingsRepo = SettingsRepository(newDataStore())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newDataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(UnconfinedTestDispatcher(mainDispatcher.scheduler) + Job()),
            produceFile = { File(tmpFolder.root, "settings.preferences_pb") },
        )

    @Test fun `starts with two blank team drafts with distinct ids`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)

        val teams = viewModel.teams.value
        assertEquals(2, teams.size)
        assertEquals(listOf("", ""), teams.map { it.name })
        assertEquals(listOf("", ""), teams.map { it.player1 })
        assertEquals(listOf("", ""), teams.map { it.player2 })
        assertEquals(2, teams.map { it.id }.distinct().size)
        assertTrue(teams.none { it.id.isBlank() })
    }

    @Test fun `addTeam appends a new blank draft`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)

        viewModel.addTeam()
        viewModel.addTeam()

        assertEquals(4, viewModel.teams.value.size)
        assertEquals(4, viewModel.teams.value.map { it.id }.distinct().size)
    }

    @Test fun `removeTeam drops the matching draft`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)
        viewModel.addTeam()
        val removedId = viewModel.teams.value[1].id

        viewModel.removeTeam(removedId)

        assertEquals(2, viewModel.teams.value.size)
        assertTrue(viewModel.teams.value.none { it.id == removedId })
    }

    @Test fun `removeTeam refuses to go below two teams`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)
        val firstId = viewModel.teams.value[0].id

        viewModel.removeTeam(firstId)

        assertEquals(2, viewModel.teams.value.size)
        assertEquals(firstId, viewModel.teams.value[0].id)
    }

    @Test fun `removeTeam ignores an unknown id`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)
        viewModel.addTeam()

        viewModel.removeTeam("not-a-real-id")

        assertEquals(3, viewModel.teams.value.size)
    }

    @Test fun `updateTeam only changes the named fields of the matching draft`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)
        val id = viewModel.teams.value[0].id

        viewModel.updateTeam(id, name = "Lisice")
        viewModel.updateTeam(id, player1 = "Ana")
        viewModel.updateTeam(id, player2 = "Boris")

        val updated = viewModel.teams.value[0]
        assertEquals("Lisice", updated.name)
        assertEquals("Ana", updated.player1)
        assertEquals("Boris", updated.player2)
        assertEquals("", viewModel.teams.value[1].name)
    }

    @Test fun `canStart is true for two teams and stays true as teams are added`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)
        advanceUntilIdle()

        assertTrue(viewModel.canStart.value)

        viewModel.addTeam()
        advanceUntilIdle()
        assertTrue(viewModel.canStart.value)
    }

    @Test fun `canStart stays true at the two-team floor`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)

        // removeTeam enforces the floor, so canStart can never drop below the minimum
        repeat(3) { viewModel.removeTeam(viewModel.teams.value[0].id) }
        advanceUntilIdle()

        assertEquals(2, viewModel.teams.value.size)
        assertTrue(viewModel.canStart.value)
    }

    @Test fun `settings mirrors the repository`() = runTest {
        settingsRepo.update { it.copy(pointsToWin = 30, difficulty = Difficulty.HARD) }
        val viewModel = SetupViewModel(settingsRepo)
        advanceUntilIdle()

        assertEquals(30, viewModel.settings.value.pointsToWin)
        assertEquals(Difficulty.HARD, viewModel.settings.value.difficulty)
    }

    @Test fun `settings starts at the defaults before the repository emits`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)

        assertEquals(GameSettings(), viewModel.settings.value)
        assertFalse(viewModel.settings.value.skipPenalty)
    }

    @Test fun `updateSettings writes through to the repository`() = runTest {
        val viewModel = SetupViewModel(settingsRepo)

        viewModel.updateSettings { it.copy(roundSeconds = 45, skipPenalty = true) }
        advanceUntilIdle()

        val persisted = settingsRepo.settings.first()
        assertEquals(45, persisted.roundSeconds)
        assertTrue(persisted.skipPenalty)
        assertEquals(45, viewModel.settings.value.roundSeconds)
    }
}
