package com.filipfrlic.alias.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filipfrlic.alias.data.game.GameStateRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Kept subscribed briefly across configuration changes so the home screen does not flicker. */
private const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

/** Drives the single decision the home screen makes: whether "resume game" is offered at all. */
class HomeViewModel(gameRepo: GameStateRepository) : ViewModel() {
    val hasSavedGame: StateFlow<Boolean> = gameRepo.saved
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), false)
}
