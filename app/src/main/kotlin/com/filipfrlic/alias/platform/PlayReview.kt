package com.filipfrlic.alias.platform

import android.app.Activity
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import kotlinx.coroutines.CancellationException

private const val TAG = "PlayReview"

/**
 * Shows Play's in-app rating card over [activity]. Play decides whether it actually appears (it
 * enforces a quota per user and shows nothing on sideloaded or Play-less devices), and gives no
 * result either way, so there is nothing to report back: a failure is only logged.
 */
suspend fun launchPlayReview(activity: Activity) {
    try {
        val manager = ReviewManagerFactory.create(activity)
        val info = manager.requestReview()
        manager.launchReview(activity, info)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.i(TAG, "In-app review unavailable", e)
    }
}
