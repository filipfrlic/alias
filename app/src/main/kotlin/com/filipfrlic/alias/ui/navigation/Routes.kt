package com.filipfrlic.alias.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose destinations. None carries arguments: everything a screen needs
 * lives in a view model, so the routes stay plain marker objects.
 */
@Serializable data object HomeRoute

@Serializable data object SetupRoute

/** Parent of the four in-game destinations, so the whole game is one back-stack unit. */
@Serializable data object GameGraphRoute

@Serializable data object TurnIntroRoute

@Serializable data object PlayRoute

@Serializable data object ReviewRoute

@Serializable data object GameOverRoute
