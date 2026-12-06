package com.filipfrlic.alias.ui.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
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
import com.filipfrlic.alias.platform.launchPlayReview
import com.filipfrlic.alias.ui.game.GameViewModel
import com.filipfrlic.alias.ui.game.over.GameOverScreen
import com.filipfrlic.alias.ui.game.play.PlayScreen
import com.filipfrlic.alias.ui.game.review.RoundReviewScreen
import com.filipfrlic.alias.ui.game.turn.TurnIntroScreen
import com.filipfrlic.alias.ui.home.HomeScreen
import com.filipfrlic.alias.ui.home.HomeViewModel
import com.filipfrlic.alias.ui.setup.SetupViewModel
import com.filipfrlic.alias.ui.setup.TeamSetupScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ENTER_MILLIS = 300
private const val EXIT_MILLIS = 200

/** Lets the podium and confetti play out before Play's rating card slides over them. */
private const val REVIEW_PROMPT_DELAY_MILLIS = 2_500L

/** Destinations slide in from a third of the way across the screen rather than the full width. */
private const val SLIDE_FRACTION = 3

/**
 * The whole navigation graph. Each screen is a plain composable taking state and callbacks, so the
 * wiring between them is decided once, in this file, rather than spread across the screens.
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

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier.fillMaxSize(),
        enterTransition = { slideInHorizontally { it / SLIDE_FRACTION } + fadeIn(tween(ENTER_MILLIS)) },
        exitTransition = { fadeOut(tween(EXIT_MILLIS)) },
        popEnterTransition = { fadeIn(tween(ENTER_MILLIS)) },
        popExitTransition = { slideOutHorizontally { it / SLIDE_FRACTION } + fadeOut(tween(EXIT_MILLIS)) },
    ) {
        composable<HomeRoute> {
            val homeViewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val hasSavedGame by homeViewModel.hasSavedGame.collectAsStateWithLifecycle()

            // resume() suspends, so "Nastavi igru" stays tappable while it runs; without this latch
            // a double tap pushes two copies of the game graph onto the back stack.
            var resuming by remember { mutableStateOf(false) }

            val onNewGame: () -> Unit = { navController.navigate(SetupRoute) }
            val onResume: () -> Unit = {
                if (!resuming) {
                    resuming = true
                    scope.launch {
                        try {
                            if (gameViewModel.resume()) {
                                navigateOnMain { navController.navigate(GameGraphRoute) }
                            } else {
                                // Nothing to resume: the button stays usable.
                                resuming = false
                            }
                        } catch (t: Throwable) {
                            // Never strand the button — a failed resume has to be retryable.
                            resuming = false
                            throw t
                        }
                    }
                }
            }

            HomeScreen(hasSavedGame, onNewGame, onResume)
        }

        composable<SetupRoute> {
            val setupViewModel: SetupViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val teams by setupViewModel.teams.collectAsStateWithLifecycle()
            val canStart by setupViewModel.canStart.collectAsStateWithLifecycle()
            val settings by setupViewModel.settings.collectAsStateWithLifecycle()

            // newGame() suspends, so "Pokreni igru" stays tappable while it runs; without this
            // latch a double tap builds two games and pushes two copies of the game graph.
            var starting by remember { mutableStateOf(false) }
            val resources = LocalResources.current

            val onStart: (List<TeamDraft>) -> Unit = { entered ->
                // Blank names become "Tim 2" / "Igrač 1" in the UI language; the names are stored
                // in the game, so they must be resolved here, where the resources are.
                val drafts = entered.mapIndexed { index, draft ->
                    draft.copy(
                        name = draft.name.ifBlank { resources.getString(R.string.default_team_name, index + 1) },
                        player1 = draft.player1.ifBlank { resources.getString(R.string.player_1) },
                        player2 = draft.player2.ifBlank { resources.getString(R.string.player_2) },
                    )
                }
                if (!starting) {
                    starting = true
                    scope.launch {
                        try {
                            gameViewModel.newGame(drafts)
                            navigateOnMain {
                                navController.navigate(GameGraphRoute) { popUpTo(HomeRoute) }
                            }
                        } catch (t: Throwable) {
                            // Never strand the button — a failed start has to be retryable.
                            starting = false
                            throw t
                        }
                    }
                }
            }
            val onBack: () -> Unit = { navController.popBackStack() }

            TeamSetupScreen(
                teams = teams,
                canStart = canStart,
                settings = settings,
                languages = setupViewModel.languages,
                onAddTeam = setupViewModel::addTeam,
                onRemoveTeam = setupViewModel::removeTeam,
                onUpdateTeam = setupViewModel::updateTeam,
                onUpdateSettings = setupViewModel::updateSettings,
                onBack = onBack,
                onStart = onStart,
            )
        }

        navigation<GameGraphRoute>(startDestination = TurnIntroRoute) {
            composable<TurnIntroRoute> {
                val state by gameViewModel.state.collectAsStateWithLifecycle()
                val preCountdown by gameViewModel.preCountdown.collectAsStateWithLifecycle()

                val onGo: () -> Unit = { gameViewModel.beginTurn() }
                val onAbandon: () -> Unit = {
                    gameViewModel.abandon()
                    navController.navigate(HomeRoute) { popUpTo(HomeRoute) { inclusive = true } }
                }

                // beginTurn() runs the "3, 2, 1" lead-in itself and only then flips the phase to
                // PLAYING, so the move to the play screen follows that state change rather than
                // the tap on "Kreni".
                //
                // This is also the landing pad for a resumed game: the game graph always starts at
                // this destination, so a restored state that is *not* a turn intro has to be
                // forwarded from here or it dead-ends (a saved REVIEW state left the player on a
                // turn intro whose "Kreni" did nothing). The pop-up-to semantics mirror the
                // transitions the review and game-over screens use themselves, so the back stack
                // stays the same shape however the destination was reached.
                LaunchedEffect(state?.phase) {
                    when (state?.phase) {
                        // launchSingleTop: a stale phase re-observed on re-entry to this
                        // destination (e.g. process restore) must not push a duplicate copy.
                        GamePhase.PLAYING ->
                            navController.navigate(PlayRoute) { launchSingleTop = true }
                        GamePhase.REVIEW ->
                            navController.navigate(ReviewRoute) {
                                popUpTo(TurnIntroRoute)
                                launchSingleTop = true
                            }
                        GamePhase.GAME_OVER ->
                            navController.navigate(GameOverRoute) {
                                popUpTo(TurnIntroRoute) { inclusive = true }
                                launchSingleTop = true
                            }
                        else -> Unit
                    }
                }

                rememberLastNonNull(state)?.let { game ->
                    TurnIntroScreen(
                        state = game,
                        preCountdown = preCountdown,
                        onBegin = onGo,
                        onAbandon = onAbandon,
                    )
                }
            }

            composable<PlayRoute> {
                val state by gameViewModel.state.collectAsStateWithLifecycle()
                val secondsLeft by gameViewModel.secondsLeft.collectAsStateWithLifecycle()

                val onCorrect: () -> Unit = { gameViewModel.markWord(correct = true) }
                val onSkip: () -> Unit = { gameViewModel.markWord(correct = false) }
                val onAbandon: () -> Unit = {
                    gameViewModel.abandon()
                    navController.navigate(HomeRoute) { popUpTo(HomeRoute) { inclusive = true } }
                }

                // The round ends on the clock, not on a tap, so the move to review is state-driven.
                LaunchedEffect(state?.phase) {
                    if (state?.phase == GamePhase.REVIEW) {
                        navController.navigate(ReviewRoute) { popUpTo(TurnIntroRoute) }
                    }
                }

                rememberLastNonNull(state)?.let { game ->
                    PlayScreen(
                        state = game,
                        secondsLeft = secondsLeft,
                        onMark = { correct -> if (correct) onCorrect() else onSkip() },
                        onAbandon = onAbandon,
                    )
                }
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

                state?.let { RoundReviewScreen(it, onToggleWord, onContinue) }
            }

            composable<GameOverRoute> {
                val state by gameViewModel.state.collectAsStateWithLifecycle()

                val onRematch: () -> Unit = {
                    gameViewModel.rematch()
                    navController.navigate(TurnIntroRoute) { popUpTo(GameGraphRoute) }
                }
                val onHome: () -> Unit = {
                    gameViewModel.abandon()
                    navController.navigate(HomeRoute) { popUpTo(HomeRoute) { inclusive = true } }
                }

                // Ask for a rating at the high point — confetti still falling, winner on screen —
                // but only once the celebration has had a moment. Handled before launching so a
                // recomposition can never ask twice.
                val askForReview by gameViewModel.askForReview.collectAsStateWithLifecycle()
                val activity = LocalActivity.current
                LaunchedEffect(askForReview) {
                    if (askForReview && activity != null) {
                        gameViewModel.reviewPromptHandled()
                        delay(REVIEW_PROMPT_DELAY_MILLIS)
                        launchPlayReview(activity)
                    }
                }

                state?.let { GameOverScreen(it, onRematch, onHome) }
            }
        }
    }
}

/**
 * Runs [block] — a `NavController` call — on the main thread.
 *
 * Navigation that follows a suspending call must not be left wherever the continuation happens to
 * land. [GameViewModel.newGame] and [GameViewModel.resume] suspend on DataStore, whose continuation
 * can resume on a DataStore worker thread; `NavController.navigate` then drives the back stack
 * entry's `LifecycleRegistry`, and `setCurrentState` is main-thread only. On device this survives by
 * luck: `rememberCoroutineScope` hands back `AndroidUiDispatcher`, which re-dispatches to the main
 * thread. A Compose test `Recomposer` running on an unconfined dispatcher does not, and the same
 * code crashes with "Method setCurrentState must be called on the main thread". Pinning the
 * navigation makes the thread a property of this code rather than of whoever supplied the
 * dispatcher.
 */
private suspend fun navigateOnMain(block: () -> Unit) {
    withContext(Dispatchers.Main.immediate) { block() }
}

/**
 * The last non-null [value] this call site has seen, so a screen can outlive the state it draws.
 *
 * [GameViewModel.abandon] nulls the game state and the destination then navigates away, but the
 * destination is not removed from the composition until its exit transition has finished. Rendering
 * straight off the live state left the turn-intro and play screens drawing nothing for those ~200 ms
 * — the content vanished and an empty background slid to the home screen. Holding the last state
 * means the screen fades out still showing what the player was looking at.
 *
 * A plain [remember] would be enough for the retention, but the value has to be *observable* so the
 * first non-null state arriving after a null one actually draws.
 */
@Composable
private fun <T : Any> rememberLastNonNull(value: T?): T? {
    // Written before it is read in the same composition, so this never invalidates a recorded read.
    val held = remember { mutableStateOf<T?>(null) }
    if (value != null) held.value = value
    return held.value
}
