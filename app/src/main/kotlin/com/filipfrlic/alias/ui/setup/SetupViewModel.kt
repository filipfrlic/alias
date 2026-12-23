package com.filipfrlic.alias.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.WordLanguage
import com.filipfrlic.alias.domain.model.TeamDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** A game needs at least two teams, so the setup screen never drops below this. */
private const val MIN_TEAMS = 2

/**
 * Holds the team drafts being edited on the setup screen. Drafts are deliberately kept in memory
 * only: they become a real game the moment the user starts one. Settings, in contrast, are written
 * straight through to [SettingsRepository] so they survive between games.
 */
class SetupViewModel(
    private val settingsRepo: SettingsRepository,
    /** Word languages the app ships, for the settings sheet's picker. */
    val languages: List<WordLanguage> = listOf(WordLanguage.HR),
) : ViewModel() {

    private val _teams = MutableStateFlow(List(MIN_TEAMS) { blankDraft() })
    val teams: StateFlow<List<TeamDraft>> = _teams.asStateFlow()

    val settings: StateFlow<GameSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    val canStart: StateFlow<Boolean> = _teams
        .map { it.size >= MIN_TEAMS }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _teams.value.size >= MIN_TEAMS)

    fun addTeam() {
        _teams.update { it + blankDraft() }
    }

    /** Ignored when only [MIN_TEAMS] drafts are left, or when no draft has this id. */
    fun removeTeam(id: String) {
        _teams.update { drafts ->
            if (drafts.size <= MIN_TEAMS) drafts else drafts.filterNot { it.id == id }
        }
    }

    /** Null arguments leave the corresponding field untouched. */
    fun updateTeam(id: String, name: String? = null, player1: String? = null, player2: String? = null) {
        _teams.update { drafts ->
            drafts.map { draft ->
                if (draft.id != id) {
                    draft
                } else {
                    draft.copy(
                        name = name ?: draft.name,
                        player1 = player1 ?: draft.player1,
                        player2 = player2 ?: draft.player2,
                    )
                }
            }
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch { settingsRepo.update(transform) }
    }

    private fun blankDraft() = TeamDraft(id = UUID.randomUUID().toString())
}
