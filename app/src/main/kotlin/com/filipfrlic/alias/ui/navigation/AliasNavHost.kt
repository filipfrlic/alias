package com.filipfrlic.alias.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.filipfrlic.alias.R
import com.filipfrlic.alias.di.AppViewModelProvider
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.TeamDraft
import com.filipfrlic.alias.ui.game.GameViewModel
import com.filipfrlic.alias.ui.home.HomeViewModel
import com.filipfrlic.alias.ui.setup.SetupViewModel
import kotlinx.coroutines.launch

private const val ENTER_MILLIS = 300
private const val EXIT_MILLIS = 200

/** Destinations slide in from a third of the way across the screen rather than the full width. */
private const val SLIDE_FRACTION = 3

/**
 * The whole navigation graph. Screens are placeholders here; each screen task replaces the body of
 * its own `composable<Route>` block and keeps the callbacks declared alongside it, so the wiring
 * between screens is decided once, in this file.
 *
 * ## Why [GameViewModel] is scoped to the activity
 * The obvious home for it is the [GameGraphRoute] nav graph entry, obtained with
 * `viewModel(navController.getBackStackEntry<GameGraphRoute>())`. That does not work here: the
 * setup screen has to call the suspending [GameViewModel.newGame] *before* navigating into the
 * graph, and the graph's back stack entry does not exist until navigation has happened. Working
 * around it (navigate first, then start the game from the turn-intro destination) would put game
 * setup in the wrong place and make an empty game state briefly observable. Scoping the view model
 * to the activity instead gives one instance that both setup and the game graph can reach, which
 * is also what the "one game at a time" model wants. The cost is that it outlives the game graph,
 * so [GameViewModel.abandon] is responsible for clearing the state when the user leaves a game.
 */
