package com.filipfrlic.alias.domain.engine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CountdownTest {
    @Test fun `emits total down to zero`() = runTest {
        assertEquals(listOf(3, 2, 1, 0), countdownFlow(3).toList())
    }

    @Test fun `zero seconds emits just zero`() = runTest {
        assertEquals(listOf(0), countdownFlow(0).toList())
    }

    @Test fun `advances virtual time by tickMillis per tick`() = runTest {
        countdownFlow(2).toList()
        assertEquals(2000L, testScheduler.currentTime)
    }
}
