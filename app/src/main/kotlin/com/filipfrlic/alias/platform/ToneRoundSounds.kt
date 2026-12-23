package com.filipfrlic.alias.platform

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import com.filipfrlic.alias.ui.game.RoundSounds

private const val TAG = "ToneRoundSounds"
private const val VOLUME_PERCENT = 85
private const val TICK_MILLIS = 90
private const val TIME_UP_MILLIS = 900

/**
 * [RoundSounds] from the system [ToneGenerator]: no audio assets, no extra dependency, and it plays
 * on the media stream so the phone's volume rocker controls it.
 *
 * The generator is created lazily and kept for the life of the process (it is owned by
 * `AppContainer`): the time-up tone must keep sounding after the play screen has already left.
 * Creating one can fail on devices with no free audio track; the game must never crash over a
 * beep, so a failure leaves the round silent.
 */
class ToneRoundSounds : RoundSounds {
    private val generator: ToneGenerator? by lazy {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME_PERCENT)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No tone generator available; rounds will be silent", e)
            null
        }
    }

    override fun tick() {
        generator?.startTone(ToneGenerator.TONE_PROP_BEEP, TICK_MILLIS)
    }

    override fun timeUp() {
        generator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, TIME_UP_MILLIS)
    }
}
