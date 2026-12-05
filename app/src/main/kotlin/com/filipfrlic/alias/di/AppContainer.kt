package com.filipfrlic.alias.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.filipfrlic.alias.AliasApp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.data.game.GameStateRepository
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.data.usage.UsageRepository
import com.filipfrlic.alias.data.words.RawResourceWordSource
import com.filipfrlic.alias.data.words.WordRepository
import com.filipfrlic.alias.platform.ToneRoundSounds
import com.filipfrlic.alias.ui.game.GameViewModel
import com.filipfrlic.alias.ui.game.RoundSounds
import com.filipfrlic.alias.ui.home.HomeViewModel
import com.filipfrlic.alias.ui.setup.SetupViewModel
import kotlin.random.Random

/**
 * Hand-rolled dependency container: the app is small enough that a DI framework would cost more
 * than it saves. Created once in [AliasApp.onCreate] and reached from view models through
 * [AppViewModelProvider].
 *
 * DataStore requires exactly one instance per file for the lifetime of the process, which is why
 * both stores are built here and nowhere else.
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    // A half-written store file — a kill mid-write, a bad restore — otherwise makes every read
    // throw CorruptionException for the rest of the install: the app would launch straight into a
    // crash loop with no way out but clearing its data. Both stores hold nothing precious (the
    // settings have defaults, the saved game is one match), so starting over beats staying broken.
    private val settingsDataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { appContext.preferencesDataStoreFile(SETTINGS_STORE) },
    )

    private val gameDataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { appContext.preferencesDataStoreFile(GAME_STORE) },
    )

    val wordRepository: WordRepository = WordRepository(
        RawResourceWordSource(
            context = appContext,
            resIds = listOf(R.raw.words_hr_a, R.raw.words_hr_b, R.raw.words_hr_c, R.raw.words_hr_d),
        ),
    )

    val settingsRepository: SettingsRepository = SettingsRepository(settingsDataStore)

    val gameStateRepository: GameStateRepository = GameStateRepository(gameDataStore)

    val usageRepository: UsageRepository = UsageRepository(settingsDataStore)

    val random: Random = Random.Default

    /** Process-wide so the time-up tone outlives the play screen it was started from. */
    val roundSounds: RoundSounds = ToneRoundSounds()

    private companion object {
        const val SETTINGS_STORE = "settings"
        const val GAME_STORE = "game"
    }
}

/**
 * The one factory every screen uses. Each view model is built from the [AppContainer] that hangs
 * off the [AliasApp] instance, which [CreationExtras] hands us via
 * [ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] — that is how a `ViewModel` gets at
 * application-scoped collaborators without taking an Android dependency of its own.
 */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(gameRepo = aliasApp().container.gameStateRepository)
        }
        initializer {
            SetupViewModel(settingsRepo = aliasApp().container.settingsRepository)
        }
        initializer {
            val container = aliasApp().container
            GameViewModel(
                wordRepo = container.wordRepository,
                settingsRepo = container.settingsRepository,
                gameRepo = container.gameStateRepository,
                usageRepo = container.usageRepository,
                random = container.random,
                sounds = container.roundSounds,
            )
        }
    }
}

private fun CreationExtras.aliasApp(): AliasApp =
    checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as? AliasApp) {
        "AppViewModelProvider.Factory needs the AliasApp application in its CreationExtras"
    }
