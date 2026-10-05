package com.stint.core.common.timer

import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.common.time.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Instant

object CountdownEngine {

    fun createCountdownFlow(targetInstant: Instant?): Flow<CountdownDisplayData> = flow {
        if (targetInstant == null) {
            emit(CountdownDisplayData(0, 0, 0, 0, isFinished = true))
            return@flow
        }

        while (true) {
            val now = Instant.now()
            val remainingMillis = targetInstant.toEpochMilli() - now.toEpochMilli()
            val displayData = TimeUtils.formatCountdown(remainingMillis)
            emit(displayData)

            if (displayData.isFinished) {
                break
            }
            delay(1000L)
        }
    }
}
