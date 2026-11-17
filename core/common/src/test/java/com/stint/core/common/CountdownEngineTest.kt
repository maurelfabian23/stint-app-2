package com.stint.core.common

import com.stint.core.common.timer.CountdownEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CountdownEngineTest {

    @Test
    fun nullTarget_reportsFinishedImmediately() = runBlocking {
        // Documents WHY callers must not schedule a "reload when finished" countdown on a null
        // target: it completes instantly and would trigger a reload loop.
        assertTrue(CountdownEngine.createCountdownFlow(null).first().isFinished)
    }

    @Test
    fun futureTarget_isNotFinished() = runBlocking {
        val data = CountdownEngine.createCountdownFlow(Instant.now().plusSeconds(3600)).first()
        assertFalse(data.isFinished)
    }
}
