package com.stint.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.common.timer.CountdownEngine
import java.time.Instant

/**
 * Countdown to [target] that ticks once per second **only while the UI is visible** (STARTED).
 *
 * Read the returned [State] inside the smallest composable that shows it: reading it higher up makes
 * everything below recompose every second (a whole LazyColumn, for instance).
 */
@Composable
fun rememberCountdown(target: Instant?): State<CountdownDisplayData> {
    val flow = remember(target) { CountdownEngine.createCountdownFlow(target) }
    return flow.collectAsStateWithLifecycle(initialValue = CountdownDisplayData(0, 0, 0, 0, isFinished = false))
}