@Composable
fun AliasNavHost(
    navController: NavHostController = rememberNavController(),
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val gameViewModel: GameViewModel = viewModel(factory = AppViewModelProvider.Factory)

    // AliasTheme is a bare MaterialTheme, so nothing provides LocalContentColor and unstyled text
    // would render in Material's default black on the near-black background. This Surface paints
    // the app background once and hands every destination the matching content colour.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            enterTransition = { slideInHorizontally { it / SLIDE_FRACTION } + fadeIn(tween(ENTER_MILLIS)) },
            exitTransition = { fadeOut(tween(EXIT_MILLIS)) },
            popEnterTransition = { fadeIn(tween(ENTER_MILLIS)) },
            popExitTransition = { slideOutHorizontally { it / SLIDE_FRACTION } + fadeOut(tween(EXIT_MILLIS)) },
        ) {
            composable<HomeRoute> {
                val homeViewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val hasSavedGame by homeViewModel.hasSavedGame.collectAsStateWithLifecycle()

                val onNewGame: () -> Unit = { navController.navigate(SetupRoute) }
                val onResume: () -> Unit = {
                    scope.launch {
                        if (gameViewModel.resume()) navController.navigate(GameGraphRoute)
                    }
                }

                PlaceholderScreen(
                    title = stringResource(R.string.app_name),
                    actions = buildList {
                        add(PlaceholderAction(stringResource(R.string.new_game), onNewGame))
                        if (hasSavedGame) add(PlaceholderAction(stringResource(R.string.resume_game), onResume))
                    },
                )
            }

            composable<SetupRoute> {
                val setupViewModel: SetupViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val teams by setupViewModel.teams.collectAsStateWithLifecycle()
                val canStart by setupViewModel.canStart.collectAsStateWithLifecycle()

                val onStart: (List<TeamDraft>) -> Unit = { drafts ->
                    scope.launch {
                        gameViewModel.newGame(drafts)
                        navController.navigate(GameGraphRoute) { popUpTo(HomeRoute) }
                    }
                }
                val onBack: () -> Unit = { navController.popBackStack() }

                PlaceholderScreen(
                    title = stringResource(R.string.teams),
                    actions = buildList {
                        if (canStart) add(PlaceholderAction(stringResource(R.string.start_game)) { onStart(teams) })
                        add(PlaceholderAction(stringResource(R.string.add_team), setupViewModel::addTeam))
                        add(PlaceholderAction(stringResource(R.string.cd_back), onBack))
                    },
                )
            }

            navigation<GameGraphRoute>(startDestination = TurnIntroRoute) {
                composable<TurnIntroRoute> {
                    val state by gameViewModel.state.collectAsStateWithLifecycle()

                    val onGo: () -> Unit = {
                        gameViewModel.beginTurn()
                        navController.navigate(PlayRoute)
                    }
                    val onAbandon: () -> Unit = {
                        gameViewModel.abandon()
                        navController.navigate(HomeRoute) { popUpTo(HomeRoute) { inclusive = true } }
                    }

                    PlaceholderScreen(
                        title = stringResource(R.string.round_n, state?.roundNumber ?: 1),
                        actions = listOf(
                            PlaceholderAction(stringResource(R.string.go), onGo),
                            PlaceholderAction(stringResource(R.string.abandon), onAbandon),
                        ),
                    )
                }

                composable<PlayRoute> {
                    val state by gameViewModel.state.collectAsStateWithLifecycle()
                    val secondsLeft by gameViewModel.secondsLeft.collectAsStateWithLifecycle()

                    val onCorrect: () -> Unit = { gameViewModel.markWord(correct = true) }
                    val onSkip: () -> Unit = { gameViewModel.markWord(correct = false) }

                    // The round ends on the clock, not on a tap, so the move to review is state-driven.
                    LaunchedEffect(state?.phase) {
                        if (state?.phase == GamePhase.REVIEW) {
                            navController.navigate(ReviewRoute) { popUpTo(TurnIntroRoute) }
                        }
                    }

                    PlaceholderScreen(
                        title = stringResource(R.string.seconds_format, secondsLeft),
                        actions = listOf(
                            PlaceholderAction(stringResource(R.string.correct), onCorrect),
                            PlaceholderAction(stringResource(R.string.skip), onSkip),
                        ),
                    )
                }

                composable<ReviewRoute> {
                    val state by gameViewModel.state.collectAsStateWithLifecycle()

                    val onToggleWord: (Int) -> Unit = gameViewModel::toggleReviewWord
                    val onContinue: () -> Unit = gameViewModel::continueAfterReview

                    // continueAfterReview decides whether the match is over, so the destination follows
                    // the phase it lands on rather than being chosen at the tap.
                    LaunchedEffect(state?.phase) {
                        when (state?.phase) {
                            GamePhase.TURN_INTRO ->
                                navController.navigate(TurnIntroRoute) {
                                    popUpTo(TurnIntroRoute) { inclusive = true }
                                }
                            GamePhase.GAME_OVER ->
                                navController.navigate(GameOverRoute) {
                                    popUpTo(TurnIntroRoute) { inclusive = true }
                                }
                            else -> Unit
                        }
                    }

                    PlaceholderScreen(
                        title = stringResource(R.string.round_over),
                        actions = buildList {
                            state?.roundWords?.forEachIndexed { index, roundWord ->
                                add(PlaceholderAction(roundWord.word) { onToggleWord(index) })
                            }
                            add(PlaceholderAction(stringResource(R.string.continue_), onContinue))
                        },
                    )
                }

                composable<GameOverRoute> {
                    val onRematch: () -> Unit = {
                        gameViewModel.rematch()
                        navController.navigate(TurnIntroRoute) { popUpTo(GameGraphRoute) }
                    }
                    val onHome: () -> Unit = {
                        gameViewModel.abandon()
                        navController.navigate(HomeRoute) { popUpTo(HomeRoute) { inclusive = true } }
                    }

                    PlaceholderScreen(
                        title = stringResource(R.string.game_over),
                        actions = listOf(
                            PlaceholderAction(stringResource(R.string.rematch), onRematch),
                            PlaceholderAction(stringResource(R.string.home), onHome),
                        ),
                    )
                }
            }
        }
    }
}

/** A tappable line on a placeholder screen; replaced by real controls as screens land. */
private data class PlaceholderAction(val label: String, val onClick: () -> Unit)

@Composable
private fun PlaceholderScreen(title: String, actions: List<PlaceholderAction> = emptyList()) {
    Box(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            actions.forEach { action ->
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = action.onClick),
                )
            }
        }
    }
}
