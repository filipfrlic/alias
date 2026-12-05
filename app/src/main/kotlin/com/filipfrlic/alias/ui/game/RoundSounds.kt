package com.filipfrlic.alias.ui.game

/**
 * The audible half of the round clock. Only the explainer feels the haptic ticks; at a loud table
 * the guessers and the other teams need to *hear* that time is running out and that it is up.
 *
 * An interface so [GameViewModel] stays free of Android types and its tests can count the calls.
 */
interface RoundSounds {
    /** One short tick for each of the closing seconds. */
    fun tick()

    /** The round is over. */
    fun timeUp()

    /** Plays nothing; the default for tests and previews. */
    object None : RoundSounds {
        override fun tick() = Unit
        override fun timeUp() = Unit
    }
}
