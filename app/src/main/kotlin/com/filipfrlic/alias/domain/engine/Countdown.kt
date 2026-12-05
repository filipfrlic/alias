package com.filipfrlic.alias.domain.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits totalSeconds immediately, then one value per tickMillis down to and including 0, then completes. */
fun countdownFlow(totalSeconds: Int, tickMillis: Long = 1_000L): Flow<Int> = flow {
    emit(totalSeconds)
    for (i in totalSeconds - 1 downTo 0) {
        delay(tickMillis)
        emit(i)
    }
}
