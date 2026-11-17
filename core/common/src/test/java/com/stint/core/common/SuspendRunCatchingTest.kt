package com.stint.core.common

import com.stint.core.common.coroutines.suspendRunCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SuspendRunCatchingTest {

    @Test
    fun returnsSuccessValue() {
        assertEquals(42, suspendRunCatching { 42 }.getOrNull())
    }

    @Test
    fun capturesRegularExceptions() {
        val result = suspendRunCatching { error("boom") }
        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
    }

    @Test
    fun rethrowsCancellationException() = runBlocking {
        try {
            suspendRunCatching { throw CancellationException("cancelled") }
            fail("CancellationException must propagate")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }
}
