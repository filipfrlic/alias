package com.filipfrlic.alias

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test fun `coroutines test runs`() = runTest { assertEquals(2, 1 + 1) }
}
